package com.buddy.app

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.features.community.CommunityNav
import com.buddy.app.features.home.inicio.InicioRowsLogic
import com.buddy.app.features.home.inicio.InicioRowsViewModel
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
 * Una sola pila de páginas, como la navegación de iOS (3 Dic 2026): perfil, Publicación,
 * fichas y el mapa del destino se abren en cualquier orden y volver regresa a la anterior
 * tal como estaba. Datos reales, solo lectura: no guarda, no sube, no publica.
 */
@RunWith(AndroidJUnit4::class)
class NavigationStackJourneysTest {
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

    /** Perfil → Publicación → volver: el perfil sigue donde estaba (antes volvía arriba). */
    @Test fun postOverProfile_backKeepsProfileScroll() {
        waitFor("inicioSearch")
        val found = travelerWithPost()
        assumeTrue("Sin viajeros con publicaciones", found != null)
        val (travelerId, post) = found!!
        rule.runOnUiThread { PlaceNav.openTraveler(travelerId) }
        waitFor("travelerProfile")
        // «Fotos»: la misma grilla que Yo (iOS, 3 Dic 2026; antes «Publicaciones»).
        val title = hasText("Fotos") and hasAnyAncestor(hasTestTag("travelerProfile"))
        rule.waitUntil(15_000) { rule.onAllNodes(title).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithTag("travelerProfile").onFirst().performTouchInput { swipeUp() }
        rule.waitForIdle()
        val before = rule.onAllNodes(title).onFirst().fetchSemanticsNode().boundsInRoot.top

        rule.runOnUiThread { CommunityNav.openPost(post) }
        waitFor("publicationScreen", 10_000)
        // TalkBack solo lee la de arriba: el perfil tapado queda marcado como invisible.
        rule.onAllNodes(title and hasAnyAncestor(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
            androidx.compose.ui.semantics.SemanticsProperties.InvisibleToUser))).onFirst().assertExists()

        rule.runOnUiThread { CommunityNav.closePost() }
        waitGone("publicationScreen")
        val after = rule.onAllNodes(title).onFirst().fetchSemanticsNode().boundsInRoot.top
        assertEquals(before, after, 1f)
    }

    /** Mapa del destino: un negocio abre su página encima (iOS openBusinessPage); volver, al mapa. */
    @Test fun map_businessCard_opensBusinessPage_backReturnsToMap() {
        waitFor("inicioSearch")
        val dest = runBlocking {
            runCatching {
                PlaceServices.get(rule.activity).home
                    .placeShares(limit = 30, lat = InicioRowsLogic.VILLA_RICA_LAT, lng = InicioRowsLogic.VILLA_RICA_LNG)
                    .items.firstNotNullOfOrNull { it.destinationId }
            }.getOrNull()
        }
        assumeTrue("Sin destino", dest != null)
        rule.runOnUiThread { PlaceNav.openDestination(dest!!, "Villa Rica") }
        waitFor("tripMapScreen")
        waitFor("mapPlaceCard", 20_000)
        rule.onAllNodes(hasContentDescription("Ver todo")).onFirst().performClick()
        rule.waitForIdle()
        // Una tarjeta que no es un lugar turístico (la categoría va escrita en la tarjeta).
        val tourist = InicioRowsViewModel.TOURIST_CATEGORIES.map { hasText(it) }.reduce { x, y -> x or y }
        val business = hasTestTag("mapPlaceCard") and !hasAnyDescendant(tourist)
        assumeTrue("Sin negocios en el mapa", rule.onAllNodes(business).fetchSemanticsNodes().isNotEmpty())
        rule.onAllNodes(business).onFirst().performClick()
        waitFor("businessPageScreen", 10_000)
        rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag("businessPageScreen"))).performClick()
        waitGone("businessPageScreen")
        rule.onAllNodesWithTag("tripMapScreen").onFirst().assertExists()
    }
}
