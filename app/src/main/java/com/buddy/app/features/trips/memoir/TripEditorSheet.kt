package com.buddy.app.features.trips.memoir

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.buddy.app.core.data.model.ApiJourney
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope

/**
 * Espejo de TripEditorSheet (TripsView.swift): editor DIRECTO sin book view.
 *
 * "Tu historia empieza aquí" / "+" → onEdit(-1): si el libro solo tiene la
 * página vacía del init se edita esa, si no se crea una página nueva.
 * Tap en una página existente → onEdit(index): editor en esa página.
 * Al salir del editor (isEditing = false) se cierra la pantalla completa.
 *
 * isStandaloneShare (Fase 2 "Compartir un lugar"): sin tarjeta de trip ni
 * botón "Publicar" visible para este journey (TripsViewModel.visibleTrips lo
 * excluye a propósito — ver ese archivo), así que salir del editor con
 * contenido ES el acto de publicar, sin segundo paso manual.
 */
@Composable
fun TripEditorSheet(
    journey: ApiJourney,
    initialPage: Int,
    isStandaloneShare: Boolean = false,
    /** Trip en curso abierto directo desde Yo o al crearlo (Keyla, 28 Nov 2026). */
    isTripWorkspace: Boolean = false,
    onTripPublished: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val persistence = remember { MemoirPersistence(context.applicationContext) }
    val book = remember(journey.id) { TripBookState(journey.id, persistence, scope) }
    val publishVm: MemoirPublishViewModel = hiltViewModel()
    var didStart by remember { mutableStateOf(false) }
    val sessionVm: com.buddy.app.features.authentication.SessionViewModel = hiltViewModel()
    val session by sessionVm.session.collectAsState()
    var openCameraOnStart by remember { mutableStateOf(false) }
    var choosingPlace by remember { mutableStateOf(false) }
    val isDraft = com.buddy.app.features.trips.TripDraft.isDraft(journey.id)
    var isPublishingShare by remember { mutableStateOf(false) }
    // Salir del editor de UNA página (el check del canvas) solo guarda esa
    // página — no es "terminé de compartir". Este confirm es el único lugar
    // donde esa decisión se toma explícitamente.
    var showShareConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Guard: igual que iOS — el arranque solo corre una vez
        if (didStart) return@LaunchedEffect
        didStart = true
        if (isTripWorkspace) {
            // Páginas vacías que quedaron si la app se cerró a mitad: fuera.
            // Solo páginas de verdad vacías: sin fotos y con el fondo por defecto (o ninguno).
            val withPhotos = book.pages.filter { pg ->
                pg.itemSnapshots.isNotEmpty() || (pg.backgroundImageFile != null && !pg.backgroundImageFile.startsWith("bg_strip_"))
            }
            if (withPhotos.isNotEmpty() && withPhotos.size != book.pages.size) {
                book.pages.clear(); book.pages.addAll(withPhotos)
                val snapshot = withPhotos.toList()
                scope.launch(kotlinx.coroutines.Dispatchers.IO) { persistence.save(snapshot, journey.id) }
            }
            // Con fotos: se abre en la primera para revisar y publicar. Sin fotos: cámara.
            if (withPhotos.isNotEmpty()) { book.enterEdit(0); return@LaunchedEffect }
            openCameraOnStart = true
        }
        if (initialPage == -1) {
            // "Nuevo momento": si solo existe la página vacía del init,
            // editarla en vez de añadir otra (evita la página fantasma).
            val onlyEmptyPage = book.pages.size == 1 &&
                book.pages[0].itemSnapshots.isEmpty() &&
                book.pages[0].backgroundImageFile == null
            if (onlyEmptyPage) book.enterEdit(0) else book.addPage()
        } else {
            book.enterEdit(initialPage.coerceIn(0, book.pages.size - 1))
        }
    }

    // Espejo de onChange(bookVM.isEditing): salir del editor cierra la pantalla
    LaunchedEffect(book.isEditing) {
        if (!didStart || book.isEditing) return@LaunchedEffect
        if (isStandaloneShare) {
            val hasContent = book.pages.any { it.itemSnapshots.isNotEmpty() || it.backgroundImageFile != null }
            if (hasContent) {
                showShareConfirm = true   // guardaste la foto — ¿ya terminaste?
            } else {
                // Sin fotos — nada que compartir. El journey queda sin publicar
                // (is_public sigue false, nunca visible) y se descarta.
                onDismiss()
            }
        } else {
            onDismiss()
        }
    }

    if (book.isEditing) {
        // isStandaloneShare ES el caso de la recomendación: se entró desde
        // "Compartir un lugar" y lo que se guarda tiene que quedar publicado.
        TripCanvasEditor(
            book, publicaAlGuardar = isStandaloneShare,
            onPublishTrip = if (isTripWorkspace) ({
                // viewModelScope: sigue publicando aunque la pantalla ya se cerró.
                // Aviso claro de inicio, éxito o error (Keyla, 28 Nov 2026): las
                // fotos siguen guardadas en el teléfono si falla.
                val pages = book.pages.filter { pg ->
                    pg.itemSnapshots.isNotEmpty() || (pg.backgroundImageFile != null && !pg.backgroundImageFile.startsWith("bg_strip_"))
                }.toList()
                val app = context.applicationContext
                if (pages.isNotEmpty()) publishVm.viewModelScope.launch {
                    android.widget.Toast.makeText(app, "Publicando tu trip…", android.widget.Toast.LENGTH_SHORT).show()
                    val ok = publishVm.publish(journey, pages, persistence)
                    android.widget.Toast.makeText(
                        app,
                        if (ok) "Listo, tu trip ya está publicado"
                        else "Sin señal: no se publicó. Tus fotos siguen guardadas.",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    onTripPublished()
                }
            }) else null,
            autoOpenCamera = openCameraOnStart,
            signInBeforePublish = isTripWorkspace && session?.isVerified != true,
            onSignIn = { sessionVm.signInWithGoogle(context) },
            onChoosePlace = if (isTripWorkspace && isDraft) ({ choosingPlace = true }) else null,
        )
    }

    // Borrador: el lugar se elige al publicar; ahí se crea el trip, se mueven las
    // fotos a su id y se publica (Keyla, 28 Nov 2026, como iOS).
    if (choosingPlace) {
        androidx.activity.compose.BackHandler { choosingPlace = false }
        com.buddy.app.features.trips.register.RegisterTripScreen(
            heading = "Publica tu trip",
            submitTitle = "Publicar trip",
            previewPages = remember { book.previewPages() },
            onCreated = { created ->
                choosingPlace = false
                val w = book.editingCanvas.canvasW; val h = book.editingCanvas.canvasH
                book.exitEdit(w, h)
                val app = context.applicationContext
                val draftPages = book.pages.toList()
                publishVm.viewModelScope.launch {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        persistence.save(draftPages, journey.id)
                        persistence.moveAll(journey.id, created.id)
                    }
                    com.buddy.app.features.trips.TripDraft.clear(app, deleteFiles = false)
                    android.widget.Toast.makeText(app, "Publicando tu trip…", android.widget.Toast.LENGTH_SHORT).show()
                    val pages = draftPages.filter { pg ->
                        pg.itemSnapshots.isNotEmpty() || (pg.backgroundImageFile != null && !pg.backgroundImageFile.startsWith("bg_strip_"))
                    }
                    val ok = publishVm.publish(created, pages, persistence)
                    android.widget.Toast.makeText(app,
                        if (ok) "Listo, tu trip ya está publicado" else "Sin señal: no se publicó. Tus fotos siguen guardadas.",
                        android.widget.Toast.LENGTH_LONG).show()
                    onTripPublished()
                }
            },
            onBack = { choosingPlace = false },
        )
        return
    }

    if (showShareConfirm) {
        AlertDialog(
            onDismissRequest = { showShareConfirm = false; onDismiss() },
            title = { Text("¿Listo para compartir?") },
            confirmButton = {
                TextButton(onClick = {
                    showShareConfirm = false
                    if (!isPublishingShare) {
                        isPublishingShare = true
                        scope.launch {
                            publishVm.publish(journey, book.pages.toList(), persistence)
                            onDismiss()
                        }
                    }
                }) { Text("Compartir") }
            },
            dismissButton = {
                TextButton(onClick = { showShareConfirm = false; book.addPage() }) {
                    Text("Agregar otra foto")
                }
            },
        )
    }
}
