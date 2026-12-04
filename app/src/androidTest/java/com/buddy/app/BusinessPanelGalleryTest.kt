package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.features.business.BusinessHomeViewModel
import com.buddy.app.features.business.BusinessHoursEditor
import com.buddy.app.features.business.BusinessPanel
import com.buddy.app.features.business.BusinessPhotosSection
import com.buddy.app.features.business.BusinessSection
import com.buddy.app.features.business.CatalogCategory
import com.buddy.app.features.business.ContactSection
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.business.DescriptionSection
import com.buddy.app.features.business.DetailsSection
import com.buddy.app.features.business.FarmCategories
import com.buddy.app.features.business.FarmSpot
import com.buddy.app.features.business.LocationsContent
import com.buddy.app.features.business.OwnerPhoto
import com.buddy.app.features.business.VisitorDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * «Negocio · Panel de mi negocio» (iOS 2 Dic 2026) con datos de ejemplo: guardar son funciones
 * falsas, nada llega al servidor. Guarda files/panel-N.png para revisar el diseño.
 */
@RunWith(AndroidJUnit4::class)
class BusinessPanelGalleryTest {
    @get:Rule val compose = createComposeRule()

    /** Solo para revisar el diseño: si el teclado o el mapa aún se mueven, reintenta y, si no, sigue. */
    private fun shot(name: String) {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        repeat(3) {
            Thread.sleep(700)
            val image = runCatching { compose.onRoot().captureToImage().asAndroidBitmap() }.getOrNull() ?: return@repeat
            File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return
        }
        android.util.Log.w("BusinessPanelGalleryTest", "Sin captura: $name")
    }

    private val loaded = BusinessHomeViewModel.State(loading = false, profileLoading = false, categoriesLoaded = true,
        catalog = listOf(CatalogCategory("c1", "Cafeterías"), CatalogCategory("c2", "Fincas"), CatalogCategory("c3", "Hospedaje")))
    private val spot = FarmSpot("s1", "Café Lunayesitos", -10.735, -75.267)
    private val spot2 = FarmSpot("s2", "Tienda en la plaza", -10.738, -75.270)

    private fun panel(s: BusinessHomeViewModel.State, onSection: (BusinessSection) -> Unit = {}, onHours: (FarmSpot) -> Unit = {},
                      onProducts: () -> Unit = {}) = compose.setContent {
        Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).verticalScroll(rememberScrollState()).padding(20.dp)) {
            BusinessPanel(s, isLinked = true, onShowProducts = onProducts, onOpenSection = onSection, onOpenHours = onHours,
                          onEditEntry = {}, onEditTourist = {})
        }
    }

    private fun row(tag: String, text: String) = hasTestTag(tag) and hasText(text, substring = true)

    @Test fun panel_newBusiness_warmRowsAndFicha() {
        var opened: BusinessSection? = null
        panel(loaded, onSection = { opened = it })
        compose.onNodeWithTag("fichaNext").assertExists()
        compose.onNode(hasText("Siguiente: agrega tu ubicación")).assertExists()
        compose.onNode(hasText("0 de 7 listos")).assertExists()
        // Sin ubicación: Ubicación, Fotos y (sin categoría) Descripción piden atención.
        compose.onNode(row("panelUbicacion", "Obligatorio")).assertExists()
        compose.onNode(row("panelFotos", "Obligatorio")).assertExists()
        compose.onNode(row("panelDescripcion", "Obligatorio")).assertExists()
        compose.onNode(row("panelHorario", "Sin ubicaciones")).assertExists()
        compose.onAllNodesWithTag("panelEntry").assertCountEquals0()
        compose.onNode(hasText("WhatsApp privado · sin agregar")).assertExists()
        compose.onNode(hasText("Agregar") and hasAnyAncestor(hasTestTag("privateContact"))).assertExists()
        shot("panel-1-new")
        compose.onNodeWithTag("fichaButton").performClick()
        assertEquals(BusinessSection.Ubicacion, opened)
        compose.onNodeWithTag("panelEtiquetas").performScrollTo().performClick()
        assertEquals(BusinessSection.Etiquetas, opened)
    }

    @Test fun panel_complete_noFicha_hoursOpensItsLocation() {
        var hoursFor: FarmSpot? = null
        val s = loaded.copy(spots = listOf(spot), cities = mapOf("s1" to "Villa Rica"), categories = FarmCategories("c1"),
            about = "Café de altura y postres", contact = "987654321", hours = mapOf("s1" to DayHours.defaults()),
            products = listOf(com.buddy.app.core.data.model.FincasProduct(id = "p1", name = "Café")),
            photos = mapOf("s1" to (1..4).map { OwnerPhoto("ph$it", "https://example.com/$it.jpg", it) }),
            details = VisitorDetails(setOf("yape", "efectivo"), listOf("Café de la zona"), "Rosa"))
        panel(s, onHours = { hoursFor = it })
        compose.onAllNodesWithTag("fichaCard").assertCountEquals0()
        compose.onNode(row("panelUbicacion", "1 ubicación · Villa Rica")).assertExists()
        compose.onNode(row("panelFotos", "4 fotos")).assertExists()
        compose.onNode(row("panelDescripcion", "Cafeterías · Café de altura")).assertExists()
        compose.onNode(row("panelVisitante", "Efectivo, Yape · Atiende Rosa")).assertExists()
        compose.onNode(hasText("WhatsApp privado · ••• ••• 321")).assertExists()
        compose.onNode(hasTestTag("panelFotos") and hasContentDescription("Completo")).assertExists()
        shot("panel-2-complete")
        compose.onNodeWithTag("panelHorario").performClick()
        assertEquals("s1", hoursFor?.id)
    }

    @Test fun description_oneCategory_saveOnlyWhenChanged() {
        var saved: Pair<String, String?>? = null
        compose.setContent {
            DescriptionSection("Lunayesitos", loaded.copy(about = "Café", categories = FarmCategories("c1")), onClose = {}) { a, m, done ->
                saved = a to m; done(true)
            }
        }
        compose.onNodeWithTag("sectionSave").assertHasNoClickAction()
        compose.onNodeWithText("Fincas").performClick()
        compose.onNodeWithTag("sectionSave").assertHasClickAction()
        compose.onNodeWithTag("aboutField").performTextInput("x".repeat(400))
        compose.onNode(hasText("300 / 300")).assertExists()
        shot("panel-3-description")
        compose.onNodeWithTag("sectionSave").performClick()
        assertEquals("c2", saved?.second)
        assertEquals(300, saved?.first?.length)
    }

    @Test fun visitorAndTags_saveShowsSaved() {
        var sent: VisitorDetails? = null
        var section by mutableStateOf(BusinessSection.Visitante)
        var saved by mutableStateOf<VisitorDetails?>(VisitorDetails(setOf("efectivo")))
        compose.setContent {
            DetailsSection(section, "Lunayesitos", saved, loading = false, onClose = {}) { d, done -> sent = d; saved = d.normalized(); done(true) }
        }
        compose.onNodeWithTag("sectionSave").assertHasNoClickAction()
        compose.onNodeWithText("Yape").performClick()
        compose.onNodeWithTag("attendantName").performTextInput("Rosa")
        compose.onNodeWithTag("sectionSave").assertHasClickAction()
        shot("panel-4-visitor")
        compose.onNodeWithTag("sectionSave").performClick()
        assertEquals(setOf("efectivo", "yape"), sent?.payments)
        compose.onNode(hasText("Guardado.")).assertExists()

        section = BusinessSection.Etiquetas
        compose.onNodeWithTag("tagField").performTextInput("Miel")
        compose.onNodeWithTag("tagAdd").performClick()
        compose.onNodeWithTag("tagField").performTextInput("miel")
        compose.onNodeWithTag("tagAdd").performClick()
        compose.onAllNodesWithText("Miel").assertCountEquals(1)
        shot("panel-5-tags")
        compose.onNodeWithContentDescription("Quitar Miel").performClick()
        compose.onAllNodesWithText("Miel").assertCountEquals0()
    }

    @Test fun contact_cancelAndSave() {
        var sent: String? = null
        compose.setContent { ContactSection("Lunayesitos", "", null, onClose = {}) { c, done -> sent = c; done(true) } }
        compose.onAllNodesWithTag("sectionSave").assertCountEquals0()
        compose.onNodeWithTag("contactField").performTextInput("987654321")
        compose.onNodeWithTag("sectionSave").performClick()
        assertEquals("987654321", sent)
        shot("panel-6-contact")
    }

    @Test fun hours_presetsDaysAndValidation() {
        var sent: List<DayHours>? = null
        compose.setContent { BusinessHoursEditor("Lunayesitos", saved = null, onClose = {}) { h, done -> sent = h; done(true) } }
        compose.onNode(hasText("Es una sugerencia", substring = true)).assertExists()
        compose.onNodeWithText("Todos los días").performClick()
        compose.onNodeWithContentDescription("Domingo abierto").performScrollTo().assertIsOn()
        shot("panel-7-hours")
        compose.onNodeWithContentDescription("Domingo abierto").performClick()
        compose.onNodeWithContentDescription("Domingo abierto").assertIsOff()
        // Un día apagado pasa a «Personalizado»: cada día abierto muestra sus horas.
        compose.onNodeWithContentDescription("Lunes abre").performScrollTo().assertExists()
        compose.onNodeWithTag("sectionSave").performClick()
        assertEquals(7, sent?.size)
        assertTrue(sent!!.first { it.day == 6 }.open.not())
        compose.onNode(hasText("Horario guardado.")).assertExists()
    }

    @Test fun photos_gridCoverAndNote() {
        val s = loaded.copy(spots = listOf(spot, spot2),
            photos = mapOf("s1" to listOf(OwnerPhoto("a", "https://example.com/a.jpg", 0), OwnerPhoto("b", "https://example.com/b.jpg", 1)),
                           "s2" to emptyList()))
        var chosen by mutableStateOf(s)
        compose.setContent { BusinessPhotosSection("Lunayesitos", chosen, {}, { _, _, _ -> }, { _, _ -> }, { _, _ -> }, {}, {}) }
        compose.onAllNodesWithTag("photoTile").assertCountEquals(2)
        compose.onNodeWithTag("addPhoto").assertExists()
        compose.onNode(hasText("Agrega 1 foto más", substring = true)).assertExists()
        compose.onNode(hasText("PORTADA")).assertExists()
        shot("panel-8-photos")
        compose.onNodeWithText("Tienda en la plaza").performClick()
        compose.onAllNodesWithTag("photoTile").assertCountEquals0()
        compose.onNode(hasText("Agrega 3 fotos más", substring = true)).assertExists()
        compose.onNode(hasText("Poner portada")).assertExists()
    }

    @Test fun locations_emptyAndList() {
        var removed: FarmSpot? = null
        var opened: FarmSpot? = null
        var noPlace = 0
        var s by mutableStateOf(loaded)
        compose.setContent {
            LocationsContent("Lunayesitos", s, onClose = {}, onAdd = {}, onOpen = { opened = it }, onSetMain = {},
                             onRemove = { removed = it }, onNoPlace = { noPlace++ })
        }
        compose.onNode(hasText("Aún no estás en el mapa")).assertExists()
        shot("panel-9-locations-empty")
        compose.onNodeWithTag("emptyNoPlace").performClick()
        assertEquals(1, noPlace)
        s = loaded.copy(spots = listOf(spot, spot2), cities = mapOf("s1" to "Villa Rica"), hours = mapOf("s1" to DayHours.defaults()))
        compose.onAllNodesWithTag("locationRow").assertCountEquals(2)
        compose.onNode(hasText("PRINCIPAL")).assertExists()
        // Sin horario no se muestra nada (iOS 5f2a600, Keyla 4 Dic 2026).
        assertEquals(0, compose.onAllNodes(hasText("Sin horario")).fetchSemanticsNodes().size)
        compose.waitForIdle()
        shot("panel-10-locations")
        // «Editar» abre la misma pantalla que tocar la fila (iOS locationEditor).
        compose.onNodeWithContentDescription("Opciones de Tienda en la plaza").performClick()
        compose.onNodeWithText("Editar").performClick()
        assertEquals("s2", opened?.id)
        compose.onNodeWithContentDescription("Opciones de Tienda en la plaza").performClick()
        compose.onNodeWithText("Hacer principal").assertExists()
        compose.onNodeWithText("Quitar ubicación").performClick()
        compose.onNodeWithText("Quitar").performClick()
        assertEquals("s2", removed?.id)
    }
    private fun removablePanel(s: BusinessHomeViewModel.State, onRemove: () -> Unit) = compose.setContent {
        Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).verticalScroll(rememberScrollState()).padding(20.dp)) {
            BusinessPanel(s, isLinked = true, onShowProducts = {}, onOpenSection = {}, onOpenHours = {},
                          onEditEntry = {}, onEditTourist = {}, businessName = "Lunayesitos", onRemoveBusiness = onRemove)
        }
    }

    /** «Quitar negocio» (iOS, Keyla 4 Dic 2026): pide confirmar y Cancelar no quita nada. Sin servidor. */
    @Test fun removeBusiness_asksFirst_cancelKeepsIt() {
        var removed = 0
        removablePanel(loaded.copy(spots = listOf(spot))) { removed++ }
        compose.onNodeWithTag("removeBusiness").performScrollTo().performClick()
        compose.onNodeWithText("¿Quitar «Lunayesitos»?").assertExists()
        compose.onNodeWithText("Deja de verse en tu cuenta y ya no podrás administrarlo desde Buddy.").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle { assertEquals(0, removed) }
        compose.onNodeWithTag("removeBusiness").performScrollTo().performClick()
        compose.onNodeWithTag("removeBusinessConfirm").performClick()
        compose.runOnIdle { assertEquals(1, removed) }
    }

    /** Sin señal no se quita nada y se dice; mientras se quita, el botón no responde. */
    @Test fun removeBusiness_errorShown_busyDisabled() {
        removablePanel(loaded.copy(spots = listOf(spot), removingBusiness = true,
                                   removeBusinessError = "No pudimos quitar el negocio. Intenta de nuevo.")) {}
        compose.onNodeWithTag("removeBusinessError").performScrollTo().assertExists()
        compose.onNodeWithText("No pudimos quitar el negocio. Intenta de nuevo.").assertExists()
        compose.onNodeWithTag("removeBusiness").assertIsNotEnabled()
    }

    /** Sin la acción (p. ej. pruebas viejas) el panel no muestra el botón. */
    @Test fun removeBusiness_hiddenWithoutAction() {
        panel(loaded.copy(spots = listOf(spot)))
        assertEquals(0, compose.onAllNodesWithTag("removeBusiness").fetchSemanticsNodes().size)
    }

}

private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals0() = assertCountEquals(0)
private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals(n: Int) {
    assertEquals(n, fetchSemanticsNodes().size)
}
