package com.buddy.app

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.features.trips.memoir.MemoirPersistence
import com.buddy.app.features.trips.memoir.TripBookState
import com.buddy.app.features.trips.memoir.TripCanvasEditor
import com.buddy.app.features.trips.memoir.UsarFoto
import com.buddy.app.features.trips.memoir.UsarFotoContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Editor de páginas como iOS (tablero «Crear publicación · 2»): «Página X de N», Deshacer,
 * Stickers, Texto, tira «PÁGINAS» y «Siguiente». Usa un borrador de prueba solo en el
 * teléfono (se borra al terminar); nada va al servidor.
 */
@RunWith(AndroidJUnit4::class)
class CanvasEditorJourneysTest {
    @get:Rule(order = 0) val camera: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(android.Manifest.permission.CAMERA)
    @get:Rule(order = 1) val compose = createComposeRule()
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val journeyId = "test-editor-${UUID.randomUUID()}"

    @After fun clean() {
        Thread.sleep(300)   // deja terminar el último guardado en disco
        MemoirPersistence(ctx).deleteAll(journeyId)
    }

    private fun open(cameraFirst: Boolean = false): TripBookState {
        lateinit var book: TripBookState
        compose.setContent {
            val scope = rememberCoroutineScope()
            val b = remember { TripBookState(journeyId, MemoirPersistence(ctx), scope) }
            book = b
            // Como TripEditorSheet: el editor se abre desde un LaunchedEffect.
            LaunchedEffect(Unit) { b.enterEdit(0) }
            if (b.isEditing) TripCanvasEditor(b, onPublishTrip = {}, cameraFirst = cameraFirst)
        }
        compose.waitForIdle()
        // La página se carga del teléfono; mientras tanto el aviso bloquea los toques.
        compose.waitUntil(5_000) { !book.isLoadingPage }
        compose.waitForIdle()
        return book
    }

    @Test fun stickers_text_undo_andNothingToPublish() {
        val book = open()
        compose.onNodeWithText("Página 1 de 1").assertExists()
        compose.onNodeWithContentDescription("Volver a elegir fotos").assertExists()
        compose.onNodeWithContentDescription("Deshacer").assertIsNotEnabled()

        compose.onNodeWithText("Stickers").performClick()
        compose.onNodeWithContentDescription("Sticker VILLA RICA").performClick()
        compose.waitForIdle()
        assertEquals(1, book.editingCanvas.items.size)
        assertTrue(book.editingCanvas.items[0].isSticker)

        compose.onNodeWithContentDescription("Deshacer").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(0, book.editingCanvas.items.size)

        compose.onNodeWithText("Texto").performClick()
        compose.onNodeWithText("Se agrega como sticker sobre la página.").assertExists()
        compose.onNodeWithTag("textoSticker").performTextInput("Oxa")
        compose.onNodeWithText("Agregar").performClick()
        compose.waitForIdle()
        assertEquals(1, book.editingCanvas.items.size)
        compose.onNodeWithContentDescription("Deshacer").performClick()
        compose.waitForIdle()

        // Sin fotos, «Siguiente» pide agregar una (iOS showNothingToPublish).
        compose.onNodeWithTag("editorNext").performClick()
        compose.onNodeWithText("Agrega al menos una foto").assertExists()
        compose.onNodeWithText("Cerrar").performClick()
    }

    @Test fun pageStrip_longPress_removesOnlyPageContent() {
        val book = open()
        compose.onNodeWithText("PÁGINAS").assertExists()
        compose.onNodeWithContentDescription("Agregar una página").assertExists()
        compose.onNodeWithText("Stickers").performClick()
        // «MI TRIP» queda fuera de la pantalla en la fila: se desliza hasta él.
        compose.onNodeWithContentDescription("Sticker MI TRIP").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(1, book.editingCanvas.items.size)

        compose.onNodeWithContentDescription("Página 1, seleccionada").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.waitUntil(3_000) { compose.onAllNodesWithText("Quitar página").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Quitar página").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("¿Quitar esta página?").assertExists()
        compose.onNodeWithText("Se quita de esta publicación. Tus fotos de la galería no cambian.").assertExists()
        compose.onNodeWithText("Quitar página").performClick()
        compose.waitForIdle()
        // La única página no se borra: se vacía, y se puede deshacer.
        assertEquals(1, book.pages.size)
        assertEquals(0, book.editingCanvas.items.size)
        compose.onNodeWithContentDescription("Deshacer").assertIsEnabled()
    }

    private fun photo(): android.graphics.Bitmap =
        android.graphics.Bitmap.createBitmap(300, 400, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.rgb(90, 140, 110)) }

    /** Columna derecha en el orden de iOS; «Fondo» vuelve la foto el fondo, se deshace
     *  y queda guardado con la página como {pageId}_bg.jpg. */
    @Test fun rightColumn_fondo_undo_andSavedWithThePage() {
        val book = open()
        compose.runOnUiThread { book.editingCanvas.addPhoto(photo()) }
        compose.waitForIdle()
        listOf("Copiar", "Silueta", "Recortar", "Marco", "Fondo", "Bordes", "Borrar").forEach {
            compose.onNodeWithContentDescription(it).assertExists()
        }

        compose.onNodeWithContentDescription("Fondo").performClick()
        compose.waitForIdle()
        assertEquals(0, book.editingCanvas.items.size)
        assertTrue(book.editingCanvas.hasPhotoBackground)
        compose.onNodeWithTag("fondoBadge").assertExists()
        compose.onNodeWithText("Toca para agregar tus fotos").assertDoesNotExist()

        compose.onNodeWithContentDescription("Deshacer").performClick()
        compose.waitForIdle()
        assertEquals(1, book.editingCanvas.items.size)
        assertFalse(book.editingCanvas.hasPhotoBackground)
        compose.onNodeWithTag("fondoBadge").assertDoesNotExist()

        compose.runOnUiThread {
            val c = book.editingCanvas
            c.useAsBackground(c.items[0].id)
            book.exitEdit(c.canvasW, c.canvasH)
        }
        compose.waitForIdle()
        Thread.sleep(500)   // guardado en disco
        val page = MemoirPersistence(ctx).load(journeyId).single()
        assertEquals("${page.id}_bg.jpg", page.backgroundImageFile)

        // Al reabrir el borrador el fondo sigue siendo un fondo (sin velo, con la marca).
        lateinit var again: TripBookState
        compose.runOnUiThread {
            again = TripBookState(journeyId, MemoirPersistence(ctx), kotlinx.coroutines.MainScope())
            again.enterEdit(0)
        }
        compose.waitUntil(5_000) { !again.isLoadingPage }
        assertTrue(again.editingCanvas.hasPhotoBackground)
        assertTrue(again.editingCanvas.backgroundBitmap != null)
    }

    @Test fun usarFoto_textsLikeIos_andChoice() {
        var picked: UsarFoto? = null
        var photos by mutableStateOf(listOf(photo()))
        compose.setContent { UsarFotoContent(photos, pageNumber = 2, nextPageNumber = 4) { picked = it } }
        listOf(
            "FOTO ELEGIDA", "¿Cómo quieres usarla?",
            "Recortar como sticker", "NUEVO", "Quitamos el fondo y queda solo la figura",
            "Usar como fondo", "Reemplaza el fondo de esta página",
            "Pegar encima con marco", "Como una foto impresa sobre el fondo",
            "Nueva página", "La foto va sola, en la página 4",
            "Agregar a la página 2",
        ).forEach { compose.onNodeWithText(it).assertExists() }

        compose.onNodeWithText("Nueva página").performClick()
        compose.onNodeWithText("Agregar como página 4").assertExists()
        compose.onNodeWithTag("usarFotoAgregar").performClick()
        assertEquals(UsarFoto.NEW_PAGE, picked)

        photos = listOf(photo(), photo())
        compose.onNodeWithText("2 FOTOS ELEGIDAS").assertExists()
        compose.onNodeWithText("¿Cómo quieres usarlas?").assertExists()
    }

    // ── Cámara primero (iOS cameraFirst): nuevo trip sin fotos ──────────────

    @Test fun cameraFirst_closingWithoutPhotos_closesTheFlow() {
        val book = open(cameraFirst = true)
        compose.onNodeWithContentDescription("Cancelar").assertExists()
        compose.onNodeWithContentDescription("Siguiente, 0 fotos").assertExists()
        compose.onNodeWithContentDescription("Cancelar").performClick()
        compose.waitForIdle()
        assertFalse(book.isEditing)
    }

    @Test fun cameraFirst_photoGoesToThePage_andTheEditorStays() {
        val book = open(cameraFirst = true)
        val shutter = androidx.compose.ui.test.hasContentDescription("Tomar foto") and androidx.compose.ui.test.isEnabled()
        compose.waitUntil(10_000) { compose.onAllNodes(shutter).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(1_000)   // la vista previa de la cámara termina de arrancar
        compose.onNode(shutter).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("1 de 10 fotos").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Foto 1").assertExists()
        compose.onNodeWithContentDescription("Siguiente, 1 fotos").performClick()
        compose.waitUntil(10_000) { book.editingCanvas.items.size == 1 }
        assertTrue(book.isEditing)
        assertEquals(1, book.pages.size)
        compose.onNodeWithText("Página 1 de 1").assertExists()
    }
}
