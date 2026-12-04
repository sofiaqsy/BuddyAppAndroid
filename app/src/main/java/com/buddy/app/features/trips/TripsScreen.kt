package com.buddy.app.features.trips

import android.Manifest
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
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
import com.buddy.app.core.designsystem.components.BuddyLoading
import kotlinx.coroutines.launch

/**
 * Espejo 1:1 de TripsView (iOS):
 * - Header "TU BITÁCORA" + "Tu trip." (trip. en brand) + menú ⋯ del trip
 *   seleccionado (única acción: Cancelar trip, con confirmación destructiva)
 * - Selector horizontal SOLO si hay >1 trips (long-press → Eliminar lugar)
 * - UN TripFeedCard: el trip seleccionado
 * - Empty state: icono mapa + "Tu próximo trip te espera" + botón cápsula
 *   "＋ Registrar trip" (único punto de registro del tab, igual que iOS)
 */
@Composable
fun TripsScreen(
    modifier: Modifier = Modifier,
    onOpenConexiones: () -> Unit = {},
    /** Abre el editor Memoir a pantalla completa — el overlay vive en BuddyRoot,
     *  fuera del Scaffold. page: -1 = nuevo momento, índice = editar página.
     *  isStandaloneShare: true solo para "Compartir un lugar" (Fase 2) —
     *  publica solo al salir del editor, ver TripEditorSheet.kt. */
    onOpenBook: (ApiJourney, Int, Boolean) -> Unit = { _, _, _ -> },
    /** Trip recién creado: directo a su editor (Keyla, 28 Nov 2026). */
    onOpenTripEditor: (ApiJourney) -> Unit = {},
    /** La ficha del lugar recién elegido, en el mapa de su destino. */
    onOpenPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = {},
    /** Abre el mapa del trip a pantalla completa (overlay en BuddyRoot, como iOS). */
    onOpenMap: (ApiJourney) -> Unit = {},
    /** Tras publicar: volver al Inicio (espejo de AppRouter.switchTo(.inicio)). */
    onPublished: () -> Unit = {},
    /** Fase 2 "Buddy Community Places" — mismo flag que ya gatea "Oportunidades
     *  para ayudar" en Conexiones (BuddyNavHost lo pasa desde conexionesState). */
    isApprovedBuddy: Boolean = false,
    /** La cara y el nombre del autor de una historia abren su perfil. */
    onOpenProfile: (travelerId: String, name: String?, avatarUrl: String?) -> Unit = { _, _, _ -> },
    /** Sube con el re-tap del tab: vuelve arriba (espejo de .tabReselected). */
    scrollToTopToken: Int = 0,
    /** true dentro de Yo -> "Mis trips" (iOS TripsView embedded): encabezado
     *  "Tus trips" y sin historias de otros (viven en Comunidad). */
    embedded: Boolean = false,
    /** Abre el chat de un match directamente (overlay de BuddyRoot). */
    onOpenChat: (matchId: String) -> Unit = {},
    /** Trip cancelado: el overlay de Yo se cierra al instante, sin esperar
     *  al servidor (iOS cancelActiveTrip, Keyla 26 Nov 2026). */
    onTripCancelled: () -> Unit = {},
    viewModel: TripsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var showCancelConfirm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ApiJourney?>(null) }

    // ── Fase 2 "Buddy Community Places": Compartir un lugar ────────────────
    var shareLugarStep by remember { mutableStateOf(ShareLugarStep.Choose) }
    val locationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) viewModel.shareCurrentLocation()
    }
    // Elegir un lugar lleva a su FICHA (el mapa), donde vive "Añadir foto".
    // No se creó nada todavía: publicar esa foto es lo que crea la
    // recomendación.
    androidx.compose.runtime.LaunchedEffect(state.lugarElegido) {
        state.lugarElegido?.let { spot ->
            onOpenPlace(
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
            viewModel.consumeLugarElegido()
        }
    }


    // ── Publicar historia — gate de identidad + confirmación (espejo iOS) ──
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val sessionVm: com.buddy.app.features.authentication.SessionViewModel = hiltViewModel()
    val session by sessionVm.session.collectAsState()
    val isSigningIn by sessionVm.isSigningIn.collectAsState()
    val signInError by sessionVm.error.collectAsState()
    val publishVm: com.buddy.app.features.trips.memoir.MemoirPublishViewModel = hiltViewModel()
    val persistence = remember {
        com.buddy.app.features.trips.memoir.MemoirPersistence(context.applicationContext)
    }
    var showPublishConfirm by remember { mutableStateOf(false) }
    var showLoginSheet by remember { mutableStateOf(false) }
    var showBlankAlert by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }

    // Espejo del onDismiss del IdentitySheet(purpose: .publish) en iOS:
    // al completar el login con el sheet abierto → disparar la confirmación.
    androidx.compose.runtime.LaunchedEffect(session?.isVerified) {
        if (session?.isVerified == true && showLoginSheet) {
            showLoginSheet = false
            showPublishConfirm = true
        }
    }

    fun publishSelectedTrip() {
        val journey = state.selectedTrip ?: return
        scope.launch {
            isPublishing = true
            val pages = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                persistence.load(journey.id)
            }.filter { it.itemSnapshots.isNotEmpty() || it.backgroundImageFile != null }
            if (pages.isEmpty()) {
                isPublishing = false
                showBlankAlert = true
                return@launch
            }
            publishVm.publish(journey, pages, persistence)
            isPublishing = false
            viewModel.load()
            onPublished()
        }
    }

    // Registro a pantalla completa — espejo del navigation push de iOS
    if (state.showRegisterSheet) {
        com.buddy.app.features.trips.register.RegisterTripScreen(
            onCreated = { creado -> viewModel.closeRegister(); viewModel.load(); onOpenTripEditor(creado) },
            onBack = viewModel::closeRegister,
        )
        return
    }

    val scrollState = rememberScrollState()
    // Re-tap del tab: arriba. Se salta el valor inicial para no mover el
    // scroll al volver al tab, solo al tocarlo estando ya en él.
    androidx.compose.runtime.LaunchedEffect(scrollToTopToken) {
        if (scrollToTopToken > 0) scrollState.animateScrollTo(0)
    }

    // Logo fijo arriba (como iOS); sin título de sección —ni "TU BITÁCORA" ni
    // "Tu trip."—. Las acciones del trip viven dentro de su tarjeta.
    Column(modifier.fillMaxSize().background(BuddyColor.Canvas)) {
    if (!embedded) com.buddy.app.core.designsystem.components.BuddyLogoHeader()
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState),
    ) {
        if (embedded) {
            // Encabezado como iOS: "Tus trips" + "Tu bitácora de viaje"; "Nuevo
            // trip" solo cuando ya hay uno (sin trips, la tarjeta vacía trae su botón).
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.edge, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (state.selectedTrip != null) "Tu publicación en curso" else "Tus publicaciones", style = BuddyType.DisplayXL, color = BuddyColor.Brand)
                    Text("Tu bitácora de viaje", style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                }
                // Sin "+ Nuevo trip" con un trip en curso: el servidor añadiría el
                // lugar nuevo a ESE trip y cancelarlo después se llevaría ambos.
                // Igual que iOS (Keyla, 26 Nov 2026).
                if (false) {
                    Row(Modifier.height(36.dp).clip(RoundedCornerShape(50)).background(BuddyColor.Brand)
                            .clickable(onClick = viewModel::openRegister).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.Add, null, Modifier.size(14.dp), tint = BuddyColor.InkInverse)
                        Text("Nueva publicación", style = BuddyType.FootnoteBold, color = BuddyColor.InkInverse)
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.sm))

        // ── Selector horizontal — solo con más de un trip ──────────────────
        if (state.visibleTrips.size > 1) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.edge),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                state.visibleTrips.forEach { trip ->
                    TripSelectorCard(
                        journey = trip,
                        isSelected = trip.id == state.selectedTrip?.id,
                        onTap = { viewModel.selectTrip(trip.id) },
                        onLongPress = { deleteTarget = trip },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.md))
        }

        // ── Contenido según estado del trip seleccionado ───────────────────
        when {
            state.isLoading -> BuddyLoading(Modifier.height(480.dp))
            state.selectedTrip != null -> Box(Modifier.padding(horizontal = Spacing.edge)) {
              TripFeedCard(
                journey = state.selectedTrip!!,
                buddyName = state.activeBuddyName,
                buddyAvatarUrl = state.activeBuddyAvatarUrl,
                onEdit = { page -> state.selectedTrip?.let { onOpenBook(it, page, false) } },
                onMapTap = { state.selectedTrip?.let(onOpenMap) },
                // Sin login → sheet de identidad; con login → confirmación (iOS)
                onPublishTap = {
                    if (session?.isVerified == true) showPublishConfirm = true
                    else showLoginSheet = true
                },
                isPublishing = isPublishing,
                // "¿Una duda en X?" abre el chat con el buddy asignado, no la
                // lista de Conexiones: la pregunta es para esa persona. Sin
                // match conocido, la lista sigue siendo el camino.
                onBuddyTap = { state.activeMatchId?.let(onOpenChat) ?: onOpenConexiones() },
                // El menú ⋯ al final de la cabecera de la tarjeta, en fila con
                // el resto: flotando encima se montaba sobre "Desde hoy".
                headerTrailing = { TripActionsMenu(onCancelTrip = { showCancelConfirm = true }) },
              )
            }
            else -> EmptyTripsState(onRegister = viewModel::openRegister)
        }

        // Sin la tarjeta "¿ERES BUDDY? Compartir un lugar": iOS no la muestra en
        // Trips. Recomendar un lugar sigue disponible desde el perfil y el mapa.

        // Historias de otros viajeros, después de lo propio (el trip en curso
        // o la invitación a registrar uno).
        if (!embedded) {
        Spacer(Modifier.height(Spacing.xl))
        TravelerStoriesSection(
            reloadToken = scrollToTopToken,
            scrollState = scrollState,
            onOpenProfile = onOpenProfile,
            onOpenDestination = { destinationId, nombre ->
                onOpenPlace(
                    com.buddy.app.core.data.model.ApiPlaceCard(
                        id = destinationId, name = nombre,
                        destinationId = destinationId, destinationName = nombre,
                    ),
                )
            },
        )
        }

        Spacer(Modifier.height(100.dp))
    }
    }

    // Lugar nuevo del mapa: fotos primero; se crea al publicar (26 Nov 2026).
    state.nuevoLugar?.let { lugar ->
        RecomendarFotosScreen(lugar, onClose = viewModel::cancelNuevoLugar) { jpegs, done ->
            viewModel.publicarNuevoLugar(lugar, jpegs) { ok -> if (ok) viewModel.load(); done(ok) }
        }
        return
    }

    if (state.showShareLugarSheet) {
        CompartirLugarSheet(
            step = shareLugarStep,
            nearbySpots = state.nearbySpots,
            isPrefetchingNearby = state.isPrefetchingNearby,
            userLat = state.shareLugarLat,
            userLng = state.shareLugarLng,
            categories = state.spotCategories,
            isSubmitting = state.isSharingLugar,
            errorMessage = state.shareLugarError,
            onDismiss = viewModel::closeShareLugar,
            onStep = { shareLugarStep = it },
            onPickSpot = viewModel::pickSpot,
            onPropose = { nombre, categoriaId -> viewModel.proposeSpot(nombre, categoriaId) },
            onProposeAt = { nombre, categoriaId, lat, lng ->
                viewModel.proposeSpot(nombre, categoriaId, lat, lng)
            },
        )
    }


    // Confirmación "¿Cancelar tu viaje?" — misma copy que iOS
    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            containerColor = BuddyColor.Surface,
            title = { Text("¿Cancelar tu viaje?", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = {
                Text(
                    "Se eliminarán todos los lugares de este viaje y sus momentos. No se puede deshacer.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { showCancelConfirm = false; viewModel.cancelSelectedTrip(); if (embedded) onTripCancelled() }) {
                    Text("Cancelar publicación", color = BuddyColor.ErrorRed, style = BuddyType.FootnoteBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text("Mantener", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
        )
    }

    // Confirmación "¿Eliminar este lugar?" — misma copy que iOS
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = BuddyColor.Surface,
            title = { Text("¿Eliminar este lugar?", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = {
                Text(
                    "Se quitará este lugar del viaje. El resto se mantiene.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { deleteTarget?.let(viewModel::deleteJourney); deleteTarget = null }) {
                    Text("Eliminar lugar", color = BuddyColor.ErrorRed, style = BuddyType.FootnoteBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancelar", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
        )
    }

    // Confirmación "¿Publicar esta historia?" — misma copy que iOS
    if (showPublishConfirm) {
        AlertDialog(
            onDismissRequest = { showPublishConfirm = false },
            containerColor = BuddyColor.Surface,
            title = { Text("¿Publicar esta historia?", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = {
                Text(
                    "Tu historia quedará visible para la comunidad. Después no podrás editarla.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPublishConfirm = false; publishSelectedTrip() }) {
                    Text("Publicar", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPublishConfirm = false }) {
                    Text("Cancelar", color = BuddyColor.InkMuted, style = BuddyType.FootnoteBold)
                }
            },
        )
    }

    // "Tu portada está en blanco" — misma copy que iOS
    if (showBlankAlert) {
        AlertDialog(
            onDismissRequest = { showBlankAlert = false },
            containerColor = BuddyColor.Surface,
            title = { Text("Tu portada está en blanco", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = {
                Text(
                    "Agrega al menos una foto a tu portada antes de publicarla.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { showBlankAlert = false }) {
                    Text("Entendido", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
        )
    }

    // Sheet de identidad — espejo de IdentitySheet(purpose: .publish) en iOS
    if (showLoginSheet) {
        com.buddy.app.core.designsystem.components.BuddySheet(onDismiss = { showLoginSheet = false }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.edge, vertical = Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text("Publica tu historia", style = BuddyType.Title3, color = BuddyColor.Ink)
                Text(
                    "Crea tu perfil para que la comunidad sepa quién comparte esta historia.",
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(50))
                        .background(BuddyColor.Canvas)
                        .border(1.dp, BuddyColor.Border, RoundedCornerShape(50))
                        .clickable(enabled = !isSigningIn) { sessionVm.signInWithGoogle(context) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSigningIn) {
                        androidx.compose.material3.CircularProgressIndicator(
                            Modifier.size(18.dp), color = BuddyColor.Ink, strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Continuar con Google", style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
                    }
                }
                if (signInError != null) {
                    Text(
                        signInError!!, style = BuddyType.Caption1, color = BuddyColor.ErrorRed,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
            }
        }
    }
}

/** Menú ⋯ del viaje — única acción: cancelar (destructiva), igual que iOS. */
@Composable
private fun TripActionsMenu(onCancelTrip: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.MoreHoriz, contentDescription = "Acciones de la publicación", tint = BuddyColor.Ink)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Cancelar publicación", color = BuddyColor.ErrorRed, style = BuddyType.Body) },
                onClick = { expanded = false; onCancelTrip() },
            )
        }
    }
}

/** Espejo de TripSelectorCard (iOS): cover 116×70 + nombre; borde brand al seleccionar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TripSelectorCard(
    journey: ApiJourney,
    isSelected: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val name = journey.destination?.name ?: journey.title ?: "Publicación"
    val outerShape = RoundedCornerShape(Radius.md + 2.dp)
    Column(
        Modifier
            .clip(outerShape)
            .background(if (isSelected) BuddyColor.Surface else Color.Transparent)
            .border(2.dp, if (isSelected) BuddyColor.Brand else Color.Transparent, outerShape)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(4.dp)
            .width(116.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AsyncImage(
            model = journey.destination?.coverUrl,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 116.dp, height = 70.dp).clip(RoundedCornerShape(Radius.md)),
        )
        Text(
            name,
            style = BuddyType.Caption1,
            color = if (isSelected) BuddyColor.Ink else BuddyColor.InkMuted,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

/** Empty state como iOS emptyCard: insignia pale sage, título y botón forest. */
@Composable
private fun EmptyTripsState(onRegister: () -> Unit) {
    Column(
        Modifier.padding(horizontal = Spacing.edge, vertical = Spacing.md).fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.05f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.05f))
            .clip(RoundedCornerShape(14.dp)).background(BuddyColor.Surface)
            .padding(horizontal = Spacing.md, vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(56.dp).background(BuddyColor.PaleSage, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Map, contentDescription = null, Modifier.size(26.dp), tint = BuddyColor.Brand)
        }
        Text("Tu próxima publicación te espera", style = BuddyType.Title3, color = BuddyColor.Ink, textAlign = TextAlign.Center)
        Text("Registra tu próximo destino y comparte tu publicación.", style = BuddyType.Callout,
             color = BuddyColor.InkMuted, textAlign = TextAlign.Center)
        Row(
            Modifier.padding(top = Spacing.xs).height(44.dp)
                .clip(RoundedCornerShape(50)).background(BuddyColor.Brand)
                .clickable(onClick = onRegister).padding(horizontal = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(16.dp), tint = BuddyColor.InkInverse)
            Text("Crear publicación", style = BuddyType.FootnoteBold, color = BuddyColor.InkInverse)
        }
    }
}
