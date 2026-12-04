package com.buddy.app.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.Spacing
import com.buddy.app.features.profile.data.ApiUser
import com.buddy.app.features.profile.data.ApiUserSticker
import com.buddy.app.features.profile.data.ProfileApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class UserProfileViewModel @Inject constructor(
    private val api: ProfileApi,
) : ViewModel() {

    data class State(
        val user: ApiUser? = null,
        val isLoadingUser: Boolean = true,
        val stickers: List<ApiUserSticker> = emptyList(),
        val journeys: List<ApiJourney> = emptyList(),
        val shares: List<ApiPlaceCard> = emptyList(),
        /**
         * Si los trips llegaron DE VERDAD.
         *
         * Sin esto, `journeys.isEmpty()` es ambiguo: puede ser "no tiene
         * viajes" o "todavía no sé", y la cabecera pintaba las dos igual,
         * afirmando "0 trips" sobre alguien con siete. Es información falsa
         * sobre una persona real, y quien abra y cierre rápido se queda con
         * ella.
         */
        val tripsConocidos: Boolean = false,
        val loadFailed: Boolean = false,
    )

    var state by mutableStateOf(State())
        private set

    suspend fun cargar(travelerId: String) {
        if (state.user != null) return
        if (state.loadFailed) state = state.copy(isLoadingUser = true, loadFailed = false)
        withContext(Dispatchers.IO) {
            val user = async { runCatching { api.user(travelerId) }.getOrNull() }
            val stickers = async { runCatching { api.stickers(travelerId) }.getOrDefault(emptyList()) }
            val trips = async { runCatching { api.trips(travelerId) }.getOrNull() }
            val shares = async { runCatching { api.shares(travelerId).items }.getOrDefault(emptyList()) }

            val cargado = user.await()
            state = state.copy(
                user = cargado,
                isLoadingUser = false,
                loadFailed = cargado == null,
                stickers = stickers.await(),
                journeys = trips.await()?.items ?: emptyList(),
                tripsConocidos = trips.await() != null,
                shares = shares.await(),
            )
        }
    }

    /** «Ver N»: hasta 30 lugares que recomienda; null si no hubo señal. */
    suspend fun allShares(travelerId: String): List<ApiPlaceCard>? =
        runCatching { api.shares(travelerId, limit = 30).items }.getOrNull()
}

/**
 * Perfil público de otra persona — espejo de UserProfileView (iOS).
 *
 * El mismo perfil del tab Yo, en modo lectura. Deliberadamente la misma
 * disposición y los mismos componentes: quien ve el perfil de un buddy tiene
 * que reconocer de inmediato que está viendo "lo mismo que tengo yo", porque
 * eso es lo que le dice qué puede llegar a construir. Una pantalla distinta
 * rompería esa lectura.
 *
 * Lo que NO aparece es todo lo que es una acción sobre uno mismo: el menú de
 * cuenta, editar la bio, cambiar el avatar, "Añadir lugar" y el CTA de hacerse
 * buddy. Ver el perfil de alguien no ofrece nada que hacer sobre él salvo mirar
 * lo que aportó.
 */
@Composable
fun UserProfileScreen(
    travelerId: String,
    /** Nombre y avatar de donde se venía tocando. La cabecera los pinta
     *  mientras llega /users/:id, así que nunca sale gris — es la misma imagen
     *  y ya está en caché. */
    previewName: String? = null,
    previewAvatarUrl: String? = null,
    onBack: () -> Unit,
    /** Ya no se usa: el perfil propio se abre en modo vista (3 Dic 2026). Se quita con el OK de Keyla. */
    onOpenTrips: () -> Unit = {},
    /** Un lugar que recomienda: su ficha (la misma que desde Inicio). */
    onOpenPlace: (ApiPlaceCard) -> Unit = { com.buddy.app.features.place.PlaceNav.openPlace(it) },
    vm: UserProfileViewModel = hiltViewModel(),
    sessionVm: com.buddy.app.features.authentication.SessionViewModel = hiltViewModel(),
) {
    // Tu propio perfil también se abre aquí, en modo vista: como lo ven los demás (iOS
    // TravelerProfileView, Keyla 3 Dic 2026). Antes se cambiaba a la pantalla de Yo.
    val session by sessionVm.session.collectAsState()
    val isMe = session?.travelerId?.equals(travelerId, ignoreCase = true) == true

    LaunchedEffect(travelerId) { vm.cargar(travelerId) }
    val state = vm.state
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val nombre = com.buddy.app.features.community.CommunityLogic.capitalized(state.user?.fullName ?: previewName)
    var showAllShares by remember { mutableStateOf(false) }

    // Perfil de otro viajero como iOS TravelerProfileView (3 Dic 2026): el mismo encabezado que
    // Yo (foto que se abre en grande, nombre, desde cuándo viaja, estado y Seguir), «Lo que más
    // recomienda», sus lugares sin Recomendar ni borrar y sus fotos, que abren la Publicación.
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().background(BuddyColor.Canvas)
            .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.statusBars)
            .verticalScroll(rememberScrollState()).testTag("travelerProfile"),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        com.buddy.app.core.designsystem.components.CircleBackButton(
            onClick = onBack, label = "Volver", modifier = Modifier.padding(start = Spacing.edge, top = 8.dp))

        Box(Modifier.padding(horizontal = Spacing.edge)) {
            ProfileIdentityHeader(
                avatarUrl = state.user?.avatarUrl ?: previewAvatarUrl, name = nombre,
                subtitle = subtitleLine(state.user), followers = null, nameTestTag = "travelerName",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.user?.bio?.takeIf { it.isNotBlank() }?.let { ProfileStatusPill(it, Modifier.weight(1f, fill = false)) }
                    // Seguir: no en el propio perfil ni para invitados.
                    if (session?.isVerified == true && !isMe) com.buddy.app.features.community.FollowButton(travelerId, compact = true)
                }
            }
        }

        when {
            state.isLoadingUser -> Column(Modifier.padding(horizontal = Spacing.edge), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Box(Modifier.fillMaxWidth().height(158.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.SurfaceRaised))
                Box(Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(16.dp)).background(BuddyColor.SurfaceRaised))
            }
            state.loadFailed && state.user == null -> Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("No pudimos cargar este perfil", style = BuddyType.Callout, color = BuddyColor.InkMuted)
                Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).clickable { scope.launch { vm.cargar(travelerId) } },
                    contentAlignment = Alignment.Center) {
                    Text("Reintentar", style = BuddyType.FootnoteBold, color = BuddyColor.Ink,
                         modifier = Modifier.background(BuddyColor.Surface, RoundedCornerShape(50)).padding(horizontal = Spacing.lg, vertical = 10.dp))
                }
            }
            else -> {
                ProfileTopCategoriesRow("Lo que más recomienda", YoLogic.topCategories(state.shares),
                                        Modifier.padding(horizontal = Spacing.edge))
                // Como «Lugares que recomiendas» en Yo, sin la tarjeta Recomendar.
                if (state.shares.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    ProfileSectionHeader("RECOMENDACIONES", "Lugares que recomienda") {
                        if (state.shares.size > 1) com.buddy.app.features.community.SeeAllPill(
                            onClick = { showAllShares = true },
                            label = "Ver los ${state.shares.size} lugares que recomienda", title = "Ver ${state.shares.size}")
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = Spacing.edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.shares, key = { it.id }) { lugar ->
                            RecommendedPlaceTile(lugar, Modifier.width(168.dp), loading = false, onOpen = { onOpenPlace(lugar) }, onLongPress = null)
                        }
                    }
                }
                // La misma grilla de fotos que Yo. Estándar de publicaciones: todo abre Publicación.
                if (state.journeys.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    ProfileSectionHeader(null, "Fotos")
                    ProfileTripsGrid(
                        journeys = state.journeys, currentTrip = null, limit = null, onAdd = null, onCancelTrip = {},
                        onOpen = { j ->
                            val autor = j.users?.takeIf { it.fullName != null }
                                ?: com.buddy.app.core.data.model.ApiUserRef(travelerId, state.user?.fullName ?: previewName,
                                                                           state.user?.avatarUrl ?: previewAvatarUrl)
                            com.buddy.app.features.community.CommunityNav.openPost(j.copy(users = autor))
                        },
                        onDelete = null,
                        thumb = { TripThumb(it) },
                    )
                }
                if (state.shares.isEmpty() && state.journeys.isEmpty()) {
                    Estado("Todavía no ha publicado nada.")
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
    // «Ver N»: todos sus lugares, por ciudad, encima del perfil (iOS MySharesView isMine: false).
    if (showAllShares) {
        androidx.activity.compose.BackHandler { showAllShares = false }
        MySharesScreen(
            load = { vm.allShares(travelerId) }, openingId = null, canDelete = false,
            onBack = { showAllShares = false }, onOpen = onOpenPlace, onRecommend = {},
            onDelete = { _, done -> done(false) }, isMine = false,
        )
    }
    }
}

/** «Buddy en Villa Rica» o, si no es buddy, desde cuándo viaja (iOS subtitleLine). */
private fun subtitleLine(user: ApiUser?): String? {
    user?.buddyProfile?.let { bp -> return bp.destination?.name?.let { "Buddy en $it" } ?: "Buddy" }
    return user?.memberSince?.let { mesDeAlta(it) }?.let { "Viajando desde ${it.lowercase()}" }
}

@Composable
private fun Estado(texto: String) {
    Text(
        texto,
        style = BuddyType.Callout, color = BuddyColor.InkMuted, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.xxl),
    )
}

private val formatoMes = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "PE"))

private fun mesDeAlta(iso: String): String? = runCatching {
    OffsetDateTime.parse(iso).format(formatoMes).replaceFirstChar { it.uppercaseChar() }
}.getOrNull()
