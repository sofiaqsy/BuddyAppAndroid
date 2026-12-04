package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.ServiceReserveScreen
import com.buddy.app.features.place.TransportListContent
import com.buddy.app.features.place.TransportLogic
import com.buddy.app.features.place.VisitInfo
import com.buddy.app.features.place.VisitStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Transporte y Pedir reserva con ruta (iOS 041729a, Keyla 3 Dic 2026) con datos de ejemplo: sin
 * red ni sesión. «Enviar solicitud» solo pone el chat en la pila (aquí no se dibuja): no se envía
 * nada. Guarda files/transport-N.png para revisarla a ojo.
 */
@RunWith(AndroidJUnit4::class)
class TransportGalleryTest {
    @get:Rule val compose = createComposeRule()

    private val mashin = ApiPlaceCard(id = "t1", name = "MASHIN", category = "Transporte con conductor", lat = -10.73, lng = -75.26)
    private val zeta = ApiPlaceCard(id = "t2", name = "Zeta Tours", category = "Transporte turístico", lat = -10.73, lng = -75.26)
    private fun pres(id: String, price: Double, unit: String) = FincasProduct.Presentation(id, 1.0, unit, price)
    private val taxi = FincasProduct(id = "p1", name = "Taxi a la catarata", presentations = listOf(pres("a", 30.0, "por viaje")))
    private val moto = FincasProduct(id = "p2", name = "Mototaxi", presentations = listOf(pres("b", 8.0, "por viaje")))
    private val combi = FincasProduct(id = "p3", name = "Combi compartida", presentations = listOf(pres("c", 5.0, "por persona")))
    private val offers = TransportLogic.sorted(
        TransportLogic.offers(mashin, listOf(taxi, moto)) + TransportLogic.offers(zeta, listOf(combi)))
    private val noSignalVisit = VisitInfo(
        steps = listOf(VisitStep("Desde la Plaza de Villa Rica", "Mototaxi · 10 min"), VisitStep("Camina al mirador")),
        hasSignal = false,
    )

    @After fun closeLayers() { InstrumentationRegistry.getInstrumentation().runOnMainSync { PlaceNav.closeAll() } }

    private fun save(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val image = node.captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Tarjetas de servicio, chips por empresa, aviso sin señal; tocar la tarjeta abre el detalle y
     *  «Pedir reserva», la reserva. */
    @Test fun transportList_cardsChipsAndNoSignal() {
        val opened = mutableListOf<String>()
        val reserved = mutableListOf<String>()
        compose.setContent {
            TransportListContent("Catarata El Encanto", offers, noSignalVisit, onClose = {},
                                 onOpenDetail = { opened += it.id }, onReserve = { reserved += it.id })
        }
        compose.waitForIdle()
        save("transport-1")
        compose.onAllNodesWithText("PARA LLEGAR A CATARATA EL ENCANTO").onFirst().assertExists()
        compose.onAllNodesWithText("Transporte").onFirst().assertExists()
        compose.onAllNodesWithText("En Catarata El Encanto no hay señal de celular. Acuerda la hora de regreso antes de ir.")
            .onFirst().assertExists()
        // Una tarjeta por servicio, ordenadas por empresa y luego por servicio.
        assertEquals(3, compose.onAllNodesWithTag("transportOffer").fetchSemanticsNodes().size)
        val tops = listOf("Mototaxi", "Taxi a la catarata", "Combi compartida").map {
            compose.onAllNodesWithText(it).onFirst().fetchSemanticsNode().positionInRoot.let { p -> p.y * 10_000 + p.x }
        }
        assertEquals(tops.sorted(), tops)
        assertTrue(compose.onAllNodesWithText("el viaje").fetchSemanticsNodes().size == 2)
        compose.onAllNodesWithText("por persona").onFirst().assertExists()
        compose.onAllNodesWithText("Servicio").onFirst().assertExists()
        compose.onAllNodesWithText("Pagas directamente al conductor. Buddy no cobra.").onFirst().assertExists()

        // Chips: Todos + una por empresa; elegir una filtra, volver a tocarla quita el filtro.
        val inChips = hasAnyAncestor(hasTestTag("transportChips"))
        compose.onNode(hasText("Todos") and inChips).assertExists()
        compose.onNode(hasText("Zeta Tours") and inChips).performClick()
        assertEquals(1, compose.onAllNodesWithTag("transportOffer").fetchSemanticsNodes().size)
        save("transport-2")
        compose.onNode(hasText("Zeta Tours") and inChips).performClick()
        assertEquals(3, compose.onAllNodesWithTag("transportOffer").fetchSemanticsNodes().size)

        compose.onAllNodesWithText("Taxi a la catarata").onFirst().performClick()
        compose.onAllNodesWithTag("transportReserve").onFirst().performClick()
        compose.runOnIdle {
            assertEquals(listOf("t1|p1|a"), opened)
            assertEquals(listOf("t1|p2|b"), reserved)    // la primera tarjeta: Mototaxi
        }
    }

    /** Sin servicios: lo dice y muestra los pasos para llegar; con una empresa, sin chips. */
    @Test fun transportList_emptyShowsSteps_oneCompanyNoChips() {
        var data by mutableStateOf<List<TransportLogic.Offer>?>(null)
        compose.setContent {
            TransportListContent("Catarata El Encanto", data, noSignalVisit.copy(hasSignal = true), onClose = {},
                                 onOpenDetail = {}, onReserve = {})
        }
        // Cargando: ni vacío ni tarjetas.
        assertEquals(0, compose.onAllNodesWithTag("transportEmpty").fetchSemanticsNodes().size)
        compose.runOnIdle { data = emptyList() }
        compose.onNodeWithTag("transportEmpty").assertExists()
        compose.onAllNodesWithText("Aún no hay transporte en Buddy para este lugar").onFirst().assertExists()
        compose.onAllNodesWithText("Desde la Plaza de Villa Rica").onFirst().assertExists()
        assertEquals(0, compose.onAllNodesWithTag("noSignalNote").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Pagas directamente al conductor. Buddy no cobra.").fetchSemanticsNodes().size)
        save("transport-3")

        compose.runOnIdle { data = TransportLogic.offers(mashin, listOf(taxi, moto)) }
        compose.waitForIdle()
        assertEquals(2, compose.onAllNodesWithTag("transportOffer").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithTag("transportChips").fetchSemanticsNodes().size)
    }

    /** Ruta, hora de recojo, ida y vuelta (total x2) con su hora de regreso y el aviso sin señal;
     *  sin punto de recojo no se envía. El borrador lleva la ruta. */
    @Test fun reserve_withTrip_routeRoundTripAndDraft() {
        compose.setContent {
            ServiceReserveScreen(PlaceNav.ReserveRoute(mashin, taxi, taxi.presentations!!.first(),
                trip = TransportLogic.Trip(destination = "Catarata El Encanto", noSignal = true)), onClose = {})
        }
        compose.waitForIdle()
        save("transport-4")
        compose.onAllNodesWithText("Ruta").onFirst().assertExists()
        compose.onNodeWithTag("tripPickup").assertTextEquals("Plaza de Villa Rica")
        compose.onAllNodesWithText("Catarata El Encanto").onFirst().assertExists()
        compose.onAllNodesWithText("Hora de recojo").onFirst().assertExists()
        compose.onNodeWithTag("reserveTotal").assertTextEquals("S/ 30.00")
        assertEquals(0, compose.onAllNodesWithText("Hora de regreso").fetchSemanticsNodes().size)

        compose.onNodeWithTag("tripRoundTrip").performScrollTo().performClick()
        compose.onAllNodesWithText("Hora de regreso").onFirst().assertExists()
        compose.onNodeWithTag("tripReturnTime").assertTextEquals("16:00")
        compose.onNodeWithTag("reserveTotal").assertTextEquals("S/ 60.00")
        compose.onNode(hasTestTag("reserveSummary") and hasText("vuelta 16:00", substring = true)).assertExists()
        compose.onAllNodesWithText("En Catarata El Encanto no hay señal: deja el regreso acordado.").onFirst().assertExists()
        save("transport-5")

        // Sin punto de recojo, «Enviar solicitud» no se puede tocar.
        compose.onNodeWithTag("tripPickup").performScrollTo().performTextClearance()
        compose.onNodeWithTag("reserveSend").assertHasNoClickAction()
        compose.onNodeWithTag("tripPickup").performTextInput("Hotel Central")
        compose.onNodeWithTag("reserveSend").assertHasClickAction().performClick()
        compose.runOnIdle {
            val chat = PlaceNav.stack.last() as PlaceNav.Screen.Chat
            val draft = chat.target.draft.orEmpty()
            assertTrue(draft, draft.startsWith("Hola, quiero reservar Taxi a la catarata para el "))
            assertTrue(draft, draft.contains("Recojo en Hotel Central hacia Catarata El Encanto, ida y vuelta (regreso a las 16:00), 1 unidad. Total S/ 60.00."))
            assertEquals("t1", chat.target.spotId)
        }
    }

    /** Pedir reserva desde un servicio (sin ruta) sigue como antes. */
    @Test fun reserve_withoutTrip_unchanged() {
        compose.setContent {
            ServiceReserveScreen(PlaceNav.ReserveRoute(mashin, taxi, taxi.presentations!!.first()), onClose = {})
        }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("Ruta").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("¿Te recoge de vuelta?").fetchSemanticsNodes().size)
        compose.onAllNodesWithText("Hora").onFirst().assertExists()
        compose.onNodeWithTag("reserveTotal").assertTextEquals("S/ 30.00")
        compose.onNodeWithTag("reserveSend").assertHasClickAction()
    }
}
