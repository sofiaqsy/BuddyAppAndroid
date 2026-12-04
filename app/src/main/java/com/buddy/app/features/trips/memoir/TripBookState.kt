package com.buddy.app.features.trips.memoir

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Espejo de NotificationCenter .memoirPageSaved (iOS): tick observable que
 * incrementa tras cada guardado — TripFeedCard lo observa para recargar
 * las portadas locales.
 */
object MemoirEvents {
    var saveTick by mutableStateOf(0)
}

/**
 * Estado del Trip Book — port de TripBookViewModel.swift.
 * pages + página actual + modo edición, con caché de canvas por página
 * mientras se edita, flush a disco al salir.
 */
class TripBookState(
    val journeyId: String,
    private val persistence: MemoirPersistence,
    private val scope: CoroutineScope,
) {
    val pages = mutableStateListOf<CollagePage>()
    var currentPageIndex by mutableIntStateOf(0)
    var isEditing by mutableStateOf(false)
    var editingCanvas by mutableStateOf(CanvasState())
    var isLoadingPage by mutableStateOf(false)

    private val vmCache = mutableMapOf<String, CanvasState>()
    /** Página creada al abrir el editor: si se sale sin fotos se descarta (como iOS). */
    private var pageAddedThisSession: String? = null

    init {
        pages.addAll(persistence.load(journeyId))
        if (pages.isEmpty()) pages.add(CollagePage())
        assignBackgroundStrips()
    }

    // ── Enter / Exit edit ────────────────────────────────────────────────────

    fun enterEdit(index: Int) {
        pageAddedThisSession = null
        currentPageIndex = index
        isEditing = true
        val id = pages[index].id
        vmCache[id]?.let { editingCanvas = it; return }
        loadPage(index)
    }

    /** Portadas para la pre-visualización al publicar (como iOS, 28 Nov 2026). */
    fun previewPages(): List<String> {
        val currentId = pages.getOrNull(currentPageIndex)?.id
        return pages.mapNotNull { page ->
            val live = if (page.id == currentId && isEditing) editingCanvas else vmCache[page.id]
            val fresh = live?.takeIf { it.canvasW > 0f }?.let { c ->
                persistence.generateThumbnail(c.sortedItems, c.backgroundBitmap, c.backgroundRGBA,
                    c.canvasW, c.canvasH, page.id, journeyId, veil = !c.hasPhotoBackground)
            }
            (fresh ?: page.thumbnailFileName)?.let { f ->
                persistence.thumbnailFile(f, journeyId).takeIf { it.exists() }
                    // La versión en la URL evita que Coil muestre una miniatura vieja.
                    ?.let { "file://${it.absolutePath}?v=${it.lastModified()}" }
            }
        }
    }

    fun exitEdit(canvasW: Float, canvasH: Float) {
        if (canvasW > 0f) {
            editingCanvas.canvasW = canvasW
            editingCanvas.canvasH = canvasH
        }
        vmCache[pages[currentPageIndex].id] = editingCanvas
        flushCacheToDisk()
        // Espejo de discardAddedPageIfEmpty (iOS): la página nueva sin fotos no queda.
        pageAddedThisSession?.let { id ->
            val idx = pages.indexOfFirst { it.id == id }
            if (idx >= 0 && pages.size > 1 && pages[idx].itemSnapshots.isEmpty()) {
                pages.removeAt(idx)
                if (currentPageIndex >= pages.size) currentPageIndex = pages.size - 1
            }
        }
        pageAddedThisSession = null
        vmCache.clear()
        isEditing = false
        saveAsync()
    }

    // ── Navegación entre páginas dentro del editor ───────────────────────────

    fun navigateToNext() {
        if (currentPageIndex < pages.size - 1) switchPage(currentPageIndex + 1)
    }

    fun navigateToPrevious() {
        if (currentPageIndex > 0) switchPage(currentPageIndex - 1)
    }

    /** Tocar una miniatura de la tira «PÁGINAS» (iOS goToPage). */
    fun goToPage(index: Int) {
        if (index !in pages.indices || index == currentPageIndex) return
        switchPage(index)
    }

    /**
     * «Quitar página» desde la tira, sin salir del editor (iOS: deletePage + enterEdit).
     * Con una sola página no se quita la página: el editor vacía sus fotos.
     */
    fun removePageInEditor(index: Int) {
        if (pages.size <= 1 || index !in pages.indices) return
        val removed = pages[index].id
        vmCache.remove(removed)
        pages.removeAt(index)
        if (pageAddedThisSession == removed) pageAddedThisSession = null
        currentPageIndex = index.coerceAtMost(pages.size - 1)
        val id = pages[currentPageIndex].id
        val cached = vmCache[id]
        if (cached != null) editingCanvas = cached else loadPage(currentPageIndex)
        saveAsync()
    }

    /**
     * Qué dibujar en cada miniatura de la tira: la página abierta y las ya visitadas se
     * dibujan de lo que hay en memoria; las otras usan su miniatura guardada.
     * Se llama en el hilo principal; el dibujo se hace después, fuera de él.
     */
    fun stripSources(): List<StripSource> = pages.mapIndexed { i, page ->
        val live = if (i == currentPageIndex && isEditing) editingCanvas else vmCache[page.id]
        if (live != null) StripSource.Live(live.sortedItems, live.backgroundBitmap, live.backgroundRGBA, !live.hasPhotoBackground)
        else StripSource.Saved(page.thumbnailFileName, page.editVersion)
    }

    private val stripCache = java.util.concurrent.ConcurrentHashMap<String, android.graphics.Bitmap>()

    /** Dibuja una miniatura de la tira (fuera del hilo principal). */
    fun stripThumb(src: StripSource, w: Float, h: Float): android.graphics.Bitmap? = when (src) {
        is StripSource.Live -> persistence.renderPage(src.items, src.bg, src.rgba, w, h, 0.35f, src.veil)
        is StripSource.Saved -> src.file?.let { f ->
            val key = "$f:${src.version}"
            stripCache[key] ?: persistence.loadThumbnailSmall(f, journeyId)?.also { stripCache[key] = it }
        }
    }

    private fun switchPage(index: Int) {
        vmCache[pages[currentPageIndex].id] = editingCanvas
        currentPageIndex = index
        val id = pages[index].id
        vmCache[id]?.let { editingCanvas = it; return }
        loadPage(index)
    }

    private fun loadPage(index: Int) {
        isLoadingPage = true
        val page = pages[index]
        scope.launch {
            val (items, bg) = withContext(Dispatchers.IO) {
                persistence.buildItems(page, journeyId) to
                    page.backgroundImageFile?.let { persistence.loadBackground(it, journeyId) }
            }
            val canvas = CanvasState().apply {
                backgroundRGBA = page.backgroundRGBA
                backgroundBitmap = bg
                hasPhotoBackground = bg != null && page.backgroundImageFile?.startsWith("bg_strip_") == false
                if (hasPhotoBackground) savedBackground = bg
                this.items.addAll(items)
            }
            if (pages.getOrNull(index)?.id == page.id) {
                vmCache[page.id] = canvas
                editingCanvas = canvas
            }
            isLoadingPage = false
        }
    }

    // ── Add / Delete páginas ─────────────────────────────────────────────────

    fun addPage() {
        if (isEditing) vmCache[pages[currentPageIndex].id] = editingCanvas
        var newPage = CollagePage()
        val newCanvas = CanvasState()
        val stripFile = "bg_strip_${pages.size % 3}.jpg"
        if (persistence.backgroundStripExists(stripFile)) {
            newPage = newPage.copy(backgroundImageFile = stripFile)
            newCanvas.backgroundBitmap = persistence.loadBackground(stripFile, journeyId)
        }
        pages.add(newPage)
        pageAddedThisSession = newPage.id
        currentPageIndex = pages.size - 1
        vmCache[newPage.id] = newCanvas
        editingCanvas = newCanvas
        isEditing = true
        saveAsync()
    }

    fun deletePage(index: Int) {
        if (pages.size <= 1) return
        vmCache.remove(pages[index].id)
        pages.removeAt(index)
        if (currentPageIndex >= pages.size) currentPageIndex = pages.size - 1
        if (isEditing) isEditing = false
        saveAsync()
    }

    // ── Privados ─────────────────────────────────────────────────────────────

    private fun flushCacheToDisk() {
        for ((pageId, canvas) in vmCache) {
            val idx = pages.indexOfFirst { it.id == pageId }
            if (idx < 0) continue
            val ownBg = canvas.backgroundBitmap.takeIf { canvas.hasPhotoBackground }
            var snap = persistence.snapshot(
                canvas.items.toList(), canvas.backgroundRGBA, pages[idx], journeyId,
                photoBackground = ownBg, writeBackground = ownBg != null && ownBg !== canvas.savedBackground,
            )
            canvas.savedBackground = ownBg
            val thumb = persistence.generateThumbnail(
                canvas.sortedItems, canvas.backgroundBitmap, canvas.backgroundRGBA,
                canvas.canvasW, canvas.canvasH, pageId, journeyId, veil = !canvas.hasPhotoBackground,
            )
            if (thumb != null) snap = snap.copy(thumbnailFileName = thumb)
            pages[idx] = snap.copy(editVersion = pages[idx].editVersion + 1)
        }
    }

    private fun assignBackgroundStrips() {
        var changed = false
        for (i in pages.indices) {
            if (pages[i].backgroundImageFile != null) continue
            val stripFile = "bg_strip_${i % 3}.jpg"
            if (persistence.backgroundStripExists(stripFile)) {
                pages[i] = pages[i].copy(backgroundImageFile = stripFile)
                changed = true
            }
        }
        if (changed) saveAsync()
    }

    private fun saveAsync() {
        val snapshot = pages.toList()
        scope.launch(Dispatchers.IO) {
            persistence.save(snapshot, journeyId)
            // Notificar DESPUÉS de que el guardado termine (como iOS)
            MemoirEvents.saveTick++
        }
    }
}

/** Fuente de una miniatura de la tira «PÁGINAS» del editor. */
sealed interface StripSource {
    class Live(val items: List<CollageItem>, val bg: android.graphics.Bitmap?, val rgba: List<Double>, val veil: Boolean) : StripSource
    data class Saved(val file: String?, val version: Int) : StripSource
}
