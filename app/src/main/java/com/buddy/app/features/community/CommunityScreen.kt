package com.buddy.app.features.community

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.CircularProgressIndicator
import com.buddy.app.core.designsystem.components.UploadStatus
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.Spacing
import com.buddy.app.core.designsystem.components.BuddyIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.features.trips.TravelerStoriesViewModel

private val Edge = 20.dp
private val CardShape = RoundedCornerShape(16.dp)

/**
 * Pestaña Comunidad, espejo de CommunityView + StoriesRowsView (iOS, rediseño del
 * 1 Dic 2026): «COMPARTE Y DESCUBRE · Comunidad» con buscar y «+», chips (Todo,
 * Personas que sigo, destinos), «LO ÚLTIMO · Recientes» y una fila «FOTOS DE» por
 * destino. Con búsqueda o filtro, una cuadrícula. Tocar una foto abre la
 * Publicación (estándar de publicaciones, Keyla 1 Dic 2026).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    modifier: Modifier = Modifier,
    onOpenProfile: (travelerId: String, name: String?, avatarUrl: String?) -> Unit = { _, _, _ -> },
    @Suppress("UNUSED_PARAMETER") onOpenDestination: (destinationId: String, name: String) -> Unit = { _, _ -> },
    /** «+»: el mismo flujo que Yo «Nuevo trip». */
    onNewTrip: () -> Unit = {},
    scrollToTopToken: Int = 0,
    viewModel: TravelerStoriesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (state.stories.isEmpty()) viewModel.load() }
    // Al terminar una subida o publicar, «Recientes» se recarga en silencio (iOS, 4 Dic 2026).
    val contentVersion = UploadStatus.contentVersion
    LaunchedEffect(contentVersion) { viewModel.onContentVersion(contentVersion) }
    val listState = rememberLazyListState()
    // Tocar Comunidad otra vez: arriba y recarga con el esqueleto, como Inicio (iOS, Keyla 4 Dic 2026).
    LaunchedEffect(scrollToTopToken) {
        if (scrollToTopToken > 0) { viewModel.reloadShowingSkeleton(); listState.animateScrollToItem(0) }
    }
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val session by rememberMySession()
    val verified = session?.isVerified == true
    LaunchedEffect(verified) { FollowStore.load(ctx) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by remember { mutableStateOf<CommunityFilter>(CommunityFilter.All) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(searching) { if (searching) runCatching { focus.requestFocus() } }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stories = state.stories
    val half = (LocalConfiguration.current.screenWidthDp.dp - Spacing.edge * 2 - 12.dp) / 2
    fun pick(f: CommunityFilter) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        filter = if (filter == f && f != CommunityFilter.All) CommunityFilter.All else f
    }

    PullToRefreshBox(
        isRefreshing = state.isLoading && stories.isNotEmpty(),
        onRefresh = { viewModel.load() },
        modifier = modifier.fillMaxSize().background(BuddyColor.Canvas),
    ) {
        LazyColumn(state = listState, contentPadding = PaddingValues(top = topInset + 12.dp, bottom = 32.dp),
                   modifier = Modifier.fillMaxSize().testTag("communityList")) {
            item(key = "title") {
                Row(Modifier.padding(horizontal = Edge).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Eyebrow("COMPARTE Y DESCUBRE")
                        Text("Comunidad", fontSize = 32.sp, fontWeight = Heavy, color = BuddyColor.Verde900,
                             modifier = Modifier.semantics { heading() })
                    }
                    HeaderCircle(if (searching) "Cerrar búsqueda" else "Buscar en la comunidad", BuddyColor.Surface, {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        searching = !searching
                        if (!searching) query = ""
                    }) {
                        BuddyIcon(if (searching) BuddyIconName.Cerrar else BuddyIconName.Buscar, size = 20.dp, duotone = false)
                    }
                    // Mismo flujo de 3 pasos que Yo «Nuevo trip» (Keyla, 1 Dic 2026).
                    HeaderCircle("Compartir una publicación", BuddyColor.Verde900, {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onNewTrip()
                    }) {
                        Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
            }
            if (searching) item(key = "search") {
                Row(Modifier.padding(start = Edge, end = Edge, top = 14.dp).fillMaxWidth().height(46.dp)
                        .background(BuddyColor.Surface, CircleShape).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuddyIcon(BuddyIconName.Buscar, size = 18.dp, color = BuddyColor.InkMuted, duotone = false)
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Viajero, lugar o destino", fontSize = 15.sp, color = BuddyColor.InkFaint)
                        BasicTextField(query, { query = it }, singleLine = true,
                            textStyle = TextStyle(fontSize = 15.sp, color = BuddyColor.Ink),
                            cursorBrush = SolidColor(BuddyColor.Verde900),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("communitySearch"))
                    }
                }
            }
            when {
                state.showSkeleton || (state.isLoading && stories.isEmpty()) -> item(key = "skeleton") { Skeleton() }
                state.failed -> item(key = "failed") { Failed { viewModel.load() } }
                stories.isEmpty() -> item(key = "empty") { Empty() }
                else -> {
                    item(key = "refreshing") {
                        AnimatedVisibility(state.isRefreshing, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp).testTag("communityRefreshing")
                                    .semantics(mergeDescendants = true) {},
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(14.dp), color = BuddyColor.InkMuted, strokeWidth = 2.dp)
                                Text("Actualizando…", style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                            }
                        }
                    }
                    item(key = "chips") {
                        LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 18.dp)) {
                            item { CommunityChip("Todo", filter == CommunityFilter.All) { pick(CommunityFilter.All) } }
                            // Segundo lugar (iOS, Keyla 3 Dic 2026): visible sin desplazar los destinos.
                            if (verified) item {
                                CommunityChip("Personas que sigo", filter == CommunityFilter.Following) { pick(CommunityFilter.Following) }
                            }
                            items(CommunityLogic.destinationNames(stories)) { d ->
                                CommunityChip(d, filter == CommunityFilter.Destination(d)) { pick(CommunityFilter.Destination(d)) }
                            }
                        }
                    }
                    if (query.isNotBlank() || filter != CommunityFilter.All) {
                        // Con filtro o búsqueda: todas las publicaciones que coinciden, en cuadrícula.
                        val list = CommunityLogic.visible(stories, filter, query) { FollowStore.isFollowing(it) }
                        item(key = "count") {
                            Column(Modifier.padding(start = Edge, end = Edge, top = 20.dp, bottom = 12.dp),
                                   verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(CommunityLogic.publicationsText(list.size), fontSize = 13.sp, color = BuddyColor.InkMuted)
                                if (list.isEmpty()) Text(
                                    if (filter == CommunityFilter.Following)
                                        "Aún no sigues a nadie, o quienes sigues no han publicado. Toca un nombre y luego «Seguir»."
                                    else "No encontramos publicaciones con esa búsqueda.",
                                    fontSize = 15.sp, color = BuddyColor.InkMuted)
                            }
                        }
                        items(list.chunked(2), key = { "grid-" + it.first().id }) { pair ->
                            Row(Modifier.padding(horizontal = Edge, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { j ->
                                    CompactTripCard(j, width = half, height = 220.dp, onOpen = { CommunityNav.openPost(j) }, onOpenProfile = onOpenProfile)
                                }
                            }
                        }
                    } else {
                        item(key = "recent") {
                            // Ordenada por fecha (Keyla, 29 Nov 2026).
                            val recent = CommunityLogic.recent(stories)
                            Column(Modifier.padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CommunitySectionHeader("LO ÚLTIMO", "Recientes", "Lo último que compartieron")
                                LazyRow(contentPadding = PaddingValues(horizontal = Edge, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(recent, key = { it.id }) { j ->
                                        RecentTripCard(j, onOpen = { CommunityNav.openPost(j) },
                                            onOpenComments = { CommunityNav.openPost(j, comments = true) }, onOpenProfile = onOpenProfile)
                                    }
                                }
                            }
                        }
                        CommunityLogic.bigGroups(stories).forEach { (name, items) ->
                            item(key = "dest-$name") {
                                Box(Modifier.padding(top = 34.dp)) { CityRow(name, items, onOpenProfile = onOpenProfile) }
                            }
                        }
                        val singles = CommunityLogic.singles(stories)
                        if (singles.isNotEmpty()) item(key = "more") {
                            Box(Modifier.padding(top = 34.dp)) {
                                CityRow("Más publicaciones", singles, eyebrow = "OTROS DESTINOS", linkable = false, onOpenProfile = onOpenProfile)
                            }
                        }
                    }
                }
            }
        }
        // La hora y la batería sobre el fondo de la app, no sobre el texto (iOS statusBarScrim).
        Box(Modifier.fillMaxWidth().height(topInset).background(BuddyColor.Canvas))
    }
}

/** Botón redondo de 44 del encabezado (buscar, «+»), en un área táctil de 48. */
@Composable
private fun HeaderCircle(label: String, background: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(44.dp)
            .shadow(if (background == BuddyColor.Surface) 2.dp else 0.dp, CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
            .background(background, CircleShape), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun Avatar(url: String?, name: String, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
        Text(name.take(1), fontSize = (size * 0.4f).sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Brand)
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Esqueleto con la forma de las filas (iOS CommunitySkeleton, Keyla 3 Dic 2026): chips y dos
 *  filas de tarjetas del tamaño real (foto 270x320 y pie con autor). */
@Composable
private fun Skeleton() {
    val sk: @Composable (Modifier, androidx.compose.ui.unit.Dp) -> Unit = { m, r ->
        com.buddy.app.core.designsystem.components.SkeletonBox(m, r)
    }
    Column(Modifier.fillMaxWidth().padding(top = 18.dp).clipToBounds()
               .clearAndSetSemantics { contentDescription = "Cargando publicaciones"; testTag = "communitySkeleton" },
           verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Row(Modifier.padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 150, 100).forEach { w -> sk(Modifier.size(w.dp, 34.dp), 17.dp) }
        }
        repeat(2) {
            Column(Modifier.padding(start = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                sk(Modifier.size(90.dp, 11.dp), 4.dp)
                sk(Modifier.size(160.dp, 24.dp), 6.dp)
                sk(Modifier.size(200.dp, 13.dp), 4.dp)
                Row(Modifier.padding(top = 8.dp).wrapContentWidth(Alignment.Start, unbounded = true),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(2) {
                        Column(Modifier.width(270.dp).clip(RoundedCornerShape(22.dp)).background(BuddyColor.Surface)) {
                            sk(Modifier.size(270.dp, 320.dp), 0.dp)
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                sk(Modifier.size(26.dp), 13.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    sk(Modifier.size(90.dp, 12.dp), 4.dp)
                                    sk(Modifier.size(60.dp, 10.dp), 4.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Failed(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally,
           verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("No pudimos cargar las publicaciones", style = BuddyType.Callout, color = BuddyColor.InkMuted)
        Text("Reintentar", style = BuddyType.FootnoteBold, color = BuddyColor.Ink,
             modifier = Modifier.clip(CircleShape).background(BuddyColor.Surface).border(1.dp, BuddyColor.Border, CircleShape)
                 .clickable(onClick = onRetry).padding(horizontal = 24.dp, vertical = 10.dp))
    }
}

@Composable
private fun Empty() {
    Column(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally,
           verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Aún nadie ha contado su paso por aquí", style = BuddyType.Callout, color = BuddyColor.Ink)
        Text("Cuando termines tu publicación, la tuya será la primera.", style = BuddyType.Footnote, color = BuddyColor.InkMuted, textAlign = TextAlign.Center)
    }
}
