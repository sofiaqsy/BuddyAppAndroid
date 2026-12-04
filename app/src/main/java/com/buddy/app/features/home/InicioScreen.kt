package com.buddy.app.features.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.TravelerAlias
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.Radius
import com.buddy.app.core.designsystem.Spacing
import com.buddy.app.core.designsystem.components.BuddyAvatar
import com.buddy.app.core.designsystem.components.BuddyLoading
import com.buddy.app.core.designsystem.components.BuddyPrimaryButton
import com.buddy.app.core.designsystem.components.BuddySheet
import com.buddy.app.core.designsystem.components.BuddyTextButton
import com.buddy.app.features.matching.MatchingViewModel
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/**
 * Espejo 1:1 de InicioView (iOS): locationContext ("Estás en X" / activar
 * ubicación), CategoryPickerView completo (hero, grid 2×3, CTA pill oscuro
 * con availability text integrado), RegisterCTACard y HISTORIAS DE VIAJEROS
 * (carrusel con scrim + nombre + dots + footer autor/duración).
 */
@Composable
fun InicioScreen(
    modifier: Modifier = Modifier,
    reselectToken: Int = 0,
    onOpenConexiones: () -> Unit = {},
    onOpenChat: (matchId: String, initialCategory: String?) -> Unit = { _, _ -> },
    /** Abre el lugar del carrusel en el mapa de su destino. Lo resuelve quien
     *  contiene la pantalla: el Home no conoce rutas, igual que en iOS. */
    onOpenPlace: (ApiPlaceCard) -> Unit = {},
    /** Abre el perfil de una persona: quien ayudó en Comunidad viva, o quien
     *  publicó una historia. */
    onOpenProfile: (travelerId: String, name: String?, avatarUrl: String?) -> Unit = { _, _, _ -> },
    /** "Consultar en X" — abre la conversación a pantalla completa. La monta
     *  quien contiene esta pantalla, fuera del Scaffold: dentro quedaría la
     *  barra de tabs asomando y no se leería como el chat que es. */
    onStartConversation: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    matchingViewModel: MatchingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val searchState by matchingViewModel.state.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants -> viewModel.onPermissionResult(grants.values.any { it }) }

    LaunchedEffect(state.needsLocationPermission) {
        if (state.needsLocationPermission) {
            permissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ))
        }
    }

    // GPS solo con la app al frente: en background el flujo de ubicación
    // seguía vivo en el ViewModel — calor y batería sin nadie mirando.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> viewModel.resumeTracking()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> viewModel.pauseTracking()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Con lugares guardados se muestran ya (como iOS, que abre con la copia de
    // disco y actualiza detrás); el esqueleto es solo para la primera vez.
    if (state.isLoading && state.exploreCards.isEmpty()) {
        androidx.compose.runtime.LaunchedEffect(Unit) { com.buddy.app.core.perf.PerfLog.sinceStartOnce("inicio-esqueleto") }
        com.buddy.app.features.home.inicio.InicioRowsSkeleton(modifier)
        return
    }

    val isPioneerRegistering by matchingViewModel.isPioneerRegistering.collectAsState()

    // La lógica de "pedir ayuda" (pioneer, findBuddy, buddy ya asignado) se
    // mudó a ConversacionPendienteHost: ahora la dispara el tema que se elige
    // DENTRO de la conversación, y esa vive fuera de esta pantalla.

    val ctxPermiso = androidx.compose.ui.platform.LocalContext.current
    val tieneUbicacion = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION).any {
        androidx.core.content.ContextCompat.checkSelfPermission(ctxPermiso, it) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    androidx.compose.runtime.CompositionLocalProvider(com.buddy.app.features.home.inicio.LocalRealFix provides
        (state.realLat?.let { la -> state.realLng?.let { lo -> la to lo } })) {
    com.buddy.app.features.home.inicio.InicioRows(
        cards = state.exploreCards,
        placeName = state.destinationName,
        destinationId = state.destinationId,
        onOpenPlace = onOpenPlace,
        reselectToken = reselectToken,
        userLat = state.stableLat ?: state.userLat,
        userLng = state.stableLng ?: state.userLng,
        userInVillaRica = state.userInVillaRica,
        modifier = modifier,
        activeBuddyName = null,
        onPickDestination = viewModel::chooseDestination,
        // La píldora «Activa tu ubicación» del encabezado pide el permiso (iOS tapLocationPill).
        onRequestLocation = {
            permissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ))
        },
        // «Activa tu ubicación…» solo sin permiso (iOS locationContext): con permiso y sin
        // ciudad aún (sin señal) no se muestra; la píldora del encabezado ya dice dónde estás.
        locationPrompt = if (state.effectiveHomeContext == null && (state.destinationName != null || !tieneUbicacion)) {
            {
                LocationContext(
                    city = state.destinationName,
                    onRequestPermission = {
                        permissionLauncher.launch(arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ))
                    },
                )
            }
        } else null,
    )
    }

    MatchingSheet(searchState, matchingViewModel, onOpenChat, onOpenConexiones)
}

// ── Location context — "Estás en X" / activar ubicación ───────────────────
@Composable
private fun LocationContext(city: String?, onRequestPermission: () -> Unit) {
    if (city != null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, Modifier.size(11.dp), tint = BuddyColor.Brand)
            Text("Estás en $city", style = BuddyType.Caption1.copy(fontWeight = FontWeight.SemiBold), color = BuddyColor.Brand)
        }
    } else {
        Row(
            Modifier.clickable(onClick = onRequestPermission),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.MyLocation, contentDescription = null, Modifier.size(13.dp), tint = BuddyColor.Brand)
            Text(
                "Activa tu ubicación para ver lugares cerca de ti",
                style = BuddyType.Caption1, color = BuddyColor.Brand,
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
                Modifier.size(10.dp), tint = BuddyColor.Brand.copy(alpha = 0.5f),
            )
        }
    }
}

/** Espejo de PublishedTripCard (iOS): carrusel con scrim, nombre, dots, footer. */
@Composable
internal fun PublishedTripCard(
    story: ApiJourney,
    /** La cara y el nombre llevan al perfil del autor; el resto del pie sigue
     *  abriendo la historia. Mismo reparto que en Comunidad viva: quien toca a
     *  una persona quiere ver a esa persona. */
    onOpenProfile: (travelerId: String, name: String?, avatarUrl: String?) -> Unit = { _, _, _ -> },
    /** El nombre del destino abre su mapa — mismo gesto que en Comunidad viva.
     *  Nil-safe: sin destination_id no hay guía que abrir y no hay gesto. */
    onOpenDestination: (destinationId: String, name: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val thumbs = story.pageThumbs.orEmpty().ifEmpty { listOfNotNull(story.coverUrl) }
    val destName = story.destination?.name ?: story.title ?: ""
    val authorName = TravelerAlias.displayName(story.users?.fullName, story.users?.id)

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(BuddyColor.Surface),
    ) {
        if (thumbs.isNotEmpty()) {
            val pagerState = rememberPagerState(pageCount = { thumbs.size })
            Box {
                HorizontalPager(state = pagerState) { page ->
                    AsyncImage(
                        model = thumbs[page],
                        contentDescription = destName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(0.8f),
                    )
                }
                // Scrim superior — legibilidad en fotos claras
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent))),
                )
                val destinoId = story.destination?.id ?: story.destinationId
                Text(
                    destName,
                    style = BuddyType.FootnoteBold,
                    color = Color.White,
                    modifier = Modifier
                        .padding(start = 14.dp, top = 12.dp)
                        .then(
                            if (destinoId != null) {
                                Modifier.clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                ) { onOpenDestination(destinoId, destName) }
                            } else Modifier,
                        ),
                )
                if (thumbs.size > 1) {
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        repeat(thumbs.size) { i ->
                            Box(
                                Modifier.size(6.dp).background(
                                    if (i == pagerState.currentPage) Color.White else Color.White.copy(alpha = 0.5f),
                                    CircleShape,
                                ),
                            )
                        }
                    }
                }
            }
        }
        // Footer minimalista: viajero + duración
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val autorId = story.users?.id
            val gestoAutor = if (autorId != null) {
                Modifier.clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) { onOpenProfile(autorId, story.users?.fullName, story.users?.avatarUrl) }
            } else Modifier
            Box(gestoAutor) {
                BuddyAvatar(imageUrl = story.users?.avatarUrl, name = authorName, size = 24.dp)
            }
            Text(
                authorName, style = BuddyType.Footnote, color = BuddyColor.Ink,
                modifier = Modifier.weight(1f).then(gestoAutor),
            )
            durationLine(story)?.let {
                Text(it, style = BuddyType.Subhead, color = BuddyColor.InkMuted)
            }
        }
    }
}

private fun durationLine(j: ApiJourney): String? {
    val a = parseDate(j.arrivalAt) ?: return null
    val d = parseDate(j.departureAt) ?: return null
    if (d < a) return null
    val days = maxOf(1, ChronoUnit.DAYS.between(a, d).toInt())
    return if (days == 1) "1 día" else "$days días"
}

private fun parseDate(iso: String?): LocalDate? = iso?.let {
    runCatching { OffsetDateTime.parse(it).toLocalDate() }.getOrNull()
        ?: runCatching { LocalDate.parse(it.take(10)) }.getOrNull()
}

// ── Sheet de búsqueda (searching / matched / failed) ───────────────────────
@Composable
private fun MatchingSheet(
    searchState: MatchingViewModel.SearchState,
    viewModel: MatchingViewModel,
    onOpenChat: (matchId: String, initialCategory: String?) -> Unit,
    onOpenConexiones: () -> Unit,
) {
    if (searchState is MatchingViewModel.SearchState.Idle) return
    BuddySheet(
        onDismiss = {
            if (searchState is MatchingViewModel.SearchState.Searching) viewModel.cancelSearch()
            else viewModel.dismiss()
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.edge, vertical = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            when (searchState) {
                is MatchingViewModel.SearchState.Searching -> {
                    val categoryLabel = when (searchState.category) {
                        "transport" -> "Transporte"
                        "accommodation" -> "Alojamiento"
                        "food" -> "Comer"
                        "shopping" -> "Compras"
                        "translation" -> "Traducir"
                        "activities" -> "Actividades"
                        "emergency" -> "Seguridad"
                        "recommendations" -> "Consejos"
                        else -> "Ayuda"
                    }
                    BuddyLoading(Modifier.height(60.dp))
                    Text("Buscando un buddy para ti…", style = BuddyType.Title3, color = BuddyColor.Ink)
                    Text("Para: $categoryLabel", style = BuddyType.Headline, color = BuddyColor.Brand, fontWeight = FontWeight.SemiBold)
                    Text("Te conectaremos con la primera persona disponible.", style = BuddyType.Subhead, color = BuddyColor.InkMuted)
                    BuddyTextButton("Cancelar búsqueda", onClick = { viewModel.cancelSearch() })
                }
                is MatchingViewModel.SearchState.Matched -> {
                    BuddyAvatar(imageUrl = searchState.buddy?.avatarUrl, name = searchState.buddy?.fullName, size = 64.dp)
                    Text(
                        "¡${TravelerAlias.displayName(searchState.buddy?.fullName, searchState.buddy?.id)} está listo para ayudarte!",
                        style = BuddyType.Title3, color = BuddyColor.Ink,
                    )
                    BuddyPrimaryButton("Ir a la conversación", onClick = {
                        // Chat directo con la card de la intención elegida (como iOS)
                        val matchId = searchState.matchId
                        val category = searchState.category
                        viewModel.dismiss()
                        onOpenChat(matchId, category)
                    })
                }
                is MatchingViewModel.SearchState.Failed -> {
                    Text(searchState.message, style = BuddyType.Subhead, color = BuddyColor.InkMuted)
                    BuddyTextButton("Entendido", onClick = { viewModel.dismiss() })
                }
                else -> {}
            }
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}
