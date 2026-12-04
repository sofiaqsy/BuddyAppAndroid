package com.buddy.app.features.home.inicio

import com.buddy.app.core.data.model.ApiPlaceCard
import java.text.Normalizer
import java.util.Locale

/**
 * Lógica pura del Inicio en filas, copiada 1:1 de iOS (InicioView.swift:
 * HomeRowsView, PlaceSearch.swift, CategoryIcon). Sin Compose ni red: se prueba
 * con los mismos casos que BuddyAppTests (PlaceSearchTests).
 */
object InicioRowsLogic {
    const val NEARBY_ROUTE = "Cerca de ti"
    /** Lugares de otra ciudad no son "para descubrir" aquí. */
    const val LOCAL_RADIUS_METERS = 30_000

    /** Centro de Villa Rica (destination.lat/lng en la base). */
    const val VILLA_RICA_LAT = -10.7351432
    const val VILLA_RICA_LNG = -75.2676019

    /** Dentro de Villa Rica (30 km del centro). */
    fun isInVillaRica(lat: Double?, lng: Double?): Boolean {
        if (lat == null || lng == null) return false
        val out = FloatArray(1)
        android.location.Location.distanceBetween(lat, lng, VILLA_RICA_LAT, VILLA_RICA_LNG, out)
        return out[0] <= LOCAL_RADIUS_METERS
    }

    /**
     * Sin ubicación o lejos (Keyla, 29 Nov 2026): Inicio se mide desde el centro de Villa Rica.
     * Lejos y con su ciudad elegida en «Tu destino» (iOS, 2 Dic 2026): desde el usuario.
     */
    fun origin(lat: Double?, lng: Double?, useMyCity: Boolean = false): Pair<Double, Double> = when {
        lat == null || lng == null -> VILLA_RICA_LAT to VILLA_RICA_LNG
        isInVillaRica(lat, lng) || useMyCity -> lat to lng
        else -> VILLA_RICA_LAT to VILLA_RICA_LNG
    }

    /** Una opción de «Tu destino». */
    data class DestinationOption(val id: String, val title: String, val selected: Boolean)

    /**
     * «Tu destino» (iOS destinationOptions, 2 Dic 2026): lejos de Villa Rica, Villa Rica primero
     * y elegida por defecto, y la ciudad del usuario. En Villa Rica o sin ubicación, ninguna.
     */
    fun destinationOptions(hasLocation: Boolean, inVillaRica: Boolean, city: String?, useMyCity: Boolean): List<DestinationOption> {
        if (!hasLocation || inVillaRica) return emptyList()
        return listOf(
            DestinationOption(VILLA_RICA_OPTION, "Villa Rica", !useMyCity),
            DestinationOption(MY_CITY_OPTION, "${city ?: "Tu ubicación"} (tu ubicación)", useMyCity),
        )
    }
    const val VILLA_RICA_OPTION = "villarica"
    const val MY_CITY_OPTION = "mine"

    /** En su ciudad todo se mide desde el usuario (iOS originCards). */
    fun measuredFrom(lat: Double, lng: Double, cards: List<ApiPlaceCard>): List<ApiPlaceCard> = cards.map { c ->
        val la = c.lat; val lo = c.lng
        if (la == null || lo == null) c
        else c.copy(distanceMeters = com.buddy.app.core.location.DistanceResolver.meters(lat, lng, la, lo).toInt())
    }

    /** Sin tildes ni mayúsculas (iOS: folding diacritic + case insensitive). */
    fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

    fun words(query: String): List<String> = fold(query.trim()).split(" ").filter { it.isNotEmpty() }

    /** Primero por nombre o categoría (todas las palabras); luego los que solo
     *  coinciden por un producto. Sin duplicados. */
    fun <T> searchResults(items: List<T>, query: String, text: (T) -> String, hasProductHit: (T) -> Boolean): List<T> {
        val w = words(query)
        if (w.isEmpty()) return emptyList()
        val byName = items.filter { item -> val t = fold(text(item)); w.all { t.contains(it) } }
        val byProduct = items.filter { hasProductHit(it) && it !in byName }
        return byName + byProduct
    }

    fun cardText(c: ApiPlaceCard) = "${c.name} ${c.category ?: ""}"

    /** Lugares de la zona; si ninguno está cerca (otra ciudad, sin GPS), todos. */
    fun local(cards: List<ApiPlaceCard>, onlyHere: Boolean = false): List<ApiPlaceCard> {
        // Los que entregan aquí cuentan como de la zona (iOS, «A domicilio»).
        val near = cards.filter { it.delivers == true || (it.distanceMeters ?: 0) <= LOCAL_RADIUS_METERS }
        // En su propia ciudad se muestra solo lo de allí, aunque sea poco (iOS, 2 Dic 2026).
        if (onlyHere) return near
        return near.ifEmpty { cards }
    }

    /** "Cerca de ti" = a pocos minutos. */
    const val NEARBY_RADIUS_METERS = 3_000

    fun nearby(local: List<ApiPlaceCard>): List<ApiPlaceCard> =
        // Solo lo que de verdad está cerca: hasta 3 km (Keyla, 24 Nov 2026).
        // Cerca es distancia: los que solo entregan aquí no van (iOS).
        local.filter { (it.distanceMeters ?: Int.MAX_VALUE) <= NEARBY_RADIUS_METERS && it.delivers != true }.sortedBy { it.distanceMeters ?: Int.MAX_VALUE }.take(10)

    /**
     * «Lugares turísticos» con los negocios que activaron «Lugar turístico» al final, sin
     * repetir (iOS touristPlaces, Keyla 3 Dic 2026). [kinds]: id en minúsculas → tipo.
     */
    fun withTouristBusinesses(base: List<ApiPlaceCard>, local: List<ApiPlaceCard>, kinds: Map<String, String>): List<ApiPlaceCard> {
        val seen = base.map { it.id.lowercase() }.toMutableSet()
        return base + local.filter { kinds.containsKey(it.id.lowercase()) && seen.add(it.id.lowercase()) }
    }

    fun categoryName(c: ApiPlaceCard): String {
        val cat = c.category?.trim().orEmpty()
        return cat.ifEmpty { "Otros lugares" }
    }

    /** Orden neutral, estable con el mismo token (sin popularidad). */
    fun rotated(items: List<ApiPlaceCard>, token: Int): List<ApiPlaceCard> =
        items.sortedBy { mix(it.id.hashCode(), token) }

    /** "430 m", "1.2 km" (iOS distanceText sin el "A "). */
    fun distanceText(m: Int?): String? {
        m ?: return null
        if (m < 1000) return "$m m"
        return String.format(Locale.US, "%.1f km", m / 1000.0)
    }

    /** Clave del ícono de categoría (iOS CategoryIcon; el orden importa). */
    /** Clave del ícono de categoría: la regla vive en el sistema de diseño (CategoryIcons). */
    fun iconKey(category: String): String = com.buddy.app.core.designsystem.CategoryIcons.key(category)

    fun productLine(name: String, price: Double?): String =
        "Tiene: " + name + (price?.let { String.format(Locale.US, " · S/ %.2f", it) } ?: "")

    /**
     * Intercala por tienda (Keyla, 23 Nov 2026): una de cada tienda por vuelta,
     * para que dos productos de la misma tienda no salgan seguidos. Si solo queda
     * una tienda con productos, la fila termina. Máximo [max].
     */
    /** Categorías cuyo catálogo son servicios, no cosas para llevar (Keyla, 28 Nov 2026). */
    fun isServiceCategory(category: String?): Boolean {
        val c = java.text.Normalizer.normalize(category ?: return false, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase()
        return listOf("transport", "vehicul", "guia", "actividad", "recreat", "jardin", "hosped", "hotel", "hostal", "aloja")
            .any { c.contains(it) }
    }

    fun <T> interleaveByStore(perStore: List<List<T>>, storeOf: (T) -> String, max: Int = 20): List<T> {
        val out = mutableListOf<T>()
        var round = 0
        while (out.size < max) {
            val batch = perStore.mapNotNull { it.getOrNull(round) }
            if (batch.isEmpty()) break
            if (batch.size == 1 && out.lastOrNull()?.let(storeOf) == storeOf(batch[0])) break
            out += batch
            round++
        }
        return out.take(max)
    }

    /** Orden neutral de cualquier lista por su id y el token de Inicio. */
    fun <T> shuffled(items: List<T>, token: Int, id: (T) -> String): List<T> =
        items.sortedBy { mix(id(it).hashCode(), token) }

    /** Mezcla id y token (Int.hashCode es la identidad: sin esto el orden
     *  nunca cambiaba al tocar Inicio otra vez). */
    private fun mix(h: Int, token: Int): Int {
        var x = h xor (token * -0x61c88647)
        x = (x xor (x ushr 16)) * -0x7a143595
        x = (x xor (x ushr 13)) * -0x3d4d51cb
        return x xor (x ushr 16)
    }

    // ── Inicio rediseñado (iOS InicioRedesign, Keyla 1-2 Dic 2026) ─────────────

    /** «MASHIN» → «Mashin»: solo nombres todo en mayúsculas con más de 3 letras (iOS readableBusinessName). */
    fun readableBusinessName(name: String): String {
        val letters = name.filter { it.isLetter() }
        if (letters.length <= 3 || letters != letters.uppercase()) return name
        val es = Locale("es", "PE")
        // Como Swift capitalized: cada palabra con mayúscula inicial y el resto en minúscula.
        return Regex("\\p{L}+").replace(name.lowercase(es)) { m ->
            m.value.replaceFirstChar { it.titlecase(es) }
        }
    }

    /** Orden del diseño para los accesos por categoría. */
    val SHORTCUT_ORDER = listOf(
        com.buddy.app.core.designsystem.BuddyIconName.Miradores, com.buddy.app.core.designsystem.BuddyIconName.Cataratas,
        com.buddy.app.core.designsystem.BuddyIconName.Fincas, com.buddy.app.core.designsystem.BuddyIconName.Tostadurias,
        com.buddy.app.core.designsystem.BuddyIconName.Cafeterias, com.buddy.app.core.designsystem.BuddyIconName.Hospedaje,
        com.buddy.app.core.designsystem.BuddyIconName.Naturaleza, com.buddy.app.core.designsystem.BuddyIconName.Restaurantes,
        com.buddy.app.core.designsystem.BuddyIconName.Productos, com.buddy.app.core.designsystem.BuddyIconName.Artesania,
        com.buddy.app.core.designsystem.BuddyIconName.Transporte, com.buddy.app.core.designsystem.BuddyIconName.Eventos,
    )

    /** Un acceso por categoría: el nombre real de la categoría y su ícono. */
    data class Shortcut(val name: String, val icon: com.buddy.app.core.designsystem.BuddyIconName)

    /** Accesos por categoría (iOS shortcutItems): solo categorías con lugares, en el orden del diseño. */
    fun shortcutItems(tourist: List<ApiPlaceCard>, local: List<ApiPlaceCard>): List<Shortcut> {
        val byIcon = LinkedHashMap<com.buddy.app.core.designsystem.BuddyIconName, String>()
        for (c in tourist + local) {
            val cat = c.category?.takeIf { it.isNotEmpty() } ?: continue
            val ic = com.buddy.app.core.designsystem.CategoryIcons.buddyIcon(cat) ?: continue
            if (ic !in byIcon) byIcon[ic] = cat
        }
        return SHORTCUT_ORDER.mapNotNull { ic -> byIcon[ic]?.let { Shortcut(it, ic) } }
    }

    /** Tipos de servicio presentes, en orden de aparición (chips de «Servicios locales»). */
    fun serviceTypes(categories: List<String?>): List<String> =
        categories.mapNotNull { it?.takeIf { c -> c.isNotEmpty() } }.distinct()

    /** Todos los lugares de la zona sin repetir, turísticos primero (iOS allPlaces). */
    fun allPlaces(tourist: List<ApiPlaceCard>, local: List<ApiPlaceCard>): List<ApiPlaceCard> {
        val seen = HashSet<String>()
        return (tourist + local).filter { seen.add(it.id.lowercase()) }
    }

    /** Texto de la píldora de ubicación del encabezado (iOS locationLabel). */
    fun locationLabel(hasLocation: Boolean, inVillaRica: Boolean, city: String?): String = when {
        !hasLocation -> "Activa tu ubicación"
        inVillaRica -> "Estás en Villa Rica"
        city != null -> "Estás en $city"
        else -> "Tu ubicación"
    }
}
