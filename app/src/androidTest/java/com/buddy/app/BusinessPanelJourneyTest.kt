package com.buddy.app

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buddy.app.features.business.BusinessSection
import com.buddy.app.features.place.PlaceNav
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Las pantallas del panel «Mi negocio» abiertas encima de la app (sin barra de pestañas) y
 * cerradas con «Volver». Solo abren y cierran: nunca tocan «Guardar cambios» ni agregan nada.
 */
@RunWith(AndroidJUnit4::class)
class BusinessPanelJourneyTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(tag: String, ms: Long = 15_000) =
        rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    @After fun closeLayers() { rule.runOnUiThread { PlaceNav.closeAll() } }

    private fun shot(name: String) {
        Thread.sleep(800)
        val image = runCatching { rule.onRoot().captureToImage().asAndroidBitmap() }.getOrNull() ?: return
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        java.io.File(ctx.getExternalFilesDir(null), "$name.png").outputStream()
            .use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun sections_openOverTabs_andCloseWithBack() {
        waitFor("inicioSearch", 25_000)
        val farm = "00000000-0000-0000-0000-00000000f001"
        val screens = listOf(
            BusinessSection.Descripcion to "descriptionSection",
            BusinessSection.Contacto to "contactSection",
            BusinessSection.Visitante to "visitorSection",
            BusinessSection.Etiquetas to "tagsSection",
            BusinessSection.Horario to "hoursListSection",
            BusinessSection.Fotos to "photosSection",
            // Sin negocio cargado el ViewModel sigue «cargando»: Ubicación espera con su indicador.
            BusinessSection.Ubicacion to "locationsLoading",
        )
        screens.forEach { (section, tag) ->
            rule.runOnUiThread {
                PlaceNav.open(PlaceNav.Screen.BusinessSection(PlaceNav.BusinessSectionRoute(farm, "Negocio de prueba", section)))
            }
            waitFor(tag)
            shot("journey-${section.name.lowercase()}")
            rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag(tag))).performClick()
            rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
        }
        rule.runOnUiThread {
            PlaceNav.open(PlaceNav.Screen.BusinessHours(PlaceNav.BusinessHoursRoute(farm, "s1", "Sede de prueba", "Negocio de prueba")))
        }
        waitFor("hoursEditor")
        shot("journey-hours")
        rule.runOnUiThread { PlaceNav.back() }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("hoursEditor").fetchSemanticsNodes().isEmpty() }
    }

    /** Ubicación (paso 17): la ubicación con punto, «Sin local físico» y «Agregar ubicación». Solo abren
     *  y cierran: nunca tocan «Guardar», «Mover el punto» ni «Guardar ubicación». */
    @Test fun locationScreens_openOverTabs_andCloseWithBack() {
        waitFor("inicioSearch", 25_000)
        val route = PlaceNav.BusinessLocationRoute("00000000-0000-0000-0000-00000000f001", "Negocio de prueba")
        val screens = listOf(
            PlaceNav.Screen.BusinessLocationMap(route.copy(spotId = "00000000-0000-0000-0000-0000000000s1")) to "locationMap",
            PlaceNav.Screen.BusinessNoPlace(route) to "noPlaceScreen",
            PlaceNav.Screen.BusinessAddLocation(route) to "addLocationFlow",
        )
        screens.forEach { (screen, tag) ->
            rule.runOnUiThread { PlaceNav.open(screen) }
            waitFor(tag)
            shot("journey-$tag")
            rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag(tag))).performClick()
            rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
        }
    }
}
