package com.buddy.app.features.trips.register

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddy.app.core.data.model.ApiDestination
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceContext
import com.buddy.app.core.data.model.ApiPlaceResult
import com.buddy.app.features.home.data.CreateJourneyBody
import com.buddy.app.features.home.data.HomeApi
import com.buddy.app.features.home.data.ResolveRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** Opciones rápidas de llegada — espejo del enum de RegisterTripView. */
enum class QuickOption { Here, Today, Tomorrow }

/**
 * Estado y lógica de RegisterTripView (iOS) portados 1:1:
 * búsqueda debounced, populares, contexto de comunidad del lugar elegido,
 * llegada (rápida o fecha), toggles de planificación y creación del journey.
 */
@HiltViewModel
class RegisterTripViewModel @Inject constructor(
    private val api: HomeApi,
    private val locationProvider: com.buddy.app.core.location.LocationProvider,
    private val matchingApi: com.buddy.app.features.matching.data.MatchingApi,
    private val profileApi: com.buddy.app.features.profile.data.ProfileApi,
) : ViewModel() {

    data class State(
        val searchText: String = "",
        val isSearching: Boolean = false,
        val searchResults: List<ApiPlaceResult> = emptyList(),
        val popularDests: List<ApiDestination> = emptyList(),
        val popularLoadFailed: Boolean = false,
        val selectedDest: ApiDestination? = null,
        val selectedPlace: ApiPlaceResult? = null,
        val placeContext: ApiPlaceContext? = null,
        val isLoadingContext: Boolean = false,
        val quickOption: QuickOption? = QuickOption.Here,
        val selectedDate: LocalDate = LocalDate.now(),
        val showDatePicker: Boolean = false,
        val knowsHowToGet: Boolean = false,
        val hasLodging: Boolean = false,
        val isCreating: Boolean = false,
        val showCreateError: Boolean = false,
        /** Solo al publicar: sitios del destino, el más cercano primero. */
        val spots: List<com.buddy.app.features.matching.data.ApiPlace> = emptyList(),
        /** Sitios destacados, varios, en el orden elegido (vacío = "Ninguno"). */
        val selectedSpotIds: List<String> = emptyList(),
        /** Sitios escritos a mano que no existen en Buddy: solo texto del trip. */
        val customSpotLabels: List<String> = emptyList(),
        val spotQuery: String = "",
        val description: String = "",
        /** Quién publica, para la vista previa (nombre y foto). */
        val me: com.buddy.app.features.profile.data.ApiUser? = null,
    ) {
        val spotCount: Int get() = selectedSpotIds.size + customSpotLabels.size
        val hasSelection: Boolean get() = selectedDest != null || selectedPlace != null
        val canCreate: Boolean get() = hasSelection
        /** Las preguntas de planificación solo aplican a trips futuros (como iOS). */
        val showPlanningQuestions: Boolean get() = quickOption != QuickOption.Here
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var contextJob: Job? = null

    init {
        loadPopular()
        prefillCurrentLocation()
    }

    /**
     * Prellena el campo con el lugar donde el usuario está (espejo de iOS): el
     * GPS se resuelve contra el backend y el destino queda seleccionado, así
     * "Ya estoy aquí" no obliga a buscar el sitio donde ya estás. Sin permiso,
     * sin fix o sin destino resuelto, el formulario se queda vacío como antes.
     *
     * Se selecciona como resultado de fuente "destination": createTrip ya sabe
     * mandar ese id como destination_id, no hace falta otra ruta.
     */
    private fun prefillCurrentLocation() {
        if (!locationProvider.hasPermission()) return
        viewModelScope.launch {
            val loc = runCatching { locationProvider.currentLocation() }.getOrNull() ?: return@launch
            val res = runCatching { api.resolveLocation(ResolveRequest(loc.lat, loc.lng)) }.getOrNull()
            val resolved = res?.body() ?: return@launch
            // Si el usuario ya escribió o eligió algo mientras tanto, no se pisa.
            val s = _state.value
            if (s.searchText.isNotEmpty() || s.hasSelection) return@launch
            selectPlace(
                ApiPlaceResult(
                    id = resolved.destinationId,
                    source = "destination",
                    title = resolved.destinationName,
                ),
            )
        }
    }

    fun loadPopular() {
        _state.update { it.copy(popularLoadFailed = false) }
        viewModelScope.launch {
            runCatching { api.destinations(limit = 5) }
                .onSuccess { d -> _state.update { it.copy(popularDests = d.items) } }
                .onFailure {
                    Log.e(TAG, "fetchDestinations failed", it)
                    _state.update { it.copy(popularLoadFailed = true) }
                }
        }
    }

    fun onSearchTextChange(text: String) {
        _state.update { s ->
            s.copy(
                searchText = text,
                // Editar el texto deselecciona (como iOS)
                selectedDest = s.selectedDest?.takeIf { it.name == text },
                selectedPlace = s.selectedPlace?.takeIf { it.title == text },
            )
        }
        searchJob?.cancel()
        val q = text.trim()
        if (q.length < 2) {
            _state.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        _state.update { it.copy(isSearching = true) }
        searchJob = viewModelScope.launch {
            delay(300)
            runCatching { api.searchPlaces(q) }
                .onSuccess { res -> _state.update { it.copy(searchResults = res.items, isSearching = false) } }
                .onFailure { _state.update { it.copy(isSearching = false) } }
        }
    }

    fun clearSearch() {
        searchJob?.cancel(); contextJob?.cancel()
        _state.update {
            it.copy(
                searchText = "", searchResults = emptyList(),
                selectedDest = null, selectedPlace = null,
                placeContext = null, isLoadingContext = false,
            )
        }
    }

    fun selectPlace(place: ApiPlaceResult) {
        _state.update { it.copy(selectedPlace = place, selectedDest = null, searchText = place.title) }
        fetchContext(place.id, place.source)
    }

    fun selectDest(dest: ApiDestination) {
        _state.update { it.copy(selectedDest = dest, selectedPlace = null, searchText = dest.name) }
        fetchContext(dest.id, "destination")
    }

    private fun fetchContext(id: String, source: String) {
        contextJob?.cancel()
        _state.update { it.copy(placeContext = null, isLoadingContext = true) }
        contextJob = viewModelScope.launch {
            runCatching { api.placeContext(id, source) }
                .onSuccess { ctx -> _state.update { it.copy(placeContext = ctx, isLoadingContext = false) } }
                .onFailure { _state.update { it.copy(isLoadingContext = false) } }
        }
    }

    fun selectQuick(option: QuickOption) = _state.update {
        it.copy(
            quickOption = option,
            selectedDate = if (option == QuickOption.Tomorrow) LocalDate.now().plusDays(1) else LocalDate.now(),
            showDatePicker = false,
        )
    }

    fun toggleDatePicker() = _state.update { it.copy(showDatePicker = !it.showDatePicker) }

    fun selectDate(date: LocalDate) = _state.update {
        it.copy(selectedDate = date, quickOption = null, showDatePicker = false)
    }

    fun setKnowsHowToGet(v: Boolean) = _state.update { it.copy(knowsHowToGet = v) }
    fun setHasLodging(v: Boolean) = _state.update { it.copy(hasLodging = v) }
    fun dismissError() = _state.update { it.copy(showCreateError = false) }

    private var spotsFor: String? = null

    /** Carga los sitios del destino elegido (solo al publicar), más cercanos primero. */
    fun loadSpots(destinationId: String?) {
        if (destinationId == null) { spotsFor = null; _state.update { it.copy(spots = emptyList(), selectedSpotIds = emptyList()) }; return }
        if (spotsFor == destinationId) return
        spotsFor = destinationId
        _state.update { it.copy(spots = emptyList(), selectedSpotIds = emptyList()) }
        viewModelScope.launch {
            val here = runCatching { locationProvider.currentLocation() }.getOrNull()
            runCatching { matchingApi.places(destinationId) }.onSuccess { list ->
                val sorted = if (here == null) list else list.sortedBy { p ->
                    val dLat = p.lat - here.lat; val dLng = (p.lng - here.lng) * Math.cos(Math.toRadians(here.lat))
                    dLat * dLat + dLng * dLng
                }
                if (spotsFor == destinationId) _state.update { it.copy(spots = sorted) }
            }
        }
    }

    fun loadMe() {
        if (_state.value.me != null) return
        viewModelScope.launch { runCatching { profileApi.me() }.onSuccess { u -> _state.update { it.copy(me = u) } } }
    }

    /** Lugar que verá la comunidad: el sitio elegido o el destino. */
    fun previewPlaceName(): String {
        val s = _state.value
        val dest = s.selectedDest?.name ?: s.selectedPlace?.title ?: s.searchText.trim().ifEmpty { "Mi viaje" }
        val names = s.selectedSpotIds.mapNotNull { id -> s.spots.firstOrNull { it.id == id }?.name } + s.customSpotLabels
        return TripPlaceLine.make(dest, names)
    }

    fun toggleSpot(id: String) = _state.update {
        val cur = it.selectedSpotIds
        it.copy(selectedSpotIds = if (id in cur) cur - id else if (it.spotCount < 10) cur + id else cur)
    }
    fun clearSpots() = _state.update { it.copy(selectedSpotIds = emptyList(), customSpotLabels = emptyList()) }

    fun setSpotQuery(v: String) = _state.update { it.copy(spotQuery = v.take(60)) }
    fun removeSpotLabel(l: String) = _state.update { it.copy(customSpotLabels = it.customSpotLabels - l) }

    /** Sin tildes ni mayúsculas, para buscar "cafe" y encontrar "Café". */
    private fun norm(s: String) = java.text.Normalizer.normalize(s.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase()

    fun spotMatches(): List<com.buddy.app.features.matching.data.ApiPlace> {
        val s = _state.value
        val q = norm(s.spotQuery)
        val free = s.spots.filter { it.id !in s.selectedSpotIds }
        return (if (q.isEmpty()) free else free.filter { norm(it.name).contains(q) }).take(5)
    }

    /** "Agregar «…»" solo si lo escrito no es ya un sitio de Buddy ni uno agregado. */
    fun canAddTyped(): Boolean {
        val s = _state.value
        val q = norm(s.spotQuery)
        return q.isNotEmpty() && s.spots.none { norm(it.name) == q } && s.customSpotLabels.none { norm(it) == q }
    }

    /** Lo escrito: si es un sitio de Buddy se elige ese; si no, queda como etiqueta. */
    fun addTypedSpot() {
        val s = _state.value
        val text = s.spotQuery.trim().replace(Regex("\\s+"), " ")
        if (text.isEmpty() || s.spotCount >= 10) return
        val hit = s.spots.firstOrNull { norm(it.name) == norm(text) }
        _state.update {
            when {
                hit != null && hit.id !in it.selectedSpotIds -> it.copy(selectedSpotIds = it.selectedSpotIds + hit.id, spotQuery = "")
                hit == null && it.customSpotLabels.none { l -> norm(l) == norm(text) } -> it.copy(customSpotLabels = it.customSpotLabels + text, spotQuery = "")
                else -> it.copy(spotQuery = "")
            }
        }
    }
    fun setDescription(v: String) = _state.update { it.copy(description = v.take(280)) }

    /** Espejo exacto de createTrip (iOS): resuelve qué mandar según el origen. */
    fun createTrip(publishMode: Boolean = false, onCreated: (ApiJourney) -> Unit) {
        val s = _state.value
        if (!s.canCreate || s.isCreating) return

        var destinationId: String? = s.selectedDest?.id
        var placeId: String? = null
        var osmId: String? = null
        var lat: Double? = null
        var lng: Double? = null

        val place = s.selectedPlace
        if (place != null) {
            when (place.source) {
                "place" -> placeId = place.id
                "destination" -> destinationId = destinationId ?: place.id
                else -> {
                    lat = place.lat; lng = place.lng
                    if (place.id.firstOrNull() in listOf('N', 'W', 'R')) osmId = place.id
                }
            }
        }
        if (destinationId == null && placeId == null && (lat == null || lng == null)) return

        val isHere = s.quickOption == QuickOption.Here
        _state.update { it.copy(isCreating = true) }
        viewModelScope.launch {
            runCatching {
                api.createJourney(
                    CreateJourneyBody(
                        destinationId = destinationId,
                        placeId = placeId,
                        osmId = osmId,
                        lat = lat,
                        lng = lng,
                        arrivalAt = if (isHere) null else s.selectedDate.atStartOfDay().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z",
                        knowsHowToGet = if (isHere) null else s.knowsHowToGet,
                        hasLodging = if (isHere) null else s.hasLodging,
                        spotIds = if (publishMode) s.selectedSpotIds.ifEmpty { null } else null,
                        spotLabels = if (publishMode) s.customSpotLabels.ifEmpty { null } else null,
                        description = if (publishMode) s.description.trim().ifEmpty { null } else null,
                    ),
                )
            }.onSuccess { journey ->
                _state.update { it.copy(isCreating = false) }
                onCreated(journey)
            }.onFailure {
                Log.e(TAG, "createTrip failed", it)
                _state.update { it.copy(isCreating = false, showCreateError = true) }
            }
        }
    }

    companion object { private const val TAG = "RegisterTripVM" }
}


/** Línea del lugar en el visor (iOS TripPlaceLine): "Villa Rica · Plaza, Aneczú". */
object TripPlaceLine {
    fun make(destination: String, spots: List<String>): String {
        val s = spots.filter { it.isNotEmpty() && it != destination }
        return if (s.isEmpty()) destination else "$destination · ${s.joinToString(", ")}"
    }
}
