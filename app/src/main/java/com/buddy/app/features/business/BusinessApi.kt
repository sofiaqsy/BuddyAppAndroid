package com.buddy.app.features.business

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** buddy-core: vínculo Buddy ↔ negocio de Apartalo, sus lugares y categorías (iOS APIClient). */
interface BusinessApi {
    @POST("integrations/fincas/link")
    suspend fun link(@Body body: LinkBody): LinkAnswer

    /** Los negocios ya vinculados a esta cuenta en Buddy. */
    @GET("integrations/fincas/links")
    suspend fun links(): LinkAnswer

    /** «Quitar negocio»: borra el vínculo de esta cuenta en Buddy; el negocio sigue en Apartalo. */
    @retrofit2.http.DELETE("integrations/fincas/links/{farmId}")
    suspend fun unlink(@Path("farmId") farmId: String): kotlinx.serialization.json.JsonObject

    @GET("integrations/fincas/farms/{farmId}/spots")
    suspend fun farmSpots(@Path("farmId") farmId: String): FarmSpots

    @GET("integrations/fincas/farms/{farmId}/categories")
    suspend fun farmCategories(@Path("farmId") farmId: String): FarmCategories

    @retrofit2.http.PUT("integrations/fincas/farms/{farmId}/categories")
    suspend fun setFarmCategories(@Path("farmId") farmId: String, @Body body: FarmCategoriesBody): FarmCategories

    /** El dueño reclama este lugar como sede de su negocio. */
    @POST("integrations/fincas/spots/{spotId}/claim")
    suspend fun claim(@Path("spotId") spotId: String, @Body body: ClaimBody): kotlinx.serialization.json.JsonObject

    @retrofit2.http.DELETE("integrations/fincas/spots/{spotId}/claim/{farmId}")
    suspend fun release(@Path("spotId") spotId: String, @Path("farmId") farmId: String): kotlinx.serialization.json.JsonObject

    /** Foto del dueño para su lugar (la primera es la portada en Inicio). */
    @retrofit2.http.Multipart
    @POST("integrations/fincas/spots/{spotId}/photos")
    suspend fun uploadOwnerPhoto(@Path("spotId") spotId: String,
                                 @retrofit2.http.Part photo: okhttp3.MultipartBody.Part,
                                 @retrofit2.http.Part("farmId") farmId: okhttp3.RequestBody): kotlinx.serialization.json.JsonObject

    @retrofit2.http.DELETE("integrations/fincas/spots/{spotId}/photos/{photoId}")
    suspend fun deleteOwnerPhoto(@Path("spotId") spotId: String, @Path("photoId") photoId: String,
                                 @retrofit2.http.Query("farmId") farmId: String): kotlinx.serialization.json.JsonObject

    @POST("integrations/fincas/spots/{spotId}/photos/{photoId}/cover")
    suspend fun setOwnerCover(@Path("spotId") spotId: String, @Path("photoId") photoId: String,
                              @Body body: ClaimBody): kotlinx.serialization.json.JsonObject

    @GET("integrations/fincas/spots/{spotId}/photos")
    suspend fun ownerPhotos(@Path("spotId") spotId: String): OwnerPhotos

    @GET("places/categories")
    suspend fun catalog(): CategoryCatalog

    // Perfil del negocio y horario por sede (servidor, 26 Nov 2026, igual que iOS).
    @GET("integrations/fincas/farms/{farmId}/profile")
    suspend fun farmProfile(@Path("farmId") farmId: String): FarmProfile

    @retrofit2.http.PUT("integrations/fincas/farms/{farmId}/profile")
    suspend fun saveFarmProfile(@Path("farmId") farmId: String, @Body body: FarmProfileBody): kotlinx.serialization.json.JsonObject

    /** Para el visitante y Etiquetas: el mismo perfil; el servidor cambia solo lo enviado (iOS saveDetails). */
    @retrofit2.http.PUT("integrations/fincas/farms/{farmId}/profile")
    suspend fun saveFarmDetails(@Path("farmId") farmId: String, @Body body: FarmDetailsBody): kotlinx.serialization.json.JsonObject

    @retrofit2.http.PUT("integrations/fincas/spots/{spotId}/hours")
    suspend fun saveSpotHours(@Path("spotId") spotId: String, @Body body: SpotHoursBody): kotlinx.serialization.json.JsonObject

    /** Público: descripción y horario. Nunca trae el WhatsApp. */
    @GET("integrations/fincas/spots/{spotId}/info")
    suspend fun spotInfo(@Path("spotId") spotId: String): SpotInfo

    /** Negocio · Entrada (Keyla, 3 Dic 2026): precio al llegar, sin reserva. */
    @retrofit2.http.PUT("integrations/fincas/spots/{spotId}/entry")
    suspend fun saveSpotEntry(@Path("spotId") spotId: String, @Body body: SpotEntryBody): kotlinx.serialization.json.JsonObject

    /** Negocio · Ubicación → Cómo llegar (iOS 5f2a600): punto de partida y pasos, para cualquier negocio. */
    @retrofit2.http.PUT("integrations/fincas/spots/{spotId}/how-to-get")
    suspend fun saveHowToGet(@Path("spotId") spotId: String, @Body body: HowToGetBody): kotlinx.serialization.json.JsonObject

    /** Negocio · Lugar turístico (Keyla, 3 Dic 2026): tipo y datos de la visita; no la entrada ni la descripción. */
    @retrofit2.http.PUT("integrations/fincas/spots/{spotId}/tourist")
    suspend fun saveSpotTourist(@Path("spotId") spotId: String, @Body body: SpotTouristBody): kotlinx.serialization.json.JsonObject

    // Ubicación (iOS saveSpotPlace, createAreaSpot, fetchCoverage; 2 Dic 2026).
    /** Mover el punto, la referencia o, sin local, cómo te encuentran. Solo cambia lo enviado. */
    @retrofit2.http.PUT("integrations/fincas/spots/{spotId}/place")
    suspend fun saveSpotPlace(@Path("spotId") spotId: String, @Body body: SpotPlaceBody): kotlinx.serialization.json.JsonObject

    /** «No tengo local físico»: un lugar sin punto en el mapa, en las ciudades donde atiende. */
    @POST("integrations/fincas/area-spots")
    suspend fun createAreaSpot(@Body body: AreaSpotBody): AreaSpotAnswer

    /** Ciudades (destinos) donde atiende un lugar sin local. */
    @GET("integrations/fincas/spots/{spotId}/coverage")
    suspend fun coverage(@Path("spotId") spotId: String): CoverageAnswer

    /** Buscador de destinos (iOS searchDestinations): mezcla destinos y lugares; `source` los distingue. */
    @GET("destinations")
    suspend fun searchDestinations(@retrofit2.http.Query("q") q: String, @retrofit2.http.Query("limit") limit: Int = 8): DestinationHits
}

/** Lo que no se manda queda igual: sin encodeDefaults, los null no viajan (iOS manda solo lo que cambia). */
@Serializable data class SpotPlaceBody(
    val farmId: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val reference: String? = null,
    val reachModes: List<String>? = null,
)
@Serializable data class AreaSpotBody(val farmId: String, val name: String, val destinationIds: List<String>)
@Serializable data class AreaSpotAnswer(val spot: AreaSpot)
@Serializable data class AreaSpot(val id: String, val name: String, val lat: Double = 0.0, val lng: Double = 0.0,
                                  val destinationId: String? = null)
@Serializable data class CoverageAnswer(val destinations: List<CoverageDestination> = emptyList())
/** Destino (distrito) donde atiende un negocio. */
@Serializable data class CoverageDestination(val id: String, val name: String? = null)
@Serializable data class DestinationHits(val items: List<DestinationHit> = emptyList())
@Serializable data class DestinationHit(val id: String, val name: String, val source: String? = null)

/** 0 = lunes … 6 = domingo; minutos desde medianoche (igual que iOS DayHours). */
@Serializable data class DayHours(val day: Int, val open: Boolean, val from: Int, val to: Int) {
    companion object {
        val names = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
        fun defaults() = (0..6).map { DayHours(it, it < 6, 8 * 60, 18 * 60) }
    }
}
@Serializable data class FarmProfile(
    val about: String? = null,
    val contact: String? = null,
    val hours: Map<String, List<DayHours>>? = null,
    /** «Para el visitante» y «Etiquetas» (iOS 2 Dic 2026); null = el servidor aún no los envía. */
    @SerialName("payment_methods") val paymentMethods: List<String>? = null,
    val tags: List<String>? = null,
    @SerialName("attendant_name") val attendantName: String? = null,
    @SerialName("attendant_note") val attendantNote: String? = null,
)
@Serializable data class FarmProfileBody(val about: String?, val contact: String?)
@Serializable data class SpotHoursBody(val farmId: String, val hours: List<DayHours>)
@Serializable data class SpotInfo(
    val about: String? = null,
    val hours: List<DayHours>? = null,
    /** Si este viajero guardó el lugar (botón Guardar de la ficha). */
    @SerialName("saved_by_me") val savedByMe: Boolean = false,
    /** Ficha del negocio (Mi negocio, 1 Dic 2026): formas de pago, etiquetas y quién atiende. */
    @SerialName("payment_methods") val paymentMethods: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val attendant: Attendant? = null,
    /** Dirección o referencia de la ubicación (Mi negocio · Ubicación). */
    val reference: String? = null,
    @SerialName("reach_modes") val reachModes: List<String> = emptyList(),
    /** Entrada que se paga al llegar (Keyla, 3 Dic 2026); null = el negocio no la indicó. */
    val entry: EntryInfo? = null,
    /** Negocio que también es lugar turístico (migración 056): su tipo («Mirador»); null = no lo es. */
    @SerialName("tourist_kind") val touristKind: String? = null,
) {
    @Serializable data class Attendant(
        val name: String? = null,
        val note: String? = null,
        @SerialName("reply_time") val replyTime: String? = null,
    )
}

/** Entrada de un negocio (spot.entry, iOS EntryInfo): tarifas que se pagan al llegar. */
@Serializable data class EntryInfo(
    val charges: Boolean = false,
    val rates: List<Rate> = emptyList(),
    val includes: List<String> = emptyList(),
) {
    @Serializable data class Rate(val name: String = "", val note: String? = null, val price: Double = 0.0)

    /** «Desde S/ 5» = la tarifa más baja mayor que cero; null si todas son 0. */
    val fromPrice: Double? get() = rates.map { it.price }.filter { it > 0 }.minOrNull()

    companion object {
        fun money(v: Double): String = if (v == 0.0) "Gratis" else String.format(java.util.Locale.US, "S/ %.2f", v)
    }
}

/** Textos del horario, iguales a iOS HoursSummary. */
object HoursSummary {
    private val short = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    fun time(minutes: Int): String {
        val h = minutes / 60; val m = minutes % 60
        val suffix = if (h < 12) "a. m." else "p. m."
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "%d:%02d %s".format(h12, m, suffix)
    }
    fun text(days: List<DayHours>): String {
        val open = days.sortedBy { it.day }.filter { it.open }
        if (open.isEmpty()) return "Cerrado todos los días"
        val groups = mutableListOf<Triple<Int, Int, DayHours>>()
        for (d in open) {
            val last = groups.lastOrNull()
            if (last != null && last.second == d.day - 1 && last.third.from == d.from && last.third.to == d.to)
                groups[groups.size - 1] = Triple(last.first, d.day, last.third)
            else groups.add(Triple(d.day, d.day, d))
        }
        if (open.size == 7 && groups.size == 1) return "Todos los días · ${time(groups[0].third.from)} – ${time(groups[0].third.to)}"
        return groups.joinToString(" · ") { g ->
            val ds = if (g.first == g.second) short[g.first] else "${short[g.first]}–${short[g.second]}"
            "$ds · ${time(g.third.from)} – ${time(g.third.to)}"
        }
    }
    private val lima = java.util.TimeZone.getTimeZone("America/Lima")
    /** Hoy, 0 = lunes, hora de Perú. */
    fun today(): Int = (java.util.Calendar.getInstance(lima).get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    private fun nowMinutes(): Int = java.util.Calendar.getInstance(lima).let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) }
    fun isOpenNow(h: List<DayHours>): Boolean {
        val d = h.firstOrNull { it.day == today() } ?: return false
        return d.open && nowMinutes() in d.from until d.to
    }
    fun nowText(h: List<DayHours>): String {
        val t = today(); val now = nowMinutes()
        h.firstOrNull { it.day == t }?.takeIf { it.open }?.let { d ->
            if (now < d.from) return "Cerrado ahora · abre ${time(d.from)}"
            if (now < d.to) return "Abierto ahora · cierra ${time(d.to)}"
        }
        for (i in 1..7) {
            val day = (t + i) % 7
            h.firstOrNull { it.day == day && it.open }?.let { d ->
                return "Cerrado ahora · abre ${if (i == 1) "mañana" else DayHours.names[day].lowercase()} ${time(d.from)}"
            }
        }
        return "Cerrado"
    }
}

@Serializable data class FarmCategoriesBody(val main: String, val secondary: List<String>)
@Serializable data class CategoryCatalog(val categories: List<CatalogCategory> = emptyList())
@Serializable data class CatalogCategory(val id: String, val name: String, val icon: String? = null)

/**
 * [restoreFarmIds]: negocios quitados con «Quitar negocio» que la persona vuelve a agregar a
 * propósito. Sin él, buddy-core no vuelve a vincular un negocio quitado (Keyla, 4 Dic 2026).
 */
@Serializable data class LinkBody(val firebaseToken: String, val restoreFarmIds: List<String>? = null)
@Serializable data class LinkAnswer(val links: List<LinkItem>? = null)
@Serializable data class LinkItem(val farmId: String? = null, val name: String? = null)
@Serializable data class FarmSpots(val spots: List<FarmSpot> = emptyList())
@Serializable data class FarmSpot(
    val id: String,
    val name: String,
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    @SerialName("no_place") val noPlace: Boolean? = null,
)
@Serializable data class FarmCategories(val main: String? = null, val secondary: List<String> = emptyList())

@Serializable data class OwnerPhotos(val photos: List<OwnerPhoto> = emptyList())
@Serializable data class OwnerPhoto(val id: String, val url: String, val position: Int = 0)
@Serializable data class ClaimBody(val farmId: String)

/** Lugares del negocio activo: spotId -> farmId. El mapa los usa para el modo dueño. */
object OwnerSpots {
    val map = kotlinx.coroutines.flow.MutableStateFlow<Map<String, String>>(emptyMap())
}

/** Lo que puede hacer el dueño en el panel de su lugar (iOS modo edición). */
data class OwnerActions(
    val onAddProduct: () -> Unit,
    val onAddPhoto: () -> Unit,
    /** url -> id de las fotos que subió el dueño (las únicas que puede quitar). */
    val ownerPhotoIds: Map<String, String> = emptyMap(),
    /** id de la portada actual (la primera). */
    val coverId: String? = null,
    val onRemovePhoto: (String) -> Unit = {},
    val onMakeCover: (String) -> Unit = {},
)

/** Para usar BusinessApi fuera de un ViewModel (el panel del mapa). */
@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface BusinessEntryPoint { fun businessApi(): BusinessApi }

/** JPEG de máx. 1600 px a 0.8, como iOS. */
object Jpeg {
    fun from(ctx: android.content.Context, uri: android.net.Uri): ByteArray {
        val src = ctx.contentResolver.openInputStream(uri).use { android.graphics.BitmapFactory.decodeStream(it) }
            ?: throw FincasAuth.FincasError("No pudimos leer la foto.")
        val scale = minOf(1f, 1600f / maxOf(src.width, src.height))
        val bmp = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
        return java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    }
}
