package com.buddy.app.features.place

import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.trips.map.ApiGalleryPhotoPage
import com.buddy.app.features.trips.map.ApiGalleryVisit
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ficha del lugar turístico (iOS TouristPlaceView, 1-2 Dic 2026). */
class TouristPlaceLogicTest {
    // Mercado de Villa Rica y alrededores (coordenadas reales aproximadas).
    private val place = ApiPlaceCard(id = "PLAZA", name = "Plaza de Villa Rica", category = "Plaza y centro",
                                     lat = -10.7368955, lng = -75.2714488)

    private fun card(id: String, cat: String?, dLat: Double) =
        ApiPlaceCard(id = id, name = id, category = cat, lat = place.lat!! + dLat, lng = place.lng)

    private fun visit(id: String, photos: List<String>, created: String? = null, pages: List<String>? = null) =
        ApiGalleryVisit(journeyId = id, photos = photos, createdAt = created, photoPages = pages?.map { ApiGalleryPhotoPage(it) })

    @Test fun touristCategories_openTheTouristPage() {
        assertTrue(TouristPlaceLogic.isTourist(place))
        assertTrue(TouristPlaceLogic.isTourist(card("m", "Miradores", 0.0)))
        assertTrue(TouristPlaceLogic.isTourist(card("n", "Naturaleza", 0.0)))
        assertFalse(TouristPlaceLogic.isTourist(card("c", "Cafeterías", 0.0)))
        assertFalse(TouristPlaceLogic.isTourist(card("x", null, 0.0)))
    }

    @Test fun heroPhotos_placeFirst_thenTravelers_noRepeats() {
        val c = place.copy(coverUrl = "a", coverUrls = listOf("b", "a", ""))
        assertEquals(listOf("b", "a", "c", "d"), TouristPlaceLogic.heroPhotos(c, listOf(visit("j", listOf("c", "a", "d")))))
    }

    @Test fun facts_onlyWhatExists_inDesignOrder() {
        val v = VisitInfo(entryFee = "S/ 3 adultos", difficulty = "facil", bestTime = "Mañana")
        assertEquals(listOf("Entrada" to "S/ 3 adultos", "Dificultad" to "Fácil", "Mejor momento" to "Mañana"), TouristPlaceLogic.facts(v))
        assertEquals("Caminata" to "10 min", TouristPlaceLogic.facts(VisitInfo(walkMinutes = 10)).single())
        assertFalse(VisitInfo().hasFacts)
        assertEquals("Moderada", TouristPlaceLogic.difficultyLabel("moderada"))
        assertEquals("Difícil", TouristPlaceLogic.difficultyLabel("dificil"))
        assertEquals("Extrema", TouristPlaceLogic.difficultyLabel("extrema"))
    }

    @Test fun hoursLine_alwaysOpen_openToday_closed() {
        assertEquals(true to "Abierto todo el día", TouristPlaceLogic.hoursLine(VisitInfo(alwaysOpen = true)))
        assertNull(TouristPlaceLogic.hoursLine(null))
        assertNull(TouristPlaceLogic.hoursLine(VisitInfo(hours = listOf(DayHours(0, true, 480, 1020)))))   // no son 7 días
        val week = (0..6).map { DayHours(it, true, 8 * 60, 17 * 60) }
        assertEquals(true to "Abierto hoy · 8:00 a. m. – 5:00 p. m.",
                     TouristPlaceLogic.hoursLine(VisitInfo(hours = week), isOpenNow = { true }, today = 2))
        assertEquals(false to "Cerrado ahora · abre mañana 8:00 a. m.",
                     TouristPlaceLogic.hoursLine(VisitInfo(hours = week), isOpenNow = { false }, today = 2,
                                                 nowText = { "Cerrado ahora · abre mañana 8:00 a. m." }))
    }

    @Test fun howToGet_needsStepsOrSignal() {
        assertFalse(TouristPlaceLogic.showsHowToGet(null))
        assertFalse(TouristPlaceLogic.showsHowToGet(VisitInfo()))
        assertTrue(TouristPlaceLogic.showsHowToGet(VisitInfo(hasSignal = false)))
        assertTrue(TouristPlaceLogic.showsHowToGet(VisitInfo(steps = listOf(VisitStep("Desde la plaza")))))
    }

    @Test fun nearby_businessesWithin1km_closestFirst_max6() {
        // 0.001° de latitud ≈ 111 m.
        val far = card("lejos", "Cafeterías", 0.0095)          // ≈ 1.06 km: fuera
        val tourist = card("mirador", "Miradores", 0.001)      // turístico: fuera
        val me = card("plaza", "Cafeterías", 0.0)              // el mismo lugar (otro caso de letra): fuera
        val near = (1..7).map { card("n$it", "Restaurantes", 0.001 * (8 - it)) }
        val out = TouristPlaceLogic.nearby(place, near + listOf(far, tourist, me, card("sin", "Tiendas", 0.0).copy(lat = null)))
        assertEquals(listOf("n7", "n6", "n5", "n4", "n3", "n2"), out.map { it.id })
        assertEquals("Restaurantes · 111 m", TouristPlaceLogic.nearbySubtitle(place, near.last()))
    }

    @Test fun distance_metersAndKm() {
        assertEquals("97 m", TouristPlaceLogic.distanceText(96.6))
        assertEquals("1.2 km", TouristPlaceLogic.distanceText(1_240.0))
        assertEquals(111.0, TouristPlaceLogic.meters(0.0, 0.0, 0.001, 0.0), 1.0)
    }

    @Test fun texts_likeIos() {
        assertEquals("LUGAR TURÍSTICO · PLAZA Y CENTRO", TouristPlaceLogic.eyebrow(place))
        assertEquals("463 m · Villa Rica, Oxapampa, Pasco", TouristPlaceLogic.locationText("463 m"))
        assertEquals("Villa Rica, Oxapampa, Pasco", TouristPlaceLogic.locationText(null))
        assertEquals("Plaza de Villa Rica en Villa Rica: https://maps.google.com/?q=-10.7368955,-75.2714488",
                     TouristPlaceLogic.shareText(place))
        assertEquals("Plaza de Villa Rica en Villa Rica", TouristPlaceLogic.shareText(place.copy(lat = null)))
        assertEquals("Información revisada por Buddy · diciembre 2026", TouristPlaceLogic.reviewedText("2026-12-01"))
        assertEquals("Información revisada por Buddy · ayer", TouristPlaceLogic.reviewedText("ayer"))
    }

    @Test fun address_onlyRealStreets() {
        assertEquals("Avenida Capitan Soto, Villa Rica, Oxapampa, Pasco", TouristPlaceLogic.addressFrom("Avenida Capitan Soto"))
        assertNull(TouristPlaceLogic.addressFrom("Pozuzo"))
        assertNull(TouristPlaceLogic.addressFrom("VILLA RICA"))
        assertNull(TouristPlaceLogic.addressFrom(" "))
        assertNull(TouristPlaceLogic.addressFrom(null))
    }

    @Test fun community_tilesSeeAllAndOrder() {
        val visits = listOf(visit("a", listOf("1"), "2026-11-01"), visit("b", emptyList(), "2026-12-01"),
                            visit("c", listOf("2"), "2026-11-20"), visit("d", listOf("3"), null))
        assertEquals(3, TouristPlaceLogic.withPhoto(visits).size)
        assertEquals(2, TouristPlaceLogic.tilesShown(canUpload = true)); assertEquals(3, TouristPlaceLogic.tilesShown(canUpload = false))
        assertTrue(TouristPlaceLogic.showsSeeAll(visits, canUpload = true))
        assertFalse(TouristPlaceLogic.showsSeeAll(visits, canUpload = false))
        assertEquals(listOf("c", "a", "d"), TouristPlaceLogic.communityOrder(visits).map { it.journeyId })
        // La portada es la primera página cuando el servidor las manda.
        assertEquals("p", visit("e", listOf("x"), pages = listOf("p", "x")).coverPhoto)
        assertEquals("x", visit("f", listOf("x")).coverPhoto)
    }

    @Test fun visitInfo_decodesServerJson() {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val r = json.decodeFromString(VisitInfoResponse.serializer(), """
            {"info":{"entry_fee":"S/ 3","walk_minutes":10,"difficulty":"facil","best_time":null,
             "steps":[{"title":"Desde la plaza","detail":null}],"bring":["Repelente"],"safety_note":"Chaleco",
             "has_signal":true,"reviewed_at":"2026-12-01","hours":null,"always_open":true,"extra":1}}""")
        val v = r.info!!
        assertEquals("S/ 3", v.entryFee); assertEquals(10, v.walkMinutes); assertEquals(true, v.alwaysOpen)
        assertEquals(VisitStep("Desde la plaza"), v.steps.single()); assertEquals(true, v.hasSignal)
        assertNull(json.decodeFromString(VisitInfoResponse.serializer(), """{"info":null}""").info)
    }
}
