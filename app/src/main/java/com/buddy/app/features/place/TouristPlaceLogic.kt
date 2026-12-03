package com.buddy.app.features.place

import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.business.HoursSummary
import com.buddy.app.features.home.inicio.InicioRowsViewModel
import com.buddy.app.features.trips.map.ApiGalleryVisit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Lógica pura de la ficha del lugar turístico (iOS TouristPlaceView), con pruebas unitarias. */
object TouristPlaceLogic {
    /** Miradores, naturaleza y plaza abren la ficha turística; los negocios, su ficha (iOS PlaceDestination). */
    fun isTourist(card: ApiPlaceCard): Boolean = card.category in InicioRowsViewModel.TOURIST_CATEGORIES

    /** Fotos grandes: las del lugar y después las de viajeros, sin repetir. */
    fun heroPhotos(card: ApiPlaceCard, visits: List<ApiGalleryVisit>): List<String> =
        (card.coverUrls.orEmpty() + listOfNotNull(card.coverUrl) + visits.flatMap { it.photos })
            .filter { it.isNotEmpty() }.distinct()

    fun difficultyLabel(d: String): String = when (d) {
        "facil" -> "Fácil"
        "moderada" -> "Moderada"
        "dificil" -> "Difícil"
        else -> d.replaceFirstChar { it.titlecase(Locale("es", "PE")) }
    }

    /** Datos clave en el orden del diseño; solo los que existen. */
    fun facts(v: VisitInfo): List<Pair<String, String>> = listOfNotNull(
        v.entryFee?.let { "Entrada" to it },
        v.walkMinutes?.let { "Caminata" to "$it min" },
        v.difficulty?.let { "Dificultad" to difficultyLabel(it) },
        v.bestTime?.let { "Mejor momento" to it },
    )

    /** «Abierto todo el día», «Abierto hoy · 8:00 a. m. – 5:00 p. m.» o «Cerrado ahora · abre …». */
    fun hoursLine(v: VisitInfo?, isOpenNow: (List<DayHours>) -> Boolean = HoursSummary::isOpenNow,
                  today: Int = HoursSummary.today(), nowText: (List<DayHours>) -> String = HoursSummary::nowText): Pair<Boolean, String>? {
        if (v == null) return null
        if (v.alwaysOpen == true) return true to "Abierto todo el día"
        val h = v.hours?.takeIf { it.size == 7 } ?: return null
        val open = isOpenNow(h)
        val d = h.firstOrNull { it.day == today } ?: return open to nowText(h)
        return open to if (open) "Abierto hoy · ${HoursSummary.time(d.from)} – ${HoursSummary.time(d.to)}" else nowText(h)
    }

    /** «Cómo llegar · PASO A PASO» se muestra con pasos o con el dato de señal. */
    fun showsHowToGet(v: VisitInfo?): Boolean = v != null && (v.steps.isNotEmpty() || v.hasSignal != null)

    /** Distancia en metros entre dos puntos (haversine). */
    fun meters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_008.8
        val dLat = Math.toRadians(lat2 - lat1); val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    /** Distancia desde ESTE lugar (no desde quien mira): «de paso». */
    fun metersFrom(place: ApiPlaceCard, other: ApiPlaceCard): Double? {
        val a = place.lat ?: return null; val b = place.lng ?: return null
        val c = other.lat ?: return null; val d = other.lng ?: return null
        return meters(a, b, c, d)
    }

    fun distanceText(m: Double): String =
        if (m < 1000) "${m.roundToInt()} m" else String.format(Locale.US, "%.1f km", m / 1000)

    /** «Cerca de aquí»: negocios a 1 km o menos del lugar, del más cercano, máx. 6 (Keyla, 1 Dic 2026). */
    fun nearby(place: ApiPlaceCard, cards: List<ApiPlaceCard>): List<ApiPlaceCard> {
        val me = place.id.lowercase()
        return cards.asSequence()
            .filter { it.id.lowercase() != me && !isTourist(it) }
            .mapNotNull { c -> metersFrom(place, c)?.takeIf { it <= 1000 }?.let { c to it } }
            .sortedBy { it.second }
            .map { it.first }.distinctBy { it.id.lowercase() }
            .take(6).toList()
    }

    /** «Restaurantes · 120 m» bajo cada tarjeta de «Cerca de aquí». */
    fun nearbySubtitle(place: ApiPlaceCard, n: ApiPlaceCard): String =
        listOfNotNull(n.category?.takeIf { it.isNotEmpty() }, metersFrom(place, n)?.let(::distanceText)).joinToString(" · ")

    /** «Villa Rica, Oxapampa, Pasco», con la distancia delante cuando se sabe. */
    fun locationText(distance: String?): String =
        listOfNotNull(distance, "Villa Rica, Oxapampa, Pasco").joinToString(" · ")

    fun eyebrow(card: ApiPlaceCard): String = "LUGAR TURÍSTICO · ${(card.category ?: "").uppercase(Locale("es", "PE"))}"

    /** «Moali en Villa Rica: https://maps.google.com/?q=lat,lng» (iOS shareText). */
    fun shareText(card: ApiPlaceCard): String {
        val link = card.lat?.let { la -> card.lng?.let { lo -> "https://maps.google.com/?q=$la,$lo" } }
        return "${card.name} en Villa Rica" + (link?.let { ": $it" } ?: "")
    }

    /** «diciembre 2026» (iOS BuddyFormat.monthYear); si no se entiende, el texto tal cual. */
    fun reviewedText(iso: String): String {
        val date = runCatching { LocalDate.parse(iso.take(10)) }.getOrNull() ?: return "Información revisada por Buddy · $iso"
        return "Información revisada por Buddy · " + date.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "PE")))
    }

    /** Publicaciones de viajeros con foto. */
    fun withPhoto(visits: List<ApiGalleryVisit>): List<ApiGalleryVisit> = visits.filter { it.coverPhoto != null }

    /** Cuántas caben en la fila de la ficha: «Ver N» solo si hay más (iOS tilesShown). */
    fun tilesShown(canUpload: Boolean): Int = if (canUpload) 2 else 3

    /** «Ver N» en la fila: las publicaciones no caben todas. */
    fun showsSeeAll(visits: List<ApiGalleryVisit>, canUpload: Boolean): Boolean =
        withPhoto(visits).size > tilesShown(canUpload)

    /** «Lo que comparten los viajeros»: con foto, las más recientes primero. */
    fun communityOrder(visits: List<ApiGalleryVisit>): List<ApiGalleryVisit> =
        withPhoto(visits).sortedByDescending { it.createdAt ?: "" }

    /** Solo la calle: el geocodificador a veces da un distrito como si fuera la calle (iOS). */
    private val districts = setOf("pozuzo", "oxapampa", "villa rica", "chontabamba", "huancabamba",
                                  "palcazu", "puerto bermudez", "puerto bermúdez", "constitucion", "constitución")

    fun addressFrom(street: String?): String? =
        street?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() !in districts }?.let { "$it, Villa Rica, Oxapampa, Pasco" }
}
