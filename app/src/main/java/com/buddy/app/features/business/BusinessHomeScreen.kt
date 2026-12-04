package com.buddy.app.features.business

import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Add
import okhttp3.MediaType.Companion.toMediaType
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.data.model.soles
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Negocio (iOS BusinessHomeView, Android fase 2, 24 Nov 2026). */
@HiltViewModel
class BusinessHomeViewModel @Inject constructor(
    private val api: BusinessApi,
    private val mapApi: com.buddy.app.features.trips.map.MapApi,
    private val homeApi: com.buddy.app.features.home.data.HomeApi,
    private val location: com.buddy.app.core.location.LocationProvider,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    data class State(
        val loading: Boolean = true,
        val products: List<FincasProduct> = emptyList(),
        val productsError: String? = null,
        val spots: List<FarmSpot> = emptyList(),
        val categories: FarmCategories? = null,
        /** Catálogo de categorías: el negocio guarda ids; se muestran nombres. */
        val catalog: List<CatalogCategory> = emptyList(),
        val profileError: String? = null,
        val profileLoading: Boolean = true,
        /** spotId -> portada (la primera foto del dueño). */
        val covers: Map<String, String> = emptyMap(),
        /** spotId -> destino, para abrir el lugar en su mapa. */
        val destinations: Map<String, String> = emptyMap(),
        /** spotId -> ciudad ("Villa Rica"), bajo el nombre en Ubicaciones. */
        val cities: Map<String, String> = emptyMap(),
        /** Perfil publicado en el servidor (26 Nov 2026). */
        val about: String = "",
        val contact: String = "",
        /** spotId -> horario de esa sede. */
        val hours: Map<String, List<DayHours>> = emptyMap(),
        val profileSaveError: String? = null,
        /** «Quitar negocio» en curso y su error (iOS, Keyla 4 Dic 2026). */
        val removingBusiness: Boolean = false,
        val removeBusinessError: String? = null,
        /** Lugares nuevos que esperan aprobación ("En revisión", 26 Nov 2026). */
        val pending: Set<String> = emptySet(),
        /** Entrada y Lugar turístico de la sede principal: los resúmenes de sus filas (iOS, 3 Dic 2026). */
        val panelEntry: EntryInfo? = null,
        val panelTouristKind: String? = null,
        /** spotId -> fotos del dueño, la portada primero (panel «Fotos», iOS 2 Dic 2026). Falta = aún sin leer. */
        val photos: Map<String, List<OwnerPhoto>> = emptyMap(),
        /** Fotos guardadas en el teléfono mientras el negocio no tiene ubicación (iOS PendingOwnerPhotos). */
        val phonePhotos: List<java.io.File> = emptyList(),
        val photoBusy: Boolean = false,
        val photoError: String? = null,
        /** Ya se leyó la categoría del negocio: sin ella, la fila «Descripción y categoría» es obligatoria. */
        val categoriesLoaded: Boolean = false,
        /** «Para el visitante» y «Etiquetas»; null = aún sin leer (o sin conexión). */
        val details: VisitorDetails? = null,
        /** Ubicación (iOS 2 Dic 2026): spotId -> referencia para llegar, formas de encontrarte sin local
         *  y ciudades donde atiende. Lo del servidor gana. */
        val references: Map<String, String> = emptyMap(),
        val reachModes: Map<String, List<String>> = emptyMap(),
        val coverage: Map<String, List<CoverageDestination>> = emptyMap(),
    ) {
        val photosLoaded: Boolean get() = spots.all { it.id in photos }
        val photoCount: Int get() = spots.sumOf { photos[it.id]?.size ?: 0 }
    }
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private var loadedFor: String? = null

    val actionError = MutableStateFlow<String?>(null)

    /** Descripción y WhatsApp: al servidor (la página del lugar muestra la descripción). */
    fun saveProfile(farmId: String, about: String, contact: String) {
        BusinessStore.saveProfile(ctx, farmId, about, contact)
        _state.update { it.copy(about = about, contact = contact, profileSaveError = null) }
        viewModelScope.launch {
            runCatching { api.saveFarmProfile(farmId, FarmProfileBody(about.ifBlank { null }, contact.ifBlank { null })) }
                .onFailure { _state.update { it.copy(profileSaveError = "No pudimos publicar la descripción. Revisa tu conexión.") } }
        }
    }

    private suspend fun pushProfile(farmId: String, about: String, contact: String): Boolean =
        runCatching { api.saveFarmProfile(farmId, FarmProfileBody(about.ifBlank { null }, contact.ifBlank { null })) }.isSuccess

    /** «Editar negocio» (iOS saveBusinessEdit): la descripción y la categoría; [done] true sin errores. */
    fun saveDescription(farmId: String, about: String, main: String?, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val st = _state.value
            var ok = true
            if (about != st.about) {
                BusinessStore.saveProfile(ctx, farmId, about, st.contact)
                _state.update { it.copy(about = about) }
                if (!pushProfile(farmId, about, st.contact)) {
                    ok = false; _state.update { it.copy(profileSaveError = "No pudimos publicar la descripción. Revisa tu conexión.") }
                }
            }
            if (main != null && main != st.categories?.main) {
                val r = runCatching { api.setFarmCategories(farmId, FarmCategoriesBody(main, emptyList())) }
                if (r.isSuccess) _state.update { it.copy(categories = FarmCategories(main, emptyList())) }
                else { ok = false; _state.update { it.copy(profileSaveError = "No pudimos guardar la categoría. Intenta de nuevo.") } }
            }
            if (ok) _state.update { it.copy(profileSaveError = null) }
            done(ok)
        }
    }

    /** WhatsApp privado: se guarda en el teléfono y en el servidor con la descripción de siempre. */
    fun saveContact(farmId: String, contact: String, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val about = _state.value.about
            BusinessStore.saveProfile(ctx, farmId, about, contact)
            _state.update { it.copy(contact = contact) }
            val ok = pushProfile(farmId, about, contact)
            _state.update { it.copy(profileSaveError = if (ok) null else "No pudimos publicar la descripción. Revisa tu conexión.") }
            done(ok)
        }
    }

    /** Para el visitante y Etiquetas (iOS saveDetails): la pantalla no se cierra; muestra «Guardado.». */
    fun saveDetails(farmId: String, d: VisitorDetails, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching { api.saveFarmDetails(farmId, FarmDetailsBody.of(d)) }.isSuccess
            if (ok) _state.update { it.copy(details = d.normalized()) }
            done(ok)
        }
    }

    // ── Fotos (iOS BusinessPhotosScreen) ──────────────────────────────────

    private fun photoPart(jpeg: ByteArray) =
        okhttp3.MultipartBody.Part.createFormData("photo", "photo.jpg", okhttp3.RequestBody.create("image/jpeg".toMediaType(), jpeg))

    private suspend fun jpeg(uri: android.net.Uri) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Jpeg.from(ctx, uri) }

    private suspend fun upload(farmId: String, spotId: String, jpeg: ByteArray): String? =
        api.uploadOwnerPhoto(spotId, photoPart(jpeg), okhttp3.RequestBody.create(null, farmId))
            .let { (it["photo"] as? kotlinx.serialization.json.JsonObject)?.get("id")?.let { id -> (id as? kotlinx.serialization.json.JsonPrimitive)?.content } }

    private suspend fun reloadPhotos(spotId: String) {
        runCatching { api.ownerPhotos(spotId).photos.sortedBy { it.position } }.onSuccess { list ->
            _state.update { st ->
                st.copy(photos = st.photos + (spotId to list),
                        covers = list.firstOrNull()?.let { st.covers + (spotId to it.url) } ?: (st.covers - spotId))
            }
        }
    }

    private fun photoJob(block: suspend () -> Unit) {
        if (_state.value.photoBusy) return
        _state.update { it.copy(photoBusy = true, photoError = null) }
        viewModelScope.launch { try { block() } finally { _state.update { it.copy(photoBusy = false) } } }
    }

    /** Sube fotos a [spotId]; sin ubicación quedan en el teléfono hasta que la haya. [asCover]: la primera va de portada. */
    fun addPhotos(farmId: String, spotId: String?, uris: List<android.net.Uri>, asCover: Boolean = false) = photoJob {
        if (spotId == null) {
            uris.forEach { u -> runCatching { PhonePhotos.add(ctx, farmId, jpeg(u), front = asCover) } }
            _state.update { it.copy(phonePhotos = PhonePhotos.list(ctx, farmId)) }
            return@photoJob
        }
        var failed = false
        uris.forEachIndexed { i, u ->
            val id = runCatching { upload(farmId, spotId, jpeg(u)) }.getOrElse { failed = true; null }
            if (asCover && i == 0 && id != null) runCatching { api.setOwnerCover(spotId, id, ClaimBody(farmId)) }
                .onFailure { _state.update { it.copy(photoError = "No pudimos cambiar la portada.") } }
        }
        if (failed) _state.update { it.copy(photoError = "No pudimos subir una foto. Intenta de nuevo.") }
        reloadPhotos(spotId)
    }

    fun setCover(farmId: String, spotId: String, photoId: String) = photoJob {
        runCatching { api.setOwnerCover(spotId, photoId, ClaimBody(farmId)) }
            .onFailure { _state.update { it.copy(photoError = "No pudimos cambiar la portada.") } }
        reloadPhotos(spotId)
    }

    fun deletePhoto(farmId: String, spotId: String, photoId: String) = photoJob {
        runCatching { api.deleteOwnerPhoto(spotId, photoId, farmId) }
            .onFailure { _state.update { it.copy(photoError = "No pudimos quitar la foto.") } }
        reloadPhotos(spotId)
    }

    fun phonePhotoToFront(farmId: String, f: java.io.File) {
        PhonePhotos.toFront(ctx, farmId, f); _state.update { it.copy(phonePhotos = PhonePhotos.list(ctx, farmId)) }
    }

    fun removePhonePhoto(farmId: String, f: java.io.File) {
        f.delete(); _state.update { it.copy(phonePhotos = PhonePhotos.list(ctx, farmId)) }
    }

    /** Las fotos del teléfono suben a la ubicación principal; cada una se borra solo si subió (iOS flush). */
    private suspend fun flushPhonePhotos(farmId: String, spotId: String) {
        val files = PhonePhotos.list(ctx, farmId)
        if (files.isEmpty()) return
        files.forEach { f -> if (runCatching { upload(farmId, spotId, f.readBytes()) }.isSuccess) f.delete() }
        _state.update { it.copy(phonePhotos = PhonePhotos.list(ctx, farmId)) }
        reloadPhotos(spotId)
    }

    /** Lee la entrada y el tipo turístico de la sede principal (al abrir y al volver de sus editores). */
    fun loadPanel(spotId: String) {
        viewModelScope.launch {
            runCatching { api.spotInfo(spotId) }.onSuccess { i ->
                _state.update { it.copy(panelEntry = i.entry, panelTouristKind = i.touristKind) }
            }
        }
    }

    fun saveHours(farmId: String, spotId: String, hours: List<DayHours>, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching { api.saveSpotHours(spotId, SpotHoursBody(farmId, hours)) }
                .onSuccess { _state.update { it.copy(hours = it.hours + (spotId to hours), profileSaveError = null) }; done(true) }
                .onFailure { _state.update { it.copy(profileSaveError = "No pudimos publicar el horario. Revisa tu conexión.") }; done(false) }
        }
    }

    /** Lo del servidor gana; lo que solo estaba en este teléfono se sube una vez (iOS). */
    private suspend fun syncProfile(farmId: String) {
        val server = runCatching { api.farmProfile(farmId) }.getOrNull()
        val localAbout = BusinessStore.about(ctx, farmId); val localContact = BusinessStore.contact(ctx, farmId)
        if (server == null) { _state.update { it.copy(about = localAbout, contact = localContact) }; return }
        if (server.about != null || server.contact != null) {
            BusinessStore.saveProfile(ctx, farmId, server.about.orEmpty(), server.contact.orEmpty())
            _state.update { it.copy(about = server.about.orEmpty(), contact = server.contact.orEmpty()) }
        } else {
            _state.update { it.copy(about = localAbout, contact = localContact) }
            if (localAbout.isNotBlank() || localContact.isNotBlank())
                runCatching { api.saveFarmProfile(farmId, FarmProfileBody(localAbout.ifBlank { null }, localContact.ifBlank { null })) }
        }
        _state.update {
            it.copy(hours = server.hours.orEmpty(),
                details = VisitorDetails(server.paymentMethods.orEmpty().toSet(), server.tags.orEmpty(),
                                         server.attendantName.orEmpty(), server.attendantNote.orEmpty()))
        }
    }

    fun removeLocation(farmId: String, spotId: String) {
        viewModelScope.launch {
            runCatching { api.release(spotId, farmId) }
                .onSuccess { _state.update { st -> st.copy(spots = st.spots.filter { it.id != spotId }) }; load(farmId, force = true) }
                .onFailure { actionError.value = "No pudimos quitar la ubicación. Intenta de nuevo." }
        }
    }

    // ── Ubicación: el punto, la referencia, «Sin local físico» y «Agregar ubicación» (iOS 2 Dic 2026) ──

    /** La referencia y las formas de encontrarte guardadas en el servidor (iOS loadReference / loadModes). */
    fun loadPlaceInfo(spotId: String) {
        viewModelScope.launch {
            runCatching { api.spotInfo(spotId) }.onSuccess { i ->
                _state.update { st ->
                    st.copy(references = i.reference?.takeIf { it.isNotBlank() }?.let { st.references + (spotId to it) } ?: st.references,
                            reachModes = if (i.reachModes.isEmpty()) st.reachModes else st.reachModes + (spotId to i.reachModes.sorted()))
                }
            }
        }
    }

    /** Las ciudades donde atiende una ubicación sin local (iOS CoverageStore). */
    fun loadCoverage(spotId: String) {
        viewModelScope.launch {
            runCatching { api.coverage(spotId).destinations }
                .onSuccess { d -> _state.update { it.copy(coverage = it.coverage + (spotId to d)) } }
        }
    }

    /** Mover el punto, la referencia o cómo te encuentran (iOS saveSpotPlace). Solo cambia lo enviado. */
    fun savePlace(farmId: String, spotId: String, lat: Double? = null, lng: Double? = null, reference: String? = null,
                  reachModes: List<String>? = null, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching { api.saveSpotPlace(spotId, SpotPlaceBody(farmId, lat, lng, reference, reachModes)) }
                .onSuccess {
                    _state.update { st ->
                        st.copy(
                            spots = if (lat != null && lng != null) st.spots.map { if (it.id == spotId) it.copy(lat = lat, lng = lng) else it } else st.spots,
                            references = when {
                                reference == null -> st.references
                                reference.isEmpty() -> st.references - spotId
                                else -> st.references + (spotId to reference)
                            },
                            reachModes = reachModes?.let { st.reachModes + (spotId to it) } ?: st.reachModes,
                        )
                    }
                    done(true)
                }
                .onFailure { done(false) }
        }
    }

    /** Una ubicación con punto: la elegida en el mapa (se reclama) o una nueva (se propone y se reclama).
     *  [done] recibe el aviso de error, o null si quedó guardada (iOS BusinessLocationPicker.saveAll). */
    fun claimLocation(farmId: String, spotId: String?, name: String, lat: Double, lng: Double, done: (String?) -> Unit) {
        val st = _state.value
        if (st.spots.any { (spotId != null && it.id.equals(spotId, true)) ||
                           (it.noPlace != true && kotlin.math.abs(it.lat - lat) < 0.00005 && kotlin.math.abs(it.lng - lng) < 0.00005) }) {
            done(LocationPickerLogic.AlreadyListed); return
        }
        viewModelScope.launch {
            var id = spotId
            val r = runCatching {
                if (id == null) id = homeApi.proposeSpot(com.buddy.app.features.home.data.ProposeSpotBody(name.trim(), lat, lng)).id
                api.claim(id!!, ClaimBody(farmId))
            }
            if (r.isFailure) { done(if (id == null) LocationPickerLogic.CreateFailed else LocationPickerLogic.ClaimFailed); return@launch }
            _state.update { s -> s.copy(spots = s.spots + FarmSpot(id!!, name.trim(), lat, lng)) }
            done(null)
            load(farmId, force = true)
        }
    }

    /** «No tengo local físico»: un lugar en las ciudades donde atiende, sin punto (iOS createAreaSpot).
     *  Con [reachModes] (desde «Sin local físico») también guarda cómo te encuentran; si eso falla, el
     *  lugar ya existe y se reintenta al volver a guardar (iOS). */
    fun createNoPlace(farmId: String, name: String, destinationIds: List<String>, reachModes: List<String>?,
                      done: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching { api.createAreaSpot(AreaSpotBody(farmId, name, destinationIds)).spot }
                .onSuccess { spot ->
                    if (reachModes != null) runCatching { api.saveSpotPlace(spot.id, SpotPlaceBody(farmId, reachModes = reachModes)) }
                    _state.update { st ->
                        st.copy(spots = st.spots + FarmSpot(spot.id, spot.name, spot.lat, spot.lng, noPlace = true),
                                reachModes = reachModes?.let { st.reachModes + (spot.id to it) } ?: st.reachModes,
                                coverage = st.coverage - spot.id)
                    }
                    done(true)
                    load(farmId, force = true)
                }
                .onFailure { done(false) }
        }
    }

    /** «Sin local físico» sin ubicación: la zona de Villa Rica, la misma resolución que Inicio (iOS). */
    fun createNoPlaceInVillaRica(farmId: String, name: String, reachModes: List<String>, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val dest = resolveCity(LocationPickerLogic.VillaRicaLat, LocationPickerLogic.VillaRicaLng)
            createNoPlace(farmId, name, listOfNotNull(dest?.id), reachModes, done)
        }
    }

    suspend fun currentLocation(): com.buddy.app.core.location.UserLocation? = runCatching { location.currentLocation() }.getOrNull()
    fun hasLocationPermission(): Boolean = location.hasPermission()

    /** La ciudad (destino) de un punto; null sin red o fuera de los destinos (204). */
    suspend fun resolveCity(lat: Double, lng: Double): CoverageDestination? =
        runCatching { homeApi.resolveLocation(com.buddy.app.features.home.data.ResolveRequest(lat, lng)).body() }.getOrNull()
            ?.let { CoverageDestination(it.destinationId, it.destinationName) }

    /** Negocios a 60 m de un punto nuevo: «¿Tu negocio ya está en Buddy?» (iOS checkBeforeNew). */
    suspend fun businessesNear(lat: Double, lng: Double): List<com.buddy.app.features.home.data.ApiNearbySpot> =
        runCatching { homeApi.nearbySpots(lat, lng, 60).spots }.getOrDefault(emptyList())
            .filterNot { it.isPublicPlace } // plazas y miradores no son negocios (iOS, 4 Dic 2026)

    /** El buscador de ciudades: solo destinos, sin repetir (iOS DestinationChipsPicker.search). */
    suspend fun searchCities(q: String): List<CoverageDestination> =
        runCatching { api.searchDestinations(q, 8).items }.getOrDefault(emptyList())
            .let(LocationPickerLogic::cityResults)

    /**
     * «Quitar negocio» (iOS, Keyla 4 Dic 2026): borra el vínculo de esta cuenta en Buddy y lo saca
     * del teléfono; la pestaña vuelve a «Yo». Sin señal no se quita nada y se dice.
     */
    fun removeBusiness(farmId: String) {
        if (_state.value.removingBusiness) return
        _state.update { it.copy(removingBusiness = true, removeBusinessError = null) }
        viewModelScope.launch {
            val result = runCatching { BusinessStore.remove(ctx, farmId) { api.unlink(it) } }
            result.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
            _state.update {
                it.copy(removingBusiness = false,
                        removeBusinessError = if (result.isFailure) "No pudimos quitar el negocio. Intenta de nuevo." else null)
            }
        }
    }

    fun setMain(farmId: String, spotId: String) {
        BusinessStore.setMainSpot(ctx, farmId, spotId)
        _state.update { st -> st.copy(spots = st.spots.sortedByDescending { it.id == spotId }) }
    }

    fun load(farmId: String, force: Boolean = false) {
        if (!force && loadedFor == farmId) return
        // Volver a leer el mismo negocio deja lo que se ve hasta tener lo nuevo (sin parpadeo de «sin ubicación»).
        if (force && loadedFor == farmId) _state.update { it.copy(loading = true, profileLoading = true) } else _state.value = State()
        loadedFor = farmId
        viewModelScope.launch {
            val products = runCatching { FincasAuth.products(ctx, farmId) }
            _state.update { it.copy(products = products.getOrDefault(emptyList()), productsError = products.exceptionOrNull()?.message, loading = false) }
        }
        viewModelScope.launch {
            // Buddy necesita el vínculo con el negocio (lo valida Apartalo) para mostrar sus lugares.
            // Solo se pide si falta: el servidor vincula TODOS los negocios de la persona y volvería a
            // agregar uno quitado con «Quitar negocio» (iOS también vincula solo cuando falta).
            val linked = runCatching { api.links().links.orEmpty().any { it.farmId == farmId } }.getOrDefault(false)
            if (!linked) runCatching { api.link(LinkBody(FincasAuth.validIdToken(ctx))) }
            val main = BusinessStore.mainSpot(ctx, farmId)
            val spots = runCatching { api.farmSpots(farmId).spots.sortedByDescending { it.id == main } }
            OwnerSpots.map.value = spots.getOrDefault(emptyList()).associate { it.id.lowercase() to farmId }
            syncProfile(farmId)
            val cats = runCatching { api.farmCategories(farmId) }.getOrNull()
            val catalog = runCatching { api.catalog().categories }.getOrDefault(emptyList())
            OfferUnits.remember(farmId, cats, catalog)
            val photos = spots.getOrDefault(emptyList()).mapNotNull { sp ->
                runCatching { api.ownerPhotos(sp.id).photos.sortedBy { it.position } }.getOrNull()?.let { sp.id to it }
            }.toMap()
            val covers = photos.mapNotNull { (id, list) -> list.firstOrNull()?.let { id to it.url } }.toMap()
            // El destino de cada lugar (para abrir su mapa): lo que hay alrededor de su punto.
            val pendingIds = mutableSetOf<String>()
            val dests = spots.getOrDefault(emptyList()).filter { it.noPlace != true }.mapNotNull { sp ->
                runCatching {
                    val hit = mapApi.spotsInBounds(sp.lat - 0.002, sp.lng - 0.002, sp.lat + 0.002, sp.lng + 0.002, 50)
                        .spots.firstOrNull { it.id.equals(sp.id, true) }
                    if (hit?.estaPendiente == true) pendingIds += sp.id
                    hit?.destinationId
                }.getOrNull()?.let { sp.id to it }
            }.toMap()
            val cities = spots.getOrDefault(emptyList()).mapNotNull { sp ->
                runCatching { homeApi.searchCuratedSpots(sp.name).spots.firstOrNull { it.id.equals(sp.id, true) }?.destination?.name }
                    .getOrNull()?.let { sp.id to it }
            }.toMap()
            _state.update {
                it.copy(spots = spots.getOrDefault(emptyList()), categories = cats, catalog = catalog, profileLoading = false, covers = covers, destinations = dests, cities = cities, pending = pendingIds,
                    photos = photos, categoriesLoaded = cats != null, phonePhotos = PhonePhotos.list(ctx, farmId),
                    profileError = if (spots.isFailure) "Entra a tu cuenta de Buddy en Yo para ver las ubicaciones." else null)
            }
            // Las fotos guardadas en el teléfono sin ubicación suben a la principal (iOS flush).
            spots.getOrNull()?.firstOrNull()?.let { flushPhonePhotos(farmId, it.id) }
        }
    }
}

@Composable
fun BusinessHomeScreen(
    business: FincasAuth.Business,
    modifier: Modifier = Modifier,
    onSwitchToPersonal: () -> Unit,
    onSignOut: () -> Unit,
    onOpenPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = {},
    vm: BusinessHomeViewModel = hiltViewModel(),
) {
    val farmId = business.farmId ?: return
    LaunchedEffect(farmId) { vm.load(farmId) }
    val s by vm.state.collectAsState()
    // La sede principal es la primera (Ubicaciones: «Hacer principal»).
    val mainSpotId = s.spots.firstOrNull()?.id
    LaunchedEffect(mainSpotId) { mainSpotId?.let { vm.loadPanel(it) } }
    // La misma función en cada toque: un doble toque no abre el editor dos veces (PlaceNav.open compara).
    val onPanelSaved: () -> Unit = remember(mainSpotId) { { mainSpotId?.let(vm::loadPanel) } }
    fun editorRoute(id: String) = com.buddy.app.features.place.PlaceNav.OwnerEditorRoute(farmId, id, business.name, onPanelSaved)
    var section by remember { mutableIntStateOf(0) }   // 0 Mi negocio · 1 Productos
    var inviting by remember { mutableStateOf(false) }
    val actionError by vm.actionError.collectAsState()
    actionError?.let { msg ->
        AlertDialog(onDismissRequest = { vm.actionError.value = null }, text = { Text(msg) },
            confirmButton = { TextButton(onClick = { vm.actionError.value = null }) { Text("Entendido") } })
    }
    if (inviting) InviteTeamDialog(business) { inviting = false }
    // Editor de producto: null = cerrado. Con focusId = solo esa presentación;
    // addPresentation = una nueva vacía (iOS, Keyla 26 Nov 2026).
    var editing by remember { mutableStateOf<ProductEdit?>(null) }
    editing?.let { e ->
        ProductEditorScreen(farmId, e.product, modifier, focusPresentationId = e.focusId, addPresentation = e.add) { changed ->
            editing = null; if (changed) vm.load(farmId, force = true)
        }
        return
    }

    LazyColumn(
        modifier.fillMaxSize().background(BuddyColor.Canvas).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(business.name, style = BuddyType.Title1, color = BuddyColor.Brand,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                BusinessMenu(isOwner = business.role == "owner", onInvite = { inviting = true }, onSwitchToPersonal, onSignOut)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Storefront, null, tint = BuddyColor.Brand, modifier = Modifier.size(32.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cuenta negocio", style = BuddyType.Subhead, color = BuddyColor.InkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (business.role == "owner") "Vinculado" else "Equipo",
                            style = BuddyType.FootnoteBold, color = BuddyColor.Brand,
                            modifier = Modifier.clip(CircleShape).background(BuddyColor.SageTint).padding(horizontal = 12.dp, vertical = 5.dp))
                        // Estado en Inicio (iOS, 26 Nov 2026): rojo sin ubicación, ámbar en revisión, verde visible.
                        if (!s.profileLoading) {
                            val (label, tint) = when {
                                s.spots.isEmpty() || s.categories?.main == null -> "No visible en Inicio" to BuddyColor.ErrorRed
                                s.spots.all { it.id in s.pending } -> "En revisión" to BuddyColor.WarningAmber
                                else -> "Visible en Inicio" to BuddyColor.Brand
                            }
                            Text(label, style = BuddyType.FootnoteBold, color = tint, maxLines = 1,
                                modifier = Modifier.clip(CircleShape)
                                    .background(if (tint == BuddyColor.Brand) BuddyColor.SageTint else tint.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 5.dp))
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(BuddyColor.SurfaceRaised).padding(3.dp)) {
                listOf("Mi negocio", if (OfferUnits.isServiceFarm(farmId)) "Servicios" else "Productos").forEachIndexed { i, t ->
                    Box(
                        Modifier.weight(1f).height(38.dp).clip(CircleShape)
                            .background(if (section == i) BuddyColor.Surface else BuddyColor.SurfaceRaised)
                            .clickable { section = i },
                        contentAlignment = Alignment.Center,
                    ) { Text(t, style = BuddyType.FootnoteBold, color = BuddyColor.Ink) }
                }
            }
        }
        if (section == 0) {
            // El panel de iOS (2 Dic 2026): cada fila abre su pantalla encima, sin la barra de pestañas.
            item(key = "mi-negocio") {
                BusinessPanel(s, isLinked = true, onShowProducts = { section = 1 },
                    onOpenSection = { sec -> com.buddy.app.features.place.PlaceNav.open(com.buddy.app.features.place.PlaceNav.Screen.BusinessSection(
                        com.buddy.app.features.place.PlaceNav.BusinessSectionRoute(farmId, business.name, sec))) },
                    onOpenHours = { sp -> com.buddy.app.features.place.PlaceNav.open(com.buddy.app.features.place.PlaceNav.Screen.BusinessHours(
                        com.buddy.app.features.place.PlaceNav.BusinessHoursRoute(farmId, sp.id, sp.name, business.name))) },
                    onEditEntry = { mainSpotId?.let { com.buddy.app.features.place.PlaceNav.open(
                        com.buddy.app.features.place.PlaceNav.Screen.BusinessEntry(editorRoute(it))) } },
                    onEditTourist = { mainSpotId?.let { com.buddy.app.features.place.PlaceNav.open(
                        com.buddy.app.features.place.PlaceNav.Screen.BusinessTourist(editorRoute(it))) } },
                    businessName = business.name,
                    onRemoveBusiness = { vm.removeBusiness(farmId) },
                )
            }
        } else {
            item {
                Text(
                    if (OfferUnits.isServiceFarm(farmId)) "+ Nuevo servicio" else "+ Nuevo producto", style = BuddyType.FootnoteBold, color = BuddyColor.InkInverse,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().height(50.dp).clip(CircleShape).background(BuddyColor.Brand)
                        .clickable { editing = ProductEdit(null) }.wrapContentHeight(),
                )
            }
            when {
                // Esqueleto con la forma de las filas de productos (iOS, 3 Dic 2026).
                s.loading -> item { ProductsSkeleton() }
                s.productsError != null -> item { Text(s.productsError!!, style = BuddyType.Footnote, color = BuddyColor.InkMuted) }
                s.products.isEmpty() -> item { Text(if (OfferUnits.isServiceFarm(farmId)) "Aún no hay servicios." else "Aún no hay productos.", style = BuddyType.Footnote, color = BuddyColor.InkMuted) }
                else -> items(s.products, key = { it.id }) { p -> ProductRow(p, isService = OfferUnits.isServiceFarm(farmId),
                    onEdit = { editing = ProductEdit(p) },
                    onEditPresentation = { id -> editing = ProductEdit(p, focusId = id) },
                    onAddPresentation = { editing = ProductEdit(p, add = true) }) }
            }
        }
    }
}

@Composable
private fun BusinessMenu(isOwner: Boolean, onInvite: () -> Unit, onSwitchToPersonal: () -> Unit, onSignOut: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreHoriz, contentDescription = "Opciones de cuenta", tint = BuddyColor.InkMuted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Cambiar a mi cuenta personal", style = BuddyType.Body, color = BuddyColor.Ink) },
                leadingIcon = { Icon(Icons.Outlined.SwapHoriz, null, tint = BuddyColor.Ink) },
                onClick = { open = false; onSwitchToPersonal() },
            )
            if (isOwner) DropdownMenuItem(
                text = { Text("Invitar a mi equipo", style = BuddyType.Body, color = BuddyColor.Ink) },
                leadingIcon = { Icon(Icons.Outlined.PersonAdd, null, tint = BuddyColor.Ink) },
                onClick = { open = false; onInvite() },
            )
            DropdownMenuItem(
                text = { Text("Cerrar sesión del negocio", style = BuddyType.Body, color = BuddyColor.Ink) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = BuddyColor.Ink) },
                onClick = { open = false; onSignOut() },
            )
        }
    }
}

private data class ProductEdit(val product: FincasProduct?, val focusId: String? = null, val add: Boolean = false)

/** Igual que iOS remoteCard (Keyla, 26 Nov 2026): nombre, descripción, estado a la
 *  derecha; cada presentación con su foto, precio en píldora (oculta: solo borde
 *  tenue) y "+ Agregar presentación". */
@Composable
private fun ProductRow(p: FincasProduct, isService: Boolean = false, onEdit: () -> Unit, onEditPresentation: (String) -> Unit, onAddPresentation: () -> Unit) {
    val active = p.status == "active"
    val statusText = when (p.status) { "active" -> "En la tienda"; "archived" -> "Oculto"; else -> "Borrador" }
    val pres = p.presentations.orEmpty()
    Column(
        Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
            .background(BuddyColor.Surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onEdit), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.name, style = BuddyType.Headline, color = BuddyColor.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            p.description?.trim()?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = BuddyType.Footnote, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.align(Alignment.End).clip(CircleShape)
                    .background(if (active) BuddyColor.SageTint else BuddyColor.SurfaceRaised)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(if (active) Icons.Outlined.Storefront else Icons.Outlined.VisibilityOff, null,
                    tint = if (active) BuddyColor.Brand else BuddyColor.InkMuted, modifier = Modifier.size(13.dp))
                Text(statusText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    color = if (active) BuddyColor.Brand else BuddyColor.InkMuted)
            }
        }
        pres.forEachIndexed { i, pr ->
            val oculta = pr.visible == false
            Column {
                Row(
                    Modifier.fillMaxWidth().clickable { onEditPresentation(pr.id) }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(model = pr.ownPhoto ?: p.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        alpha = if (oculta) 0.5f else 1f,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(BuddyColor.PaleSage))
                    if (oculta) Icon(Icons.Outlined.VisibilityOff, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(16.dp))
                    Text((pr.label.ifEmpty { "Presentación" }) + if (oculta) " · oculta" else "",
                        style = BuddyType.Footnote, color = if (oculta) BuddyColor.InkMuted else BuddyColor.Ink,
                        modifier = Modifier.weight(1f))
                    pr.price?.let { price ->
                        Text(soles(price), style = BuddyType.FootnoteBold,
                            color = if (oculta) BuddyColor.InkMuted.copy(alpha = 0.6f) else BuddyColor.Brand,
                            modifier = Modifier.clip(CircleShape)
                                .then(if (oculta) Modifier.border(1.dp, BuddyColor.InkMuted.copy(alpha = 0.2f), CircleShape)
                                      else Modifier.background(BuddyColor.SageTint))
                                .padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
                if (i < pres.size - 1) Box(Modifier.padding(start = 60.dp, top = 6.dp).fillMaxWidth().height(0.5.dp)
                    .background(BuddyColor.InkMuted.copy(alpha = 0.15f)))
            }
        }
        // Botón más angosto y un "?" que explica qué es una presentación (Keyla, 26 Nov 2026).
        Row(Modifier.padding(top = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.height(40.dp).clip(CircleShape).background(BuddyColor.SageTint)
                    .clickable(onClick = onAddPresentation).padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, null, tint = BuddyColor.Brand, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nueva presentación", style = BuddyType.FootnoteBold, color = BuddyColor.Brand)
            }
            PresentationHelpButton(isService)
        }
    }
}

@Composable
private fun PresentationHelpButton(isService: Boolean) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = "¿Qué es una presentación?" }) {
            Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, tint = BuddyColor.Brand)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Column(Modifier.width(280.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("¿Qué es una presentación?", style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
                Text(if (isService) "Es otra forma de ofrecer el mismo servicio: otro tipo o duración, con su precio y su foto."
                     else "Es otra forma de vender el mismo producto: otro tamaño o empaque, con su precio y su foto.",
                     style = BuddyType.Footnote, color = BuddyColor.Ink)
                Text(if (isService) "Ej. Habitación simple a S/ 120 por noche y doble a S/ 170 por noche."
                     else "Ej. Café en bolsa de 250 g a S/ 20 y en bolsa de 1 kg a S/ 60.",
                     style = BuddyType.Footnote, color = BuddyColor.InkMuted)
            }
        }
    }
}

/** "Invitar a mi equipo" (iOS InviteTeamSheet): crea el enlace y lo comparte. */
@Composable
private fun InviteTeamDialog(business: FincasAuth.Business, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var link by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val id = business.businessId
        if (business.role != "owner" || id == null) { error = "Solo la dueña o el dueño del negocio puede invitar a otras personas."; return@LaunchedEffect }
        runCatching { FincasAuth.createJoinCode(ctx, id) }
            .onSuccess { link = "https://www.buddyapp.biz/unirse/$it" }
            .onFailure { error = it.message }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Invitar a mi equipo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Envía este enlace a la persona que te ayudará con ${business.name}. Al abrirlo y entrar con su cuenta, podrá administrar el negocio contigo.",
                    style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                when {
                    link != null -> {
                        Text(link!!, style = BuddyType.FootnoteBold, color = BuddyColor.Ink,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BuddyColor.SageTint).padding(12.dp))
                        Text("Sirve para una sola persona y vence en 48 horas.", style = BuddyType.Caption1, color = BuddyColor.InkMuted)
                    }
                    error != null -> Text(error!!, style = BuddyType.Footnote, color = BuddyColor.Ink)
                    else -> Text("Creando el enlace", style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                }
            }
        },
        confirmButton = {
            if (link != null) TextButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, "Te invito a administrar ${business.name} conmigo en Buddy. Abre este enlace: $link")
                ctx.startActivity(android.content.Intent.createChooser(send, "Compartir enlace"))
            }) { Text("Compartir enlace", color = BuddyColor.Brand) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Listo", color = BuddyColor.InkMuted) } },
    )
}

/** «Cargando tus productos»: tres filas con foto y textos (iOS BusinessHomeView). */
@Composable
private fun ProductsSkeleton() {
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Cargando tus productos"; testTag = "productsSkeleton" },
           verticalArrangement = Arrangement.spacedBy(16.dp)) {
        com.buddy.app.core.designsystem.components.SkeletonBox(Modifier.size(110.dp, 11.dp), 4.dp)
        listOf(160, 130, 180).forEach { w ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(androidx.compose.ui.graphics.Color.White).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                com.buddy.app.core.designsystem.components.SkeletonBox(Modifier.size(64.dp), 16.dp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.buddy.app.core.designsystem.components.SkeletonBox(Modifier.size(w.dp, 14.dp), 4.dp)
                    com.buddy.app.core.designsystem.components.SkeletonBox(Modifier.size(90.dp, 12.dp), 4.dp)
                }
            }
        }
    }
}
