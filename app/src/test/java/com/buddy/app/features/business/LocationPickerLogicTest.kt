package com.buddy.app.features.business

import com.buddy.app.features.business.LocationPickerLogic.Pick
import com.buddy.app.features.home.data.ApiNearbySpot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mi negocio → Ubicación (iOS BusinessLocationMapScreen, BusinessNoPlaceScreen, BusinessLocationPicker; 2 Dic 2026). */
class LocationPickerLogicTest {
    private val L = LocationPickerLogic
    private val breña = CoverageDestination("d1", "Breña")
    private val villaRica = CoverageDestination("d2", "Villa Rica")

    @Test fun citiesText_defaultsToVillaRica_andJoinsWithY() {
        assertEquals("Villa Rica", L.citiesText(emptyList()))
        assertEquals("Villa Rica", L.citiesText(listOf("", " ")))
        assertEquals("Breña", L.citiesText(listOf("Breña")))
        assertEquals("Breña y Lima", L.citiesText(listOf("Breña", "Lima")))
        assertEquals("Breña, Lima y Villa Rica", L.citiesText(listOf("Breña", "Lima", "Villa Rica")))
    }

    @Test fun rowSubtitle_andMapTitle() {
        assertEquals("Sin local físico", L.noPlaceSubtitle(null))
        assertEquals("Sin local físico", L.noPlaceSubtitle(listOf(CoverageDestination("x", null))))
        assertEquals("Sin local físico · Breña, Villa Rica", L.noPlaceSubtitle(listOf(breña, villaRica)))
        assertEquals("Ubicación", L.mapTitle(1, "Tienda en la plaza"))
        assertEquals("Tienda en la plaza", L.mapTitle(2, "Tienda en la plaza"))
        assertEquals("Ubicación", L.mapTitle(2, null))
    }

    @Test fun reference_upTo140Letters() {
        assertNull(L.referenceError("Frente a la plaza, puerta verde"))
        assertNull(L.referenceError("a".repeat(140)))
        assertNull(L.referenceError("  " + "a".repeat(140) + "  "))   // se recorta antes de contar
        assertEquals(L.ReferenceTooLong, L.referenceError("a".repeat(141)))
    }

    @Test fun noPlaceModes_saveOnlyWhenChanged() {
        assertEquals(setOf("delivery"), L.initialModes(null))
        assertEquals(setOf("delivery"), L.initialModes(emptyList()))
        assertEquals(setOf("ferias", "domicilio"), L.initialModes(listOf("ferias", "domicilio")))
        // Sin ubicación todavía: basta con una forma elegida.
        assertTrue(L.noPlaceChanged(false, setOf("delivery"), null))
        assertFalse(L.noPlaceChanged(false, emptySet(), null))
        // Con ubicación: solo si cambió y no quedó vacía.
        assertFalse(L.noPlaceChanged(true, setOf("delivery"), setOf("delivery")))
        assertTrue(L.noPlaceChanged(true, setOf("delivery", "ferias"), setOf("delivery")))
        assertFalse(L.noPlaceChanged(true, emptySet(), setOf("delivery")))
        // Guardada sin formas (recién creada desde «Agregar ubicación»): Delivery ya cuenta como cambio (iOS).
        assertTrue(L.noPlaceChanged(true, L.initialModes(null), emptySet()))
        assertEquals(listOf("delivery", "ferias", "domicilio"), L.reachModes.map { it.id })
    }

    @Test fun citySearch_onlyDestinations_noRepeats_upTo5NotChosen() {
        val hits = listOf(DestinationHit("d1", "Breña", "destination"), DestinationHit("p1", "Plaza de Breña", "place"),
                          DestinationHit("d1", "Breña"), DestinationHit("d3", "Lima", null))
        assertEquals(listOf(breña, CoverageDestination("d3", "Lima")), L.cityResults(hits))
        val many = (1..8).map { CoverageDestination("c$it", "Ciudad $it") }
        assertEquals(5, L.visibleCityResults(many, emptyList()).size)
        assertEquals(listOf("c2", "c3", "c4", "c5", "c6"), L.visibleCityResults(many, listOf(many[0])).map { it.id })
    }

    @Test fun confirmStep_labelReadyAndLine() {
        val new = Pick.Place("Lunayesitos", -10.73, -75.26, null)
        val existing = Pick.Place("Tienda en la plaza", -10.73, -75.26, "s1")
        assertNull(L.pickLabel(null, null))
        assertEquals("Punto en el mapa", L.pickLabel(new, null))
        assertEquals("Jirón Lima 12, Villa Rica", L.pickLabel(new, "Jirón Lima 12, Villa Rica"))
        assertEquals("Tienda en la plaza", L.pickLabel(existing, "Jirón Lima 12"))
        assertEquals("No tengo local físico", L.pickLabel(Pick.NoPlace, null))

        assertFalse(L.ready(null, emptyList(), false))
        assertTrue(L.ready(new, emptyList(), false))
        assertFalse(L.ready(new, emptyList(), saving = true))
        assertFalse(L.ready(Pick.NoPlace, emptyList(), false))      // sin local: al menos una ciudad
        assertTrue(L.ready(Pick.NoPlace, listOf(breña), false))

        assertEquals("Al guardar, Lunayesitos estará en el mapa", L.confirmLine("Lunayesitos", new, emptyList()))
        assertEquals("Al guardar, tu negocio estará en el mapa", L.confirmLine(" ", new, emptyList()))
        assertEquals("Al guardar, Lunayesitos aparecerá en listas y búsquedas de Breña, Villa Rica",
                     L.confirmLine("Lunayesitos", Pick.NoPlace, listOf(breña, villaRica)))
    }

    @Test fun beforeNew_oneOrSeveral_andHereSubtitle() {
        val one = listOf(ApiNearbySpot(id = "a", name = "Café Rosal", distanceMeters = 40))
        assertEquals("Encontramos este negocio a 40 m del punto que elegiste. Así evitamos que aparezca dos veces.", L.beforeNewText(one))
        assertEquals("Encontramos estos negocios cerca del punto que elegiste. Así evitamos que aparezcan dos veces.",
                     L.beforeNewText(one + ApiNearbySpot(id = "b", name = "Panadería", distanceMeters = 55)))
        assertEquals("Usar mi ubicación", L.hereSubtitle(null))
        assertEquals("Usar mi ubicación: Jirón Lima, Villa Rica", L.hereSubtitle("Jirón Lima, Villa Rica"))
    }

    /** El servidor cambia solo lo enviado: lo que es null no viaja (sin encodeDefaults, como la app). */
    @Test fun placeBody_sendsOnlyWhatChanged() {
        val json = Json { ignoreUnknownKeys = true }
        assertEquals("""{"farmId":"f","reference":"Puerta verde"}""",
                     json.encodeToString(SpotPlaceBody("f", reference = "Puerta verde")))
        assertEquals("""{"farmId":"f","lat":-10.7,"lng":-75.2}""", json.encodeToString(SpotPlaceBody("f", -10.7, -75.2)))
        assertEquals("""{"farmId":"f","reachModes":["delivery","ferias"]}""",
                     json.encodeToString(SpotPlaceBody("f", reachModes = listOf("delivery", "ferias"))))
        assertEquals("""{"farmId":"f","reference":""}""", json.encodeToString(SpotPlaceBody("f", reference = "")))
        assertEquals("""{"farmId":"f","name":"Lunayesitos","destinationIds":["d1"]}""",
                     json.encodeToString(AreaSpotBody("f", "Lunayesitos", listOf("d1"))))
    }
}
