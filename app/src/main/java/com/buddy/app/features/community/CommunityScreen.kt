package com.buddy.app.features.community

import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Place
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiUserRef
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
    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopToken) { if (scrollToTopToken > 0) listState.animateScrollToItem(0) }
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
                state.isLoading && stories.isEmpty() -> item(key = "skeleton") { Spacer(Modifier.height(24.dp)); Skeleton() }
                state.failed -> item(key = "failed") { Failed { viewModel.load() } }
                stories.isEmpty() -> item(key = "empty") { Empty() }
                else -> {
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
private fun TravelersRow(travelers: List<ApiUserRef>, onOpenProfile: (String, String?, String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(horizontal = Edge), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Viajeros", style = BuddyType.Title3, color = BuddyColor.Brand, modifier = Modifier.semantics { heading() })
            Text("${travelers.size}", style = BuddyType.FootnoteBold, color = BuddyColor.Brand,
                 modifier = Modifier.background(BuddyColor.PaleSage, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp))
        }
        LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(travelers, key = { it.id!! }) { u ->
                val name = CommunityLogic.capitalized(u.fullName)
                Column(Modifier.width(72.dp).clickable { onOpenProfile(u.id!!, u.fullName, u.avatarUrl) }
                    .semantics(mergeDescendants = true) { contentDescription = "Perfil de $name" }
                    .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Sin anillo de "historia" (iOS, 28 Nov 2026): tocar abre el perfil.
                    Box(Modifier.size(64.dp).shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f),
                            spotColor = Color.Black.copy(alpha = 0.08f))
                        .border(1.dp, BuddyColor.Ink.copy(alpha = 0.06f), CircleShape)) {
                        Avatar(u.avatarUrl, name, 64)
                    }
                    Text(CommunityLogic.firstName(u.fullName), style = BuddyType.Footnote, color = BuddyColor.Ink, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StoryRow(title: String, subtitle: String, items: List<ApiJourney>, showsPlace: Boolean,
                     onOpenMap: (() -> Unit)?, onOpenStory: (ApiJourney) -> Unit,
                     onOpenProfile: (String, String?, String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Título y subtítulo; "Ver todo" abre el mapa del destino (iOS, 28 Nov 2026).
        Row(Modifier.padding(horizontal = Edge).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = BuddyType.Title3, color = BuddyColor.Brand, modifier = Modifier.semantics { heading() })
                Text(subtitle, style = BuddyType.Footnote, color = BuddyColor.InkMuted)
            }
            if (onOpenMap != null) Row(
                Modifier.defaultMinSize(minHeight = 48.dp).clickable(onClick = onOpenMap)
                    .semantics(mergeDescendants = true) { contentDescription = "Ver todo en $title" }
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ver todo", style = BuddyType.FootnoteBold, color = BuddyColor.Brand)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.Brand, modifier = Modifier.size(18.dp))
            }
        }
        val rowState = androidx.compose.foundation.lazy.rememberLazyListState()
        com.buddy.app.core.designsystem.components.FollowViewer(rowState) { k ->
            if (k.startsWith("$title|")) items.indexOfFirst { "$title|${it.id}" == k } else -1
        }
        LazyRow(state = rowState, contentPadding = PaddingValues(horizontal = Edge, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.id }) { j -> StoryCard(j, showsPlace, { onOpenStory(j) }, onOpenProfile, "$title|") }
        }
    }
}

/** Tarjeta vertical: foto 200x250, destino, fotos y autor (iOS StoryCarouselCard). */
@Composable
internal fun StoryCard(j: ApiJourney, showsPlace: Boolean, onOpen: () -> Unit, onOpenProfile: (String, String?, String?) -> Unit, keyPrefix: String = "") {
    val cover = j.pageThumbs?.firstOrNull() ?: j.coverUrl
    // La imagen original, sin recortar: el recorte la dejaba borrosa (Keyla, 29 Nov 2026).
    val coverIsPage = false
    val place = CommunityLogic.destName(j)
    val author = CommunityLogic.capitalized(j.users?.fullName)
    val photos = j.pageThumbs?.size ?: 0
    Column(Modifier.width(200.dp)
        .shadow(6.dp, CardShape, ambientColor = Color.Black.copy(alpha = 0.05f), spotColor = Color.Black.copy(alpha = 0.05f))
        .clip(CardShape).background(BuddyColor.Surface).testTag("storyCard")) {
        Box(Modifier.width(200.dp).height(250.dp).background(BuddyColor.PaleSage)
            .then(com.buddy.app.core.designsystem.components.photoSourceModifier(keyPrefix + j.id)).clickable(onClick = onOpen)
            .semantics { contentDescription = "Publicación de $author en $place" }) {
            // Misma foto 4:5 en todas: la portada sin el margen claro de la página (iOS).
            if (cover != null) AsyncImage(
                model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(cover).apply { if (coverIsPage) transformations(TrimPageMargin) }.crossfade(true).build(),
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(BuddyColor.PaleSage, BuddyColor.SageTint)))) {
                Text(place, style = BuddyType.Title3, color = BuddyColor.Brand, maxLines = 3,
                     modifier = Modifier.align(Alignment.BottomStart).padding(16.dp))
            }
            if (showsPlace) {
                Row(Modifier.padding(10.dp).height(28.dp).background(BuddyColor.Surface, CircleShape).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Filled.Place, null, tint = BuddyColor.Brand, modifier = Modifier.size(14.dp))
                    Text(place, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (photos > 1) {
                Text("$photos fotos", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                     modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 10.dp)
                         .background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
        val uid = j.users?.id
        Row(Modifier.fillMaxWidth().then(if (uid != null) Modifier.clickable { onOpenProfile(uid, j.users?.fullName, j.users?.avatarUrl) } else Modifier)
            .height(48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(j.users?.avatarUrl, author, 26)
            Text(author, style = BuddyType.FootnoteBold, color = BuddyColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                 modifier = Modifier.weight(1f))
            // Me gusta y guardar a la derecha (Keyla, 29 Nov 2026).
            TripReactionButtons(j)
        }
    }
}

@Composable
private fun Avatar(url: String?, name: String, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
        Text(name.take(1), fontSize = (size * 0.4f).sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Brand)
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun Skeleton() {
    Column(Modifier.padding(horizontal = Edge).fillMaxWidth().clip(CardShape).background(BuddyColor.Surface)
        .semantics { contentDescription = "Cargando publicaciones" }) {
        Box(Modifier.fillMaxWidth().height(300.dp).background(BuddyColor.GroupedBg))
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(24.dp).background(BuddyColor.GroupedBg, CircleShape))
            Box(Modifier.width(100.dp).height(13.dp).background(BuddyColor.GroupedBg, RoundedCornerShape(4.dp)))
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



/**
 * Recorta el margen claro y uniforme alrededor de la foto de una portada (el
 * papel de la página del álbum), como iOS UIImage.trimmingPageMargin. Si no hay
 * margen claro o el recorte queda muy pequeño, la deja igual.
 */
private object TrimPageMargin : coil.transform.Transformation {
    override val cacheKey = "trimPageMargin-v1"
    override suspend fun transform(input: android.graphics.Bitmap, size: coil.size.Size): android.graphics.Bitmap {
        val w = 64; val h = maxOf(1, w * input.height / input.width)
        val small = android.graphics.Bitmap.createScaledBitmap(input, w, h, true)
        val px = IntArray(w * h); small.getPixels(px, 0, w, 0, 0, w, h)
        fun r(c: Int) = (c shr 16) and 0xFF
        fun g(c: Int) = (c shr 8) and 0xFF
        fun b(c: Int) = c and 0xFF
        val bg = px[0]
        if (r(bg) + g(bg) + b(bg) <= 600) return input
        fun paper(x: Int, y: Int): Boolean { val c = px[y * w + x]
            return kotlin.math.abs(r(c) - r(bg)) + kotlin.math.abs(g(c) - g(bg)) + kotlin.math.abs(b(c) - b(bg)) < 36 }
        fun rowPaper(y: Int) = (0 until w).count { paper(it, y) } > w * 9 / 10
        fun colPaper(x: Int, y0: Int, y1: Int) = (y0..y1).count { paper(x, it) } > (y1 - y0 + 1) * 9 / 10
        var top = 0; var bottom = h - 1
        while (top < bottom && rowPaper(top)) top++
        while (bottom > top && rowPaper(bottom)) bottom--
        var left = 0; var right = w - 1
        while (left < right && colPaper(left, top, bottom)) left++
        while (right > left && colPaper(right, top, bottom)) right--
        left = minOf(left + 2, right); right = maxOf(right - 2, left)
        top = minOf(top + 2, bottom); bottom = maxOf(bottom - 2, top)
        val fw = (right - left + 1).toDouble() / w; val fh = (bottom - top + 1).toDouble() / h
        if (fw * fh >= 0.85 || fw <= 0.15 || fh <= 0.15) return input
        val sx = input.width.toDouble() / w; val sy = input.height.toDouble() / h
        val x0 = (left * sx).toInt(); val y0 = (top * sy).toInt()
        val cw = minOf(input.width - x0, ((right - left + 1) * sx).toInt())
        val ch = minOf(input.height - y0, ((bottom - top + 1) * sy).toInt())
        return android.graphics.Bitmap.createBitmap(input, x0, y0, cw, ch)
    }
}
