package com.buddy.app

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.PlaceSpots
import com.buddy.app.features.place.TouristPlaceLogic
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Los editores del dueño abiertos encima de la app con un lugar real (iOS 3fd4ed3): solo leen
 * (GET info y visit-info). Nunca tocan «Guardar cambios»; el negocio de prueba no es del viajero.
 */
@RunWith(AndroidJUnit4::class)
class OwnerEditorsJourneyTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(tag: String, ms: Long = 25_000) =
        rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    @After fun closeLayers() { rule.runOnUiThread { PlaceNav.closeAll() } }

    private fun shot(name: String) {
        val image = rule.onRoot().captureToImage().asAndroidBitmap()
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        java.io.File(ctx.getExternalFilesDir(null), "$name.png").outputStream()
            .use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun editors_openOverTabs_loadRealPlace_closeWithoutSaving() {
        waitFor("inicioSearch")
        val spots = PlaceSpots.flow(rule.activity)
        rule.waitUntil(25_000) { spots.value.isNotEmpty() }
        val spot = spots.value.firstOrNull { TouristPlaceLogic.isTourist(it) } ?: spots.value.firstOrNull()
        assumeTrue("Sin lugares", spot != null)
        val route = PlaceNav.OwnerEditorRoute("00000000-0000-0000-0000-00000000f001", spot!!.id, spot.name)

        rule.runOnUiThread { PlaceNav.open(PlaceNav.Screen.BusinessTourist(route)) }
        waitFor("businessTouristEditor", 10_000)
        rule.waitUntil(20_000) {
            rule.onAllNodesWithTag("touristSwitch").fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodesWithTag("editorLoadError").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithTag("touristSwitch").onFirst().assertExists()
        shot("owner-real-tourist")
        rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag("businessTouristEditor"))).performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("businessTouristEditor").fetchSemanticsNodes().isEmpty() }

        rule.runOnUiThread { PlaceNav.open(PlaceNav.Screen.BusinessEntry(route)) }
        waitFor("businessEntryEditor", 10_000)
        rule.waitUntil(20_000) {
            rule.onAllNodesWithTag("entryCharges").fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodesWithTag("editorLoadError").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithTag("entryCharges").onFirst().performScrollTo().assertExists()
        shot("owner-real-entry")
        rule.runOnUiThread { PlaceNav.back() }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("businessEntryEditor").fetchSemanticsNodes().isEmpty() }
    }
}
