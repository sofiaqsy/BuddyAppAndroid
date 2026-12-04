package com.buddy.app.core.data.model

import com.buddy.app.features.home.data.ApiNearbySpot
import com.buddy.app.features.home.data.NearbyCategoryRef
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** iOS 5f2a600 (4 Dic 2026): «12 unidades» y no ofrecer plazas ni miradores como negocio. */
class PresentationLabelTest {
    private fun label(size: Double?, unit: String?) =
        FincasProduct.Presentation(id = "p", packSize = size, unit = unit, price = 1.0).label

    @Test fun unidad_isPluralWhenMoreThanOne() {
        assertEquals("12 unidades", label(12.0, "unidad"))
        assertEquals("1 unidad", label(1.0, "unidad"))
        assertEquals("unidad", label(null, "unidad"))
        assertEquals("0.5 unidades", label(0.5, "unidad"))
    }

    @Test fun otherUnits_unchanged() {
        assertEquals("250 g", label(250.0, "g"))
        assertEquals("por noche", label(null, "por noche"))
        assertEquals("12", label(12.0, null))
    }

    @Test fun nearbySpot_publicPlaces_areNotBusinesses() {
        fun spot(cat: String?) = ApiNearbySpot(id = "s", name = "x", category = cat?.let { NearbyCategoryRef(it) })
        assertTrue(spot("Plaza y centro").isPublicPlace)
        assertTrue(spot("Miradores").isPublicPlace)
        assertTrue(spot("Naturaleza").isPublicPlace)
        assertFalse(spot("Cafeterías").isPublicPlace)
        assertFalse(spot(null).isPublicPlace)
    }

    @Test fun nearbySpot_decodesCategoryFromNearby() {
        val json = Json { ignoreUnknownKeys = true }
        val s = json.decodeFromString(ApiNearbySpot.serializer(),
            """{"id":"a","name":"Plaza de Armas","category":{"name":"Plaza y centro","icon":"x"}}""")
        assertTrue(s.isPublicPlace)
        val noCat = json.decodeFromString(ApiNearbySpot.serializer(), """{"id":"b","name":"Café"}""")
        assertFalse(noCat.isPublicPlace)
    }
}
