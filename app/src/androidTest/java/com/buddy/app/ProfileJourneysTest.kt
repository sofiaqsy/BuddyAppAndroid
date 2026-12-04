package com.buddy.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.features.community.CommunityNav
import com.buddy.app.features.home.inicio.InicioRowsLogic
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.PlaceServices
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Perfil de otra persona, autor de la Publicación y deslizar sobre una Publicación (iOS 3fd4ed3,
 * Keyla 3 Dic 2026). Datos reales, solo lectura: no sigue, no guarda, no publica.
 */
@RunWith(AndroidJUnit4::class)
class ProfileJourneysTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(tag: String, ms: Long = 25_000) =
        rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun waitGone(tag: String, ms: Long = 5_000) =
        rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }

    @After fun closeLayers() { rule.runOnUiThread { PlaceNav.closeAll() } }

    /** Un viajero con una publicación en un lugar de Villa Rica, o null. */
    private fun travelerWithPost(): Pair<String, ApiJourney>? = runBlocking {
        val services = PlaceServices.get(rule.activity)
        runCatching {
            val card = services.home.placeShares(limit = 30, lat = InicioRowsLogic.VILLA_RICA_LAT, lng = InicioRowsLogic.VILLA_RICA_LNG)
                .items.first { it.photoCount > 0 }
            val visit = services.map.spotGallery(card.id).visits.first()
            (visit.travelerId ?: return@runCatching null) to services.place.journey(visit.journeyId)
        }.getOrNull()
    }

    private fun inProfile(text: String) = hasText(text) and hasAnyAncestor(hasTestTag("travelerProfile"))

    /** El mismo encabezado que Yo; sus lugares sin «Recomendar»; «Ver N» sin Recomendar ni borrar. */
    @Test fun travelerProfile_sameHeaderAsYo_noRecommend() {
        waitFor("inicioSearch")
        val found = travelerWithPost()
        assumeTrue("Sin viajeros con publicaciones", found != null)
        rule.runOnUiThread { PlaceNav.openTraveler(found!!.first) }
        waitFor("travelerProfile")
        waitFor("travelerName")
        rule.waitUntil(15_000) {
            rule.onAllNodes(inProfile("Fotos")).fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodes(inProfile("Lugares que recomienda")).fetchSemanticsNodes().isNotEmpty()
        }
        // «Viajando desde», como Yo (antes «Viaja con Buddy desde»); sin la tarjeta Recomendar.
        assertEquals(0, rule.onAllNodesWithText("Viaja con Buddy desde", substring = true).fetchSemanticsNodes().size)
        // (Yo, en su pestaña debajo, sí tiene la suya.)
        assertEquals(0, rule.onAllNodes(hasTestTag("recommendAddTile") and hasAnyAncestor(hasTestTag("travelerProfile"))).fetchSemanticsNodes().size)
        assertEquals(1, rule.onAllNodes(hasTestTag("profileAvatar") and hasAnyAncestor(hasTestTag("travelerProfile"))).fetchSemanticsNodes().size)
        // Sin la insignia de cámara: solo Yo cambia su foto.
        assertEquals(0, rule.onAllNodes(hasTestTag("profileChangePhoto") and hasAnyAncestor(hasTestTag("travelerProfile"))).fetchSemanticsNodes().size)

        val seeAll = hasContentDescription("lugares que recomienda", substring = true) and hasClickAction()
        if (rule.onAllNodes(seeAll).fetchSemanticsNodes().isNotEmpty()) {
            rule.onAllNodes(seeAll).onFirst().performClick()
            waitFor("mySharesScreen", 5_000)
            val inList = hasAnyAncestor(hasTestTag("mySharesScreen"))
            rule.onAllNodes(hasText("RECOMENDACIONES") and inList).onFirst().assertExists()
            rule.onAllNodes(hasText("Lugares que recomienda") and inList).onFirst().assertExists()
            assertEquals(0, rule.onAllNodes(hasText("Un lugar que te gustó") and inList).fetchSemanticsNodes().size)
            rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag("mySharesScreen"))).performClick()
            waitGone("mySharesScreen")
            rule.onAllNodesWithTag("travelerProfile").onFirst().assertExists()
        }
    }

    /** Tocar la foto o el nombre del autor en la Publicación abre su perfil (iOS, 3 Dic 2026). */
    @Test fun publication_authorOpensProfile() {
        waitFor("inicioSearch")
        val found = travelerWithPost()
        assumeTrue("Sin viajeros con publicaciones", found != null)
        val (travelerId, loaded) = found!!
        // GET /journeys/:id no trae el autor; Comunidad y los perfiles sí lo pasan (como aquí).
        val post = if (loaded.users?.id != null) loaded
                   else loaded.copy(users = com.buddy.app.core.data.model.ApiUserRef(travelerId, null, null))
        rule.runOnUiThread { CommunityNav.openPost(post) }
        waitFor("publicationScreen", 10_000)
        rule.onAllNodesWithTag("publicationAuthor").onFirst().performClick()
        waitFor("travelerProfile", 5_000)
        rule.runOnIdle {
            val top = PlaceNav.stack.last() as PlaceNav.Screen.Traveler
            assertEquals(travelerId.lowercase(), top.id.lowercase())
        }
    }

    /** Deslizar de lado sobre una Publicación abierta no cambia de pestaña (el error de iOS del
     *  3 Dic): la Publicación sigue y, al cerrarla, Comunidad está donde estaba. */
    @Test fun publication_sidewaysSwipe_keepsTab() {
        val tab = hasText("Comunidad") and hasClickAction()
        rule.waitUntil(25_000) { rule.onAllNodes(tab).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(tab).onFirst().performClick()
        waitFor("communityList")
        val found = travelerWithPost()
        assumeTrue("Sin publicaciones", found != null)
        rule.runOnUiThread { CommunityNav.openPost(found!!.second) }
        waitFor("publicationScreen", 10_000)
        // Hacia la izquierda: nada cambia, la Publicación sigue.
        rule.onAllNodesWithTag("publicationScreen").onFirst().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onAllNodesWithTag("publicationScreen").onFirst().assertExists()
        // Hacia la derecha es «volver» en Android: puede cerrar la Publicación, pero nunca
        // pasar a Inicio debajo de ella.
        rule.onAllNodesWithTag("publicationScreen").onFirst().performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.runOnUiThread { CommunityNav.closePost() }
        waitGone("publicationScreen")
        rule.onAllNodesWithTag("communityList").onFirst().assertIsDisplayed()
    }
}
