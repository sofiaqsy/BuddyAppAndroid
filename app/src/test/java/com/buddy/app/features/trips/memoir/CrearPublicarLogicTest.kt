package com.buddy.app.features.trips.memoir

import com.buddy.app.core.data.model.ApiPlaceResult
import com.buddy.app.features.home.data.ApiNearbySpot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Reglas del paso 3 «Nueva publicación», con los mismos casos que iOS CrearPublicarView. */
class CrearPublicarLogicTest {
    private fun spot(id: String, name: String = id, m: Int? = null) = ApiNearbySpot(id = id, name = name, distanceMeters = m)

    @Test fun body_fromLocation_sendsDestination() {
        val b = CrearPublicarLogic.body("dest-1", null, listOf("s1"), "  Hermoso  ")!!
        assertEquals("dest-1", b.destinationId)
        assertEquals(listOf("s1"), b.spotIds)
        assertEquals("Hermoso", b.description)
        assertNull(b.placeId); assertNull(b.lat)
    }

    @Test fun body_pickedPlace_sendsPlaceId() {
        val b = CrearPublicarLogic.body(null, ApiPlaceResult("p1", "place", "Oxapampa"), emptyList(), "")!!
        assertEquals("p1", b.placeId)
        assertNull(b.destinationId)
        // Vacíos no viajan.
        assertNull(b.spotIds); assertNull(b.description)
    }

    @Test fun body_pickedDestination_usesItsId() {
        val b = CrearPublicarLogic.body(null, ApiPlaceResult("d9", "destination", "Villa Rica"), emptyList(), "")!!
        assertEquals("d9", b.destinationId)
    }

    @Test fun body_openStreetMapResult_sendsCoordinatesAndOsmId() {
        val b = CrearPublicarLogic.body(null, ApiPlaceResult("N123", "nominatim", "Pozuzo", lat = -10.0, lng = -75.5), emptyList(), "")!!
        assertEquals(-10.0, b.lat!!, 0.0); assertEquals(-75.5, b.lng!!, 0.0)
        assertEquals("N123", b.osmId)
        val noOsm = CrearPublicarLogic.body(null, ApiPlaceResult("x1", "nominatim", "Algo", lat = 1.0, lng = 2.0), emptyList(), "")!!
        assertNull(noOsm.osmId)
    }

    @Test fun body_withoutWhere_isNull() {
        assertNull(CrearPublicarLogic.body(null, null, listOf("s1"), "x"))
        assertNull(CrearPublicarLogic.body(null, ApiPlaceResult("x1", "nominatim", "Sin coords"), emptyList(), ""))
    }

    @Test fun spotList_chosenFirst_thenBase_max8() {
        val nearby = (1..10).map { spot("n$it") }
        val chosen = listOf(spot("far"), spot("n2"))
        val list = CrearPublicarLogic.spotList("", nearby, emptyList(), chosen)
        assertEquals(8, list.size)
        assertEquals("far", list[0].id)                 // elegido que no está en la lista: primero
        assertEquals(1, list.count { it.id == "n2" })   // elegido que ya está: sin repetir
        // Con texto escrito se muestran los resultados, no los cercanos.
        assertEquals(listOf("far", "n2", "r1"), CrearPublicarLogic.spotList("caf", nearby, listOf(spot("r1")), chosen).map { it.id })
    }

    @Test fun distance_likeIos() {
        assertEquals("187 m", CrearPublicarLogic.distance(187))
        assertEquals("1.3 km", CrearPublicarLogic.distance(1250))
        assertNull(CrearPublicarLogic.distance(null))
    }

    @Test fun mergeSearch_nearbyFirst_accentInsensitive_noDuplicates() {
        val nearby = listOf(spot("a", "Café Rosal"), spot("b", "Hostal Somy"))
        val remote = listOf(spot("a", "Café Rosal"), spot("c", "Cafetería Moali"))
        assertEquals(listOf("a", "c"), CrearPublicarLogic.mergeSearch("cafe", nearby, remote).map { it.id })
    }
}
