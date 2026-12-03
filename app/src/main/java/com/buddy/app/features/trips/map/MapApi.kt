package com.buddy.app.features.trips.map

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Lo que el mapa necesita y /places?destination_id no da: la PORTADA de cada
 * lugar y sus fotos.
 *
 * El rail de abajo son tarjetas con foto, no filas con un pin, y sin imagen
 * todas se ven iguales — que es exactamente lo que el mapa ya te dice. Por eso
 * usa guide/spots (el mismo endpoint de la guía en iOS): trae cover_url ya
 * resuelta, incluso para los lugares que no la tenían guardada.
 */
interface MapApi {

    /** Lugares dentro del rectángulo visible del mapa, de cualquier destino
     *  (mapa estilo Airbnb: al mover o hacer zoom se pide lo que hay en pantalla). */
    @GET("places/in-bounds")
    suspend fun spotsInBounds(
        @Query("min_lat") minLat: Double,
        @Query("min_lng") minLng: Double,
        @Query("max_lat") maxLat: Double,
        @Query("max_lng") maxLng: Double,
        @Query("limit") limit: Int = 150,
    ): ApiSpotsInBoundsResponse

    /** Los lugares del destino CON portada y categoría curada. */
    @GET("places/{id}/guide/spots")
    suspend fun guideSpots(
        @Path("id") destinationId: String,
        @Query("source") source: String = "destination",
        @Query("limit") limit: Int = 50,
    ): ApiGuideSpotsResponse

    /**
     * Las fotos de UN lugar (source=spot, no la ciudad entera).
     *
     * Vienen agrupadas por visita porque cada aporte tiene autor; el mapa las
     * aplana para mostrarlas como galería del sitio.
     */
    @GET("places/{id}/gallery")
    suspend fun spotGallery(
        @Path("id") spotId: String,
        @Query("source") source: String = "spot",
        @Query("limit") limit: Int = 20,
    ): ApiGalleryResponse

    /** Fotos del dueño del lugar (portada primero). */
    @GET("integrations/fincas/spots/{id}/photos")
    suspend fun ownerPhotos(@retrofit2.http.Path("id") spotId: String): ApiOwnerPhotosResponse

    /** El destino, para sus COORDENADAS.
     *
     *  Hace falta cuando se llega por un nombre —la ciudad de comunidad viva, el
     *  destino de una historia—: ahí solo viaja el id, y sin lat/lng el mapa
     *  decía "este lugar aún no tiene mapa" de una ciudad que sí existe. */
    @GET("destinations/{id}")
    suspend fun destination(@Path("id") destinationId: String): com.buddy.app.core.data.model.ApiDestination

    @GET("destinations/{id}/buddies")
    suspend fun destinationBuddies(@Path("id") destinationId: String): ApiDestinationBuddiesResponse
}

@Serializable
data class ApiGuideSpotsResponse(val spots: List<ApiGuideSpot> = emptyList())

@Serializable
data class ApiSpotsInBoundsResponse(
    val spots: List<ApiGuideSpot> = emptyList(),
    val truncated: Boolean = false,
    val tooWide: Boolean = false,
)

@Serializable
data class ApiGuideSpot(
    val id: String,
    val name: String,
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    @SerialName("cover_url") val coverUrl: String? = null,
    /** "pending" mientras espera aprobación — solo llega a quien lo propuso. */
    val status: String? = null,
    @SerialName("place_category") val category: ApiSpotCategory? = null,
    @SerialName("destination_id") val destinationId: String? = null,
) {
    val categoryName: String? get() = category?.name
    val estaPendiente: Boolean get() = status == "pending"
}

@Serializable
data class ApiSpotCategory(val name: String? = null, val icon: String? = null)

@Serializable
data class ApiGalleryResponse(
    val visits: List<ApiGalleryVisit> = emptyList(),
    val totalPhotos: Int = 0,
    val buddyCount: Int = 0,
) {
    /**
     * Todas las fotos con su autor, en el orden en que llegaron las visitas.
     *
     * El servidor ya intercala a los contribuidores (nadie ocupa más de dos
     * seguidas), así que aplanar respeta esa mezcla: la galería se ve como el
     * lugar, no como el álbum de la persona que más subió.
     */
    fun fotos(): List<FotoDeLugar> = visits.flatMap { v ->
        v.photos.map { FotoDeLugar(url = it, autor = v.traveler?.fullName) }
    }
}

@Serializable
data class ApiGalleryVisit(
    @SerialName("journey_id") val journeyId: String,
    @SerialName("traveler_id") val travelerId: String? = null,
    val traveler: com.buddy.app.core.data.model.ApiUserRef? = null,
    val photos: List<String> = emptyList(),
    @SerialName("created_at") val createdAt: String? = null,
    /** Las mismas fotos con su página (server nuevo); la primera es la portada. */
    @SerialName("photo_pages") val photoPages: List<ApiGalleryPhotoPage>? = null,
) {
    /** La foto que representa la visita (iOS coverPhoto). */
    val coverPhoto: String? get() = photoPages?.firstOrNull()?.url ?: photos.firstOrNull()
}

@Serializable
data class ApiGalleryPhotoPage(val url: String, @SerialName("page_index") val pageIndex: Int = 0)

data class FotoDeLugar(val url: String, val autor: String?)

/** Fotos que el dueño subió a su lugar; la primera es la portada (iOS OwnerPhoto). */
@Serializable
data class ApiOwnerPhoto(val id: String, val url: String, val position: Int = 0)

@Serializable
data class ApiOwnerPhotosResponse(val photos: List<ApiOwnerPhoto> = emptyList())

@Serializable
data class ApiDestinationBuddiesResponse(
    val buddies: List<com.buddy.app.core.data.model.ApiPlaceBuddy> = emptyList(),
)
