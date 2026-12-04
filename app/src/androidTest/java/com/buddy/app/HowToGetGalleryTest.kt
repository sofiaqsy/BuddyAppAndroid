package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.business.BusinessHowToGetEditor
import com.buddy.app.features.business.HowToGetLoad
import com.buddy.app.features.business.HowToGetStepEditor
import com.buddy.app.features.place.VisitInfo
import com.buddy.app.features.place.VisitStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Negocio · Ubicación → Cómo llegar (iOS 5f2a600, Keyla 3-4 Dic 2026) con datos de ejemplo:
 * sin red ni sesión, nada se guarda en el servidor. Guarda files/howtoget-N.png para mirarla.
 */
@RunWith(AndroidJUnit4::class)
class HowToGetGalleryTest {
    @get:Rule val compose = createComposeRule()

    private val card = ApiPlaceCard(id = "s1", name = "Lunayesitos", lat = -10.7351, lng = -75.2676)
    private val saved = VisitInfo(startPoint = "Mercado municipal", steps = listOf(
        VisitStep("Toma un mototaxi al puente", mode = "mototaxi", minutes = 10, cost = 5.0),
        VisitStep("Sube por la escalera", mode = "a_pie", minutes = 5)))

    private fun shot(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val image = node.captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun editor_showsSaved_changesStart_andSaves() {
        var sent: Pair<String?, List<VisitStep>>? = null
        var closed = 0
        compose.setContent {
            BusinessHowToGetEditor("Lunayesitos", card,
                load = { HowToGetLoad("Frente a la plaza, puerta verde", saved) },
                save = { st, steps -> sent = st to steps },
                openStep = { _, _, _ -> }, onClose = {}, onSaved = { closed++ })
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("howToGetStep").fetchSemanticsNodes().size == 2 }
        // El punto guardado que no es de la lista sale como chip propio.
        compose.onAllNodesWithText("Mercado municipal").onFirst().assertExists()
        compose.onAllNodesWithText("Mototaxi · 10 min · S/ 5 aprox.").onFirst().assertExists()
        compose.onAllNodesWithText("Frente a la plaza, puerta verde").onFirst().performScrollTo().assertExists()
        compose.onNodeWithText("Desde Mercado municipal").performScrollTo().assertExists()
        // Sin cambios no se guarda.
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        shot("howtoget-1-editor")
        compose.onNodeWithText("Plaza de Villa Rica").performScrollTo().performClick()
        compose.onNodeWithTag("editorSave").assertHasClickAction().performClick()
        compose.waitUntil(5_000) { closed == 1 }
        assertEquals("Plaza de Villa Rica", sent?.first)
        assertEquals(2, sent?.second?.size)
    }

    @Test fun editor_stepMenu_movesAndRemoves_thenNeedsStart() {
        var sent: Pair<String?, List<VisitStep>>? = null
        compose.setContent {
            BusinessHowToGetEditor("Lunayesitos", card, load = { HowToGetLoad(null, saved) },
                save = { st, steps -> sent = st to steps }, openStep = { _, _, _ -> }, onClose = {}, onSaved = {})
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("howToGetStep").fetchSemanticsNodes().size == 2 }
        compose.onNodeWithText("Sin referencia todavía").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Opciones del paso 2").performClick()
        compose.onNodeWithText("Subir").performClick()
        compose.onNodeWithContentDescription("Opciones del paso 1").performClick()
        compose.onNodeWithText("Eliminar paso").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("howToGetStep").fetchSemanticsNodes().size == 1 }
        assertEquals(0, compose.onAllNodesWithText("Sube por la escalera").fetchSemanticsNodes().size)
        // Quitar el punto de partida con un paso: falta elegirlo y no se guarda.
        compose.onAllNodesWithText("Mercado municipal").onFirst().performScrollTo().performClick()
        compose.onNodeWithText("Elige el punto de partida.").assertExists()
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        compose.onNodeWithText("Terminal de buses").performScrollTo().performClick()
        compose.onNodeWithTag("editorSave").performClick()
        compose.waitUntil(5_000) { sent != null }
        assertEquals("Terminal de buses", sent?.first)
        assertEquals(listOf("Toma un mototaxi al puente"), sent?.second?.map { it.title })
    }

    @Test fun editor_addStep_returnsToTheList_andStopsAtFive() {
        compose.setContent {
            BusinessHowToGetEditor("Lunayesitos", card, load = { HowToGetLoad(null, null) }, save = { _, _ -> },
                // Como la pantalla «Paso N» al tocar «Agregar paso».
                openStep = { n, step, done -> assertNull(step); done(VisitStep("Paso $n", minutes = n)) },
                onClose = {}, onSaved = {})
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("howToGetAddStep").fetchSemanticsNodes().isNotEmpty() }
        repeat(5) { compose.onNodeWithTag("howToGetAddStep").performScrollTo().performClick() }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("howToGetStep").fetchSemanticsNodes().size == 5 }
        assertEquals(0, compose.onAllNodesWithTag("howToGetAddStep").fetchSemanticsNodes().size)
        compose.onNodeWithText("Elige el punto de partida.").assertExists()
    }

    /** Lo guardado no llegó: no se ofrece guardar encima (borraría los pasos), sí reintentar. */
    @Test fun editor_loadFails_offersRetry_notSave() {
        var calls = 0
        compose.setContent {
            BusinessHowToGetEditor("Lunayesitos", card,
                load = { calls++; if (calls == 1) error("sin señal") else HowToGetLoad(null, saved) },
                save = { _, _ -> }, openStep = { _, _, _ -> }, onClose = {}, onSaved = {})
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("editorLoadError").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        compose.onNodeWithText("Reintentar").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("howToGetStep").fetchSemanticsNodes().size == 2 }
    }

    @Test fun stepScreen_validates_andBuildsTheStep() {
        var got: VisitStep? = null
        compose.setContent { HowToGetStepEditor("Lunayesitos", 3, null, onSave = { got = it }, onClose = {}) }
        compose.onNodeWithText("Paso 3").assertExists()
        // Recién abierto no regaña, pero no deja guardar.
        assertEquals(0, compose.onAllNodesWithText("Escribe qué hace el viajero.").fetchSemanticsNodes().size)
        compose.onNodeWithTag("stepSave").assertHasNoClickAction()
        compose.onNodeWithTag("stepWhat").performTextInput("Cruza el puente y sube 50 m")
        compose.onNodeWithText("Mototaxi").performClick()
        compose.onNodeWithTag("stepMinutes").performTextInput("0")
        compose.onNodeWithText("Escribe los minutos (1 a 600).").assertExists()
        compose.onNodeWithTag("stepSave").assertHasNoClickAction()
        compose.onNodeWithTag("stepMinutes").performTextInput("5")   // «05»
        compose.onNodeWithTag("stepCost").performTextInput("5,5")
        shot("howtoget-2-step")
        compose.onNodeWithText("Agregar paso").performClick()
        assertEquals(VisitStep("Cruza el puente y sube 50 m", mode = "mototaxi", minutes = 5, cost = 5.5), got)
    }

    @Test fun stepScreen_editing_showsSavedValues() {
        var got: VisitStep? = null
        compose.setContent {
            HowToGetStepEditor("Lunayesitos", 1, VisitStep("Toma un mototaxi", mode = "auto", minutes = 12, cost = 4.5),
                               onSave = { got = it }, onClose = {})
        }
        compose.onNodeWithText("Toma un mototaxi").assertExists()
        compose.onNodeWithText("12").assertExists()
        compose.onNodeWithText("4.50").assertExists()
        compose.onNodeWithText("Guardar paso").performClick()
        assertTrue(got?.cost == 4.5 && got?.mode == "auto")
    }
}
