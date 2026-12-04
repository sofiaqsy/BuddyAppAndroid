package com.buddy.app.features.community

import com.buddy.app.core.data.model.ApiDestinationRef
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiUserRef
import com.buddy.app.core.data.model.ApiJourneyPlaceRef
import com.buddy.app.core.data.model.ApiJourneySpotRef
import com.buddy.app.core.data.model.ApiPlaceCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** Reglas de StoriesRowsView (iOS) para la pestaña Comunidad. */
class CommunityLogicTest {
    private fun j(id: String, dest: String?, user: String? = null, at: String? = null, destId: String? = null) = ApiJourney(
        id = id, status = "completed", createdAt = at,
        destination = dest?.let { ApiDestinationRef(id = destId, name = it, city = it) },
        users = user?.let { ApiUserRef(id = it, fullName = "ana pérez $it") },
    )

    private val stories = listOf(
        j("1", "Villa Rica", "u1", "2026-11-01", "d1"), j("2", "Lima", "u2", "2026-11-05"),
        j("3", "Villa Rica", "u1", "2026-11-03", "d1"), j("4", "Cusco", "u3", "2026-10-01"), j("5", null, null, null),
    )

    @Test fun groups_keepServerOrder() =
        assertEquals(listOf("Villa Rica", "Lima", "Cusco", "Otros lugares"), CommunityLogic.groups(stories).map { it.first })

    @Test fun bigGroups_onlyWithMoreThanOne() = assertEquals(listOf("Villa Rica"), CommunityLogic.bigGroups(stories).map { it.first })

    @Test fun singles_areTheRest() = assertEquals(listOf("2", "4", "5"), CommunityLogic.singles(stories).map { it.id })

    @Test fun recent_newestFirst_max10() = assertEquals(listOf("2", "3", "1", "4", "5"), CommunityLogic.recent(stories).map { it.id })

    @Test fun travelers_uniqueById() = assertEquals(listOf("u1", "u2", "u3"), CommunityLogic.travelers(stories).map { it.id })

    @Test fun destId_firstAvailable() = assertEquals("d1", CommunityLogic.destId(CommunityLogic.bigGroups(stories).first().second))

    @Test fun names() {
        assertEquals("Ana Pérez", CommunityLogic.capitalized("ana PÉREZ"))
        assertEquals("Ana", CommunityLogic.firstName("ana pérez"))
        assertEquals("Viajero", CommunityLogic.capitalized(null))
    }

    // ── Rediseño del 1 Dic 2026 (iOS StoriesRowsView, CommunityRedesign, PublicationText) ──

    @Test fun destName_usesPlaceWhenNoDestination() {
        val gps = ApiJourney(id = "g", status = "completed", place = ApiJourneyPlaceRef(name = "Oxapampa"), title = "Mi viaje")
        assertEquals("Oxapampa", CommunityLogic.destName(gps))
        assertEquals("Otros lugares", CommunityLogic.destName(ApiJourney(id = "x", status = "completed", title = "Mi viaje")))
    }

    @Test fun destinationChips_skipOtherPlaces() =
        assertEquals(listOf("Villa Rica", "Lima", "Cusco"), CommunityLogic.destinationNames(stories))

    @Test fun filter_byDestinationAndFollowing() {
        assertEquals(listOf("1", "3"), CommunityLogic.visible(stories, CommunityFilter.Destination("Villa Rica"), "") { false }.map { it.id })
        assertEquals(listOf("2"), CommunityLogic.visible(stories, CommunityFilter.Following, "") { it == "u2" }.map { it.id })
        assertEquals(stories, CommunityLogic.visible(stories, CommunityFilter.All, "  ") { false })
    }

    @Test fun search_ignoresAccentsAndCase_andLooksInSpots() {
        val withSpot = stories + ApiJourney(id = "6", status = "completed", spotNames = listOf("Catarata El Encanto"))
        assertEquals(listOf("1", "2", "3", "4"), CommunityLogic.visible(withSpot, CommunityFilter.All, "PEREZ") { false }.map { it.id })
        assertEquals(listOf("6"), CommunityLogic.visible(withSpot, CommunityFilter.All, "encanto") { false }.map { it.id })
        assertEquals(listOf("2"), CommunityLogic.visible(withSpot, CommunityFilter.Destination("Lima"), "lim") { false }.map { it.id })
    }

    @Test fun cityRowSubtitle_countsPhotosAndSpots() {
        val a = ApiJourney(id = "a", status = "completed", pageThumbs = listOf("1", "2", "3"), spotId = "s1")
        val b = ApiJourney(id = "b", status = "completed", spotId = "s1")
        val c = ApiJourney(id = "c", status = "completed", pageThumbs = emptyList(), spotId = "s2")
        assertEquals("5 fotos · 2 lugares en Buddy", CommunityLogic.cityRowSubtitle(listOf(a, b, c)))
        assertEquals("1 foto · 1 lugar en Buddy", CommunityLogic.cityRowSubtitle(listOf(b)))
        assertEquals("1 foto", CommunityLogic.cityRowSubtitle(listOf(ApiJourney(id = "d", status = "completed"))))
        assertEquals("1 publicación", CommunityLogic.publicationsText(1))
        assertEquals("0 publicaciones", CommunityLogic.publicationsText(0))
    }

    @Test fun taggedPlaces_uniqueIgnoringCase() {
        val a = ApiJourney(id = "a", status = "completed", spotNames = listOf("Mirador", "Finca Rosal"))
        val b = ApiJourney(id = "b", status = "completed", spotNames = listOf("mirador"), spot = ApiJourneySpotRef(name = "Moali"))
        assertEquals(listOf("Mirador", "Finca Rosal", "Moali"), CommunityLogic.taggedPlaces(listOf(a, b)))
    }

    @Test fun relativeAgo_likeIos() {
        val zone = ZoneId.of("America/Lima")
        val now = ZonedDateTime.of(2026, 12, 3, 12, 0, 0, 0, zone)
        fun ago(daysBack: Long, hours: Long = 0) = CommunityLogic.relativeAgo(now.minusDays(daysBack).minusHours(hours).toOffsetDateTime().toString(), now)
        assertEquals("Hoy", ago(0, 5))
        assertEquals("Ayer", ago(1))
        assertEquals("Hace 3 días", ago(3))
        assertEquals("Hace 1 semana", ago(9))
        assertEquals("Hace 2 semanas", ago(15))
        assertNull(CommunityLogic.relativeAgo(null, now))
        // Formato del servidor (UTC con fracción de segundo).
        assertEquals("Ayer", CommunityLogic.relativeAgo("2026-12-02T11:00:00.123456+00:00", now))
    }

    @Test fun caption_skipsTitleEqualToDestination() {
        assertEquals("Un café increíble", PublicationText.caption("Villa Rica", "Un café increíble", "Villa Rica"))
        assertEquals("Mi viaje. Un café", PublicationText.caption(" Mi viaje ", "Un café", "Villa Rica"))
        assertEquals("", PublicationText.caption("VILLA RICA", null, "Villa Rica"))
        assertNull(PublicationText.placeChip("villa rica", "Villa Rica"))
        assertEquals("Moali", PublicationText.placeChip("Moali", "Villa Rica"))
    }

    @Test fun recommendation_splitsKnownTagsFromText() {
        assertEquals(listOf("Tranquilo", "Bien ubicado") to "Volvería", PublicationText.recommendation("Tranquilo · Bien ubicado\nVolvería"))
        assertEquals(listOf("Limpio") to "", PublicationText.recommendation("Limpio"))
        // Una primera línea que no son etiquetas es texto normal.
        assertEquals(emptyList<String>() to "Muy bonito · gracias", PublicationText.recommendation("Muy bonito · gracias"))
    }

    @Test fun comments_repliesUnderTheirParent() {
        fun c(id: String, parent: String? = null) = TripComment(id = id, parentId = parent)
        assertEquals(listOf("a", "a1", "a2", "b", "b1"),
            orderedComments(listOf(c("a"), c("b"), c("a1", "a"), c("b1", "b"), c("a2", "a"))).map { it.id })
    }

    // ── Lugar de una recomendación (iOS TripCommentsView.recommendation, spotCard de Yo) ──

    private val moali = ApiPlaceCard(id = "S1", name = "Moali", category = "Tostadurías", lat = -10.7, lng = -75.2)

    @Test fun recommendedSpot_usesSpotWhenTheServerSendsIt() {
        val rec = j("1", "Villa Rica").copy(spot = ApiJourneySpotRef(id = "S9", name = "Finca Rosal"))
        assertEquals("Finca Rosal", PublicationText.recommendedSpot(rec, moali)?.name)
    }

    @Test fun recommendedSpot_fallsBackToTheKnownPlaceOnlyWhenItIsTheSame() {
        val sinSpot = j("1", "Villa Rica")
        assertEquals("Moali", PublicationText.recommendedSpot(sinSpot, moali)?.name)
        assertEquals("Moali", PublicationText.recommendedSpot(sinSpot.copy(spotId = "s1"), moali)?.name)
        assertNull(PublicationText.recommendedSpot(sinSpot.copy(spotId = "OTRO"), moali))
        assertNull(PublicationText.recommendedSpot(sinSpot, null))
    }

    @Test fun recommendedSpot_aTripPhotoIsNeverARecommendation() {
        val foto = j("1", "Villa Rica").copy(tripId = "T1", spot = ApiJourneySpotRef(id = "S9", name = "Finca Rosal"))
        assertNull(PublicationText.recommendedSpot(foto, moali))
    }

    @Test fun placeCard_prefersTheKnownCardSoTheCategoryPicksThePage() {
        val rec = j("1", "Villa Rica", destId = "D1")
        val spot = ApiJourneySpotRef(id = "S1", name = "Moali", coverUrl = "c")
        assertEquals(moali, PublicationText.placeCard(rec, spot, moali, "Villa Rica"))
        val built = PublicationText.placeCard(rec, spot, null, "Villa Rica")
        assertEquals("S1", built.id); assertEquals("Moali", built.name); assertEquals("D1", built.destinationId)
        assertEquals("Villa Rica", built.destinationName); assertEquals("c", built.coverUrl)
    }

    // iOS a6f6907 (4 Dic 2026): «Recientes» se recarga tras subir o publicar.
    @Test fun contentChanged_firstVersionIsOnlyNoted() {
        assertEquals(false, CommunityLogic.contentChanged(null, 0))
        assertEquals(false, CommunityLogic.contentChanged(null, 3))
    }

    @Test fun contentChanged_reloadsOnlyWhenTheVersionMoved() {
        assertEquals(false, CommunityLogic.contentChanged(2, 2))
        assertEquals(true, CommunityLogic.contentChanged(2, 3))
    }

    // iOS a6f6907: «Revisa tu conexión» solo cuando falló la red.
    @Test fun failureText_networkErrorsAskToCheckTheConnection() {
        assertEquals("No se pudo enviar. Revisa tu conexión.",
            CommunityLogic.failureText("No se pudo enviar.", java.io.IOException("offline")))
        assertEquals("No pudimos guardar tu cambio. Revisa tu conexión.",
            CommunityLogic.failureText("No pudimos guardar tu cambio.", java.net.SocketTimeoutException()))
        assertEquals("No se pudo enviar. Revisa tu conexión.",
            CommunityLogic.failureText("No se pudo enviar.", java.net.UnknownHostException()))
    }

    @Test fun failureText_serverErrorsSayTryAgain() {
        val http500 = retrofit2.HttpException(
            retrofit2.Response.error<Any>(500, okhttp3.ResponseBody.Companion.create(null, "")))
        assertEquals("No se pudo enviar. Intenta de nuevo.", CommunityLogic.failureText("No se pudo enviar.", http500))
        assertEquals("No pudimos guardar tu cambio. Intenta de nuevo.",
            CommunityLogic.failureText("No pudimos guardar tu cambio.", kotlinx.serialization.SerializationException("bad json")))
        assertEquals("No se pudo enviar. Intenta de nuevo.", CommunityLogic.failureText("No se pudo enviar.", IllegalStateException()))
    }
}
