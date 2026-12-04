package com.buddy.app.features.profile

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.Radius
import com.buddy.app.core.designsystem.Spacing
import com.buddy.app.core.designsystem.components.BuddyTextField
import com.buddy.app.features.authentication.SessionViewModel
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Espejo 1:1 de YoView (iOS): header "TU PERFIL / Tu historia." + menú ⋯
 * (Cerrar sesión / Eliminar mi cuenta), profileHeader (avatar + metaLine +
 * "Viajando desde"), bio editable inline, fila/CTA de Buddy, STICKERS con
 * slots punteados y TRIPS en grid 3 col con celdas fantasma.
 * Guests ven la invitación "Tu historia viaja contigo".
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun YoScreen(
    modifier: Modifier = Modifier,
    onOpenTrips: () -> Unit = {},
    /** Abre la ficha de un lugar que recomiendo, en el mapa de su destino. */
    onOpenPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = {},
    /** Lugar elegido para recomendar: su ficha abre en Fotos con "Añadir foto". */
    onRecommendPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = onOpenPlace,
    /** El editor de fotos del lugar recién elegido — el mismo del tab Tu trip. */
    onOpenBook: (ApiJourney, Int, Boolean) -> Unit = { _, _, _ -> },
    /** "Editar trip": abre el editor del trip en curso (Agregar · Guardar · Publicar). */
    onOpenTripEditor: (ApiJourney) -> Unit = {},
    viewModel: YoViewModel = hiltViewModel(),
    sessionViewModel: SessionViewModel = hiltViewModel(),
    // El MISMO ViewModel que usa el tab Tu trip (scope de Activity): añadir un
    // lugar es el mismo flujo, y duplicarlo aquí serían dos búsquedas y dos
    // estados que se contradicen.
    tripsViewModel: com.buddy.app.features.trips.TripsViewModel = hiltViewModel(),
) {
    val tripsState by tripsViewModel.state.collectAsState()
    var shareLugarStep by remember { mutableStateOf(com.buddy.app.features.trips.ShareLugarStep.Choose) }
    val locationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants -> if (grants.values.any { it }) tripsViewModel.shareCurrentLocation() }
    // Elegir un lugar lleva a su FICHA (el mapa), donde vive "Añadir foto".
    // No se creó nada todavía: publicar esa foto es lo que crea la
    // recomendación.
    androidx.compose.runtime.LaunchedEffect(tripsState.lugarElegido) {
        tripsState.lugarElegido?.let { spot ->
            onRecommendPlace(
                com.buddy.app.core.data.model.ApiPlaceCard(
                    id = spot.id,
                    name = spot.name,
                    destinationId = spot.destinationId,
                    destinationName = spot.destination?.name,
                    lat = spot.lat, lng = spot.lng,
                    coverUrl = spot.coverUrl,
                    status = spot.status,
                ),
            )
            tripsViewModel.consumeLugarElegido()
        }
    }

    val state by viewModel.state.collectAsState()
    val session by sessionViewModel.session.collectAsState()
    val isSigningIn by sessionViewModel.isSigningIn.collectAsState()
    val signInError by sessionViewModel.error.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    var showBecomeBuddyConfirm by remember { mutableStateOf(false) }
    var deletePublicationTarget by remember { mutableStateOf<ApiJourney?>(null) }
    var cancelTripTarget by remember { mutableStateOf<ApiJourney?>(null) }
    val ctxYo = androidx.compose.ui.platform.LocalContext.current
    var draftTick by remember { mutableStateOf(0) }
    val draftTrip = remember(draftTick, com.buddy.app.features.trips.memoir.MemoirEvents.saveTick) {
        com.buddy.app.features.trips.TripDraft.withPhotos(ctxYo)
    }
    var showBuddyProfile by remember { mutableStateOf(false) }

    // "Sé buddy en mi ciudad" a pantalla completa — espejo del NavigationLink
    // hacia BuddyProfileView (iOS). Vive fuera del scroll del perfil.
    val buddyProfile = state.buddyMe?.profile
    if (showBuddyProfile && buddyProfile != null) {
        BuddyProfileScreen(
            profile = buddyProfile,
            onBack = { showBuddyProfile = false },
            onUpdated = { updated -> viewModel.applyBuddyProfileUpdate(updated) },
        )
        return
    }

    // El VM carga en init UNA vez — si el usuario se logueó después (p. ej.
    // desde el flujo de publicar), el perfil quedaba con los datos del guest.
    // Recargar cuando cambia la identidad del traveler (login/merge/logout).
    androidx.compose.runtime.LaunchedEffect(session?.travelerId, session?.isVerified) {
        if (session?.isVerified == true) viewModel.load()
    }

    // Lugar nuevo del mapa: fotos primero; se crea al publicar (26 Nov 2026).
    tripsState.nuevoLugar?.let { lugar ->
        com.buddy.app.features.trips.RecomendarFotosScreen(lugar, onClose = tripsViewModel::cancelNuevoLugar) { jpegs, done ->
            tripsViewModel.publicarNuevoLugar(lugar, jpegs) { ok -> if (ok) viewModel.load(); done(ok) }
        }
        return
    }

    // Con «Recomendar» abierto, la hoja la pinta su capa (YoOverlays): una sola, no dos.
    if (tripsState.showShareLugarSheet && !tripsState.recomendarFormOpen) {
        com.buddy.app.features.trips.CompartirLugarSheet(
            step = shareLugarStep,
            nearbySpots = tripsState.nearbySpots,
            isPrefetchingNearby = tripsState.isPrefetchingNearby,
            userLat = tripsState.shareLugarLat,
            userLng = tripsState.shareLugarLng,
            categories = tripsState.spotCategories,
            isSubmitting = tripsState.isSharingLugar,
            errorMessage = tripsState.shareLugarError,
            onDismiss = tripsViewModel::closeShareLugar,
            onStep = { shareLugarStep = it },
            onPickSpot = tripsViewModel::pickSpot,
            onPropose = { nombre, categoriaId -> tripsViewModel.proposeSpot(nombre, categoriaId) },
            onProposeAt = { nombre, categoriaId, lat, lng ->
                tripsViewModel.proposeSpot(nombre, categoriaId, lat, lng)
            },
        )
    }

    // Selector de foto de perfil — espejo del PhotosPicker del avatar (iOS)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val avatarPicker = com.buddy.app.core.designsystem.components.rememberPhotoCapture { uris -> val uri = uris.firstOrNull()
        if (uri != null) {
            scope.launch {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    }.getOrNull()
                }
                if (bytes != null) viewModel.uploadAvatar(bytes)
            }
        }
    }

    val shareOpener = rememberShareOpener()
    val services = com.buddy.app.features.place.rememberPlaceServices()
    val businesses by com.buddy.app.features.business.BusinessStore.businesses.collectAsState()
    var profileTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("fotos") }
    var showAllPhotos by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var editingStatus by remember { mutableStateOf(false) }
    var deleteShareTarget by remember { mutableStateOf<com.buddy.app.core.data.model.ApiPlaceCard?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    // Seguidores y cuentas de negocio de esta persona (encabezado y «N seguidores»).
    androidx.compose.runtime.LaunchedEffect(session?.travelerId, session?.isVerified) {
        if (session?.isVerified == true) {
            com.buddy.app.features.business.BusinessStore.load(context)
            runCatching { com.buddy.app.features.community.FollowStore.load(context) }
        }
    }
    val currentTrip = tripsState.selectedTrip ?: draftTrip

    // Yo · Tu perfil (tableros del 1-2 Dic 2026): encabezado con cuentas, Compartir y
    // Ajustes; identidad abierta; Lugares que recomiendas; Mis fotos | Guardados.
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            scope.launch {
                refreshing = true
                viewModel.refresh()
                if (profileTab == "guardados") SavedStore.load(services)
                refreshing = false
            }
        },
        modifier = modifier.fillMaxSize().background(BuddyColor.Lienzo),
    ) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("yoScreen")) {
        if (session?.isVerified != true) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.edge, vertical = Spacing.md)) {
                Text("Tu perfil", fontSize = 32.sp, fontWeight = com.buddy.app.features.community.Heavy, letterSpacing = (-0.8).sp,
                     color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
            }
            // ── Vista anónima — "Tu historia viaja contigo" ─────────────────
            AnonymousProfileState(
                isLoading = isSigningIn,
                error = signInError,
                onGoogle = { sessionViewModel.signInWithGoogle(context) },
            )
        } else if (state.isLoading) {
            Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.5.dp)
            }
        } else if (state.loadFailed && state.user == null) {
            // Sin señal y nada guardado en el teléfono: decirlo y dar «Reintentar»
            // (antes el círculo de carga no terminaba nunca). Mismo estilo que el perfil ajeno.
            Column(
                Modifier.fillMaxWidth().height(300.dp).padding(horizontal = Spacing.edge).testTag("yoLoadFailed"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterVertically),
            ) {
                Text("No pudimos cargar tu perfil", style = BuddyType.Headline, color = BuddyColor.Ink,
                     textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text("Revisa tu señal e inténtalo de nuevo.", style = BuddyType.Callout, color = BuddyColor.InkMuted,
                     textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).clickable { viewModel.load() },
                    contentAlignment = Alignment.Center) {
                    Text("Reintentar", style = BuddyType.FootnoteBold, color = BuddyColor.Ink,
                         modifier = Modifier.background(BuddyColor.Surface, RoundedCornerShape(50)).padding(horizontal = Spacing.lg, vertical = 10.dp))
                }
            }
        } else {
            // Android aún no crea ni vincula negocios: la flecha de cuentas solo con un negocio.
            YoHeader(
                onAccounts = if (businesses.any { it.farmId != null }) ({ YoNav.open(YoNav.Route.Accounts) }) else null,
                onShare = {
                    val text = "Mira mi perfil de viajes en Buddy: ${state.user?.fullName.orEmpty()}\nhttps://www.buddyapp.biz"
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, text)
                    context.startActivity(android.content.Intent.createChooser(send, "Compartir perfil"))
                },
                onSettings = { YoNav.open(YoNav.Route.Settings) },
            )
            Spacer(Modifier.height(Spacing.md))
            ProfileIdentity(
                user = state.user,
                memberSince = memberSinceLabel(state.user?.memberSince),
                followers = com.buddy.app.features.community.FollowStore.followers,
                uploading = state.isUploadingAvatar,
                topCategories = YoLogic.topCategories(state.shares),
                onAvatar = { avatarPicker() },
                onStatus = { editingStatus = true },
                onEdit = { YoNav.open(YoNav.Route.EditProfile) },
                statusEditor = if (editingStatus) ({
                    StatusEditor(
                        initial = state.user?.bio.orEmpty(),
                        saving = state.isSavingBio,
                        onCancel = { editingStatus = false },
                        onSave = { viewModel.saveBio(it.trim()) { editingStatus = false } },
                    )
                }) else null,
            )

            // Cualquier viajero con sesión puede recomendar lugares (iOS, Keyla 20 Nov 2026);
            // a quien ya recomendó no se le esconde lo suyo.
            val puedeRecomendar = session?.isVerified == true
            if (puedeRecomendar || state.shares.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.xl))
                RecommendationsSection(
                    shares = state.shares,
                    canRecommend = puedeRecomendar,
                    openingId = shareOpener.openingId,
                    // Una sola pantalla: lugar, fotos y comentario (iOS, 28 Nov 2026).
                    onRecommend = { tripsViewModel.openRecomendarForm() },
                    // Abre su Publicación directo (Keyla, 2 Dic 2026); sin publicación, la ficha.
                    onOpen = { shareOpener.open(it, state.user, state.journeys, onRecommendPlace) },
                    onSeeAll = { YoNav.open(YoNav.Route.Shares) },
                    onDelete = { deleteShareTarget = it },
                )
            }

            Spacer(Modifier.height(28.dp))
            com.buddy.app.core.designsystem.components.SegmentedTabs(
                options = listOf(
                    com.buddy.app.core.designsystem.components.SegmentOption("fotos", YoLogic.photosLabel(state.journeys.size)),
                    com.buddy.app.core.designsystem.components.SegmentOption("guardados", YoLogic.guardadosLabel(SavedStore.loaded, SavedStore.total)),
                ),
                selection = profileTab,
                onSelect = { profileTab = it },
                modifier = Modifier.padding(horizontal = Spacing.edge),
            )
            Spacer(Modifier.height(14.dp))
            if (profileTab == "fotos") {
                ProfileTripsGrid(
                    journeys = state.journeys,
                    currentTrip = currentTrip,
                    limit = if (showAllPhotos) null else 5,
                    // "Editar publicación": el editor es la pantalla del trip (Keyla, 28 Nov 2026).
                    // Sin trip en curso: borrador en el teléfono, directo a la cámara.
                    onAdd = {
                        val trip = tripsState.selectedTrip ?: com.buddy.app.features.trips.TripDraft.withPhotos(ctxYo)
                            ?: com.buddy.app.features.trips.TripDraft.currentOrNew(ctxYo)
                        onOpenTripEditor(trip)
                    },
                    onCancelTrip = { cancelTripTarget = it },
                    // Estándar de publicaciones (Keyla, 3 Dic 2026): la misma Publicación que en Inicio.
                    onOpen = { com.buddy.app.features.community.CommunityNav.openPost(withAuthor(it, state.user)) },
                    onDelete = { deletePublicationTarget = it },
                    thumb = { j -> TripThumb(j, preferLocal = j.id == currentTrip?.id) },
                )
                if (!showAllPhotos) YoLogic.seeAllPhotos(state.journeys.size)?.let { SeeAllPhotosButton(it) { showAllPhotos = true } }
            } else {
                GuardadosSection(onOpenTrip = { com.buddy.app.features.community.CommunityNav.openPost(it) })
            }
        }
        Spacer(Modifier.height(100.dp))
    }
    }

    deleteShareTarget?.let { card ->
        RecommendationDeleteDialog(card, onDismiss = { deleteShareTarget = null }) { done ->
            scope.launch {
                val me = state.user?.id ?: session?.travelerId
                val ok = me != null && deleteMyRecommendation(services, card.id, me)
                if (ok) viewModel.removeShare(card.id)
                done(ok)
            }
        }
    }

    // "¿Eliminar esta publicación?" — misma copy que iOS
    cancelTripTarget?.let { target ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { cancelTripTarget = null },
            containerColor = Color.White,
            title = { Text("¿Cancelar esta publicación?") },
            text = { Text("Las fotos que no publicaste se pierden.") },
            confirmButton = {
                TextButton(onClick = {
                    if (com.buddy.app.features.trips.TripDraft.isDraft(target.id)) com.buddy.app.features.trips.TripDraft.clear(ctxYo, deleteFiles = true)
                    else tripsViewModel.deleteJourney(target)
                    cancelTripTarget = null; draftTick++
                }) {
                    Text("Cancelar publicación", color = BuddyColor.ErrorRed)
                }
            },
            dismissButton = { TextButton(onClick = { cancelTripTarget = null }) { Text("Volver") } },
        )
    }
    deletePublicationTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletePublicationTarget = null },
            containerColor = BuddyColor.Surface,
            title = { Text("¿Eliminar esta publicación?", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = {
                Text(
                    "Se quitará de tu perfil y del feed de la comunidad. No se puede deshacer.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.deletePublication(target); deletePublicationTarget = null }) {
                    Text("Eliminar publicación", color = BuddyColor.ErrorRed, style = BuddyType.FootnoteBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletePublicationTarget = null }) {
                    Text("Cancelar", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
        )
    }

    // La publicación ya volvió al grid cuando esto aparece. El aviso explica
    // por qué reapareció: sin él, la vuelta se lee como un bug y el usuario
    // intenta borrarla otra vez.
    if (state.deletePublicationFailed) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteError,
            containerColor = BuddyColor.Surface,
            title = { Text("No se pudo eliminar", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = {
                Text(
                    "La publicación sigue en tu perfil. Revisa tu conexión e inténtalo de nuevo.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissDeleteError) {
                    Text("Entendido", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
        )
    }

    // "No se pudo subir la foto" — misma copy que iOS
    if (state.avatarUploadFailed) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.dismissAvatarError() },
            containerColor = BuddyColor.Surface,
            title = { Text("No se pudo subir la foto", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = { Text("Inténtalo de nuevo.", style = BuddyType.Subhead, color = BuddyColor.InkMuted) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { viewModel.dismissAvatarError() }) {
                    Text("OK", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
        )
    }

    // Cerrar sesión y eliminar la cuenta viven en Ajustes (YoOverlays).
    if (showBecomeBuddyConfirm) {
        AlertDialog(
            onDismissRequest = { showBecomeBuddyConfirm = false },
            containerColor = BuddyColor.Surface,
            title = { Text("Alguien está llegando a tu ciudad.", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = {
                Text(
                    "Los Buddies son personas locales que eligen estar cuando alguien llega por primera vez. Tú sabes cosas que ningún mapa puede mostrar.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { showBecomeBuddyConfirm = false; viewModel.becomeBuddy() }) {
                    Text("Ser Buddy en mi ciudad", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBecomeBuddyConfirm = false }) {
                    Text("Ahora no", color = BuddyColor.InkMuted, style = BuddyType.FootnoteBold)
                }
            },
        )
    }
    if (state.bioSaveFailed) {
        ConfirmDialog(
            title = "No pudimos guardar",
            message = "Tu bio no se guardó. Verifica tu conexión e inténtalo de nuevo.",
            confirmLabel = "Entendido",
            onConfirm = viewModel::dismissBioError,
            onDismiss = viewModel::dismissBioError,
        )
    }
}

@Composable
private fun ConfirmDialog(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BuddyColor.Surface,
        title = { Text(title, style = BuddyType.Headline, color = BuddyColor.Ink) },
        text = { Text(message, style = BuddyType.Subhead, color = BuddyColor.InkMuted) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = BuddyColor.ErrorRed, style = BuddyType.FootnoteBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = BuddyColor.Brand, style = BuddyType.FootnoteBold) }
        },
    )
}

@Composable
private fun AccountMenu(onLogout: () -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreHoriz, contentDescription = "Opciones de cuenta", tint = BuddyColor.InkMuted)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            // Negocios vinculados en este teléfono (Android fase 2, 24 Nov 2026).
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val bizs by com.buddy.app.features.business.BusinessStore.businesses.collectAsState()
            bizs.filter { it.farmId != null }.forEach { b ->
                DropdownMenuItem(
                    text = { Text("Cambiar a ${b.name}", style = BuddyType.Body, color = BuddyColor.Ink) },
                    leadingIcon = { Icon(Icons.Outlined.Storefront, null, tint = BuddyColor.Ink) },
                    onClick = { expanded = false; com.buddy.app.features.business.BusinessStore.activate(ctx, b.farmId) },
                )
            }
            DropdownMenuItem(
                text = { Text("Cerrar sesión", style = BuddyType.Body, color = BuddyColor.Ink) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = BuddyColor.Ink) },
                onClick = { expanded = false; onLogout() },
            )
            DropdownMenuItem(
                text = { Text("Eliminar mi cuenta", style = BuddyType.Body, color = BuddyColor.ErrorRed) },
                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = BuddyColor.ErrorRed) },
                onClick = { expanded = false; onDelete() },
            )
        }
    }
}

// ── Profile header — avatar 88 + identidad ─────────────────────────────────
@Composable
private fun ProfileHeader(
    state: YoViewModel.State,
    modifier: Modifier = Modifier,
    onPickAvatar: () -> Unit = {},
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        // Avatar tapeable para cambiar la foto — espejo del PhotosPicker (iOS)
        Box(Modifier.clickable(enabled = !state.isUploadingAvatar, onClick = onPickAvatar)) {
            Box(
                Modifier.size(88.dp).clip(CircleShape).background(BuddyColor.PaleSage),
                contentAlignment = Alignment.Center,
            ) {
                if (state.user?.avatarUrl != null) {
                    AsyncImage(
                        model = state.user.avatarUrl, contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop, modifier = Modifier.size(88.dp),
                    )
                } else {
                    Icon(Icons.Filled.Person, contentDescription = null, Modifier.size(36.dp), tint = BuddyColor.Brand)
                }
                if (state.isUploadingAvatar) {
                    Box(
                        Modifier.size(88.dp).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = androidx.compose.ui.graphics.Color.White, strokeWidth = 2.dp)
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(28.dp)
                    .background(BuddyColor.Brand, CircleShape)
                    .border(2.dp, BuddyColor.Canvas, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = "Cambiar foto", Modifier.size(11.dp), tint = BuddyColor.InkInverse)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // Sin contadores (iOS, Keyla 20 Nov 2026: "unnecessary").
            Text(state.user?.fullName ?: "Tú", style = BuddyType.Title3.copy(fontSize = 22.sp), color = BuddyColor.Ink, maxLines = 1)
            memberSinceLabel(state.user?.memberSince)?.let {
                Text("Viajando desde $it", style = BuddyType.Caption1, color = BuddyColor.InkMuted)
            }
        }
    }
}

private fun memberSinceLabel(iso: String?): String? = iso?.let {
    runCatching { OffsetDateTime.parse(it).toLocalDate() }.getOrNull()
        ?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "PE")))
}

// ── Bio — vista/edición inline ─────────────────────────────────────────────
@Composable
private fun BioSection(state: YoViewModel.State, viewModel: YoViewModel, modifier: Modifier = Modifier) {
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    Column(modifier) {
        if (editing) {
            BuddyTextField(
                value = draft, onValueChange = { draft = it },
                placeholder = "Cuéntanos algo sobre ti…",
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Cancelar", style = BuddyType.Footnote, color = BuddyColor.InkMuted,
                    modifier = Modifier.clickable { editing = false },
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(BuddyColor.Ink)
                        .clickable(enabled = !state.isSavingBio) {
                            viewModel.saveBio(draft) { editing = false }
                        }
                        .padding(horizontal = Spacing.md, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isSavingBio) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Guardar", style = BuddyType.FootnoteBold, color = BuddyColor.InkInverse)
                    }
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { draft = state.user?.bio.orEmpty(); editing = true }
                    .padding(vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    state.user?.bio?.takeIf { it.isNotEmpty() } ?: "Cuéntale al mundo quién eres…",
                    style = BuddyType.Callout,
                    color = if (state.user?.bio.isNullOrEmpty()) BuddyColor.InkMuted.copy(alpha = 0.7f) else BuddyColor.Ink,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.Edit, contentDescription = "Editar bio", Modifier.size(13.dp), tint = BuddyColor.InkMuted)
            }
        }
    }
}

// ── Buddy row / CTA ─────────────────────────────────────────────────────────
@Composable
private fun BuddyNavRow(state: YoViewModel.State, modifier: Modifier = Modifier) {
    val p = state.buddyMe?.profile
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(BuddyColor.Surface)
            .border(1.dp, BuddyColor.Border, RoundedCornerShape(Radius.md))
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(Icons.Filled.HowToReg, contentDescription = null, Modifier.size(18.dp), tint = BuddyColor.Accent)
        Column(Modifier.weight(1f)) {
            Text("Perfil de Buddy", style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
            Text(
                if (p?.isAvailable == true) "Disponible para ayudar" else "No disponible ahora",
                style = BuddyType.Caption1, color = BuddyColor.InkMuted,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = BuddyColor.InkMuted.copy(alpha = 0.5f))
    }
}

@Composable
private fun BecomeBuddyCTA(isLoading: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        HorizontalDivider(color = BuddyColor.Hairline)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !isLoading, onClick = onTap)
                .padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Ser Buddy en mi ciudad", style = BuddyType.Footnote, color = BuddyColor.InkMuted)
            Spacer(Modifier.weight(1f))
            if (isLoading) {
                CircularProgressIndicator(Modifier.size(12.dp), color = BuddyColor.InkMuted, strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
                    Modifier.size(11.dp), tint = BuddyColor.InkMuted.copy(alpha = 0.5f),
                )
            }
        }
    }
}

// ── Stickers — colección con slots de progresión ───────────────────────────
@Composable
private fun StickerSection(state: YoViewModel.State) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader("STICKERS", state.stickers.size)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.edge),
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            state.stickers.forEach { s ->
                Column(
                    Modifier.width(72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(BuddyColor.GroupedBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (s.stickerCatalog?.imageUrl != null) {
                            AsyncImage(
                                model = s.stickerCatalog.imageUrl, contentDescription = s.stickerCatalog.name,
                                contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp),
                            )
                        } else {
                            Icon(Icons.Filled.Star, contentDescription = null, Modifier.size(24.dp), tint = BuddyColor.Brand)
                        }
                    }
                    Text(s.stickerCatalog?.name ?: "Sticker", style = BuddyType.Caption1, color = BuddyColor.Ink, maxLines = 1)
                    stickerDate(s.unlockedAt)?.let {
                        Text(it, style = BuddyType.Caption2, color = BuddyColor.InkMuted)
                    }
                }
            }
            // Slots vacíos punteados — hay más por coleccionar
            repeat(maxOf(0, 3 - state.stickers.size)) {
                Box(
                    Modifier
                        .width(72.dp)
                        .size(64.dp)
                        .drawBehind {
                            drawCircle(
                                color = BuddyColor.InkMuted.copy(alpha = 0.25f),
                                radius = size.minDimension / 2,
                                style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.QuestionMark, contentDescription = null,
                        Modifier.size(18.dp), tint = BuddyColor.InkMuted.copy(alpha = 0.3f),
                    )
                }
            }
        }
        Text(
            "Cada sticker guarda un lugar que te recibió.",
            style = BuddyType.Caption1, color = BuddyColor.InkMuted,
            modifier = Modifier.padding(horizontal = Spacing.edge),
        )
    }
}

private fun stickerDate(iso: String?): String? = iso?.let {
    runCatching { OffsetDateTime.parse(it).toLocalDate() }.getOrNull()
        ?.format(DateTimeFormatter.ofPattern("d MMM", Locale("es", "PE")))
}

@Composable
internal fun SectionHeader(title: String, count: Int) {
    Row(
        Modifier.padding(horizontal = Spacing.edge),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = BuddyType.Eyebrow.copy(letterSpacing = 1.5.sp), color = BuddyColor.Ink)
        if (count > 0) Text("· $count", style = BuddyType.Eyebrow, color = BuddyColor.InkMuted)
    }
}

/**
 * Los lugares que recomiendo — espejo de sharesSection (iOS).
 *
 * Sección aparte de TRIPS a propósito: un viaje es una narración mía y un lugar
 * recomendado es un aporte al catálogo de la comunidad.
 */
@Composable
private fun LugaresQueRecomiendasSection(
    shares: List<com.buddy.app.core.data.model.ApiPlaceCard>,
    puedeRecomendar: Boolean,
    onAdd: () -> Unit,
    onOpenPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader("LUGARES QUE RECOMIENDAS", shares.size)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.edge)
                .height(androidx.compose.foundation.layout.IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Siempre primero: es la ACCIÓN, no un elemento más de la colección.
            // Al final habría que arrastrar toda la lista para encontrarla, y el
            // recorrido crece con cada lugar que se suma.
            if (puedeRecomendar) {
                Column(
                    Modifier
                        .width(120.dp).heightIn(min = 200.dp).fillMaxHeight()
                        .clip(RoundedCornerShape(Radius.md))
                        .background(BuddyColor.Surface)
                        // Punteado: se lee como un hueco por llenar y no como un
                        // lugar más ya aportado.
                        .drawBehind {
                            drawRoundRect(
                                color = BuddyColor.Sage,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f,
                                    ),
                                ),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(Radius.md.toPx()),
                            )
                        }
                        .clickable(onClick = onAdd),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(44.dp).background(BuddyColor.SageTint, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, null, Modifier.size(22.dp), tint = BuddyColor.Brand)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Recomendar", style = BuddyType.FootnoteBold, color = BuddyColor.Brand)
                }
            }

            // La misma tarjeta de "Cerca de ti" en Inicio (iOS, 25 Nov 2026).
            shares.forEach { lugar ->
                Box(Modifier.clickable { onOpenPlace(lugar) }) {
                    com.buddy.app.features.home.inicio.PlaceCard(card = lugar, large = false, tall = true, showsDistance = true, widthOverride = 120.dp)
                }
            }
        }
    }
}

// ── Trips — grid 3 columnas con celdas fantasma ────────────────────────────
@Composable
private fun TripsSection(
    state: YoViewModel.State,
    currentTrip: ApiJourney?,
    onAddTrip: () -> Unit,
    onCancelTrip: (ApiJourney) -> Unit = {},
    onDeleteRequest: (ApiJourney) -> Unit = {},
    onOpenStory: (ApiJourney) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader("TRIPS PUBLICADOS", state.journeys.size)
        // Primera celda: "Nuevo trip" (punteada) o "Editar trip" con la vista
        // previa del trip en curso, como "Añadir lugar" (iOS, Keyla 25 Nov 2026).
        val cells = listOf<TripCell>(TripCell.Add) + state.journeys.map { TripCell.Journey(it) }
        val remainder = cells.size % 3
        val ghosts = if (remainder == 0) 0 else 3 - remainder
        Column(Modifier.padding(horizontal = Spacing.edge), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            (cells + List(ghosts) { TripCell.Ghost })
                .chunked(3)
                .forEach { rowCells ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        rowCells.forEach { cell ->
                            when (cell) {
                                TripCell.Add -> AddTripCell(currentTrip, onAddTrip, Modifier.weight(1f), onLongPress = { currentTrip?.let(onCancelTrip) })
                                is TripCell.Journey -> OwnedTripCell(
                                    journey = cell.journey,
                                    onTap = { onOpenStory(cell.journey) },
                                    onDeleteRequest = { onDeleteRequest(cell.journey) },
                                    modifier = Modifier.weight(1f)
                                        .then(com.buddy.app.core.designsystem.components.photoSourceModifier(cell.journey.id)),
                                )
                                TripCell.Ghost -> Spacer(Modifier.weight(1f).aspectRatio(4f / 5f))
                            }
                        }
                    }
                }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun AddTripCell(currentTrip: ApiJourney?, onTap: () -> Unit, modifier: Modifier = Modifier, onLongPress: () -> Unit = {}) {
    if (currentTrip != null) {
        // Vista previa del trip en curso como iOS (Keyla, 26 Nov 2026): la primera
        // página guardada en el teléfono (el trip aún no está publicado), si no la
        // portada; "Privado" con candado arriba y "Editar trip" abajo.
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var localThumb by remember(currentTrip.id) { mutableStateOf<java.io.File?>(null) }
        androidx.compose.runtime.LaunchedEffect(currentTrip.id, com.buddy.app.features.trips.memoir.MemoirEvents.saveTick) {
            localThumb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val per = com.buddy.app.features.trips.memoir.MemoirPersistence(ctx.applicationContext)
                per.load(currentTrip.id).firstNotNullOfOrNull { pg ->
                    pg.thumbnailFileName?.let { per.thumbnailFile(it, currentTrip.id) }?.takeIf { it.exists() }
                }
            }
        }
        val model: Any? = localThumb ?: currentTrip.pageThumbs?.firstOrNull() ?: currentTrip.coverUrl ?: currentTrip.destination?.coverUrl
        Box(modifier.aspectRatio(4f / 5f).clip(RoundedCornerShape(Radius.sm)).background(BuddyColor.GroupedBg)
            // Mantener presionado → "Cancelar trip" (Keyla, 28 Nov 2026, como iOS).
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)) {
            if (model != null) AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (currentTrip.isPublic == false) Row(
                Modifier.align(Alignment.TopStart).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(Icons.Filled.Lock, null, tint = Color.White, modifier = Modifier.size(11.dp))
                Text("Privado", style = BuddyType.Caption2.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
            }
            Text(
                "Editar publicación",
                style = BuddyType.FootnoteBold, color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    .clip(RoundedCornerShape(50)).background(BuddyColor.Brand)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    } else {
        Column(
            modifier
                .aspectRatio(4f / 5f)
                .drawBehind {
                    drawRoundRect(
                        color = BuddyColor.Sage,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f,
                            ),
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(Radius.sm.toPx()),
                    )
                }
                .clip(RoundedCornerShape(Radius.sm))
                .clickable(onClick = onTap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(44.dp).background(BuddyColor.SageTint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, null, Modifier.size(22.dp), tint = BuddyColor.Brand)
            }
            Spacer(Modifier.height(8.dp))
            Text("Nueva publicación", style = BuddyType.FootnoteBold, color = BuddyColor.Brand)
        }
    }
}

private sealed interface TripCell {
    data class Journey(val journey: ApiJourney) : TripCell
    data object Ghost : TripCell
    data object Add : TripCell
}

/**
 * Visor de publicaciones: el mismo de toda la app (PhotoViewer, regla 26). Con
 * una lista, al terminar las fotos sigue con la siguiente publicación y hacia
 * arriba salta al siguiente trip (como iOS, Keyla 21 nov 2026).
 */
@Composable
internal fun StoryViewerDialog(
    journey: ApiJourney,
    thumbsProvider: suspend (ApiJourney) -> List<String>,
    onDismiss: () -> Unit,
    journeys: List<ApiJourney> = listOf(journey),
    /** La publicación que se ve (el perfil se desplaza para tener su miniatura en pantalla). */
    onShowingJourney: (ApiJourney) -> Unit = {},
    /** Para filas donde la misma publicación puede estar dos veces (Comunidad). */
    sourceKeyPrefix: String = "",
    /** Me gusta y guardar (Keyla, 29 Nov 2026); no en vistas previas sin publicar. */
    showsReactions: Boolean = true,
) {
    val list = journeys.ifEmpty { listOf(journey) }
    val start = list.indexOfFirst { it.id == journey.id }.coerceAtLeast(0)
    // Fotos de cada publicación (las que no vienen en la lista se piden).
    val groups by androidx.compose.runtime.produceState<List<List<String>>?>(null, list.map { it.id }) {
        value = list.map { j -> j.pageThumbs?.takeIf { it.isNotEmpty() } ?: runCatching { thumbsProvider(j) }.getOrDefault(emptyList()) }
    }
    val g = groups
    if (g == null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = androidx.compose.ui.graphics.Color.White, strokeWidth = 2.dp)
            }
        }
        return
    }
    val pages = com.buddy.app.core.designsystem.components.ViewerPages.make(g) { list[it].destination?.coverUrl }
    com.buddy.app.core.designsystem.components.PhotoViewerDialog(
        pages = pages,
        startPage = com.buddy.app.core.designsystem.components.ViewerPages.firstOf(pages, start).coerceAtLeast(0),
        onDismiss = onDismiss,
        // Abre y cierra desde la miniatura de cada publicación (como iOS).
        sourceKey = { sourceKeyPrefix + list[it.group].id },
        onShowing = { onShowingJourney(list[it.group]) },
        headerFor = { i ->
            val j = list[i]
            com.buddy.app.core.designsystem.components.ViewerHeader(
                title = com.buddy.app.features.community.CommunityLogic.capitalized(j.users?.fullName),
                subtitle = com.buddy.app.features.trips.register.TripPlaceLine.make(
                    j.destination?.name ?: j.title ?: "Mi viaje", j.spotNames.orEmpty()),
                avatarUrl = j.users?.avatarUrl,
                caption = j.description,
                actions = if (showsReactions) ({ com.buddy.app.features.community.TripReactionButtons(j, onDark = true) }) else null,
            )
        },
    )
}

/**
 * Celda del grid del DUEÑO del perfil: long-press → "Eliminar publicación"
 * (espejo del .contextMenu de iOS en tripsSection).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun OwnedTripCell(
    journey: ApiJourney,
    onTap: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMenu by remember { mutableStateOf(false) }
    Box(modifier) {
        TripGridCell(
            journey,
            Modifier.combinedClickable(
                onClick = onTap,
                onLongClick = { showMenu = true },
            ),
        )
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text("Eliminar publicación", color = BuddyColor.ErrorRed, style = BuddyType.Body) },
                onClick = { showMenu = false; onDeleteRequest() },
            )
        }
    }
}

@Composable
private fun TripGridCell(journey: ApiJourney, modifier: Modifier = Modifier) {
    val thumb = journey.pageThumbs?.firstOrNull() ?: journey.coverUrl ?: journey.destination?.coverUrl
    Box(modifier.aspectRatio(4f / 5f).clip(RoundedCornerShape(Radius.sm)).background(BuddyColor.GroupedBg)) {
        if (thumb != null) {
            AsyncImage(
                model = thumb, contentDescription = journey.title,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
        if (journey.isPublic == false) {
            Text(
                "Privado",
                style = BuddyType.Caption2.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}

// ── Vista anónima — "Tu historia viaja contigo" ────────────────────────────
@Composable
private fun AnonymousProfileState(
    isLoading: Boolean,
    error: String?,
    onGoogle: () -> Unit,
) {
    Column(
        Modifier
            .padding(horizontal = Spacing.edge, vertical = Spacing.lg)
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(BuddyColor.Surface)
            .border(1.dp, BuddyColor.Border, RoundedCornerShape(Radius.lg))
            .padding(Spacing.lg),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(44.dp).background(BuddyColor.GroupedBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Route, contentDescription = null, Modifier.size(18.dp), tint = BuddyColor.Brand)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Tu historia viaja contigo", style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
                Text(
                    "Crea tu perfil para que Buddy recuerde cada parte del camino.",
                    style = BuddyType.Caption1, color = BuddyColor.InkMuted,
                )
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        HorizontalDivider(color = BuddyColor.Border)
        Spacer(Modifier.height(Spacing.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AnonymousBenefit(Icons.Filled.Person, "Tus viajes", "Cada destino pasa a ser parte de tu historia.")
            AnonymousBenefit(Icons.Filled.CameraAlt, "Tus momentos", "Las fotos y recuerdos que guardaste te siguen a donde vayas.")
            AnonymousBenefit(Icons.Filled.Star, "Tus stickers", "Recuerdos de los lugares que te recibieron.")
        }
        Spacer(Modifier.height(Spacing.md))
        HorizontalDivider(color = BuddyColor.Border)
        Spacer(Modifier.height(Spacing.md))
        Text(
            "Continúa con", style = BuddyType.Caption1, color = BuddyColor.InkMuted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.sm))
        Box(
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(50))
                .background(BuddyColor.Canvas)
                .border(1.dp, BuddyColor.Border, RoundedCornerShape(50))
                .clickable(enabled = !isLoading, onClick = onGoogle),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = BuddyColor.Ink, strokeWidth = 2.dp)
            } else {
                Text("Continuar con Google", style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
            }
        }
        if (error != null) {
            Spacer(Modifier.height(Spacing.xs))
            Text(error, style = BuddyType.Caption1, color = BuddyColor.ErrorRed, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = BuddyColor.InkMuted)) { append("Al continuar confirmas que tienes ") }
                withStyle(SpanStyle(color = BuddyColor.InkMuted, fontWeight = FontWeight.Bold)) { append("18+ años") }
                withStyle(SpanStyle(color = BuddyColor.InkMuted)) { append(" y aceptas nuestros ") }
                withStyle(SpanStyle(color = BuddyColor.InkMuted, fontWeight = FontWeight.Bold)) { append("términos, privacidad") }
                withStyle(SpanStyle(color = BuddyColor.InkMuted)) { append(" y ") }
                withStyle(SpanStyle(color = BuddyColor.InkMuted, fontWeight = FontWeight.Bold)) { append("código de conducta") }
            },
            style = BuddyType.Caption1, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AnonymousBenefit(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, Modifier.size(18.dp), tint = BuddyColor.Brand)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
            Text(subtitle, style = BuddyType.Caption1, color = BuddyColor.InkMuted)
        }
    }
}


/** Entrada a "Mis trips" en Yo: misma tarjeta que iOS MyTripsEntryCard. */
@Composable
private fun MyTripsEntryCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier.fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.05f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.05f))
            .clip(RoundedCornerShape(16.dp)).background(BuddyColor.Surface)
            .clickable(onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).background(BuddyColor.PaleSage, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(androidx.compose.material.icons.Icons.Outlined.WorkOutline, null, tint = BuddyColor.Brand, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Mis publicaciones", style = BuddyType.Headline.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = BuddyColor.Brand)
            Text("Registra tu próxima publicación y sigue la que está en curso", style = BuddyType.Footnote, color = BuddyColor.InkMuted)
        }
        Box(Modifier.size(32.dp).background(BuddyColor.SageTint, CircleShape), contentAlignment = Alignment.Center) {
            Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.Brand, modifier = Modifier.size(20.dp))
        }
    }
}

// ── Yo · Tu perfil: piezas de la pantalla principal (1-2 Dic 2026) ───────────

/** Estado en línea, debajo de la identidad (iOS bioSection). */
@Composable
private fun StatusEditor(initial: String, saving: Boolean, onCancel: () -> Unit, onSave: (String) -> Unit) {
    var draft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        BuddyTextField(
            value = draft, onValueChange = { draft = it },
            placeholder = "Cuéntanos algo sobre ti…",
            singleLine = false,
            modifier = Modifier.fillMaxWidth().testTag("statusEditor"),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).clickable(onClick = onCancel).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center) {
                Text("Cancelar", fontSize = 14.sp, color = BuddyColor.InkMuted)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.height(40.dp).clip(RoundedCornerShape(50)).background(BuddyColor.Verde900)
                    .clickable(enabled = !saving) { onSave(draft) }.padding(horizontal = Spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Guardar", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

/**
 * Miniatura de una publicación: la foto del post; la publicación en curso usa la
 * primera página guardada en el teléfono (aún no está publicada).
 */
@Composable
internal fun TripThumb(j: ApiJourney, preferLocal: Boolean = false) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val remote = j.pageThumbs?.firstOrNull() ?: j.coverUrl
    var local by remember(j.id) { mutableStateOf<java.io.File?>(null) }
    if (preferLocal || remote == null) androidx.compose.runtime.LaunchedEffect(j.id, com.buddy.app.features.trips.memoir.MemoirEvents.saveTick) {
        local = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val per = com.buddy.app.features.trips.memoir.MemoirPersistence(ctx.applicationContext)
            per.load(j.id).firstNotNullOfOrNull { pg -> pg.thumbnailFileName?.let { per.thumbnailFile(it, j.id) }?.takeIf { it.exists() } }
        }
    }
    val model: Any? = (if (preferLocal) local ?: remote else remote ?: local) ?: j.destination?.coverUrl
    Box(Modifier.fillMaxSize().background(BuddyColor.GroupedBg)) {
        if (model != null) AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Ajustes, Editar perfil, Cambiar de cuenta y «Ver N» encima de la app, sin barra de
 * pestañas. Los dibuja BuddyNavHost con el mismo YoViewModel que la pestaña Yo; cada
 * una queda compuesta debajo de la siguiente, así volver la deja como estaba.
 */
@Composable
fun YoOverlays(
    onRecommendPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit,
    viewModel: YoViewModel = hiltViewModel(),
    sessionViewModel: SessionViewModel = hiltViewModel(),
    tripsViewModel: com.buddy.app.features.trips.TripsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val businesses by com.buddy.app.features.business.BusinessStore.businesses.collectAsState()
    val services = com.buddy.app.features.place.rememberPlaceServices()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val shareOpener = rememberShareOpener()
    var showLogout by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    YoNav.stack.forEachIndexed { i, route ->
        androidx.compose.runtime.key(i, route) {
            Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).pointerInput(Unit) {}) {
                com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { YoNav.back() }) {
                    when (route) {
                        YoNav.Route.Settings -> YoSettingsScreen(
                            hasBusinesses = businesses.any { it.farmId != null },
                            onBack = { YoNav.back() },
                            onPersonalData = { YoNav.open(YoNav.Route.EditProfile) },
                            onSwitchAccount = { YoNav.open(YoNav.Route.Accounts) },
                            onLogout = { showLogout = true },
                            onDelete = { showDelete = true },
                        )
                        YoNav.Route.EditProfile -> EditProfileScreen(
                            name = state.user?.fullName.orEmpty(), bio = state.user?.bio.orEmpty(), onBack = { YoNav.back() },
                        ) { n, b, done -> viewModel.saveProfile(n, b, done) }
                        YoNav.Route.Accounts -> AccountSwitcherScreen(
                            personName = state.user?.fullName ?: "Tú", personAvatar = state.user?.avatarUrl,
                            onBack = { YoNav.back() }, onDone = { YoNav.closeAll() },
                        )
                        YoNav.Route.Shares -> MySharesScreen(
                            load = { viewModel.allShares() },
                            openingId = shareOpener.openingId,
                            canDelete = state.user != null,
                            onBack = { YoNav.back() },
                            onOpen = { shareOpener.open(it, state.user, state.journeys, onRecommendPlace) },
                            // El formulario de recomendar vive en la pestaña Yo: se vuelve a ella.
                            onRecommend = { YoNav.closeAll(); tripsViewModel.openRecomendarForm() },
                            onDelete = { card, done ->
                                scope.launch {
                                    val me = state.user?.id
                                    val ok = me != null && deleteMyRecommendation(services, card.id, me)
                                    if (ok) viewModel.removeShare(card.id)
                                    done(ok)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    // «Recomendar un lugar» en 3 pasos y Listo (iOS RecomendarLugarView, 2-3 Dic 2026). La hoja
    // del mapa se pinta encima (más abajo) y devuelve lo elegido aquí.
    val tripsState by tripsViewModel.state.collectAsState()
    var shareLugarStep by remember { mutableStateOf(com.buddy.app.features.trips.ShareLugarStep.Choose) }
    val recCtx = androidx.compose.ui.platform.LocalContext.current
    // Publicada la recomendación (en segundo plano), Yo vuelve a pedir sus lugares.
    val recPublished = com.buddy.app.features.trips.RecommendUpload.publishedVersion
    androidx.compose.runtime.LaunchedEffect(recPublished) { if (recPublished > 0) viewModel.load() }
    // Capa a pantalla completa sobre la app (sin barra de pestañas), como Ajustes y «Ver N».
    if (tripsState.recomendarFormOpen) Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).pointerInput(Unit) {}) {
        com.buddy.app.features.trips.RecomendarLugarScreen(
            firstName = state.user?.fullName?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }
                ?.let { com.buddy.app.features.community.CommunityLogic.capitalized(it) },
            nearbySpots = tripsState.nearbySpots,
            chosenSpot = tripsState.formSpot,
            chosenNewName = tripsState.formNuevo?.nombre,
            onToggleSpot = tripsViewModel::toggleFormSpot,
            onPickOnMap = {
                shareLugarStep = com.buddy.app.features.trips.ShareLugarStep.Map
                tripsViewModel.openShareLugar()
            },
            search = tripsViewModel::searchRecommendSpots,
            onClose = tripsViewModel::closeRecomendarForm,
            onReset = tripsViewModel::resetRecomendarPlace,
            onRecommend = { uris, picked, comment ->
                tripsViewModel.publicarRecomendacion(recCtx, uris,
                    com.buddy.app.features.trips.RecommendText.description(picked, comment))
            },
        )
        if (tripsState.showShareLugarSheet) {
            com.buddy.app.features.trips.CompartirLugarSheet(
                step = shareLugarStep,
                nearbySpots = tripsState.nearbySpots,
                isPrefetchingNearby = tripsState.isPrefetchingNearby,
                userLat = tripsState.shareLugarLat,
                userLng = tripsState.shareLugarLng,
                categories = tripsState.spotCategories,
                isSubmitting = tripsState.isSharingLugar,
                errorMessage = tripsState.shareLugarError,
                onDismiss = tripsViewModel::closeShareLugar,
                // Desde el formulario el mapa es el único paso: atrás vuelve al formulario.
                onStep = {
                    if (it == com.buddy.app.features.trips.ShareLugarStep.Choose) tripsViewModel.closeShareLugar()
                    else shareLugarStep = it
                },
                onPickSpot = tripsViewModel::pickSpot,
                onPropose = { nombre, categoriaId -> tripsViewModel.proposeSpot(nombre, categoriaId) },
                onProposeAt = { nombre, categoriaId, lat, lng ->
                    tripsViewModel.proposeSpot(nombre, categoriaId, lat, lng)
                },
                enFormulario = true,
            )
        }
    }


    // ── Diálogos de Ajustes — misma copy que iOS ──────────────────────────────
    if (showLogout) {
        ConfirmDialog(
            title = "¿Cerrar sesión?",
            message = "Tendrás que volver a verificar tu identidad. Puedes regresar cuando quieras.",
            confirmLabel = "Cerrar sesión",
            onConfirm = { showLogout = false; YoNav.closeAll(); sessionViewModel.signOut() },
            onDismiss = { showLogout = false },
        )
    }
    if (showDelete) {
        ConfirmDialog(
            title = "¿Eliminar tu cuenta?",
            message = "Se eliminarán todos tus datos personales. Esta acción no se puede deshacer.",
            confirmLabel = "Eliminar cuenta permanentemente",
            onConfirm = {
                showDelete = false
                viewModel.deleteAccount { YoNav.closeAll(); sessionViewModel.signOut() }
            },
            onDismiss = { showDelete = false },
        )
    }
    if (state.isDeletingAccount) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).pointerInput(Unit) {}, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                Text("Eliminando cuenta…", fontSize = 16.sp, color = Color.White)
            }
        }
    }
}
