package com.buddy.app

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.community.CommunityNav
import com.buddy.app.features.home.inicio.InicioRowsLogic
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.PlaceServices
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Lugar turístico · Ficha completa y «Ver N» (iOS TouristPlaceView y PlaceCommunityView,
 * 1-2 Dic 2026). Datos reales, solo lectura: no guarda, no sube, no publica.
 */
@RunWith(AndroidJUnit4::class)
class TouristPlaceJourneysTest {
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

    /** El volver de la ficha turística (encima puede haber otro «Volver» debajo, del Listado). */
    private fun tapTouristBack() =
        rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag("touristPlaceScreen"))).performClick()

    /** Las capas son de toda la app (objetos): una abierta taparía la prueba siguiente. */
    @After fun closeLayers() {
        rule.runOnUiThread {
            CommunityNav.closePost(); PlaceNav.closeAll()
            com.buddy.app.features.home.inicio.InicioNav.closeListado(); com.buddy.app.features.home.inicio.InicioNav.closeBuscar()
        }
    }

    /** Un lugar turístico de Inicio abre su ficha (no el mapa); volver regresa a Inicio. */
    @Test fun touristCard_opensTouristPage_thenBack() {
        waitFor("touristCard")
        rule.onAllNodesWithTag("touristCard").onFirst().performClick()
        waitFor("touristPlaceScreen", 5_000)
        rule.onAllNodesWithText("LUGAR TURÍSTICO", substring = true).onFirst().assertExists()
        // «A 3,1 km de Villa Rica», medido desde la plaza; sin «Ubicación» ni botón «Cómo llegar» (iOS, 3 Dic 2026).
        rule.onAllNodesWithTag("touristFromTown").onFirst().assertExists()
        assert(rule.onAllNodesWithText("Ubicación").fetchSemanticsNodes().isEmpty())
        assert(rule.onAllNodesWithTag("placeLocationCard").fetchSemanticsNodes().isEmpty())
        assert(rule.onAllNodesWithTag("touristDirections").fetchSemanticsNodes().isEmpty())
        tapTouristBack()
        waitGone("touristPlaceScreen")
        rule.onAllNodesWithTag("inicioSearch").onFirst().assertExists()
    }

    /** Desde el Listado de Miradores, la ficha se abre encima y volver regresa al Listado (iOS). */
    @Test fun listado_touristPlace_backReturnsToListado() {
        waitFor("touristCard")
        rule.waitUntil(10_000) {
            rule.onAllNodes(hasTestTag("categoryShortcut") and hasText("Miradores")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasTestTag("categoryShortcut") and hasText("Miradores")).onFirst().performClick()
        waitFor("listadoScreen", 5_000)
        waitFor("listadoCard", 10_000)
        rule.onAllNodesWithTag("listadoCard").onFirst().performClick()
        waitFor("touristPlaceScreen", 5_000)
        rule.onAllNodesWithText("MIRADORES", substring = true).onFirst().assertExists()
        tapTouristBack()
        waitGone("touristPlaceScreen")
        rule.onAllNodesWithTag("listadoScreen").onFirst().assertExists()
    }

    /** Un lugar con fotos de viajeros (el feed de lugares solo trae esos), o null. */
    private fun placeWithTravelerPhotos(): ApiPlaceCard? = runBlocking {
        val services = PlaceServices.get(rule.activity)
        runCatching {
            services.home.placeShares(limit = 30, lat = InicioRowsLogic.VILLA_RICA_LAT, lng = InicioRowsLogic.VILLA_RICA_LNG).items
        }.getOrNull()?.firstOrNull { it.photoCount > 0 }
    }

    /** «Fotos de viajeros» en la ficha: tocar una foto abre ESA publicación. */
    @Test fun communityRow_tile_opensPublication() {
        waitFor("inicioSearch")
        val card = placeWithTravelerPhotos()
        assumeTrue("Sin lugares con fotos de viajeros", card != null)
        rule.runOnUiThread { PlaceNav.openTourist(card!!) }
        waitFor("touristPlaceScreen", 5_000)
        waitFor("communityTile", 15_000)
        // La fila está abajo de la ficha: primero a la vista, si no el toque cae fuera.
        rule.onAllNodesWithTag("communityTile").onFirst().performScrollTo().performClick()
        waitFor("publicationScreen", 15_000)
    }

    /** «Ver N»: una tarjeta por publicación; tocarla abre la Publicación. */
    @Test fun placeCommunity_listsPosts_opensPublication() {
        waitFor("inicioSearch")
        val card = placeWithTravelerPhotos()
        assumeTrue("Sin lugares con fotos de viajeros", card != null)
        rule.runOnUiThread { PlaceNav.openTourist(card!!); PlaceNav.openCommunity(PlaceNav.CommunityRoute(card.id.lowercase(), card.name, false)) }
        waitFor("placeCommunityScreen", 5_000)
        rule.onAllNodesWithText("Lo que comparten los viajeros").onFirst().assertExists()
        waitFor("placeCommunityCard", 15_000)
        rule.onAllNodesWithText("publicaci", substring = true).onFirst().assertExists()
        // Sin poder subir no hay barra «Subir».
        rule.onAllNodesWithTag("placeCommunityUpload").fetchSemanticsNodes().let { assert(it.isEmpty()) }
        rule.onAllNodesWithTag("placeCommunityCard").onFirst().performClick()
        waitFor("publicationScreen", 15_000)
    }

    /** El mapa pequeño de «Cómo llegar» abre el mapa con el lugar elegido; el transporte, su
     *  lista encima. Volver cierra cada capa. Solo abre pantallas: no guarda ni envía nada. */
    @Test fun focusMap_andTransportList_openOverThePage() {
        waitFor("inicioSearch")
        val card = ApiPlaceCard(id = "00000000-0000-0000-0000-0000000000a1", name = "Finca El Mirador",
                                destinationId = "d", destinationName = "Villa Rica", lat = -10.7290, lng = -75.2610, category = "Fincas")
        rule.runOnUiThread { PlaceNav.open(PlaceNav.Screen.FocusMap(card)) }
        waitFor("placeFocusMap", 10_000)
        rule.onAllNodesWithText("Finca El Mirador").onFirst().assertExists()
        rule.waitForIdle(); Thread.sleep(2_500)   // teselas del mapa
        save("focus-map", rule.onRoot())
        rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag("placeFocusMap"))).performClick()
        waitGone("placeFocusMap")

        // Transporte (iOS 041729a) con los negocios de transporte reales: solo lee sus servicios.
        val spots = com.buddy.app.features.place.PlaceSpots.flow(rule.activity)
        rule.waitUntil(25_000) { spots.value.isNotEmpty() }
        val transport = com.buddy.app.features.place.BusinessPageLogic.transportPlaces(spots.value)
        val visit = com.buddy.app.features.place.VisitInfo(steps = listOf(com.buddy.app.features.place.VisitStep("Desde la Plaza de Villa Rica")),
                                                           hasSignal = false)
        rule.runOnUiThread {
            PlaceNav.open(PlaceNav.Screen.Transport(PlaceNav.TransportRoute("Finca El Mirador", transport, visit)))
        }
        waitFor("transportScreen", 10_000)
        rule.waitUntil(20_000) {
            rule.onAllNodesWithTag("transportOffer").fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodesWithTag("transportEmpty").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("PARA LLEGAR A FINCA EL MIRADOR").onFirst().assertExists()
        rule.onAllNodesWithTag("noSignalNote").onFirst().assertExists()
        rule.waitForIdle(); Thread.sleep(1_500)   // fotos
        save("transport-real", rule.onRoot())

        // «Pedir reserva» abre la reserva con la ruta; no se envía nada: se vuelve.
        if (rule.onAllNodesWithTag("transportReserve").fetchSemanticsNodes().isNotEmpty()) {
            rule.onAllNodesWithTag("transportReserve").onFirst().performClick()
            waitFor("serviceReserveScreen", 5_000)
            rule.onNode(hasText("Ruta") and hasAnyAncestor(hasTestTag("serviceReserveScreen"))).assertExists()
            rule.onNode(hasText("Finca El Mirador") and hasAnyAncestor(hasTestTag("tripRoute"))).assertExists()
            save("transport-real-reserve", rule.onRoot())
            rule.onNode(hasContentDescription("Volver") and hasAnyAncestor(hasTestTag("serviceReserveScreen"))).performClick()
            waitGone("serviceReserveScreen")
            rule.onAllNodesWithTag("transportScreen").onFirst().assertExists()
        }
    }

    private fun save(name: String, node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val image = node.captureToImage().asAndroidBitmap()
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        java.io.File(ctx.getExternalFilesDir(null), "$name.png").outputStream()
            .use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
