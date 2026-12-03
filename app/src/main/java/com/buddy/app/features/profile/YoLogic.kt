package com.buddy.app.features.profile

import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard

/** Yo · Tu perfil, Guardados y «Ver N» (tableros del 1-2 Dic 2026, iOS YoView). Sin Compose. */
object YoLogic {
    /** Las categorías que más se repiten en mis recomendaciones (empate: orden alfabético). */
    fun categoriesByCount(shares: List<ApiPlaceCard>): List<String> =
        shares.mapNotNull { it.category?.takeIf { c -> c.isNotEmpty() } }
            .groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }

    /** «Lo que más recomiendas»: las 3 primeras. */
    fun topCategories(shares: List<ApiPlaceCard>): List<String> = categoriesByCount(shares).take(3)

    fun followersText(n: Int?): String { val c = n ?: 0; return "$c ${if (c == 1) "seguidor" else "seguidores"}" }

    fun photosLabel(count: Int, hasMore: Boolean = false): String = if (hasMore) "Mis fotos" else "Mis fotos · $count"

    fun guardadosLabel(loaded: Boolean, total: Int): String = if (loaded) "Guardados · $total" else "Guardados"

    /** «Ver las N fotos» debajo de las 5 primeras. */
    fun seeAllPhotos(count: Int, hasMore: Boolean = false): String? = when {
        count <= 5 -> null
        hasMore -> "Ver todas las fotos"
        else -> "Ver las $count fotos"
    }

    /** «Ver N» de mis recomendaciones: por ciudad, en el orden en que llegan (la más reciente primero). */
    fun cityGroups(items: List<ApiPlaceCard>, category: String?): List<Pair<String, List<ApiPlaceCard>>> {
        val groups = LinkedHashMap<String, MutableList<ApiPlaceCard>>()
        items.filter { category == null || it.category == category }.forEach { p ->
            val city = p.destinationName?.takeIf { it.isNotEmpty() } ?: "Otros lugares"
            groups.getOrPut(city) { mutableListOf() } += p
        }
        return groups.map { it.key to it.value }
    }

    /** Mi publicación más reciente de ese lugar, si ya está entre las mías. */
    fun myPostFor(journeys: List<ApiJourney>, placeId: String): ApiJourney? =
        journeys.filter { (it.spotId == placeId || it.spot?.id == placeId) && it.status != "cancelled" }
            .maxByOrNull { it.createdAt.orEmpty() }

    /** Distancia corta de una fila: «850 m» o «1.9 km». */
    fun distance(meters: Int?): String? = meters?.let { if (it < 1000) "$it m" else String.format(java.util.Locale.US, "%.1f km", it / 1000.0) }

    /** «Categoría · 1.9 km» debajo del nombre de un lugar guardado. */
    fun placeSubtitle(card: ApiPlaceCard): String = listOfNotNull(card.category, distance(card.distanceMeters)).joinToString(" · ")
}
