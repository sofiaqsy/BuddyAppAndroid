package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.features.business.BusinessEntryEditor
import com.buddy.app.features.business.BusinessTouristEditor
import com.buddy.app.features.business.EntryInfo
import com.buddy.app.features.business.OwnerEditorsLogic
import com.buddy.app.features.business.TouristLoad
import com.buddy.app.features.business.BusinessHomeViewModel
import com.buddy.app.features.business.BusinessPanel
import com.buddy.app.features.business.FarmSpot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Mi negocio → Entrada y Lugar turístico (iOS 3fd4ed3, Keyla 3 Dic 2026) con datos de ejemplo:
 * leer y guardar son funciones falsas, nada llega al servidor. Guarda files/owner-N.png.
 */
@RunWith(AndroidJUnit4::class)
class OwnerEditorsGalleryTest {
    @get:Rule val compose = createComposeRule()

    private fun save(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val image = node.captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun inEditor(text: String, tag: String) = hasText(text) and hasAnyAncestor(hasTestTag(tag))

    /** Sin dato: «No» elegido y nada que guardar; con «Sí», tarifas, «qué incluye», vista previa y guardar. */
    @Test fun entry_chargesRatesIncludesAndSave() {
        var saved: EntryInfo? = null
        var closed = 0
        compose.setContent {
            BusinessEntryEditor("Finca El Mirador", load = { null }, save = { saved = it }, onClose = {}, onSaved = { closed++ })
        }
        compose.waitForIdle()
        compose.onNode(inEditor("No, es gratis", "businessEntryEditor")).assertIsSelected()
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        save("owner-1")

        compose.onNode(inEditor("Sí, cobro entrada", "businessEntryEditor")).performClick()
        compose.onAllNodesWithText("Agrega al menos una tarifa.").onFirst().assertExists()
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        compose.onNodeWithTag("entryAddRate").performScrollTo().performClick()
        compose.onAllNodesWithTag("rateName")[0].assertTextEquals("Adultos")      // la primera ya dice «Adultos»
        compose.onAllNodesWithTag("ratePrice")[0].performTextInput("10")
        compose.onNodeWithTag("entryPreview").assertTextEquals("Entrada desde S/ 10.00")
        compose.onNodeWithTag("entryAddRate").performScrollTo().performClick()
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()                // la segunda sin nombre
        compose.onAllNodesWithTag("rateName")[1].performTextInput("Niños")
        compose.onAllNodesWithTag("rateNote")[1].performTextInput("Hasta 12 años")
        compose.onAllNodesWithTag("ratePrice")[1].performTextInput("5")
        compose.onNodeWithTag("entryPreview").assertTextEquals("Entrada desde S/ 5.00")

        compose.onNode(inEditor("Guía", "businessEntryEditor")).performScrollTo().performClick()
        compose.onNode(inEditor("Guía", "businessEntryEditor")).assertIsSelected()
        compose.onNode(inEditor("+ Escribir otro", "businessEntryEditor")).performClick()
        compose.onNodeWithTag("promptField").performTextInput("Degustación")
        compose.onNodeWithText("Agregar").performClick()
        compose.onNode(inEditor("Degustación", "businessEntryEditor")).assertIsSelected()
        save("owner-2")

        compose.onNodeWithTag("editorSave").assertHasClickAction().performClick()
        compose.waitUntil(5_000) { closed == 1 }
        assertEquals(EntryInfo(true, listOf(EntryInfo.Rate("Adultos", null, 10.0), EntryInfo.Rate("Niños", "Hasta 12 años", 5.0)),
                               listOf("Guía", "Degustación")), saved)
    }

    /** Si no carga, no hay formulario ni guardar (nunca pisa lo guardado); «Reintentar» lo trae. */
    @Test fun entry_loadFails_retry_thenNoChanges() {
        var calls = 0
        val stored = EntryInfo(true, listOf(EntryInfo.Rate("Adultos", null, 10.0)), listOf("Guía"))
        compose.setContent {
            BusinessEntryEditor("Finca El Mirador",
                load = { calls++; if (calls == 1) throw java.io.IOException("sin señal") else stored },
                save = {}, onClose = {}, onSaved = {})
        }
        compose.onNodeWithTag("editorLoadError").assertExists()
        assertEquals(0, compose.onAllNodesWithText("¿Cobras entrada a los visitantes?").fetchSemanticsNodes().size)
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        save("owner-3")
        compose.onNodeWithText("Reintentar").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("entryRate").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(inEditor("Sí, cobro entrada", "businessEntryEditor")).assertIsSelected()
        compose.onAllNodesWithTag("ratePrice")[0].assertTextEquals("10.00")
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()     // nada cambió
    }

    /** Si guardar falla, lo dice y no vuelve al panel. */
    @Test fun entry_saveFails_saysSo() {
        var closed = 0
        compose.setContent {
            BusinessEntryEditor("Finca El Mirador", load = { EntryInfo(false) },
                                save = { throw java.io.IOException("sin señal") }, onClose = {}, onSaved = { closed++ })
        }
        compose.waitForIdle()
        compose.onNode(inEditor("Sí, cobro entrada", "businessEntryEditor")).performClick()
        compose.onNodeWithTag("entryAddRate").performScrollTo().performClick()
        compose.onNodeWithTag("editorSave").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("No se pudo guardar. Revisa tu conexión e inténtalo de nuevo.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { assertEquals(0, closed) }
    }

    /** Desactivado: qué se desbloquea; al activarlo, tipo, datos, qué llevar, aviso, vista previa y guardar. */
    @Test fun tourist_enable_fill_andSave() {
        var saved: OwnerEditorsLogic.TouristDraft? = null
        var savedKind: String? = "sin llamar"
        val entry = EntryInfo(true, listOf(EntryInfo.Rate("Adultos", null, 10.0), EntryInfo.Rate("Niños", null, 5.0)))
        compose.setContent {
            BusinessTouristEditor("Finca El Mirador",
                load = { TouristLoad(OwnerEditorsLogic.TouristDraft(), entry) },
                save = { saved = it }, onClose = {}, onSaved = { savedKind = it })
        }
        compose.waitForIdle()
        compose.onNodeWithTag("touristUnlocks").assertExists()
        compose.onAllNodesWithText("Desactivado").onFirst().assertExists()
        assertEquals(0, compose.onAllNodesWithText("Cómo llegar, paso a paso").fetchSemanticsNodes().size)
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        save("owner-4")

        compose.onNodeWithTag("touristSwitch").performClick()
        compose.onAllNodesWithText("Elige el tipo de lugar.").onFirst().assertExists()
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        compose.onNode(hasText("Mirador") and hasAnyAncestor(hasTestTag("touristKinds"))).performClick()
        compose.onNodeWithTag("touristWalk").performScrollTo().performTextInput("15")
        compose.onNode(hasText("Media") and hasAnyAncestor(hasTestTag("touristDifficulty"))).performClick()
        compose.onNode(hasText("Mañana") and hasAnyAncestor(hasTestTag("touristBestTime"))).performClick()
        compose.onNode(hasText("No") and hasAnyAncestor(hasTestTag("touristSignal"))).performScrollTo().performClick()
        compose.onNode(inEditor("Agua", "businessTouristEditor")).performScrollTo().performClick()
        compose.onNodeWithTag("touristSafety").performScrollTo().performTextInput("El sendero resbala con lluvia.")
        compose.onNodeWithTag("touristPreview").performScrollTo()
        compose.onNode(hasText("LUGAR TURÍSTICO · MIRADOR") and hasAnyAncestor(hasTestTag("touristPreview"))).assertExists()
        compose.onNode(hasText("Desde S/ 5.00", substring = true) and hasAnyAncestor(hasTestTag("touristPreview"))).assertExists()
        compose.onNode(hasText("15 min", substring = true) and hasAnyAncestor(hasTestTag("touristPreview"))).assertExists()
        save("owner-5")

        compose.onNodeWithTag("editorSave").assertHasClickAction().performClick()
        compose.waitUntil(5_000) { savedKind != "sin llamar" }
        assertEquals("Mirador", savedKind)
        assertEquals(OwnerEditorsLogic.TouristDraft(true, "Mirador", 15, "moderada", "Mañana", false, listOf("Agua"),
                                                    "El sendero resbala con lluvia."), saved)
    }

    /** Tocar la opción elegida la quita; desactivar guarda y avisa «sin tipo». */
    @Test fun tourist_loaded_toggleOffAndDisable() {
        var saved: OwnerEditorsLogic.TouristDraft? = null
        var savedKind: String? = "sin llamar"
        val loaded = OwnerEditorsLogic.TouristDraft(true, "Bosque", 20, "moderada", null, true, listOf("Linterna"), null)
        compose.setContent {
            BusinessTouristEditor("Finca El Mirador", load = { TouristLoad(loaded, null) },
                                  save = { saved = it }, onClose = {}, onSaved = { savedKind = it })
        }
        compose.waitForIdle()
        // Lo escrito por el dueño aparece como chip elegido.
        compose.onNode(hasText("Bosque") and hasAnyAncestor(hasTestTag("touristKinds"))).assertIsSelected()
        compose.onNode(inEditor("Linterna", "businessTouristEditor")).performScrollTo().assertIsSelected()
        compose.onNodeWithTag("touristWalk").performScrollTo().assertTextEquals("20")
        compose.onNodeWithTag("editorSave").assertHasNoClickAction()
        compose.onNode(hasText("Media") and hasAnyAncestor(hasTestTag("touristDifficulty"))).performScrollTo().performClick()
        compose.onNodeWithTag("editorSave").assertHasClickAction()
        compose.onNodeWithTag("touristWalk").performTextClearance()

        compose.onNodeWithTag("touristSwitch").performScrollTo().performClick()
        compose.onNodeWithTag("touristUnlocks").assertExists()
        compose.onNodeWithTag("editorSave").performClick()
        compose.waitUntil(5_000) { savedKind != "sin llamar" }
        assertNull(savedKind)
        assertEquals(false, saved!!.enabled)
    }

    /** Las filas Entrada y Lugar turístico del panel «Mi negocio»: resumen, check cuando está completo
     *  y cada una abre su editor (antes en las filas viejas, ya borradas). */
    @Test fun panelRows_summariesAndTaps() {
        var opened = ""
        var entry by mutableStateOf<EntryInfo?>(null)
        var kind by mutableStateOf<String?>(null)
        val base = BusinessHomeViewModel.State(loading = false, profileLoading = false, categoriesLoaded = true,
                                               spots = listOf(FarmSpot("s1", "Café Lunayesitos", -10.735, -75.267)))
        compose.setContent {
            BusinessPanel(base.copy(panelEntry = entry, panelTouristKind = kind), isLinked = true, onShowProducts = {},
                          onOpenSection = {}, onOpenHours = {}, onEditEntry = { opened += "E" }, onEditTourist = { opened += "T" })
        }
        compose.onNode(hasTestTag("panelEntry") and hasText("¿Cobras entrada? Indícalo aquí")).assertExists()
        compose.onNode(hasTestTag("panelTourist") and hasText("Desactivado")).assertExists()
        compose.onAllNodes(hasTestTag("panelEntry") and hasContentDescription("Completo")).assertCountEquals(0)
        compose.runOnIdle { entry = EntryInfo(true, listOf(EntryInfo.Rate("A", null, 10.0), EntryInfo.Rate("B", null, 5.0))); kind = "Mirador" }
        compose.onNode(hasTestTag("panelEntry") and hasText("Desde S/ 5.00")).assertExists()
        compose.onNode(hasTestTag("panelTourist") and hasText("Activado · Mirador")).assertExists()
        compose.onNode(hasTestTag("panelEntry") and hasContentDescription("Completo")).assertExists()
        compose.onNode(hasTestTag("panelTourist") and hasContentDescription("Completo")).assertExists()
        save("owner-6")
        compose.onNodeWithTag("panelEntry").performClick()
        compose.onNodeWithTag("panelTourist").performClick()
        compose.runOnIdle { assertTrue(opened == "ET") }
    }
}
