package com.buddy.app.features.trips

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceResult
import com.buddy.app.features.authentication.data.TravelerRepository
import com.buddy.app.features.home.data.HomeApi
import com.buddy.app.features.trips.data.TripRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Espejo del estado de TripsView (iOS): trips visibles (active/planning,
 * activos primero), selección, cancelación optimista de viaje/lugar.
 */
/** Lugar nuevo nombrado en el mapa, aún sin crear en el servidor. */
data class NuevoLugar(val nombre: String, val categoriaId: String?, val lat: Double, val lng: Double)

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val api: HomeApi,
    private val tripRepo: TripRepository,
    private val travelerRepo: TravelerRepository,
    private val matchingRepo: com.buddy.app.features.matching.data.MatchingRepository,
    private val sse: com.buddy.app.core.network.SseClient,
    private val locationProvider: com.buddy.app.core.location.LocationProvider,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context,
) : ViewModel() {

    // Última lista de trips en el teléfono (Keyla, 28 Nov 2026, como el disco de
    // JourneysStore en iOS): sin señal, "Editar trip" sigue llevando al trip en
    // curso y sus fotos guardadas, en vez de ofrecer crear otro.
    private val cachePrefs by lazy { appContext.getSharedPreferences("trips_cache", android.content.Context.MODE_PRIVATE) }
    private val cacheJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; explicitNulls = false }
    private fun saveCache(list: List<ApiJourney>) = runCatching {
        cachePrefs.edit().putString("journeys", cacheJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(ApiJourney.serializer()), list)).apply()
    }
    private fun readCache(): List<ApiJourney> = runCatching {
        cachePrefs.getString("journeys", null)?.let {
            cacheJson.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ApiJourney.serializer()), it)
        }
    }.getOrNull() ?: emptyList()

    data class TripsState(
        val isLoading: Boolean = true,
        val journeys: List<ApiJourney> = emptyList(),
        val selectedTripId: String? = null,
        val showRegisterSheet: Boolean = false,
        val searchResults: List<ApiPlaceResult> = emptyList(),
        val isCreating: Boolean = false,
        val activeBuddyName: String? = null,
        val activeBuddyAvatarUrl: String? = null,
        /** El match del buddy asignado: "¿Una duda en X?" abre ESE chat. */
        val activeMatchId: String? = null,
        // Fase 2 "Buddy Community Places" — estado separado del de "Registrar
        // trip" a propósito: son dos sheets distintos, no deben compartir
        // resultados de búsqueda ni flags de carga entre sí.
        val showShareLugarSheet: Boolean = false,
        val shareLugarSearchResults: List<com.buddy.app.features.home.data.ApiNearbySpot> = emptyList(),
        /** Spots curados a la redonda: SON las opciones de la primera pantalla,
         *  así que se piden al abrir la hoja y no al tocar un botón. */
        val nearbySpots: List<com.buddy.app.features.home.data.ApiNearbySpot> = emptyList(),
        val isPrefetchingNearby: Boolean = false,
        /** Dónde está el buddy al abrir la hoja: el mapa de "Buscar en el
         *  mapa" nace centrado ahí. */
        val shareLugarLat: Double? = null,
        val shareLugarLng: Double? = null,
        /** Lugar elegido en la hoja. One-shot para navegar: NO se creó nada. */
        val lugarElegido: com.buddy.app.features.home.data.ApiNearbySpot? = null,
        /** Lugar nuevo nombrado en el mapa: se crea recién al publicar con fotos (iOS, 26 Nov 2026). */
        val nuevoLugar: NuevoLugar? = null,
        /** "Recomienda un lugar" en una sola pantalla (iOS, 28 Nov 2026): mientras
         *  está abierto, lo elegido en la hoja vuelve al formulario. */
        val recomendarFormOpen: Boolean = false,
        val formSpot: com.buddy.app.features.home.data.ApiNearbySpot? = null,
        val formNuevo: NuevoLugar? = null,
        val spotCategories: List<com.buddy.app.features.home.data.ApiSpotCategoryRef> = emptyList(),
        val isSharingLugar: Boolean = false,
        val shareLugarError: String? = null,
        /** One-shot: la pantalla lo consume (abre el editor Memoir) y lo limpia. */
        val sharedLugarJourney: ApiJourney? = null,
    ) {
        /** Mismo filtro/orden que visibleTrips (iOS): active primero, luego llegada desc. */
        // tripId == null excluye a propósito los journeys de "Compartir un
        // lugar" (Fase 2): sin este filtro, uno de esos journeys se colaba
        // como si fuera TU viaje en curso — su tarjeta, su cancelar, etc.,
        // cuando en realidad no es un trip. Se publican solos al salir del
        // editor (ver TripsScreen.onOpenBook / MemoirPublishViewModel) y de
        // ahí en más solo viven en la galería del lugar.
        val visibleTrips: List<ApiJourney>
            get() = journeys
                .filter { it.tripId != null && it.status in listOf("active", "planning") }
                .sortedWith(compareBy({ if (it.status == "active") 0 else 1 }, { it.arrivalAt ?: "" }))

        val selectedTrip: ApiJourney?
            get() = visibleTrips.firstOrNull { it.id == selectedTripId } ?: visibleTrips.firstOrNull()
    }

    private val _state = MutableStateFlow(TripsState())
    val state: StateFlow<TripsState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        load()
        observeRealtime()
    }

    /**
     * Tiempo real de Tu trip — el stream SSE global emite match/offer/message:
     * si el buddy (o el propio usuario desde el chat) cierra la ayuda, la fila
     * "¿Una duda en X?" se actualiza sin salir del tab. Debounce anti-ráfagas.
     */
    private var realtimeJob: Job? = null
    private fun observeRealtime() {
        viewModelScope.launch {
            // Solo eventos de match: aquí lo único que depende del stream es la
            // fila "¿Una duda en X?". Antes recargaba journeys + matches con
            // CADA mensaje de chat, que es el evento más frecuente de todos.
            sse.events("stream").filter { it.event == null || it.event == "match" }.collect {
                realtimeJob?.cancel()
                realtimeJob = viewModelScope.launch {
                    delay(800)
                    load()
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            try {
                travelerRepo.ensureSession()
                val journeys = tripRepo.myJourneys("trips:load")
                saveCache(journeys)
                // Match activo para la fila del buddy (como activeMatch en iOS)
                val hasActive = journeys.any { it.tripId != null && it.status == "active" }
                val activeMatch = if (hasActive) {
                    runCatching { matchingRepo.matches("trips:load") }.getOrDefault(emptyList())
                        .firstOrNull { it.status in listOf("pending", "accepted", "active") }
                } else null
                _state.update { s ->
                    s.copy(
                        isLoading = false,
                        journeys = journeys,
                        activeBuddyName = activeMatch?.buddy?.fullName?.split(" ")?.firstOrNull()?.replaceFirstChar { it.uppercase() },
                        activeBuddyAvatarUrl = activeMatch?.buddy?.avatarUrl,
                        activeMatchId = activeMatch?.id,
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "load failed", e)
                val cached = if (_state.value.journeys.isEmpty()) readCache() else emptyList()
                _state.update { if (cached.isNotEmpty()) it.copy(isLoading = false, journeys = cached) else it.copy(isLoading = false) }
            }
        }
    }

    fun selectTrip(id: String) = _state.update { it.copy(selectedTripId = id) }

    /** Cancela el VIAJE completo — optimista, igual que cancelActiveTrip (iOS). */
    fun cancelSelectedTrip() {
        val trip = _state.value.selectedTrip ?: return
        val tripId = trip.tripId
        _state.update { s ->
            s.copy(
                journeys = if (tripId != null) s.journeys.filter { it.tripId != tripId }
                           else s.journeys.filter { it.id != trip.id },
                selectedTripId = null,
            )
        }
        viewModelScope.launch {
            runCatching {
                if (tripId != null) api.cancelTrip(tripId) else api.cancelJourney(trip.id)
            }.onFailure { Log.e(TAG, "cancelTrip failed", it) }
        }
    }

    /** Elimina UN lugar del viaje — optimista, igual que deleteJourney (iOS). */
    fun deleteJourney(journey: ApiJourney) {
        _state.update { s ->
            s.copy(
                journeys = s.journeys.filter { it.id != journey.id },
                selectedTripId = if (s.selectedTripId == journey.id) null else s.selectedTripId,
            )
        }
        viewModelScope.launch {
            runCatching { api.cancelJourney(journey.id) }
                .onFailure { Log.e(TAG, "deleteJourney failed", it) }
        }
    }

    fun openRegister() = _state.update { it.copy(showRegisterSheet = true, searchResults = emptyList()) }
    fun closeRegister() = _state.update { it.copy(showRegisterSheet = false) }

    /** Debounce 300ms — mismo comportamiento que el triggerSearch de iOS. */
    fun search(query: String) {
        searchJob?.cancel()
        if (query.length < 2) {
            _state.update { it.copy(searchResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            runCatching { api.searchPlaces(query) }
                .onSuccess { res -> _state.update { it.copy(searchResults = res.items) } }
                .onFailure { Log.e(TAG, "search failed", it) }
        }
    }

    fun registerTrip(place: ApiPlaceResult) {
        if (_state.value.isCreating) return
        viewModelScope.launch {
            _state.update { it.copy(isCreating = true) }
            runCatching {
                when (place.source) {
                    "destination" -> tripRepo.createTrip(destinationId = place.id)
                    "place" -> tripRepo.createTrip(placeId = place.id, lat = place.lat, lng = place.lng)
                    else -> tripRepo.createTrip(lat = place.lat, lng = place.lng)
                }
            }.onSuccess {
                _state.update { it.copy(showRegisterSheet = false, isCreating = false) }
                load()
            }.onFailure {
                Log.e(TAG, "registerTrip failed", it)
                _state.update { it.copy(isCreating = false) }
            }
        }
    }

    // ── Fase 2 "Buddy Community Places": Compartir un lugar ──────────────

    private var shareLugarSearchJob: Job? = null

    fun openShareLugar() {
        _state.update {
            it.copy(showShareLugarSheet = true, shareLugarSearchResults = emptyList(), shareLugarError = null)
        }
        prefetchNearby()
    }

    /**
     * Consulta el catálogo al ABRIR la hoja, no al tocar un botón: los locales
     * cercanos son las opciones de la primera pantalla, así que tienen que
     * estar antes de pintarla. En paralelo trae las categorías, que hacen falta
     * en el único camino que sigue: nombrar un lugar que no existe.
     */
    private fun prefetchNearby() {
        viewModelScope.launch {
            _state.update { it.copy(isPrefetchingNearby = true) }
            val inicio = android.os.SystemClock.elapsedRealtime()
            val loc = locationProvider.currentLocation()
            Log.d(TAG, "prefetchNearby: ubicación ${if (loc != null) "(${loc.lat},${loc.lng})" else "NULL"} en ${android.os.SystemClock.elapsedRealtime() - inicio}ms")
            if (loc == null) {
                _state.update { it.copy(isPrefetchingNearby = false) }
                return@launch
            }
            val spots = runCatching { api.nearbySpots(loc.lat, loc.lng).spots }.getOrDefault(emptyList())
            val cats = runCatching { api.spotCategories().categories }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    nearbySpots = spots, spotCategories = cats, isPrefetchingNearby = false,
                    shareLugarLat = loc.lat, shareLugarLng = loc.lng,
                )
            }
        }
    }

    /** Propone el lugar (el spot SÍ se crea: el admin lo revisa exista o no una
     *  recomendación) y sigue al editor con él. */
    fun proposeSpot(nombre: String, categoriaId: String?, lat: Double? = null, lng: Double? = null) {
        if (_state.value.isSharingLugar) return
        viewModelScope.launch {
            _state.update { it.copy(isSharingLugar = true, shareLugarError = null) }
            // Con un punto elegido en el mapa manda ESE; sin él, donde está el
            // buddy (el "Registrar nuevo lugar" de siempre).
            val loc = if (lat != null && lng != null) {
                com.buddy.app.core.location.UserLocation(lat, lng)
            } else locationProvider.currentLocation()
            Log.d(TAG, "proposeSpot \"${nombre.trim()}\" origen=${if (lat != null) "mapa" else "gps"} coords=(${loc?.lat},${loc?.lng})")
            if (loc == null) {
                _state.update {
                    it.copy(isSharingLugar = false,
                            shareLugarError = "No pudimos obtener tu ubicación. Activa el GPS o busca el lugar manualmente.")
                }
                return@launch
            }
            // Nada se crea todavía: el lugar y la recomendación nacen al publicar
            // con fotos. Antes quedaba un lugar vacío si no se subía ninguna (Keyla, 26 Nov 2026).
            val nuevo = NuevoLugar(nombre.trim(), categoriaId, loc.lat, loc.lng)
            _state.update {
                if (it.recomendarFormOpen) it.copy(isSharingLugar = false, showShareLugarSheet = false, formNuevo = nuevo, formSpot = null)
                else it.copy(isSharingLugar = false, showShareLugarSheet = false, nuevoLugar = nuevo)
            }
        }
    }

    fun openRecomendarForm() {
        _state.update { it.copy(recomendarFormOpen = true, formSpot = null, formNuevo = null) }
        prefetchNearby()
    }
    /** Tocar un cercano en el formulario lo elige; tocarlo otra vez lo quita. */
    fun toggleFormSpot(spot: com.buddy.app.features.home.data.ApiNearbySpot) = _state.update {
        if (it.formSpot?.id == spot.id) it.copy(formSpot = null) else it.copy(formSpot = spot, formNuevo = null)
    }
    fun closeRecomendarForm() = _state.update { it.copy(recomendarFormOpen = false, formSpot = null, formNuevo = null) }

    /** "Recomendar" del formulario: crea el lugar (si es nuevo) y la recomendación
     *  con su comentario, sube las fotos y la publica. */
    fun publicarRecomendacion(jpegs: List<ByteArray>, comentario: String, done: (Boolean) -> Unit) {
        val s = _state.value
        viewModelScope.launch {
            val ok = runCatching {
                val (spotId, lat, lng) = when {
                    s.formSpot != null -> Triple(s.formSpot.id, s.formSpot.lat, s.formSpot.lng)
                    s.formNuevo != null -> {
                        val n = s.formNuevo
                        val spot = api.proposeSpot(com.buddy.app.features.home.data.ProposeSpotBody(
                            name = n.nombre, lat = n.lat, lng = n.lng, categoryId = n.categoriaId))
                        Triple(spot.id, n.lat, n.lng)
                    }
                    else -> error("sin lugar")
                }
                val journey = api.createJourney(com.buddy.app.features.home.data.CreateJourneyBody(
                    spotId = spotId, lat = lat, lng = lng, attachToTrip = false,
                    description = comentario.trim().ifEmpty { null }))
                val parts = jpegs.flatMapIndexed { i, jpg ->
                    listOf(
                        okhttp3.MultipartBody.Part.createFormData("page_$i", "page_$i.jpg",
                            okhttp3.RequestBody.create(okhttp3.MediaType.Companion.run { "image/jpeg".toMediaType() }, jpg)),
                        okhttp3.MultipartBody.Part.createFormData("client_page_id_$i", java.util.UUID.randomUUID().toString()),
                    )
                }
                api.uploadJourneyPages(journey.id, parts)
                api.publishJourney(journey.id, com.buddy.app.features.home.data.PublishBody(status = "completed", isPublic = true))
            }.onFailure { Log.e(TAG, "publicarRecomendacion failed", it) }.isSuccess
            if (ok) closeRecomendarForm()
            done(ok)
        }
    }

    fun cancelNuevoLugar() = _state.update { it.copy(nuevoLugar = null) }

    /** Publicar: propone el lugar, crea la recomendación, sube las fotos y la publica. */
    fun publicarNuevoLugar(lugar: NuevoLugar, jpegs: List<ByteArray>, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                val spot = api.proposeSpot(com.buddy.app.features.home.data.ProposeSpotBody(
                    name = lugar.nombre, lat = lugar.lat, lng = lugar.lng, categoryId = lugar.categoriaId))
                val journey = tripRepo.shareLugar(spotId = spot.id, lat = lugar.lat, lng = lugar.lng)
                val parts = jpegs.flatMapIndexed { i, jpg ->
                    listOf(
                        okhttp3.MultipartBody.Part.createFormData("page_$i", "page_$i.jpg",
                            okhttp3.RequestBody.create(okhttp3.MediaType.Companion.run { "image/jpeg".toMediaType() }, jpg)),
                        okhttp3.MultipartBody.Part.createFormData("client_page_id_$i", java.util.UUID.randomUUID().toString()),
                    )
                }
                api.uploadJourneyPages(journey.id, parts)
                api.publishJourney(journey.id, com.buddy.app.features.home.data.PublishBody(status = "completed", isPublic = true))
            }.onFailure { Log.e(TAG, "publicarNuevoLugar failed", it) }.isSuccess
            if (ok) _state.update { it.copy(nuevoLugar = null) }
            done(ok)
        }
    }

    /**
     * ELEGIR UN LUGAR NO ESCRIBE NADA.
     *
     * Antes esto creaba el journey en el acto, y quien se arrepentía dejaba uno
     * vivo para siempre. Como en iOS, elegir solo lleva a la FICHA del lugar:
     * ahí vive "Añadir foto", y publicar esa foto es lo que crea la
     * recomendación. Elegir un lugar que ya es tuyo es pedir sumarle algo, no
     * empezarlo de nuevo — y como la ficha es la misma, ese caso no necesita
     * rama aparte.
     */
    fun pickSpot(spot: com.buddy.app.features.home.data.ApiNearbySpot) {
        Log.d(TAG, "lugar elegido ${spot.id.take(8)} — sin crear nada todavía")
        if (_state.value.recomendarFormOpen) {
            _state.update { it.copy(showShareLugarSheet = false, formSpot = spot, formNuevo = null) }
            return
        }
        _state.update { it.copy(showShareLugarSheet = false, lugarElegido = spot) }
    }

    fun consumeLugarElegido() = _state.update { it.copy(lugarElegido = null) }
    fun closeShareLugar() = _state.update { it.copy(showShareLugarSheet = false) }

    fun shareLugarSearch(query: String) {
        shareLugarSearchJob?.cancel()
        if (query.trim().length < 2) {
            _state.update { it.copy(shareLugarSearchResults = emptyList()) }
            return
        }
        shareLugarSearchJob = viewModelScope.launch {
            delay(300)
            // El catálogo curado y no OpenStreetMap: aquí se elige un lugar que
            // el buddy PUEDE documentar. Con las coordenadas el backend pone
            // primero los de donde está parado.
            val loc = runCatching { locationProvider.currentLocation() }.getOrNull()
            runCatching { api.searchCuratedSpots(query.trim(), loc?.lat, loc?.lng).spots }
                .onSuccess { spots -> _state.update { it.copy(shareLugarSearchResults = spots) } }
                .onFailure { Log.e(TAG, "shareLugarSearch failed", it) }
        }
    }

    /** Requiere permiso de ubicación ya concedido — TripsScreen lo pide antes de llamar esto. */
    fun shareCurrentLocation() {
        if (_state.value.isSharingLugar) return
        viewModelScope.launch {
            val loc = locationProvider.currentLocation()
            if (loc == null) {
                _state.update { it.copy(shareLugarError = "No pudimos obtener tu ubicación. Activa el GPS o busca el lugar manualmente.") }
                return@launch
            }
            shareLugar { tripRepo.shareLugar(lat = loc.lat, lng = loc.lng) }
        }
    }


    private fun shareLugar(create: suspend () -> ApiJourney) {
        if (_state.value.isSharingLugar) return
        viewModelScope.launch {
            _state.update { it.copy(isSharingLugar = true, shareLugarError = null) }
            runCatching { create() }
                .onSuccess { journey ->
                    _state.update {
                        it.copy(isSharingLugar = false, showShareLugarSheet = false, sharedLugarJourney = journey)
                    }
                }
                .onFailure { e ->
                    Log.e(TAG, "shareLugar failed", e)
                    _state.update { it.copy(isSharingLugar = false, shareLugarError = "No pudimos compartir este lugar. Inténtalo de nuevo.") }
                }
        }
    }

    /** Consumido por TripsScreen tras abrir el editor Memoir con el journey creado. */
    fun consumeSharedLugarJourney() = _state.update { it.copy(sharedLugarJourney = null) }

    companion object { private const val TAG = "TripsVM" }
}
