package com.buddy.app.features.profile

import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiJourneySpotRef
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.ApiUserRef
import com.buddy.app.features.profile.data.ApiUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Yo · Tu perfil, «Ver N» y Guardados: los mismos casos que iOS YoView / MySharesView. */
class YoLogicTest {
    private fun card(id: String, category: String? = null, city: String? = null, meters: Int? = null) =
        ApiPlaceCard(id = id, name = "Lugar $id", category = category, destinationName = city, distanceMeters = meters)

    @Test fun topCategories_byCountThenAlphabetical_three() {
        val shares = listOf(card("1", "Cafeterías"), card("2", "Miradores"), card("3", "Cafeterías"),
                            card("4", "Artesanía"), card("5", "Naturaleza"), card("6", ""), card("7", null))
        // Cafeterías 2; empate de 1 en orden alfabético; vacías y nulas no cuentan.
        assertEquals(listOf("Cafeterías", "Artesanía", "Miradores"), YoLogic.topCategories(shares))
        assertEquals(4, YoLogic.categoriesByCount(shares).size)
    }

    @Test fun followers_singularAndPlural() {
        assertEquals("0 seguidores", YoLogic.followersText(null))
        assertEquals("1 seguidor", YoLogic.followersText(1))
        assertEquals("12 seguidores", YoLogic.followersText(12))
    }

    @Test fun tabLabels() {
        assertEquals("Mis fotos · 7", YoLogic.photosLabel(7))
        assertEquals("Mis fotos", YoLogic.photosLabel(7, hasMore = true))
        assertEquals("Guardados", YoLogic.guardadosLabel(loaded = false, total = 3))
        assertEquals("Guardados · 3", YoLogic.guardadosLabel(loaded = true, total = 3))
    }

    @Test fun seeAllPhotos_onlyAfterFive() {
        assertNull(YoLogic.seeAllPhotos(5))
        assertEquals("Ver las 6 fotos", YoLogic.seeAllPhotos(6))
        assertEquals("Ver todas las fotos", YoLogic.seeAllPhotos(30, hasMore = true))
    }

    @Test fun cityGroups_keepOrderFilterAndFallback() {
        val items = listOf(card("1", "Cafeterías", "Villa Rica"), card("2", "Miradores", "Oxapampa"),
                           card("3", "Cafeterías", "Villa Rica"), card("4", "Cafeterías", null), card("5", "Cafeterías", ""))
        val all = YoLogic.cityGroups(items, null)
        assertEquals(listOf("Villa Rica", "Oxapampa", "Otros lugares"), all.map { it.first })
        assertEquals(listOf("1", "3"), all[0].second.map { it.id })
        assertEquals(listOf("4", "5"), all[2].second.map { it.id })
        val cafes = YoLogic.cityGroups(items, "Cafeterías")
        assertEquals(listOf("Villa Rica", "Otros lugares"), cafes.map { it.first })
    }

    @Test fun myPostFor_latestNotCancelled_bySpotIdOrSpot() {
        val js = listOf(
            ApiJourney(id = "a", status = "completed", spotId = "s1", createdAt = "2026-11-20T10:00:00Z"),
            ApiJourney(id = "b", status = "completed", spot = ApiJourneySpotRef(id = "s1"), createdAt = "2026-11-28T10:00:00Z"),
            ApiJourney(id = "c", spotId = "s1", status = "cancelled", createdAt = "2026-12-01T10:00:00Z"),
            ApiJourney(id = "d", status = "completed", spotId = "s2", createdAt = "2026-12-02T10:00:00Z"),
        )
        assertEquals("b", YoLogic.myPostFor(js, "s1")?.id)
        assertNull(YoLogic.myPostFor(js, "s3"))
    }

    @Test fun distanceAndSubtitle() {
        assertEquals("850 m", YoLogic.distance(850))
        assertEquals("1.9 km", YoLogic.distance(1900))
        assertNull(YoLogic.distance(null))
        assertEquals("Cafeterías · 1.2 km", YoLogic.placeSubtitle(card("1", "Cafeterías", meters = 1234)))
        assertEquals("Cafeterías", YoLogic.placeSubtitle(card("1", "Cafeterías")))
    }

    @Test fun withAuthor_fillsOnlyWhenMissing() {
        val me = ApiUser(id = "me", fullName = "Keyla Prueba", avatarUrl = "https://x/a.jpg")
        val bare = ApiJourney(id = "t1", status = "completed")
        assertEquals("Keyla Prueba", withAuthor(bare, me).users?.fullName)
        assertEquals("me", withAuthor(bare, me).users?.id)
        val other = ApiJourney(id = "t2", status = "completed", users = ApiUserRef(id = "x", fullName = "Otra"))
        assertSame(other, withAuthor(other, me))
        assertSame(bare, withAuthor(bare, null))
    }
}
