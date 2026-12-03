package com.buddy.app.features.community

import com.buddy.app.features.place.PlaceNav
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.buddy.app.core.data.model.ApiJourney
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Comentarios en trips (migración 047) y seguir a viajeros (migración 046), igual
// que iOS APIClient+Business: GET/POST /trips/:id/comments, DELETE /trips/comments/:id,
// POST /trips/comments/:id/report, PUT /trips/block/:travelerId,
// GET /travelers/me/following, PUT/DELETE /travelers/:id/follow.

interface CommunityApi {
    @GET("trips/{id}/comments") suspend fun comments(@Path("id") tripId: String): TripCommentsPage
    @POST("trips/{id}/comments") suspend fun postComment(@Path("id") tripId: String, @Body body: NewTripComment): CreatedId
    @DELETE("trips/comments/{id}") suspend fun deleteComment(@Path("id") id: String): Response<Unit>
    @POST("trips/comments/{id}/report") suspend fun report(@Path("id") id: String, @Body body: CommentReport): Response<Unit>
    @PUT("trips/block/{id}") suspend fun block(@Path("id") travelerId: String): Response<Unit>
    @GET("travelers/me/following") suspend fun following(): FollowingResponse
    @PUT("travelers/{id}/follow") suspend fun follow(@Path("id") travelerId: String): Response<Unit>
    @DELETE("travelers/{id}/follow") suspend fun unfollow(@Path("id") travelerId: String): Response<Unit>
}

@Serializable
data class TripComment(
    val id: String,
    @SerialName("parent_id") val parentId: String? = null,
    val body: String = "",
    @SerialName("created_at") val createdAt: String = "",
    val author: Author = Author(""),
    @SerialName("is_trip_author") val isTripAuthor: Boolean = false,
    @SerialName("can_delete") val canDelete: Boolean = false,
) {
    @Serializable
    data class Author(
        val id: String,
        @SerialName("full_name") val fullName: String? = null,
        @SerialName("avatar_url") val avatarUrl: String? = null,
    )
}

@Serializable data class TripCommentsPage(val items: List<TripComment> = emptyList())
@Serializable data class NewTripComment(val body: String, @SerialName("parent_id") val parentId: String? = null)
@Serializable data class CreatedId(val id: String? = null)
@Serializable data class CommentReport(val reason: String)
@Serializable data class FollowingResponse(val ids: List<String> = emptyList(), val followers: Int? = null)

/** La API de Comunidad con el Retrofit de la app (con la sesión), sin ViewModel. */
fun communityApi(ctx: Context): CommunityApi =
    dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, TripReactionsEntryPoint::class.java)
        .retrofit().create(CommunityApi::class.java)

/** Mi sesión: verificada (puede comentar, seguir, guardar) y mi id. */
suspend fun mySession(ctx: Context) =
    dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, TripReactionsEntryPoint::class.java)
        .sessionStore().current()

/**
 * A quién sigo (iOS FollowStore). Cambia al instante y vuelve atrás si falla.
 */
object FollowStore {
    private val ids = mutableStateMapOf<String, Boolean>()
    var loaded by mutableStateOf(false); private set
    /** Cuántos me siguen (Yo · Tu perfil). null si el servidor no lo envía. */
    var followers by mutableStateOf<Int?>(null); private set

    suspend fun load(ctx: Context) {
        if (mySession(ctx)?.isVerified != true) { ids.clear(); loaded = true; return }
        runCatching { communityApi(ctx).following() }.onSuccess { r ->
            ids.clear(); r.ids.forEach { ids[it.lowercase()] = true }
            followers = r.followers
        }
        loaded = true
    }

    fun isFollowing(id: String): Boolean = ids[id.lowercase()] == true

    /** true si el servidor lo guardó. */
    suspend fun toggle(ctx: Context, id: String): Boolean {
        val key = id.lowercase()
        val was = isFollowing(key)
        if (was) ids.remove(key) else ids[key] = true
        return runCatching {
            val api = communityApi(ctx)
            val r = if (was) api.unfollow(key) else api.follow(key)
            check(r.isSuccessful) { "HTTP ${r.code()}" }
        }.fold(onSuccess = { true }, onFailure = {
            if (was) ids[key] = true else ids.remove(key)
            false
        })
    }

    /** Al cerrar sesión: lo guardado es de otra persona. */
    fun clear() { ids.clear(); loaded = false; followers = null }
}

/** Comentarios visibles por trip, para que la tarjeta muestre el número al volver. */
object CommentCounts {
    private val counts = mutableStateMapOf<String, Int>()
    fun of(j: ApiJourney): Int = counts[j.id] ?: j.commentsCount ?: 0
    fun set(id: String, n: Int) { counts[id] = n }
}

/**
 * «Comunidad · Publicación» y «Comunidad · Ciudad» como capas encima de la app,
 * sin barra de pestañas (iOS .hidesBuddyTabBar). Estándar de publicaciones (Keyla,
 * 1 Dic 2026): todo trip abre esta misma página, desde cualquier pantalla.
 */
object CommunityNav {
    /** [spotCard]: el lugar ya conocido (Yo); GET /journeys/:id trae spot_id pero no `spot` (iOS TripPostRoute). */
    data class PostRoute(val journey: ApiJourney, val comments: Boolean = false,
                         val spotCard: com.buddy.app.core.data.model.ApiPlaceCard? = null)
    data class CityRoute(val name: String, val journeys: List<ApiJourney>)

    var city by mutableStateOf<CityRoute?>(null); private set

    /** La Publicación de arriba, si la página de arriba es una. Vive en la pila de PlaceNav:
     *  un lugar abierto desde ella queda encima y volver regresa a ella (como iOS). */
    val post: PostRoute? get() = (PlaceNav.stack.lastOrNull() as? PlaceNav.Screen.Post)?.route

    fun openPost(j: ApiJourney, comments: Boolean = false, spotCard: com.buddy.app.core.data.model.ApiPlaceCard? = null) =
        PlaceNav.open(PlaceNav.Screen.Post(PostRoute(j, comments, spotCard)))
    fun closePost() { if (PlaceNav.stack.lastOrNull() is PlaceNav.Screen.Post) PlaceNav.back() }
    fun openCity(name: String, journeys: List<ApiJourney>) { city = CityRoute(name, journeys) }
    fun closeCity() { city = null }
}

/** Mi sesión como estado: cambia al iniciar o cerrar sesión. */
@androidx.compose.runtime.Composable
fun rememberMySession(): androidx.compose.runtime.State<com.buddy.app.core.data.TravelerSession?> {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = androidx.compose.runtime.remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, TripReactionsEntryPoint::class.java).sessionStore()
    }
    return store.session.collectAsState(initial = null)
}
