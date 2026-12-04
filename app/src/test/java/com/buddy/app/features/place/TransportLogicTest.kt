package com.buddy.app.features.place

import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.data.model.FincasProduct.Presentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Transporte y Pedir reserva con ruta (iOS 041729a, Keyla 3 Dic 2026). */
class TransportLogicTest {
    private val T = TransportLogic

    private val mashin = ApiPlaceCard(id = "T1", name = "MASHIN", category = "Transporte con conductor", lat = -10.73, lng = -75.26)
    private val cafe = ApiPlaceCard(id = "C1", name = "Café Aroma", category = "Cafeterías", lat = -10.73, lng = -75.26)

    private fun pres(id: String, price: Double?, unit: String?, visible: Boolean? = null) =
        Presentation(id = id, packSize = 1.0, unit = unit, price = price, visible = visible)

    @Test fun offers_serviceBusiness_takesAllVisibleWithPrice() {
        val taxi = FincasProduct(id = "p1", name = "Taxi a la catarata", presentations = listOf(
            pres("a", 30.0, "por viaje"), pres("b", 15.0, "unidad"),      // negocio de servicios: cuenta igual
            pres("c", null, "por viaje"),                                 // sin precio: no
            pres("d", 40.0, "por grupo", visible = false)))               // oculta: no
        val offers = T.offers(mashin, listOf(taxi))
        assertEquals(listOf("a", "b"), offers.map { it.pres.id })
        assertEquals("T1|p1|a", offers.first().id)
    }

    @Test fun offers_otherBusiness_onlyPerUnitServices() {
        val p = FincasProduct(id = "p2", name = "Tour del café", presentations = listOf(
            pres("a", 25.0, "g"), pres("b", 30.0, "por persona")))
        assertEquals(listOf("b"), T.offers(cafe, listOf(p)).map { it.pres.id })
        assertTrue(T.offers(cafe, emptyList()).isEmpty())
    }

    @Test fun sorted_byBusinessThenService_andCompanyChips() {
        val zeta = ApiPlaceCard(id = "Z", name = "Zeta Tours", category = "Transporte", lat = 0.0, lng = 0.0)
        fun o(card: ApiPlaceCard, name: String) =
            TransportLogic.Offer(card, FincasProduct(id = name, name = name), pres("x", 1.0, "por viaje"))
        val list = T.sorted(listOf(o(zeta, "Moto"), o(mashin, "Taxi"), o(mashin, "Auto"), o(zeta, "Combi")))
        assertEquals(listOf("Auto", "Taxi", "Combi", "Moto"), list.map { it.product.name })
        // «MASHIN» se lee «Mashin»; una empresa por chip, en el orden de la lista.
        assertEquals(listOf("Mashin", "Zeta Tours"), T.companies(list))
        assertEquals(listOf("Combi", "Moto"), T.filtered(list, "Zeta Tours").map { it.product.name })
        assertEquals(4, T.filtered(list, null).size)
    }

    @Test fun unitText_andCompanyLine() {
        assertEquals("el viaje", T.unitText("por viaje"))
        assertEquals("el grupo", T.unitText("por grupo"))
        assertEquals("por persona", T.unitText("por persona"))
        assertEquals("", T.unitText(null))
        val p = pres("a", 30.0, "por viaje")
        assertEquals("Mashin", T.companyLine(TransportLogic.Offer(mashin, FincasProduct(id = "1", name = "Taxi"), p)))
        // El servicio se llama como el negocio: no se repite.
        assertNull(T.companyLine(TransportLogic.Offer(mashin, FincasProduct(id = "1", name = "mashin"), p)))
    }

    @Test fun reserve_totalSummaryAndMessage() {
        val day = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 7, 0, 0) }   // lunes
        assertEquals(30.0, T.total(30.0, 1, roundTrip = false), 0.0)
        assertEquals(120.0, T.total(30.0, 2, roundTrip = true), 0.0)     // ida y vuelta cobra dos viajes
        assertEquals("Lun 7 · 9:00 · 1 unidad", T.summary(day, 9, 0, null, false, 1))
        assertEquals("Lun 7 · 9:00 · vuelta 16:00 · 2 personas", T.summary(day, 9, 0, 16 to 0, true, 2))

        val taxi = FincasProduct(id = "p1", name = "Taxi a la catarata")
        val trip = TransportLogic.Trip(destination = "Catarata El Encanto")
        assertEquals("Plaza de Villa Rica", trip.pickup)
        assertEquals(
            "Hola, quiero reservar Taxi a la catarata para el lun 7 a las 9:00. Recojo en Plaza de Villa Rica hacia " +
                "Catarata El Encanto, solo ida, 1 unidad. Total S/ 30.00.",
            T.message(taxi, day, 9, 0, trip, "Plaza de Villa Rica", null, false, 1, 30.0))
        assertEquals(
            "Hola, quiero reservar Taxi a la catarata para el lun 7 a las 8:30. Recojo en Hotel Central hacia " +
                "Catarata El Encanto, ida y vuelta (regreso a las 16:05), 1 unidad. Total S/ 60.00.",
            T.message(taxi, day, 8, 30, trip, "  Hotel Central ", 16 to 5, false, 1, 30.0))
    }

    @Test fun canSend_needsPickup() {
        assertTrue(T.canSend("Plaza de Villa Rica"))
        assertFalse(T.canSend(""))
        assertFalse(T.canSend("   "))
    }
}
