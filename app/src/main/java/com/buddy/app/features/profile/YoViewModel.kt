package com.buddy.app.features.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddy.app.core.data.SessionStore
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.features.profile.data.ApiBuddyMe
import com.buddy.app.features.profile.data.ApiUser
import com.buddy.app.features.profile.data.ApiUserSticker
import com.buddy.app.features.profile.data.BioBody
import com.buddy.app.features.profile.data.ProfileApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Espejo del estado de YoView (iOS): perfil, bio, stickers, trips, buddy. */
@HiltViewModel
class YoViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val api: ProfileApi,
    private val sessionStore: SessionStore,
    private val auth: com.buddy.app.features.authentication.data.AuthRepository,
) : ViewModel() {

    data class State(
        val isLoading: Boolean = true,
        val user: ApiUser? = null,
        val journeys: List<ApiJourney> = emptyList(),
        val stickers: List<ApiUserSticker> = emptyList(),
        /** Los lugares que recomiendo — sección propia, aparte de los trips:
         *  son aportes al catálogo de la comunidad, no viajes míos. */
        val shares: List<com.buddy.app.core.data.model.ApiPlaceCard> = emptyList(),
        val buddyMe: ApiBuddyMe? = null,
        val isSavingBio: Boolean = false,
        val bioSaveFailed: Boolean = false,
        val isBecomingBuddy: Boolean = false,
        val isDeletingAccount: Boolean = false,
        val isUploadingAvatar: Boolean = false,
        val avatarUploadFailed: Boolean = false,
        val deletePublicationFailed: Boolean = false,
        /** No hubo señal y no había nada guardado: Yo muestra «Reintentar». */
        val loadFailed: Boolean = false,
    ) {
        /** "N trips" — igual que metaLine (iOS). Sin la cuenta de stickers:
         *  la sección salió del perfil y contar algo que no se ve confunde. */
        val metaLine: String
            get() = if (journeys.size == 1) "1 publicación" else "${journeys.size} publicaciones"
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    init { load() }

    fun load() { viewModelScope.launch { showSaved(); refresh() } }

    /** Sin señal Yo abre con lo último guardado en el teléfono, no con el círculo de carga. */
    private suspend fun showSaved() {
        if (_state.value.user != null) return
        val myId = runCatching { sessionStore.current()?.travelerId }.getOrNull() ?: return
        val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { YoCache.load(context, myId) } ?: return
        _state.update {
            if (it.user != null) it
            else it.copy(isLoading = false, user = saved.user, journeys = saved.journeys, shares = saved.shares)
        }
    }

    /** Guarda lo que se ve para abrir Yo sin señal la próxima vez. */
    private fun persist() {
        val s = _state.value
        val user = s.user ?: return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val myId = runCatching { sessionStore.current()?.travelerId }.getOrNull() ?: return@launch
            YoCache.save(context, YoSnapshot(myId, user, s.journeys, s.shares))
        }
    }

    /**
     * Carga el perfil como iOS (loadProfile): /users/me primero y la cabecera se ve sin
     * esperar lo demás; luego publicaciones, lugares y buddy en paralelo. Cada pedido tiene
     * un tope de 15 s y lo que falla no borra lo que ya se veía. Tirar hacia abajo espera.
     */
    suspend fun refresh() {
        try {
            val myId = sessionStore.current()?.travelerId ?: run {
                _state.update { it.copy(isLoading = false) }; return
            }
            _state.update { it.copy(loadFailed = false, isLoading = it.user == null) }
            // onError con log: un fallo silencioso aquí se ve como
            // "el perfil no carga" y es imposible de diagnosticar.
            val me = YoCache.withinLimit(LIMIT_MS, { Log.e(TAG, "users/me failed", it) }) { api.me() }
            if (me == null) {
                Log.e(TAG, "users/me: sin respuesta; se queda lo guardado")
                _state.update { it.copy(isLoading = false, loadFailed = it.user == null) }
                return
            }
            _state.update { it.copy(isLoading = false, user = me) }
            coroutineScope {
                val trips = async { YoCache.withinLimit(LIMIT_MS, { Log.e(TAG, "trips failed", it) }) { api.trips(myId).items } }
                val stickers = async { YoCache.withinLimit(LIMIT_MS, { Log.e(TAG, "stickers failed", it) }) { api.stickers(myId) } }
                // buddy/me responde 403 para no verificados: se trata como "no buddy".
                val buddy = async { YoCache.withinLimit(LIMIT_MS) { api.buddyMe() } }
                val shares = async { YoCache.withinLimit(LIMIT_MS, { Log.e(TAG, "shares failed", it) }) { api.shares(myId).items } }
                val t = trips.await(); val st = stickers.await(); val b = buddy.await(); val sh = shares.await()
                _state.update {
                    it.copy(
                        journeys = t ?: it.journeys,
                        stickers = st ?: it.stickers,
                        buddyMe = b ?: it.buddyMe,
                        shares = sh ?: it.shares,
                    )
                }
            }
            persist()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "load failed", e)
            _state.update { it.copy(isLoading = false, loadFailed = it.user == null) }
        }
    }

    /** «Ver N»: hasta 30 de mis recomendaciones; null si no hubo señal. */
    suspend fun allShares(): List<com.buddy.app.core.data.model.ApiPlaceCard>? {
        val myId = sessionStore.current()?.travelerId ?: return emptyList()
        return runCatching { api.shares(myId, limit = 30).items }.onFailure { Log.e(TAG, "allShares failed", it) }.getOrNull()
    }

    /** Recomendación quitada (Yo o «Ver N»): sale de la fila sin recargar. */
    fun removeShare(spotId: String) {
        _state.update { s -> s.copy(shares = s.shares.filter { it.id != spotId }) }
        persist()
    }

    /**
     * Editar perfil: nombre y estado (iOS EditProfileView). Solo cambia lo que se ve
     * cuando el servidor guardó los dos.
     */
    fun saveProfile(name: String, bio: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val myId = _state.value.user?.id ?: sessionStore.current()?.travelerId ?: return@launch onResult(false)
            runCatching {
                auth.completeProfile(name)
                api.updateBio(myId, BioBody(bio))
            }.onSuccess {
                _state.update { s -> s.copy(user = s.user?.copy(fullName = name, bio = bio)) }
                persist()
                onResult(true)
            }.onFailure {
                Log.e(TAG, "saveProfile failed", it)
                onResult(false)
            }
        }
    }

    /**
     * Foto de perfil — espejo de uploadAvatar (iOS): reescala a 400px,
     * JPEG 0.85, multipart "avatar" a POST /users/me/avatar y actualiza
     * el avatar en el estado con la URL devuelta.
     */
    fun uploadAvatar(bytes: ByteArray) {
        viewModelScope.launch {
            _state.update { it.copy(isUploadingAvatar = true, avatarUploadFailed = false) }
            try {
                val jpeg = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalArgumentException("Formato de imagen no soportado")
                    val small = com.buddy.app.features.trips.memoir.BitmapEffects
                        .limitedToMaxDimension(bmp, 400)
                    java.io.ByteArrayOutputStream()
                        .also { small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }
                        .toByteArray()
                }
                val part = okhttp3.MultipartBody.Part.createFormData(
                    "avatar", "avatar.jpg",
                    jpeg.toRequestBody("image/jpeg".toMediaType()),
                )
                val resp = api.uploadAvatar(part)
                _state.update {
                    it.copy(
                        isUploadingAvatar = false,
                        user = it.user?.copy(avatarUrl = resp.avatarUrl),
                    )
                }
                persist()
            } catch (e: Exception) {
                Log.e(TAG, "uploadAvatar failed", e)
                _state.update { it.copy(isUploadingAvatar = false, avatarUploadFailed = true) }
            }
        }
    }

    fun dismissAvatarError() = _state.update { it.copy(avatarUploadFailed = false) }

    /**
     * Portadas para el visor de historia — espejo del .task de StoryViewerSheet
     * (iOS): usa page_thumbs si vienen en el journey; si no, las pide al server.
     */
    suspend fun storyThumbs(journey: ApiJourney): List<String> {
        journey.pageThumbs?.takeIf { it.isNotEmpty() }?.let { return it }
        return runCatching { api.journeyPages(journey.id).sortedBy { it.pageIndex }.map { it.thumbnailUrl } }
            .onFailure { Log.e(TAG, "journeyPages failed", it) }
            .getOrDefault(emptyList())
    }

    /**
     * Elimina una publicación del perfil — optimista: sale del grid al
     * instante y el backend cancela el viaje entero, con lo que sale también
     * del feed de la comunidad.
     *
     * EL ID ES DE UN TRIP, NO DE UN JOURNEY
     *
     * /users/:id/trips agrupa los journeys por viaje y la RPC devuelve
     * 'id', j_group.trip_id. Esto llamaba a deleteJourney con ese id, así que
     * el servidor no encontraba ningún journey y respondía 403 SIEMPRE: el
     * borrado nunca funcionó, solo lo parecía porque la fila desaparecía de la
     * pantalla. Comprobado contra la base: de 8 publicaciones, 0 ids eran
     * journeys.
     *
     * Y si falla, la fila vuelve. Antes desaparecía igual: la vista afirmaba
     * un hecho que el servidor había rechazado, y al siguiente arranque la
     * publicación reaparecía sin explicación.
     */
    fun deletePublication(journey: ApiJourney) {
        val anteriores = _state.value.journeys
        _state.update { s -> s.copy(journeys = s.journeys.filter { it.id != journey.id }) }
        viewModelScope.launch {
            // Cada celda es un trip (/users/:id/trips): DELETE /trips/:id con su trip_id si viene (iOS, 3 Dic 2026).
            runCatching { api.cancelTrip(journey.tripId ?: journey.id) }
                .onSuccess { Log.d(TAG, "publicación ${journey.id.take(8)} eliminada"); persist() }
                .onFailure {
                    Log.e(TAG, "deletePublication failed — restaurando", it)
                    _state.update { s -> s.copy(journeys = anteriores, deletePublicationFailed = true) }
                }
        }
    }

    /** Lo enciende el fallo de borrado; lo apaga la vista al mostrar el aviso.
     *  Sin esto la fila reaparecía sola y parecía otro bug distinto. */
    fun dismissDeleteError() = _state.update { it.copy(deletePublicationFailed = false) }

    fun saveBio(bio: String, onDone: () -> Unit) {
        val myId = _state.value.user?.id ?: return
        _state.update { it.copy(isSavingBio = true, bioSaveFailed = false) }
        viewModelScope.launch {
            runCatching { api.updateBio(myId, BioBody(bio)) }
                .onSuccess {
                    _state.update { s -> s.copy(isSavingBio = false, user = s.user?.copy(bio = bio)) }
                    persist()
                    onDone()
                }
                .onFailure {
                    Log.e(TAG, "saveBio failed", it)
                    _state.update { s -> s.copy(isSavingBio = false, bioSaveFailed = true) }
                }
        }
    }

    fun dismissBioError() = _state.update { it.copy(bioSaveFailed = false) }

    /** Crea el perfil de buddy y refresca la sección — como becomeBuddy (iOS). */
    fun becomeBuddy() {
        if (_state.value.isBecomingBuddy) return
        _state.update { it.copy(isBecomingBuddy = true) }
        viewModelScope.launch {
            runCatching { api.becomeBuddy() }
                .onSuccess { result -> _state.update { it.copy(isBecomingBuddy = false, buddyMe = result) } }
                .onFailure {
                    Log.e(TAG, "becomeBuddy failed", it)
                    _state.update { s -> s.copy(isBecomingBuddy = false) }
                }
        }
    }

    /** Refleja cambios hechos en BuddyProfileScreen (disponibilidad/zonas/especialidades). */
    fun applyBuddyProfileUpdate(profile: com.buddy.app.features.profile.data.ApiBuddyMe.BuddyProfile) {
        _state.update { it.copy(buddyMe = it.buddyMe?.copy(profile = profile)) }
    }

    fun deleteAccount(onDone: () -> Unit) {
        if (_state.value.isDeletingAccount) return
        _state.update { it.copy(isDeletingAccount = true) }
        viewModelScope.launch {
            runCatching { api.deleteAccount() }
                .onSuccess { onDone() }
                .onFailure { Log.e(TAG, "deleteAccount failed", it) }
            _state.update { it.copy(isDeletingAccount = false) }
        }
    }

    companion object {
        private const val TAG = "YoVM"
        /** Tope por pedido, como iOS (15 s por paso). */
        private const val LIMIT_MS = 15_000L
    }
}
