package com.buddy.app.features.place

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.ApiUserRef
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.features.businesschat.BusinessChatTarget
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
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/** Ficha de un lugar: lo que la página pide y el resto de la app no (iOS APIClient+Business). */
interface PlaceApi {
    /** Ficha completa de un lugar turístico; `info` nulo si Buddy aún no la llenó. */
    @GET("places/{id}/visit-info")
    suspend fun visitInfo(@Path("id") spotId: String): VisitInfoResponse

    /** Negocios que activaron «Lugar turístico» (migración 056). */
    @GET("places/tourist-businesses")
    suspend fun touristBusinesses(): TouristBusinessesPage

    /** Una publicación por su id (iOS fetchJourney): la abre una foto de viajero. */
    @GET("journeys/{id}")
    suspend fun journey(@Path("id") id: String): ApiJourney

    /** Guardar o quitar un lugar (solo cuentas verificadas). Idempotente. */
    @PUT("integrations/fincas/spots/{id}/save")
    suspend fun saveSpot(@Path("id") spotId: String): SpotSaveAnswer

    @DELETE("integrations/fincas/spots/{id}/save")
    suspend fun unsaveSpot(@Path("id") spotId: String): SpotSaveAnswer

    /** Productos guardados (Yo · Guardados): una copia corta, sin llamar a fincas. */
    @GET("places/saved-products")
    suspend fun savedProducts(): SavedProductsPage

    @PUT("places/products/{id}/save")
    suspend fun saveProduct(@Path("id") productId: String, @Body body: SaveProductBody): kotlinx.serialization.json.JsonObject

    @DELETE("places/products/{id}/save")
    suspend fun unsaveProduct(@Path("id") productId: String): kotlinx.serialization.json.JsonObject

    /** Yo · Guardados: lugares guardados con «Guardar». */
    @GET("places/saved")
    suspend fun savedPlaces(@retrofit2.http.Query("limit") limit: Int = 30): com.buddy.app.core.data.model.ApiPlaceCardsResponse

    /** Yo · Guardados: publicaciones guardadas en Comunidad. */
    @GET("trips/saved")
    suspend fun savedTrips(@retrofit2.http.Query("limit") limit: Int = 30): SavedTripsPage
}

@Serializable data class SavedTripsPage(val items: List<ApiJourney> = emptyList())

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
    /** Punto de partida de «Cómo llegar» (migración 057, iOS 4 Dic 2026). */
    @SerialName("start_point") val startPoint: String? = null,
) {
    val hasFacts: Boolean get() = entryFee != null || walkMinutes != null || difficulty != null || bestTime != null

    /** La señal solo se muestra en un Lugar turístico (iOS withoutSignal). */
    val withoutSignal: VisitInfo get() = copy(hasSignal = null)

    companion object { val Empty = VisitInfo() }

    /** Entrada gratis: el texto dice «Gratis» o «Libre» (iOS VisitInfo.isFree). */
    val isFree: Boolean get() {
        val f = entryFee?.let { com.buddy.app.features.home.inicio.InicioRowsLogic.fold(it) } ?: return false
        return f.contains("gratis") || f.contains("libre")
    }
}

/** GET /places/tourist-businesses: negocios con «Lugar turístico» activado y su tipo. */
@Serializable data class TouristBusinessesPage(val items: List<Item> = emptyList()) {
    @Serializable data class Item(val id: String, val kind: String)
}

/**
 * Negocios que también son lugar turístico (iOS fetchTouristBusinesses, Keyla 3 Dic 2026):
 * id en minúsculas → tipo («Mirador»). Inicio los suma a «Lugares turísticos» con su tipo.
 */
object TouristBusinesses {
    var kinds by mutableStateOf<Map<String, String>>(emptyMap()); private set

    /** Si falla se queda lo último que se supo (vacío al principio). */
    suspend fun load(services: PlaceServices) {
        runCatching { services.place.touristBusinesses() }.onSuccess { page ->
            kinds = page.items.associate { it.id.lowercase() to it.kind }
        }
    }

    fun kind(spotId: String): String? = kinds[spotId.lowercase()]
}

@Serializable
data class VisitStep(
    val title: String,
    val detail: String? = null,
    /** Ubicación → Cómo llegar (iOS, Keyla 3 Dic 2026): a_pie | mototaxi | auto | bus,
     *  minutos y costo aproximado. */
    val mode: String? = null,
    val minutes: Int? = null,
    val cost: Double? = null,
) {
    /** Línea gris bajo el paso: «Mototaxi · 10 min · S/ 5 aprox.»; los pasos viejos muestran su detalle. */
    val summary: String? get() {
        val parts = buildList {
            mode?.let { add(modeLabel(it)) }
            minutes?.let { add("$it min") }
            cost?.let { c -> add("S/ ${if (c == Math.rint(c)) c.toLong().toString() else String.format(java.util.Locale.US, "%.2f", c)} aprox.") }
        }
        return if (parts.isEmpty()) detail else parts.joinToString(" · ")
    }

    companion object {
        val Modes = listOf("a_pie" to "A pie", "mototaxi" to "Mototaxi", "auto" to "Auto", "bus" to "Bus")
        fun modeLabel(m: String): String =
            Modes.firstOrNull { it.first == m }?.second ?: m.replaceFirstChar { it.titlecase(java.util.Locale.ROOT) }
    }
}

@Serializable data class SpotSaveAnswer(@SerialName("saved_by_me") val savedByMe: Boolean = false)

/** iOS SavedProduct: lo que guarda el servidor de un producto (nombre, precio, foto, negocio). */
@Serializable
data class SavedProduct(
    val productId: String,
    val spotId: String? = null,
    val name: String,
    val price: String? = null,
    val imageUrl: String? = null,
    val businessName: String? = null,
)
@Serializable data class SavedProductsPage(val items: List<SavedProduct> = emptyList())
@Serializable data class SaveProductBody(
    val spotId: String? = null, val name: String, val price: String? = null,
    val imageUrl: String? = null, val businessName: String? = null,
)

/** Acceso a la lista de lugares del Home (iOS SpotsStore.shared) desde las fichas. */
@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface PlaceSpotsEntryPoint {
    fun spots(): com.buddy.app.features.home.data.SpotsRepository
}

object PlaceSpots {
    /** Los lugares de la zona que ya cargó Inicio (sin red: se usa lo guardado). */
    fun flow(ctx: Context): kotlinx.coroutines.flow.StateFlow<List<ApiPlaceCard>> =
        dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, PlaceSpotsEntryPoint::class.java).spots().spots
}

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

    /** Pide la información pública del lugar; de paso, si este viajero lo guardó. */
    suspend fun load(services: PlaceServices, spotId: String): com.buddy.app.features.business.SpotInfo? {
        val id = spotId.lowercase()
        return runCatching { services.business.spotInfo(id) }.onSuccess { saved[id] = it.savedByMe }.getOrNull()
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
 * Productos guardados (iOS SavedProductsStore): el botón Guardar del detalle de producto.
 * Cambia al instante y vuelve atrás si el servidor falla.
 */
object SavedProducts {
    private val items = mutableStateListOf<SavedProduct>()
    var loaded by mutableStateOf(false); private set

    /** Lo guardado, lo más nuevo primero (Yo · Guardados). */
    val all: List<SavedProduct> get() = items

    fun isSaved(productId: String): Boolean = items.any { it.productId == productId }

    suspend fun load(services: PlaceServices) {
        runCatching { services.place.savedProducts().items }.onSuccess { items.clear(); items.addAll(it); loaded = true }
    }

    /** true si el servidor lo confirmó; si no, deja la lista como estaba. */
    suspend fun toggle(services: PlaceServices, p: SavedProduct): Boolean {
        val was = isSaved(p.productId)
        val before = items.toList()
        if (was) items.removeAll { it.productId == p.productId } else items.add(0, p)
        val ok = runCatching {
            if (was) services.place.unsaveProduct(p.productId)
            else services.place.saveProduct(p.productId, SaveProductBody(p.spotId, p.name, p.price, p.imageUrl, p.businessName))
        }.isSuccess
        if (!ok) { items.clear(); items.addAll(before) }
        return ok
    }

    /** Al cerrar sesión: lo guardado es de otra persona. */
    fun clear() { items.clear(); loaded = false }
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
 * Las páginas de un lugar como capas sobre la app, sin barra de pestañas, apiladas como la
 * navegación de iOS: ficha turística o del negocio, «Ver N», detalle de producto, pedir
 * reserva, el chat con el negocio y la Publicación. Volver quita la de arriba. Las dibuja
 * BuddyNavHost.
 */
object PlaceNav {
    data class CommunityRoute(val spotId: String, val placeName: String, val canUpload: Boolean)
    data class ProductRoute(val card: ApiPlaceCard, val product: FincasProduct, val presId: String? = null)
    data class ReserveRoute(
        val card: ApiPlaceCard, val product: FincasProduct, val pres: FincasProduct.Presentation,
        /** Solo desde «Transporte»: ruta, ida y vuelta y regreso (tablero «Transporte · 1. Pedir reserva»). */
        val trip: TransportLogic.Trip? = null,
    )

    /** «Transporte · Para llegar a X» (iOS TransportListView): los negocios de transporte de la zona
     *  y la visita del lugar (señal y pasos para llegar). */
    data class TransportRoute(val placeName: String, val businesses: List<ApiPlaceCard>, val visit: VisitInfo?)

    /** Editores del dueño de la sede principal (iOS «Negocio · Entrada» y «Negocio · Lugar
     *  turístico»). [onSaved]: el panel vuelve a leer sus resúmenes. */
    data class OwnerEditorRoute(val farmId: String, val spotId: String, val businessName: String,
                                val onSaved: () -> Unit = {})

    /** Ubicación → Cómo llegar (iOS 5f2a600): [lat]/[lng] del punto, para el mapa pequeño de «Así lo verán». */
    data class HowToGetRoute(val farmId: String, val spotId: String, val businessName: String,
                             val lat: Double? = null, val lng: Double? = null, val onSaved: () -> Unit = {})

    /** Un paso de «Cómo llegar»: [number] 1…5, [step] null = paso nuevo; [onSave] lo devuelve al editor. */
    data class HowToGetStepRoute(val businessName: String, val number: Int, val step: VisitStep?,
                                 val onSave: (VisitStep) -> Unit)

    /** Una sección del panel «Mi negocio» a pantalla completa (iOS BusinessProfileEditor.section, 2 Dic 2026). */
    data class BusinessSectionRoute(val farmId: String, val businessName: String,
                                    val section: com.buddy.app.features.business.BusinessSection)

    /** El horario de una ubicación (iOS locationBody): desde Horario o desde el paso del panel. */
    data class BusinessHoursRoute(val farmId: String, val spotId: String, val spotName: String, val businessName: String)

    /** Mi negocio → Ubicación: una ubicación con punto (iOS BusinessLocationMapScreen), la de «Sin local
     *  físico» (iOS BusinessNoPlaceScreen) o «Agregar ubicación» en 2 pasos (iOS BusinessLocationPicker).
     *  [spotId] solo para la ubicación con punto. */
    data class BusinessLocationRoute(val farmId: String, val businessName: String, val spotId: String = "")

    sealed interface Screen {
        data class Tourist(val card: ApiPlaceCard) : Screen
        data class Business(val card: ApiPlaceCard) : Screen
        data class Products(val card: ApiPlaceCard) : Screen
        data class Product(val route: ProductRoute) : Screen
        data class Reserve(val route: ReserveRoute) : Screen
        data class Chat(val target: BusinessChatTarget) : Screen
        data class Community(val route: CommunityRoute) : Screen
        /** La página Publicación: en la misma pila, así un lugar abierto desde ella queda
         *  encima y volver regresa a la publicación (iOS NavigationStack). */
        data class Post(val route: com.buddy.app.features.community.CommunityNav.PostRoute) : Screen
        /** El perfil de otro viajero: también en la pila, así perfil, publicación y lugar se
         *  abren en cualquier orden y volver regresa siempre a la anterior. */
        data class Traveler(val id: String, val name: String? = null, val avatarUrl: String? = null) : Screen
        /** El mapa del destino (iOS TripDetailView). En la pila: un negocio tocado en el mapa abre
         *  su página encima, y volver regresa al mapa como estaba. */
        data class Map(val route: MapRoute) : Screen
        /** El mapa con UN lugar ya elegido (iOS PlaceFocusMapScreen): lo abre el mapa pequeño de
         *  «Cómo llegar»; volver o su tarjeta regresan a la ficha. */
        data class FocusMap(val card: ApiPlaceCard) : Screen
        /** «¿Necesitas transporte?»: los servicios de transporte con «Pedir reserva» (iOS 041729a). */
        data class Transport(val route: TransportRoute) : Screen
        /** Mi negocio → Entrada / Lugar turístico: a pantalla completa, sin la barra de pestañas. */
        data class BusinessEntry(val route: OwnerEditorRoute) : Screen
        data class BusinessTourist(val route: OwnerEditorRoute) : Screen
        /** Ubicación → Cómo llegar y su pantalla de un paso (iOS 5f2a600). */
        data class BusinessHowToGet(val route: HowToGetRoute) : Screen
        data class BusinessHowToGetStep(val route: HowToGetStepRoute) : Screen
        /** Mi negocio → Ubicación, Fotos, Descripción y categoría, Horario, Para el visitante,
         *  Etiquetas o WhatsApp privado. */
        data class BusinessSection(val route: BusinessSectionRoute) : Screen
        data class BusinessHours(val route: BusinessHoursRoute) : Screen
        data class BusinessLocationMap(val route: BusinessLocationRoute) : Screen
        data class BusinessNoPlace(val route: BusinessLocationRoute) : Screen
        data class BusinessAddLocation(val route: BusinessLocationRoute) : Screen
    }

    /** [spotId]: el lugar ya elegido al abrir (el dueño que edita, Recomendar); [spot] su tarjeta
     *  por si no tiene pin. [recommend]: abierto desde «Recomendar», Fotos primero. */
    data class MapRoute(
        val journey: com.buddy.app.core.data.model.ApiJourney,
        val spotId: String? = null,
        val spot: com.buddy.app.features.trips.map.ApiGuideSpot? = null,
        val recommend: Boolean = false,
    )

    val stack = mutableStateListOf<Screen>()
    val isOpen: Boolean get() = stack.isNotEmpty()

    /** Sube al publicar fotos de viajeros: las fichas y «Ver N» vuelven a pedir la galería. */
    var galleryVersion by mutableIntStateOf(0); private set
    fun galleryChanged() { galleryVersion++ }

    /** Un doble toque no abre la misma página dos veces. */
    fun open(screen: Screen) { if (stack.lastOrNull() != screen) stack.add(screen) }
    /** Miradores, naturaleza y plaza abren su ficha turística; los negocios, la suya (iOS PlaceDestination). */
    fun openPlace(card: ApiPlaceCard) =
        open(if (TouristPlaceLogic.isTourist(card)) Screen.Tourist(card) else Screen.Business(card))
    fun openTourist(card: ApiPlaceCard) = open(Screen.Tourist(card))
    fun openBusiness(card: ApiPlaceCard) = open(Screen.Business(card))
    fun openProduct(card: ApiPlaceCard, product: FincasProduct, presId: String? = null) =
        open(Screen.Product(ProductRoute(card, product, presId)))
    fun openCommunity(route: CommunityRoute) = open(Screen.Community(route))
    fun openChat(target: BusinessChatTarget) = open(Screen.Chat(target))

    fun openMap(route: MapRoute) = open(Screen.Map(route))

    /** El mapa entero de un destino (una ciudad, «Ver todo»). */
    fun openDestination(destId: String, name: String, lat: Double? = null, lng: Double? = null) = openMap(MapRoute(
        com.buddy.app.core.data.model.ApiJourney(
            id = destId, title = name, status = "active",
            destination = com.buddy.app.core.data.model.ApiDestinationRef(id = destId, name = name, city = name, lat = lat, lng = lng),
            destinationId = destId,
        )))

    /** El mapa del destino de un lugar con ese lugar ya elegido (su panel). */
    fun openSpotOnMap(card: ApiPlaceCard, recommend: Boolean = false) {
        val destId = card.destinationId ?: return
        val name = card.destinationName ?: card.name
        val spotId = card.id.takeIf { it != destId }
        openMap(MapRoute(
            journey = com.buddy.app.core.data.model.ApiJourney(
                id = card.id, title = name, status = "active",
                destination = com.buddy.app.core.data.model.ApiDestinationRef(id = destId, name = name, city = name, lat = card.lat, lng = card.lng),
                destinationId = destId,
            ),
            spotId = spotId,
            spot = spotId?.let {
                com.buddy.app.features.trips.map.ApiGuideSpot(id = card.id, name = card.name, lat = card.lat ?: 0.0, lng = card.lng ?: 0.0,
                    coverUrl = card.coverUrl, destinationId = destId)
            },
            recommend = recommend,
        ))
    }
    fun openTraveler(id: String, name: String? = null, avatarUrl: String? = null) = open(Screen.Traveler(id, name, avatarUrl))
    fun back() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
    fun closeAll() = stack.clear()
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
