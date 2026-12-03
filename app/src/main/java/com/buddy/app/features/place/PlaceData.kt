package com.buddy.app.features.place

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.ApiUserRef
import com.buddy.app.features.business.BusinessApi
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.community.TripReactionsEntryPoint
import com.buddy.app.features.home.data.CreateJourneyBody
import com.buddy.app.features.home.data.HomeApi
import com.buddy.app.features.home.data.PublishBody
import com.buddy.app.features.matching.data.MatchingApi
import com.buddy.app.features.trips.map.ApiGalleryVisit
import com.buddy.app.features.trips.map.MapApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/** Ficha de un lugar: lo que la página pide y el resto de la app no (iOS APIClient+Business). */
interface PlaceApi {
    /** Ficha completa de un lugar turístico; `info` nulo si Buddy aún no la llenó. */
    @GET("places/{id}/visit-info")
    suspend fun visitInfo(@Path("id") spotId: String): VisitInfoResponse

    /** Una publicación por su id (iOS fetchJourney): la abre una foto de viajero. */
    @GET("journeys/{id}")
    suspend fun journey(@Path("id") id: String): ApiJourney

    /** Guardar o quitar un lugar (solo cuentas verificadas). Idempotente. */
    @PUT("integrations/fincas/spots/{id}/save")
    suspend fun saveSpot(@Path("id") spotId: String): SpotSaveAnswer

    @DELETE("integrations/fincas/spots/{id}/save")
    suspend fun unsaveSpot(@Path("id") spotId: String): SpotSaveAnswer
}

@Serializable data class VisitInfoResponse(val info: VisitInfo? = null)

/** iOS APIClient.VisitInfo (migraciones 044 y 045). */
@Serializable
data class VisitInfo(
    @SerialName("entry_fee") val entryFee: String? = null,
    @SerialName("walk_minutes") val walkMinutes: Int? = null,
    val difficulty: String? = null,
    @SerialName("best_time") val bestTime: String? = null,
    val steps: List<VisitStep> = emptyList(),
    val bring: List<String> = emptyList(),
    @SerialName("safety_note") val safetyNote: String? = null,
    @SerialName("has_signal") val hasSignal: Boolean? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    /** Horario de 7 días; `alwaysOpen` = abierto todo el día. */
    val hours: List<DayHours>? = null,
    @SerialName("always_open") val alwaysOpen: Boolean? = null,
) {
    val hasFacts: Boolean get() = entryFee != null || walkMinutes != null || difficulty != null || bestTime != null
}

@Serializable data class VisitStep(val title: String, val detail: String? = null)

@Serializable data class SpotSaveAnswer(@SerialName("saved_by_me") val savedByMe: Boolean = false)

/** Los servicios que usa la ficha, con el Retrofit de la app (sesión incluida). */
class PlaceServices(retrofit: Retrofit) {
    val place: PlaceApi = retrofit.create(PlaceApi::class.java)
    val map: MapApi = retrofit.create(MapApi::class.java)
    val home: HomeApi = retrofit.create(HomeApi::class.java)
    val matching: MatchingApi = retrofit.create(MatchingApi::class.java)
    val business: BusinessApi = retrofit.create(BusinessApi::class.java)

    companion object {
        @Volatile private var shared: PlaceServices? = null
        fun get(ctx: Context): PlaceServices = shared ?: synchronized(this) {
            shared ?: PlaceServices(
                dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, TripReactionsEntryPoint::class.java).retrofit()
            ).also { shared = it }
        }
    }
}

@Composable
fun rememberPlaceServices(): PlaceServices {
    val ctx = LocalContext.current
    return remember { PlaceServices.get(ctx) }
}

/**
 * Lugares guardados de esta sesión (iOS SpotInfoStore): el botón Guardar de la ficha.
 * Cambia al instante y vuelve atrás si el servidor no lo confirma.
 */
object SpotSaves {
    private val saved = mutableStateMapOf<String, Boolean>()

    fun isSaved(spotId: String): Boolean = saved[spotId.lowercase()] ?: false

    suspend fun load(services: PlaceServices, spotId: String) {
        val id = spotId.lowercase()
        runCatching { services.business.spotInfo(id) }.onSuccess { saved[id] = it.savedByMe }
    }

    /** true si el servidor lo confirmó; si no, deja el estado como estaba. */
    suspend fun toggle(services: PlaceServices, spotId: String): Boolean {
        val id = spotId.lowercase()
        val before = saved[id] ?: false
        saved[id] = !before
        val ok = runCatching { if (before) services.place.unsaveSpot(id) else services.place.saveSpot(id) }.isSuccess
        if (!ok) saved[id] = before
        return ok
    }

    /** Al cerrar sesión: lo guardado es de otra persona. */
    fun clear() = saved.clear()
}

/**
 * «¿Fuiste? Recomiéndalo» (iOS TravelerPhotoUpload): una recomendación suelta sobre el
 * lugar, sus fotos y publicarla. Cada foto se reintenta 3 veces; sin ninguna foto
 * subida no se publica (nunca un «Listo» sin fotos).
 */
object TravelerPhotoUpload {
    suspend fun upload(
        ctx: Context,
        services: PlaceServices,
        spotId: String,
        uris: List<Uri>,
        onProgress: (String) -> Unit = {},
    ): Boolean = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext false
        val journey = runCatching {
            services.home.createJourney(CreateJourneyBody(spotId = spotId.lowercase(), attachToTrip = false))
        }.getOrNull() ?: return@withContext false
        var ok = 0
        uris.forEachIndexed { i, uri ->
            withContext(Dispatchers.Main) {
                onProgress(if (uris.size > 1) "Subiendo foto ${i + 1} de ${uris.size}…" else "Subiendo tu foto…")
            }
            val jpeg = runCatching { com.buddy.app.features.business.Jpeg.from(ctx, uri) }.getOrNull() ?: return@forEachIndexed
            val pageId = java.util.UUID.randomUUID().toString()
            val parts = listOf(
                MultipartBody.Part.createFormData("page_0", "page_0.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())),
                MultipartBody.Part.createFormData("client_page_id_0", pageId),
            )
            for (attempt in 0 until 3) {
                if (runCatching { services.home.uploadJourneyPages(journey.id, parts) }.isSuccess) { ok++; break }
                delay(2000L * (attempt + 1))
            }
        }
        ok > 0 && runCatching { services.home.publishJourney(journey.id, PublishBody(status = "completed", isPublic = true)) }.isSuccess
    }
}

/**
 * La ficha del lugar turístico y su «Ver N» como capas sobre la app, sin barra de
 * pestañas (iOS TouristPlaceView y PlaceCommunityView). Las dibuja BuddyNavHost.
 */
object PlaceNav {
    data class CommunityRoute(val spotId: String, val placeName: String, val canUpload: Boolean)

    var tourist by mutableStateOf<ApiPlaceCard?>(null); private set
    var community by mutableStateOf<CommunityRoute?>(null); private set

    /** Sube al publicar fotos de viajeros: la ficha y «Ver N» vuelven a pedir la galería. */
    var galleryVersion by mutableIntStateOf(0); private set
    fun galleryChanged() { galleryVersion++ }

    fun openTourist(card: ApiPlaceCard) { community = null; tourist = card }
    fun closeTourist() { community = null; tourist = null }
    fun openCommunity(route: CommunityRoute) { community = route }
    fun closeCommunity() { community = null }
}

/** La publicación de una foto de viajero, lista para la página Publicación. */
internal suspend fun openVisitPost(services: PlaceServices, v: ApiGalleryVisit): ApiJourney? =
    runCatching { services.place.journey(v.journeyId) }.getOrNull()?.let { j ->
        j.copy(
            users = j.users ?: ApiUserRef(id = v.travelerId, fullName = v.traveler?.fullName, avatarUrl = v.traveler?.avatarUrl),
            // Las fotos de esa visita, empezando por la que se tocó (iOS photoUrl).
            pageThumbs = j.pageThumbs?.takeIf { it.isNotEmpty() } ?: v.photos.takeIf { it.isNotEmpty() },
            coverUrl = j.coverUrl ?: v.coverPhoto,
        )
    }
