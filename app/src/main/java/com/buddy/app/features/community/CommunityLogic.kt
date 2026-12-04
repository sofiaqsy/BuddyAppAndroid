package com.buddy.app.features.community

import com.buddy.app.core.data.model.ApiJourneySpotRef
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiUserRef
import com.buddy.app.core.designsystem.CategoryIcons
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Filtro de Comunidad: todo, un destino o las personas que sigo (iOS CommunityFilter). */
sealed interface CommunityFilter {
    data object All : CommunityFilter
    data class Destination(val name: String) : CommunityFilter
    data object Following : CommunityFilter
}

/**
 * Reglas de Comunidad, copiadas de StoriesRowsView (iOS, rediseño del 1 Dic 2026):
 * chips (Todo, destinos, Personas que sigo), «LO ÚLTIMO · Recientes», una fila
 * «FOTOS DE <ciudad>» por destino en orden de cercanía (el del servidor) y
 * «Más publicaciones» con los destinos de una sola publicación.
 */
object CommunityLogic {
    const val OTHER_PLACES = "Otros lugares"

    fun destName(j: ApiJourney): String = j.destination?.name ?: j.place?.name ?: OTHER_PLACES

    fun destId(items: List<ApiJourney>): String? = items.firstNotNullOfOrNull { it.destination?.id ?: it.destinationId }

    fun recent(stories: List<ApiJourney>): List<ApiJourney> =
        stories.sortedByDescending { it.createdAt ?: "" }.take(10)

    /** (destino, historias) en orden de primera aparición. */
    fun groups(stories: List<ApiJourney>): List<Pair<String, List<ApiJourney>>> {
        val map = LinkedHashMap<String, MutableList<ApiJourney>>()
        stories.forEach { map.getOrPut(destName(it)) { mutableListOf() }.add(it) }
        return map.map { it.key to it.value }
    }

    fun bigGroups(stories: List<ApiJourney>) = groups(stories).filter { it.second.size > 1 }
    fun singles(stories: List<ApiJourney>) = groups(stories).filter { it.second.size == 1 }.flatMap { it.second }

    /** Chips de destino: todos menos «Otros lugares». */
    fun destinationNames(stories: List<ApiJourney>): List<String> =
        groups(stories).map { it.first }.filter { it != OTHER_PLACES }

    fun travelers(stories: List<ApiJourney>): List<ApiUserRef> {
        val seen = mutableSetOf<String>()
        return stories.mapNotNull { it.users }.filter { u -> u.id != null && seen.add(u.id!!) }
    }

    /** Publicaciones según el filtro y la búsqueda (sin acentos ni mayúsculas). */
    fun visible(
        stories: List<ApiJourney>,
        filter: CommunityFilter,
        query: String,
        isFollowing: (String) -> Boolean,
    ): List<ApiJourney> {
        val list = when (filter) {
            CommunityFilter.All -> stories
            is CommunityFilter.Destination -> stories.filter { destName(it) == filter.name }
            CommunityFilter.Following -> stories.filter { j -> j.users?.id?.let(isFollowing) ?: false }
        }
        val q = CategoryIcons.fold(query).trim()
        if (q.isEmpty()) return list
        return list.filter { j ->
            (listOfNotNull(j.users?.fullName, j.destination?.name, j.place?.name, j.title, j.description) + (j.spotNames ?: emptyList()))
                .any { CategoryIcons.fold(it).contains(q) }
        }
    }

    fun cover(j: ApiJourney): String? = j.pageThumbs?.firstOrNull() ?: j.coverUrl ?: j.destination?.coverUrl

    /** Fotos de una fila o ciudad: cada publicación cuenta al menos una. */
    fun photoCount(items: List<ApiJourney>): Int = items.sumOf { maxOf(1, it.pageThumbs?.size ?: 1) }

    fun photosText(n: Int): String = if (n == 1) "1 foto" else "$n fotos"

    /** «12 fotos · 3 lugares en Buddy» bajo el título de la fila. */
    fun cityRowSubtitle(items: List<ApiJourney>): String {
        val spots = items.mapNotNull { it.spotId }.toSet().size
        val spotText = when (spots) { 0 -> ""; 1 -> " · 1 lugar en Buddy"; else -> " · $spots lugares en Buddy" }
        return photosText(photoCount(items)) + spotText
    }

    fun publicationsText(n: Int): String = if (n == 1) "1 publicación" else "$n publicaciones"

    /** Lugares que los viajeros etiquetaron en estos trips, sin repetir (página de la ciudad). */
    fun taggedPlaces(journeys: List<ApiJourney>): List<String> {
        val seen = mutableSetOf<String>()
        return journeys.flatMap { (it.spotNames ?: emptyList()) + listOfNotNull(it.spot?.name) }
            .filter { it.isNotEmpty() && seen.add(it.lowercase()) }
    }

    /** "ana pérez" -> "Ana Pérez" (iOS .capitalized). */
    fun capitalized(s: String?): String =
        (s ?: "Viajero").split(" ").filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.titlecase() } }

    fun firstName(s: String?): String = capitalized(s).split(" ").first()

    fun parseDate(iso: String?): ZonedDateTime? {
        if (iso.isNullOrBlank()) return null
        val zone = ZoneId.systemDefault()
        return runCatching { OffsetDateTime.parse(iso).atZoneSameInstant(zone) }
            .recoverCatching { Instant.parse(iso).atZone(zone) }
            .recoverCatching { LocalDate.parse(iso.take(10)).atStartOfDay(zone) }
            .getOrNull()
    }

    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-PE"))

    /** «Hoy», «Ayer», «Hace 3 días», «Hace 1 semana»… (iOS RelativeAgo). */
    fun relativeAgo(iso: String?, now: ZonedDateTime = ZonedDateTime.now()): String? {
        val date = parseDate(iso) ?: return null
        val days = ChronoUnit.DAYS.between(date, now.withZoneSameInstant(date.zone))
        return when {
            days < 1 -> "Hoy"
            days == 1L -> "Ayer"
            days < 7 -> "Hace $days días"
            days < 14 -> "Hace 1 semana"
            days < 31 -> "Hace ${days / 7} semanas"
            else -> dayMonthYear.format(date)
        }
    }

    /** ¿Hubo una subida o publicación nueva desde la última versión vista? La primera vez
     *  ([seen] null) solo se anota: quien acaba de abrir Comunidad ya carga todo. */
    fun contentChanged(seen: Int?, version: Int): Boolean = seen != null && version != seen

    /**
     * Texto de error al guardar o enviar (iOS, 4 Dic 2026): «Revisa tu conexión» solo cuando
     * de verdad falló la red (Retrofit lanza IOException, iOS URLError). Si el servidor
     * respondió con un error, culpar a la conexión confunde: «Intenta de nuevo».
     */
    fun failureText(prefix: String, error: Throwable): String =
        if (error is java.io.IOException) "$prefix Revisa tu conexión." else "$prefix Intenta de nuevo."
}

/**
 * Textos de una publicación sin repetir el destino (iOS PublicationText, Keyla
 * 2 Dic 2026; regla 13: el destino ya está en la cabecera, «Villa Rica · Hoy»).
 */
object PublicationText {
    /** Etiquetas de «Recomendar» (iOS RecomendarLugarView.tags). */
    val recommendationTags = listOf("Buena atención", "Limpio", "Buen precio", "Bien ubicado", "Para familias", "Tranquilo")

    fun same(a: String, b: String): Boolean = CategoryIcons.fold(a) == CategoryIcons.fold(b)

    /**
     * El lugar de una recomendación (nace sin trip). Usa `spot` si llegó; si no, el lugar ya
     * conocido cuando es el mismo (o el trip no dice cuál): iOS TripCommentsView.recommendation.
     */
    fun recommendedSpot(j: ApiJourney, known: ApiPlaceCard?): ApiJourneySpotRef? {
        if (j.tripId != null) return null
        j.spot?.takeIf { !it.name.isNullOrBlank() }?.let { return it }
        val c = known ?: return null
        if (j.spotId != null && !j.spotId.equals(c.id, ignoreCase = true)) return null
        return ApiJourneySpotRef(id = c.id, name = c.name, lat = c.lat, lng = c.lng, coverUrl = c.coverUrl)
    }

    /** La tarjeta que abre ese lugar: la conocida, o una armada con lo que trae el trip. */
    fun placeCard(j: ApiJourney, spot: ApiJourneySpotRef, known: ApiPlaceCard?, place: String): ApiPlaceCard =
        known ?: ApiPlaceCard(
            id = spot.id ?: j.spotId.orEmpty(), name = spot.name.orEmpty(),
            destinationId = j.destination?.id ?: j.destinationId,
            destinationName = place.ifBlank { null },
            lat = spot.lat, lng = spot.lng, coverUrl = spot.coverUrl,
        )

    /** Pie: título y descripción; el título se omite cuando es el mismo destino de la cabecera. */
    fun caption(title: String?, description: String?, place: String): String {
        val t = title?.trim() ?: ""
        val d = description?.trim() ?: ""
        return listOf(if (same(t, place)) "" else t, d).filter { it.isNotEmpty() }.joinToString(". ")
    }

    /** Etiqueta de lugar: solo un lugar más preciso que el destino de la cabecera; null si no lo hay. */
    fun placeChip(spot: String?, place: String): String? {
        val s = spot?.trim().orEmpty()
        return if (s.isEmpty() || same(s, place)) null else s
    }

    /**
     * Texto de una recomendación: primera línea = etiquetas elegidas
     * («Tranquilo · Bien ubicado»), el resto = comentario.
     */
    fun recommendation(description: String?): Pair<List<String>, String> {
        val d = description?.trim() ?: ""
        val lines = d.split("\n", limit = 2)
        val first = lines.firstOrNull() ?: ""
        val parts = first.split(" · ").map { it.trim() }
        if (first.isEmpty() || !parts.all { it in recommendationTags }) return emptyList<String>() to d
        val rest = if (lines.size > 1) lines[1].trim() else ""
        return parts to rest
    }
}

/** Comentarios con sus respuestas debajo (un nivel), como iOS TripCommentsView.ordered. */
fun orderedComments(items: List<TripComment>): List<TripComment> {
    val roots = items.filter { it.parentId == null }
    return roots.flatMap { r -> listOf(r) + items.filter { it.parentId == r.id } }
}
