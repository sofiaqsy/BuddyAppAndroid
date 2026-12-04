package com.buddy.app.features.business

import com.buddy.app.features.home.data.ApiNearbySpot

/**
 * Mi negocio → Ubicación (iOS BusinessLocationMapScreen, BusinessNoPlaceScreen y BusinessLocationPicker,
 * 2 Dic 2026): los textos y las reglas, sin Compose, para probarlos igual que en iOS.
 */
object LocationPickerLogic {
    const val VillaRicaLat = -10.7351
    const val VillaRicaLng = -75.2676
    const val MaxReference = 140

    // Avisos (los mismos textos que iOS).
    const val AlreadyListed = "Esta ubicación ya está en tu lista."
    const val CreateFailed = "No pudimos crear el lugar. Revisa tu conexión e intenta de nuevo."
    const val ClaimFailed = "No pudimos confirmar este lugar como tuyo. Si ya pertenece a otro negocio, escríbenos."
    const val NoPlaceFailed = "No pudimos guardar. Intenta de nuevo."
    const val NoLocation = "Activa tu ubicación o busca en el mapa."
    const val PlaceSaveFailed = "No se pudo guardar. Revisa tu conexión e inténtalo otra vez."
    const val NoPlaceSaveFailed = "No pudimos guardar. Revisa tu conexión e inténtalo otra vez."
    const val ReferenceTooLong = "La referencia es muy larga (máximo 140 letras)."

    /** Lo elegido en el paso 1: un punto (nuevo si [spotId] es null) o «No tengo local físico». */
    sealed interface Pick {
        data class Place(val name: String, val lat: Double, val lng: Double, val spotId: String?) : Pick
        data object NoPlace : Pick
    }

    /** Cómo te encuentran sin local (iOS BusinessNoPlaceScreen.options). */
    data class ReachMode(val id: String, val label: String)
    val reachModes = listOf(ReachMode("delivery", "Delivery"), ReachMode("ferias", "Ferias"), ReachMode("domicilio", "A domicilio"))

    /** «Villa Rica» si aún no hay ciudades; «A, B y C» si hay varias. */
    fun citiesText(names: List<String>): String {
        val c = names.filter { it.isNotBlank() }.ifEmpty { listOf("Villa Rica") }
        return if (c.size == 1) c[0] else c.dropLast(1).joinToString(", ") + " y " + c.last()
    }

    /** La fila de una ubicación sin local: «Sin local físico · Breña, Villa Rica». */
    fun noPlaceSubtitle(cities: List<CoverageDestination>?): String {
        val c = cities.orEmpty().mapNotNull { it.name }.filter { it.isNotBlank() }
        return if (c.isEmpty()) "Sin local físico" else "Sin local físico · " + c.joinToString(", ")
    }

    /** Con dos o más ubicaciones, el título es el nombre de esta; con una, «Ubicación». */
    fun mapTitle(locationCount: Int, locationName: String?): String =
        if (locationCount > 1) locationName ?: "Ubicación" else "Ubicación"

    /** La referencia: null si está bien; el aviso si pasa de 140 letras. */
    fun referenceError(reference: String): String? = if (reference.trim().length > MaxReference) ReferenceTooLong else null

    /** Formas de encontrarte al abrir: las guardadas o, si no hay, Delivery (iOS). */
    fun initialModes(saved: List<String>?): Set<String> = saved?.takeIf { it.isNotEmpty() }?.toSet() ?: setOf("delivery")

    /** «Guardar» solo si algo cambió; sin ubicación todavía, basta con una forma elegida (iOS changed). */
    fun noPlaceChanged(hasExisting: Boolean, modes: Set<String>, saved: Set<String>?): Boolean =
        if (!hasExisting) modes.isNotEmpty() else modes.isNotEmpty() && modes != saved

    /** Ciudades del buscador: solo destinos (no lugares), sin repetir, hasta 5 que aún no estén elegidas. */
    fun cityResults(hits: List<DestinationHit>): List<CoverageDestination> =
        hits.filter { it.source != "place" }.distinctBy { it.id }.map { CoverageDestination(it.id, it.name) }

    fun visibleCityResults(results: List<CoverageDestination>, selected: List<CoverageDestination>): List<CoverageDestination> =
        results.filter { r -> selected.none { it.id == r.id } }.take(5)

    /** Paso 2: lo elegido. Un punto nuevo muestra su calle (o «Punto en el mapa»), uno de Buddy su nombre. */
    fun pickLabel(pick: Pick?, address: String?): String? = when (pick) {
        is Pick.Place -> if (pick.spotId == null) address ?: "Punto en el mapa" else pick.name
        Pick.NoPlace -> "No tengo local físico"
        null -> null
    }

    /** «Guardar ubicación» se activa con algo elegido y, sin local, al menos una ciudad. */
    fun ready(pick: Pick?, cities: List<CoverageDestination>, saving: Boolean): Boolean =
        pick != null && !saving && (pick !is Pick.NoPlace || cities.isNotEmpty())

    /** La línea verde sobre «Guardar ubicación». */
    fun confirmLine(businessName: String?, pick: Pick, cities: List<CoverageDestination>): String {
        val nombre = businessName?.takeIf { it.isNotBlank() } ?: "tu negocio"
        return if (pick is Pick.NoPlace)
            "Al guardar, $nombre aparecerá en listas y búsquedas de ${cities.mapNotNull { it.name }.joinToString(", ")}"
        else "Al guardar, $nombre estará en el mapa"
    }

    /** «¿Tu negocio ya está en Buddy?»: el texto según uno o varios negocios cerca. */
    fun beforeNewText(close: List<ApiNearbySpot>): String =
        if (close.size == 1)
            "Encontramos este negocio ${close[0].distanciaLabel} del punto que elegiste. Así evitamos que aparezca dos veces."
        else "Encontramos estos negocios cerca del punto que elegiste. Así evitamos que aparezcan dos veces."

    /** Paso 1 «Estoy en mi negocio ahora»: «Usar mi ubicación: calle, ciudad». */
    fun hereSubtitle(address: String?): String = address?.let { "Usar mi ubicación: $it" } ?: "Usar mi ubicación"
}
