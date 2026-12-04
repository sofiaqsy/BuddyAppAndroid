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
import org.junit.After
import org.junit.Assert.assertEquals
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
    @get:Rule val compose = createComposeRule()
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val journeyId = "test-editor-${UUID.randomUUID()}"

    @After fun clean() {
        Thread.sleep(300)   // deja terminar el último guardado en disco
        MemoirPersistence(ctx).deleteAll(journeyId)
    }

    private fun open(): TripBookState {
        lateinit var book: TripBookState
        compose.setContent {
            val scope = rememberCoroutineScope()
            val b = remember { TripBookState(journeyId, MemoirPersistence(ctx), scope) }
            book = b
            // Como TripEditorSheet: el editor se abre desde un LaunchedEffect.
            LaunchedEffect(Unit) { b.enterEdit(0) }
            if (b.isEditing) TripCanvasEditor(b, onPublishTrip = {})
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
}
