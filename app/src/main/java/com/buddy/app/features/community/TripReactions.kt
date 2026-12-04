package com.buddy.app.features.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.buddy.app.core.data.SessionStore
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

// Me gusta y Guardar en trips de Comunidad (Keyla, 29 Nov 2026), igual que iOS
// TripReactionStore: un estado por trip para tarjeta, visor y Guardados; cambia
// al instante y vuelve atrás si el servidor falla.

interface TripReactionsApi {
    @PUT("trips/{id}/{kind}") suspend fun add(@Path("id") id: String, @Path("kind") kind: String): ReactionState
    @DELETE("trips/{id}/{kind}") suspend fun remove(@Path("id") id: String, @Path("kind") kind: String): ReactionState
}

@Serializable
data class ReactionState(
    @SerialName("likes_count") val likesCount: Int = 0,
    @SerialName("liked_by_me") val likedByMe: Boolean = false,
    @SerialName("saved_by_me") val savedByMe: Boolean = false,
)


@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface TripReactionsEntryPoint {
    fun retrofit(): Retrofit
    fun sessionStore(): SessionStore
}

object TripReactionStore {
    data class State(val liked: Boolean = false, val count: Int = 0, val saved: Boolean = false)

    private val states = mutableStateMapOf<String, State>()
    private val pending = mutableSetOf<String>()
    /** Sube al guardar o quitar: Guardados se recarga. */
    var savedVersion by mutableIntStateOf(0); private set
    var notice by mutableStateOf<String?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun api(ctx: android.content.Context): TripReactionsApi =
        dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, TripReactionsEntryPoint::class.java)
            .retrofit().create(TripReactionsApi::class.java)

    fun state(j: ApiJourney): State =
        states[j.id] ?: State(j.likedByMe ?: false, j.likesCount ?: 0, j.savedByMe ?: false)

    fun seed(list: List<ApiJourney>) {
        list.filter { it.id !in pending && (it.likedByMe != null || it.savedByMe != null) }
            .forEach { states[it.id] = State(it.likedByMe ?: false, it.likesCount ?: 0, it.savedByMe ?: false) }
    }

    fun toggle(ctx: android.content.Context, j: ApiJourney, kind: String) {
        val before = state(j)
        val after = if (kind == "like") before.copy(liked = !before.liked, count = (before.count + if (before.liked) -1 else 1).coerceAtLeast(0))
                    else before.copy(saved = !before.saved)
        states[j.id] = after
        pending += j.id
        val on = if (kind == "like") after.liked else after.saved
        val api = api(ctx)
        scope.launch {
            runCatching { if (on) api.add(j.id, kind) else api.remove(j.id, kind) }
                .onSuccess { r ->
                    states[j.id] = State(r.likedByMe, r.likesCount, r.savedByMe)
                    if (kind == "save") savedVersion++
                }
                .onFailure { e ->
                    states[j.id] = before
                    notice = CommunityLogic.failureText("No pudimos guardar tu cambio.", e)
                }
            pending -= j.id
        }
    }
}

/** Corazón con número ("Guardar" se quitó el 29 Nov 2026 a pedido de Keyla). `onDark` para el visor (fondo negro). */
@Composable
fun TripReactionButtons(j: ApiJourney, onDark: Boolean = false, alwaysShowCount: Boolean = false) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = TripReactionStore.state(j)
    var askSignIn by remember { mutableStateOf(false) }
    var acted by remember { mutableStateOf(false) }
    val tint = if (onDark) Color.White else BuddyColor.Ink
    val session = remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, TripReactionsEntryPoint::class.java).sessionStore()
    }
    fun act(kind: String) {
        scope.launch {
            // Invitados: primero iniciar sesión (el servidor exige cuenta verificada).
            if (session.current()?.isVerified != true) { askSignIn = true; return@launch }
            acted = true
            TripReactionStore.toggle(ctx, j, kind)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (onDark) 14.dp else 0.dp)) {
        Row(
            Modifier.defaultMinSize(minWidth = 36.dp, minHeight = 48.dp).clickable(role = androidx.compose.ui.semantics.Role.Button) { act("like") }
                .semantics { contentDescription = (if (s.liked) "Quitar me gusta" else "Me gusta") + ", ${s.count} me gusta" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(if (s.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, null,
                tint = if (s.liked) Color(0xFFFF3040) else tint, /* rojo (Keyla, 29 Nov 2026) */ modifier = Modifier.size(if (onDark) 26.dp else 20.dp))
            // El número aunque sea 0 en Recientes y en la publicación (como el diseño).
            if (s.count > 0 || alwaysShowCount) Text("${s.count}", style = if (onDark) BuddyType.Subhead else BuddyType.FootnoteBold, color = tint)
        }
    }
    if (askSignIn) {
        val sessionVm: com.buddy.app.features.authentication.SessionViewModel = hiltViewModel()
        AlertDialog(
            onDismissRequest = { askSignIn = false },
            containerColor = Color.White,
            title = { Text("Guarda las publicaciones que te inspiran") },
            text = { Text("Para dar me gusta y guardar publicaciones necesitamos saber quién eres.") },
            confirmButton = { TextButton(onClick = { askSignIn = false; sessionVm.signInWithGoogle(ctx) }) { Text("Continuar con Google", color = BuddyColor.Brand) } },
            dismissButton = { TextButton(onClick = { askSignIn = false }) { Text("Ahora no") } },
        )
    }
    val n = TripReactionStore.notice
    if (acted && n != null) {
        AlertDialog(
            onDismissRequest = { TripReactionStore.notice = null; acted = false },
            containerColor = Color.White,
            text = { Text(n) },
            confirmButton = { TextButton(onClick = { TripReactionStore.notice = null; acted = false }) { Text("OK", color = BuddyColor.Brand) } },
        )
    }
}
