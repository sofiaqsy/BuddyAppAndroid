package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.location.UserLocation
import com.buddy.app.features.business.AddLocationFlow
import com.buddy.app.features.business.CoverageDestination
import com.buddy.app.features.business.LocationMapContent
import com.buddy.app.features.business.LocationPickerLogic
import com.buddy.app.features.business.NoPlaceContent
import com.buddy.app.features.home.data.ApiNearbySpot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Mi negocio → Ubicación (iOS 2 Dic 2026): la ubicación con punto, «Sin local físico» y «Agregar
 * ubicación» con datos de ejemplo. Guardar, buscar y la ubicación son funciones falsas: nada llega
 * al servidor. Guarda files/location-N.png para revisar el diseño.
 */
@RunWith(AndroidJUnit4::class)
class LocationScreensGalleryTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        )
    @get:Rule(order = 1) val compose = createComposeRule()

    private fun shot(name: String) {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        repeat(3) {
            Thread.sleep(900)
            val image = runCatching { compose.onRoot().captureToImage().asAndroidBitmap() }.getOrNull() ?: return@repeat
            File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return
        }
        android.util.Log.w("LocationScreensGalleryTest", "Sin captura: $name")
    }

    @Test fun pointScreen_moveAndReference() {
        var moved = 0
        var savedRef: String? = null
        var reference by mutableStateOf<String?>(null)
        compose.setContent {
            LocationMapContent(
                businessName = "Lunayesitos", title = "Ubicación", name = "Lunayesitos", lat = -10.7351, lng = -75.2676,
                address = "Jirón Lima 12", reference = reference, error = null, saving = false,
                onClose = {}, onMove = { moved++ }, onSaveReference = { savedRef = it; reference = it.trim() },
            )
        }
        compose.onNodeWithText("Jirón Lima 12").assertExists()
        compose.onNodeWithText("Villa Rica, Oxapampa, Pasco").assertExists()
        compose.onNodeWithText("En el mapa").assertExists()
        compose.onAllNodesWithTag("locationReference").let { assertEquals(0, it.fetchSemanticsNodes().size) }
        shot("location-1-point")
        compose.onNodeWithTag("moveButton").performClick()
        assertEquals(1, moved)
        compose.onNodeWithTag("editReference").performClick()
        compose.onNodeWithText("Ayuda a los viajeros a encontrar la entrada. Máximo 140 letras.").assertExists()
        compose.onNodeWithTag("referenceField").performTextInput("Frente a la plaza, puerta verde")
        shot("location-2-reference")
        compose.onNodeWithText("Guardar").performClick()
        assertEquals("Frente a la plaza, puerta verde", savedRef)
        compose.onNodeWithTag("locationReference").assertExists()
        shot("location-3-point-reference")
        // Al volver a editar, el campo empieza con la referencia guardada.
        compose.onNodeWithTag("editReference").performClick()
        compose.onNode(hasTestTag("referenceField") and hasText("Frente a la plaza, puerta verde")).assertExists()
        compose.onNodeWithText("Cancelar").performClick()
    }

    @Test fun pointScreen_savingAndError() {
        compose.setContent {
            LocationMapContent("Lunayesitos", "Tienda en la plaza", "Tienda en la plaza", -10.7351, -75.2676, null, null,
                error = LocationPickerLogic.PlaceSaveFailed, saving = true, onClose = {}, onMove = {}, onSaveReference = {},
                showMap = false)
        }
        compose.onNodeWithText("Tu punto en el mapa").assertExists()
        compose.onNodeWithText("Guardando…").assertExists()
        compose.onNodeWithTag("editReference").assertHasNoClickAction()
        compose.onNodeWithText(LocationPickerLogic.PlaceSaveFailed).assertExists()
    }

    @Test fun noPlace_chipsSaveOnlyWhenChanged() {
        var modes by mutableStateOf(setOf("delivery"))
        val saved = setOf("delivery")
        var saves = 0
        var hasPlace = 0
        compose.setContent {
            NoPlaceContent("Lunayesitos", LocationPickerLogic.citiesText(listOf("Breña", "Villa Rica")), modes,
                changed = LocationPickerLogic.noPlaceChanged(true, modes, saved), saving = false, error = null,
                onToggle = { id -> modes = if (id in modes) modes - id else modes + id },
                onHasPlace = { hasPlace++ }, onSave = { saves++ }, onClose = {})
        }
        // «Atiendes en …» sobre el mapa es decorativo (iOS accessibilityHidden): se revisa en la captura.
        compose.onNodeWithText("Apareces en listas y búsquedas de Breña y Villa Rica, no como un punto en el mapa.").assertExists()
        compose.onNodeWithText("Solo listas").assertExists()
        compose.onNodeWithTag("noPlaceSave").assertHasNoClickAction()
        shot("location-4-noplace")
        compose.onNodeWithTag("reach_ferias").performClick()
        compose.onNodeWithTag("noPlaceSave").assertHasClickAction().performClick()
        assertEquals(1, saves)
        assertEquals(setOf("delivery", "ferias"), modes)
        shot("location-5-noplace-changed")
        compose.onNodeWithTag("hasPlace").performClick()
        assertEquals(1, hasPlace)
    }

    /** Paso 1 → «Buscar en el mapa» → «Confirmar este punto» (mapa de prueba: el real usa Hilt). */
    private fun proposeOnMap() {
        compose.onNodeWithTag("whereMap").performClick()
        compose.onNodeWithText("Confirmar este punto").performClick()
    }

    /** El mapa de prueba: confirma el punto de la Plaza de Villa Rica. */
    private val testMap: @androidx.compose.runtime.Composable ((String, Double, Double) -> Unit, () -> Unit) -> Unit = { propose, _ ->
        androidx.compose.material3.TextButton(onClick = { propose("", -10.7351, -75.2676) }) {
            androidx.compose.material3.Text("Confirmar este punto")
        }
    }

    @Test fun add_noPlace_prefillsCity_andSaves() {
        var savedCities: List<CoverageDestination>? = null
        compose.setContent {
            AddLocationFlow(
                businessName = "Lunayesitos",
                currentLocation = { UserLocation(-10.7351, -75.2676) },
                businessesNear = { _, _ -> emptyList() },
                resolveCity = { _, _ -> CoverageDestination("vr", "Villa Rica") },
                searchCities = { q -> listOf(CoverageDestination("br", "Breña"), CoverageDestination("vr", "Villa Rica")).filter { it.name!!.contains(q, true) } },
                streetAt = { _, _ -> "Jirón Lima, Villa Rica" },
                onSavePlace = { _, done -> done(null) },
                onSaveNoPlace = { c, done -> savedCities = c; done(null) },
                onClose = {},
            )
        }
        compose.onNodeWithText("¿Dónde está Lunayesitos?").assertExists()
        compose.onNodeWithText("Buscar en el mapa").assertExists()
        assertEquals(0, compose.onAllNodesWithText("MÁS PRECISO").fetchSemanticsNodes().size)
        shot("location-6-add-where")
        compose.onNodeWithTag("whereNoPlace").performClick()
        compose.onNodeWithText("Confirma tu ubicación").assertExists()
        compose.onNodeWithText("No tengo local físico").assertExists()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Villa Rica").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("citySearch").performTextInput("Bre")
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("cityResult").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("cityResult").performClick()
        compose.onNodeWithText("Al guardar, Lunayesitos aparecerá en listas y búsquedas de Villa Rica, Breña").performScrollTo().assertExists()
        shot("location-7-add-noplace")
        compose.onNodeWithTag("saveLocation").performScrollTo().performClick()
        assertEquals(listOf("vr", "br"), savedCities?.map { it.id })
    }

    @Test fun add_here_nearbyBusiness_thenOther_savesNewPoint() {
        var saved: LocationPickerLogic.Pick.Place? = null
        var answer: String? = LocationPickerLogic.ClaimFailed
        compose.setContent {
            AddLocationFlow(
                businessName = "Lunayesitos",
                currentLocation = { UserLocation(-10.7351, -75.2676) },
                businessesNear = { _, _ -> listOf(ApiNearbySpot(id = "c1", name = "Café Rosal", lat = -10.7352, lng = -75.2677, distanceMeters = 40)) },
                resolveCity = { _, _ -> null },
                searchCities = { emptyList() },
                streetAt = { _, _ -> null },
                onSavePlace = { p, done -> saved = p; done(answer) },
                onSaveNoPlace = { _, done -> done(null) },
                onClose = {}, mapPicker = testMap,
            )
        }
        compose.waitForIdle()
        proposeOnMap()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("confirmNewStep").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("¿Tu negocio ya está en Buddy?").assertExists()
        compose.onNodeWithText("Encontramos este negocio a 40 m del punto que elegiste. Así evitamos que aparezca dos veces.").assertExists()
        compose.onNodeWithText("Es mi negocio: pedir acceso").assertExists()
        shot("location-8-add-before")
        compose.onNodeWithTag("otherBusiness").performScrollTo().performClick()
        compose.onNodeWithText("Punto en el mapa").assertExists()
        compose.onNodeWithText("Al guardar, Lunayesitos estará en el mapa").assertExists()
        shot("location-9-add-confirm")
        // Un fallo deja el aviso y el botón listo para reintentar.
        compose.onNodeWithTag("saveLocation").performClick()
        compose.onNodeWithText(LocationPickerLogic.ClaimFailed).assertExists()
        assertNull(saved?.spotId)
        assertEquals("Lunayesitos", saved?.name)
        answer = null
        compose.onNodeWithTag("saveLocation").performClick()
        compose.onAllNodesWithText(LocationPickerLogic.ClaimFailed).let { assertEquals(0, it.fetchSemanticsNodes().size) }
        // «Cambiar» vuelve al paso 1.
        compose.onNodeWithTag("pickRow").performClick()
        compose.onNodeWithTag("whereStep").assertExists()
    }

    @Test fun add_mine_choosesExistingBusiness() {
        var saved: LocationPickerLogic.Pick.Place? = null
        compose.setContent {
            AddLocationFlow(
                businessName = "Lunayesitos",
                currentLocation = { UserLocation(-10.7351, -75.2676) },
                businessesNear = { _, _ -> listOf(ApiNearbySpot(id = "c1", name = "Café Rosal", lat = -10.7352, lng = -75.2677, distanceMeters = 40),
                                                  ApiNearbySpot(id = "c2", name = "Panadería Villa", lat = -10.7353, lng = -75.2678, distanceMeters = 55)) },
                resolveCity = { _, _ -> null }, searchCities = { emptyList() }, streetAt = { _, _ -> null },
                onSavePlace = { p, done -> saved = p; done(null) }, onSaveNoPlace = { _, done -> done(null) }, onClose = {}, mapPicker = testMap,
            )
        }
        compose.waitForIdle()
        proposeOnMap()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("nearbyBusiness").fetchSemanticsNodes().size == 2 }
        compose.onNodeWithText("Encontramos estos negocios cerca del punto que elegiste. Así evitamos que aparezcan dos veces.").assertExists()
        compose.onAllNodesWithText("Es mi negocio: pedir acceso")[1].performClick()
        compose.onNodeWithText("Panadería Villa").assertExists()
        compose.onNodeWithTag("saveLocation").performClick()
        assertEquals("c2", saved?.spotId)
        assertTrue(saved?.name == "Panadería Villa")
    }

    @Test fun add_withoutLocation_explainsAndOffersMap() {
        compose.setContent {
            AddLocationFlow(
                businessName = "Lunayesitos", currentLocation = { null },
                businessesNear = { _, _ -> emptyList() }, resolveCity = { _, _ -> null }, searchCities = { emptyList() },
                streetAt = { _, _ -> null }, onSavePlace = { _, d -> d(null) }, onSaveNoPlace = { _, d -> d(null) }, onClose = {},
            )
        }
        // «Estoy en mi negocio ahora» ya no está (iOS, 4 Dic 2026): el mapa es el camino.
        assertEquals(0, compose.onAllNodesWithText("Estoy en mi negocio ahora").fetchSemanticsNodes().size)
        compose.onNodeWithText("Mueve el mapa hasta la entrada de tu negocio").assertExists()
        // Paso 2 sin elección: «Guardar ubicación» apagado.
        compose.onNodeWithTag("whereNoPlace").performClick()
        compose.onNodeWithTag("saveLocation").performScrollTo().assertHasNoClickAction()
    }
}
