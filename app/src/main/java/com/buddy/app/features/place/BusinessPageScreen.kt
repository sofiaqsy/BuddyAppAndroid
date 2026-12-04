package com.buddy.app.features.place

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import com.buddy.app.features.business.EntryInfo
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CategoryGlyph
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.PhotoViewerDialog
import com.buddy.app.core.designsystem.components.ViewerHeader
import com.buddy.app.core.designsystem.components.ViewerPages
import com.buddy.app.core.designsystem.components.photoSource
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.business.HoursSummary
import com.buddy.app.features.business.OwnerSpots
import com.buddy.app.features.business.SpotInfo
import com.buddy.app.features.businesschat.BizCard
import com.buddy.app.features.businesschat.BusinessChatTarget
import com.buddy.app.features.community.rememberMySession
import com.buddy.app.features.home.inicio.plainDistance
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.trips.map.ApiGalleryVisit
import com.buddy.app.features.trips.map.ProductCardFace
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Ficha del negocio · Pantalla completa (iOS BusinessPageView, Keyla 2 Dic 2026): galería,
 * estado y «Escribir», sobre el negocio, productos y servicios, fotos de adentro, horario,
 * para tu visita, ubicación y fotos de viajeros. Una sección solo sale si hay datos.
 *
 * [onEdit]: el dueño mirando SU negocio; abre el panel de edición de siempre.
 */
@Composable
fun BusinessPageScreen(card: ApiPlaceCard, onClose: () -> Unit, onEdit: (ApiPlaceCard) -> Unit) {
    val ctx = LocalContext.current
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val session by rememberMySession()
    val verified = session?.isVerified == true
    val spotId = card.id.lowercase()
    val ownerSpots by OwnerSpots.map.collectAsState()
    val isOwner = ownerSpots.containsKey(spotId)
    val canUpload = verified && !isOwner

    var info by remember(spotId) { mutableStateOf<SpotInfo?>(null) }
    var ownerUrls by remember(spotId) { mutableStateOf<List<String>>(emptyList()) }
    var products by remember(spotId) { mutableStateOf<List<FincasProduct>>(emptyList()) }
    var linked by remember(spotId) { mutableStateOf(false) }
    var visits by remember(spotId) { mutableStateOf<List<ApiGalleryVisit>>(emptyList()) }
    /** Datos de la visita cuando el negocio también es lugar turístico. */
    var touristVisit by remember(spotId) { mutableStateOf<VisitInfo?>(null) }
    /** Negocios de transporte de la zona: «¿Necesitas transporte?» abre su lista. */
    val allSpots by remember { PlaceSpots.flow(ctx) }.collectAsState()
    val transportPlaces = remember(allSpots) { BusinessPageLogic.transportPlaces(allSpots) }
    /** Fotos, la primera que se ve y de dónde salen (la galería o «Cómo es por dentro»). */
    var viewer by remember { mutableStateOf<Triple<List<String>, Int, String>?>(null) }

    LaunchedEffect(spotId) {
        coroutineScope {
            launch {
                info = SpotSaves.load(services, spotId)
            }
            launch {
                // Todo negocio puede tener «Cómo llegar» (iOS, Keyla 3 Dic 2026): se lee siempre.
                // Si falla (poca señal), se queda lo que ya se mostraba.
                runCatching { services.place.visitInfo(spotId).info }.getOrNull()?.let { touristVisit = it }
            }
            launch {
                ownerUrls = runCatching { services.business.ownerPhotos(spotId).photos }.getOrNull()
                    .orEmpty().sortedBy { it.position }.map { it.url }.filter { it.isNotEmpty() }
            }
            launch {
                // Sin productos (o sin señal) no hay a quién escribir: igual que iOS.
                val page = runCatching { services.home.spotProducts(spotId) }.getOrNull()
                products = page?.items.orEmpty()
                linked = page != null && page.linked != false
            }
        }
    }
    LaunchedEffect(spotId, PlaceNav.galleryVersion) {
        runCatching { services.map.spotGallery(spotId).visits }.onSuccess { visits = it }
    }

    val photos = remember(card, ownerUrls, visits) { BusinessPageLogic.heroPhotos(card, ownerUrls, visits) }
    val pager = rememberPagerState { photos.size.coerceAtLeast(1) }
    val open = info?.hours?.let { BusinessPageLogic.openText(it) }
    val scroll = rememberScrollState()
    val goneAt = with(LocalDensity.current) { (DetailGalleryHeight - 140.dp).toPx() }
    val photoGone by remember { derivedStateOf { scroll.value > goneAt } }
    // Barra «Escribir» quitada para viajeros (iOS, Keyla 3 Dic 2026); el dueño mantiene «Editar».
    val showsBar = isOwner
    val chat = {
        PlaceNav.openChat(BusinessChatTarget(
            title = card.name, spotId = spotId,
            card = BizCard(kind = "place", title = card.name, subtitle = card.category, spotId = spotId),
            photoUrl = card.coverUrl, category = card.category,
        ))
    }

    Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("businessPageScreen")) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                DetailGallery(photos, pager, "business|$spotId", onOpen = { viewer = Triple(photos, it, "business|$spotId") }) {
                    CategoryGlyph(card.category.orEmpty(), size = 48.dp)
                }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 56.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    BusinessPageBody(
                        card, open, info, touristVisit, products, ownerUrls, visits, canUpload, transportPlaces,
                        onOpenPhotos = { list, start, prefix -> viewer = Triple(list, start, prefix) },
                    )
                }
            }
            if (showsBar) {
                DetailBottomBar(Modifier.testTag("businessBottomBar")) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(BusinessPageLogic.readableName(card.name), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                                 color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            open?.let { (isOpen, text) ->
                                Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                     color = if (isOpen) BuddyColor.Success else BuddyColor.InkMuted)
                            }
                        }
                        PrimaryPill(if (isOwner) "Editar" else "Escribir", Modifier.testTag("businessBarAction"),
                                    onClick = { if (isOwner) onEdit(card) else chat() })
                    }
                }
            }
        }

        // La hora no queda sobre el contenido cuando la foto ya subió.
        StatusScrim(photoGone)
        // Volver, editar o guardar, y compartir quedan fijos arriba al desplazar.
        val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = topInset + 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            CircleBackButton(onClick = onClose, label = "Volver")
            Spacer(Modifier.weight(1f))
            if (isOwner) {
                CircleAction("Editar mi negocio", onClick = { onEdit(card) }) {
                    Icon(Icons.Outlined.Edit, null, tint = BuddyColor.Verde900, modifier = Modifier.size(20.dp))
                }
            }
            if (verified && !isOwner) {
                val saved = SpotSaves.isSaved(spotId)
                CircleAction(if (saved) "Quitar de guardados" else "Guardar", Modifier.testTag("businessSave"), enabled = info != null, onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        if (!SpotSaves.toggle(services, spotId)) {
                            Toast.makeText(ctx, "No se pudo guardar. Revisa tu conexión.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) {
                    Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null,
                         tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
                }
            }
            CircleAction("Compartir", onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, BusinessPageLogic.shareText(card))
                ctx.startActivity(Intent.createChooser(send, null))
            }) {
                BuddyIcon(BuddyIconName.Compartir, size = 20.dp, color = BuddyColor.Verde900, duotone = false)
            }
        }
    }

    viewer?.let { (list, start, prefix) ->
        val pages = remember(list) { ViewerPages.make(listOf(list)) }
        PhotoViewerDialog(
            pages = pages, startPage = start.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
            onDismiss = { viewer = null },
            headerFor = { ViewerHeader(title = BusinessPageLogic.readableName(card.name), plain = true) },
            sourceKey = { p -> "$prefix|${p.index}" },
            onShowing = { p -> if (prefix.startsWith("business")) scope.launch { pager.scrollToPage(p.index) } },
        )
    }
}

/**
 * El contenido de la ficha bajo la galería (sin red: todo llega por parámetros, así una prueba
 * lo dibuja con datos de ejemplo). Negocio normal o, si activó «Lugar turístico» y hay datos de
 * la visita, el tablero «Ficha · Negocio que también es lugar turístico» (iOS, Keyla 3 Dic 2026).
 */
@Composable
internal fun BusinessPageBody(
    card: ApiPlaceCard,
    open: Pair<Boolean, String>?,
    info: SpotInfo?,
    touristVisit: VisitInfo?,
    products: List<FincasProduct>,
    ownerUrls: List<String>,
    visits: List<ApiGalleryVisit>,
    canUpload: Boolean,
    transportPlaces: List<ApiPlaceCard>,
    onOpenPhotos: (List<String>, Int, String) -> Unit,
) {
    val spotId = card.id.lowercase()
    TitleBlock(card, open, info)
    val about = info?.about?.takeIf { it.isNotBlank() }
    val tags = info?.tags.orEmpty()
    val tourist = info?.touristKind != null
    val aboutBlock: @Composable () -> Unit = {
        if (about != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PlaceSectionTitle(if (tourist) "Sobre el lugar" else "Sobre el negocio")
                Text(about, fontSize = 15.sp, color = BuddyColor.Verde900, lineHeight = 21.sp)
                if (tags.isNotEmpty()) OutlineTags(tags, filled = true)
            }
        } else if (tags.isNotEmpty()) OutlineTags(tags, filled = true)
    }
    val entry = info?.entry?.takeIf { it.charges && it.rates.isNotEmpty() }
    val shown = BusinessPageLogic.communityVisits(visits, ownerUrls)
    val community: @Composable () -> Unit = {
        if (BusinessPageLogic.travelerPhotos(visits, ownerUrls).isNotEmpty() || canUpload) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val posts = TouristPlaceLogic.withPhoto(visits).size
                SectionHeader(
                    "Lo que comparten los viajeros", eyebrow = "COMUNIDAD",
                    link = if (TouristPlaceLogic.showsSeeAll(visits, canUpload)) "Ver $posts" else null,
                    linkLabel = "Ver las $posts publicaciones de viajeros",
                    onLink = { PlaceNav.openCommunity(PlaceNav.CommunityRoute(spotId, card.name, canUpload)) },
                )
                CommunityPhotoRow(visits = shown, spotId = spotId, canUpload = canUpload)
            }
        }
    }
    val v = touristVisit
    if (tourist && v != null) {
        // Tablero «Ficha · Negocio que también es lugar turístico» (iOS, Keyla 3 Dic 2026):
        // recuadros, sobre el lugar, TU VISITA (cómo llegar, qué llevar, entrada, horario,
        // para tu visita) y DEL NEGOCIO (productos, fotos, comunidad).
        TouristFactsGrid(v, entryText = BusinessPageLogic.touristEntryText(info?.entry))
        aboutBlock()
        TouristDivider("TU VISITA")
        val name = BusinessPageLogic.readableName(card.name)
        if (BusinessPageLogic.hasLocation(card)) {
            TouristHowToGet(
                v, name, reference = info?.reference, mapCard = card,
                onMap = { PlaceNav.open(PlaceNav.Screen.FocusMap(card)) },
                // Transporte (iOS 041729a): siempre; sin servicios muestra los pasos para llegar.
                onTransport = { PlaceNav.open(PlaceNav.Screen.Transport(PlaceNav.TransportRoute(name, transportPlaces, v))) },
            )
        } else TouristHowToGet(v, name)
        TouristBring(v)
        entry?.let { EntrySection(it) }
        info?.hours?.takeIf { it.size == 7 }?.let { HoursSection(it) }
        info?.let { VisitSection(card, it) }
        TouristDivider("DEL NEGOCIO")
        if (products.isNotEmpty()) TouristProductsSection(card, products)
        if (ownerUrls.isNotEmpty()) InsidePhotos(spotId, ownerUrls, "Cómo es el lugar") { start -> onOpenPhotos(ownerUrls, start, "inside|$spotId") }
        community()
    } else {
        // Entrada (tablero «Ficha del negocio», 3 Dic 2026): solo si el negocio cobra.
        entry?.let { EntrySection(it) }
        aboutBlock()
        if (products.isNotEmpty()) ProductsSection(card, products)
        if (ownerUrls.isNotEmpty()) InsidePhotos(spotId, ownerUrls, "Cómo es por dentro") { start -> onOpenPhotos(ownerUrls, start, "inside|$spotId") }
        info?.hours?.takeIf { it.size == 7 }?.let { HoursSection(it) }
        info?.let { VisitSection(card, it) }
        // «Ubicación» quitada (iOS, Keyla 3 Dic 2026); en su lugar «Cómo llegar» para cualquier
        // negocio: los pasos del dueño o, sin pasos, solo el último paso con el mapa pequeño.
        // La señal solo se muestra en un Lugar turístico.
        if (BusinessPageLogic.hasLocation(card)) {
            val name = BusinessPageLogic.readableName(card.name)
            val visit = (touristVisit ?: VisitInfo.Empty).withoutSignal
            TouristHowToGet(
                visit, name, reference = info?.reference, mapCard = card,
                onMap = { PlaceNav.open(PlaceNav.Screen.FocusMap(card)) },
                onTransport = { PlaceNav.open(PlaceNav.Screen.Transport(PlaceNav.TransportRoute(name, transportPlaces, visit))) },
            )
        }
        community()
    }
}

@Composable
private fun TitleBlock(card: ApiPlaceCard, open: Pair<Boolean, String>?, info: SpotInfo?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Eyebrow(BusinessPageLogic.eyebrow(card, info?.touristKind))
        Text(BusinessPageLogic.readableName(card.name), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
             letterSpacing = (-0.6).sp, color = BuddyColor.Verde900, lineHeight = 33.sp,
             modifier = Modifier.semantics { heading() }.testTag("businessName"))
        val dist = plainDistance(card)
        if (dist != null || open != null) {
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dist?.let { Text(it, fontSize = 14.sp, color = BuddyColor.InkMuted) }
                if (dist != null && open != null) Text("·", fontSize = 14.sp, color = BuddyColor.InkMuted)
                open?.let { (isOpen, text) ->
                    Box(Modifier.size(7.dp).background(if (isOpen) BuddyColor.Success else BuddyColor.ErrorRed, CircleShape))
                    val (first, rest) = BusinessPageLogic.statusParts(text)
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = if (isOpen) BuddyColor.Success else BuddyColor.InkMuted, fontWeight = FontWeight.SemiBold)) { append(first) }
                        withStyle(SpanStyle(color = BuddyColor.InkMuted)) { append(rest) }
                    }, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // «Lugar privado · te atiende Rosa» (tablero del lugar turístico, 3 Dic 2026).
        if (info?.touristKind != null) {
            Row(Modifier.padding(top = 4.dp).height(28.dp).background(Color(0xFFDDE5DC), CircleShape).padding(horizontal = 10.dp)
                    .semantics(mergeDescendants = true) {}.testTag("businessPrivateChip"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Home, null, tint = BuddyColor.Verde900, modifier = Modifier.size(14.dp))
                Text(BusinessPageLogic.privateChip(info.attendant?.name), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                     color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // Sin «Escribir» aquí (Keyla, 3 Dic 2026): está en la barra de abajo.
    }
}

/** «Entrada»: el precio desde, «Pagas al llegar», cada tarifa y lo que incluye. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntrySection(e: EntryInfo) {
    val line = Color(0xFFEFEEE8)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceSectionTitle("Entrada")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
                   .padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 6.dp).testTag("businessEntry")) {
            Row(Modifier.padding(bottom = 12.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).background(TouristTone.FeeBg, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ConfirmationNumber, null, tint = TouristTone.DividerText, modifier = Modifier.size(20.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(BusinessPageLogic.entryHeadline(e), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)
                    Text("Pagas al llegar · no necesitas reservar", fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
            }
            e.rates.forEach { r ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(line))
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(r.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                        r.note?.takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted) }
                    }
                    Text(EntryInfo.money(r.price), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)
                }
            }
            if (e.includes.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(line))
                Column(Modifier.padding(top = 10.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Incluye", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        e.includes.forEach { t ->
                            Row(Modifier.height(30.dp).background(TouristTone.FreeBg, CircleShape).padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Filled.Check, null, tint = BuddyColor.Verde900, modifier = Modifier.size(13.dp))
                                Text(t, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** «Productos y servicios» en fila (negocio que es lugar turístico): tarjetas de 150 con su precio. */
@Composable
private fun TouristProductsSection(card: ApiPlaceCard, products: List<FincasProduct>) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeader("Productos y servicios", link = "Ver ${products.size}",
                      linkLabel = "Ver los ${products.size} productos y servicios",
                      onLink = { PlaceNav.open(PlaceNav.Screen.Products(card)) })
        LazyRow(Modifier.bleed(20.dp), contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(products, key = { it.id }) { p ->
                val s = BusinessPageLogic.shown(p)
                val service = BusinessPageLogic.isService(p, card.category)
                val cover = p.coverUrl ?: s.firstOrNull()?.let { it.photos?.firstOrNull()?.url ?: it.photoUrl }
                Column(Modifier.width(150.dp).pressable { PlaceNav.openProduct(card, p) }
                           .semantics(mergeDescendants = true) {}.testTag("businessProductCard"),
                       verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(150.dp).clip(RoundedCornerShape(18.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
                        if (cover != null) AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else BuddyIcon(if (service) BuddyIconName.Eventos else BuddyIconName.Productos, size = 28.dp)
                        if (service) {
                            Text("Servicio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TouristTone.FeeText,
                                 modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                     .background(TouristTone.FeeBg, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                    Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(p.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 2,
                             overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
                        if (s.size > 1) Text("${s.size} presentaciones", fontSize = 12.sp, color = BuddyColor.InkMuted)
                        else s.firstOrNull()?.label?.takeIf { it.isNotEmpty() }?.let {
                            Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BusinessPageLogic.rowPrice(p)?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900) }
                    }
                }
            }
        }
    }
}

/** «Productos y servicios»: las 3 primeras en una lista blanca; «Ver N» abre todas. */
@Composable
private fun ProductsSection(card: ApiPlaceCard, products: List<FincasProduct>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader("Productos y servicios", eyebrow = "LO QUE OFRECE", link = "Ver ${products.size}",
                      linkLabel = "Ver los ${products.size} productos y servicios",
                      onLink = { PlaceNav.open(PlaceNav.Screen.Products(card)) })
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)) {
            products.take(3).forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 84.dp), color = BuddyColor.Hairline)
                ProductRow(card, p)
            }
        }
    }
}

@Composable
private fun ProductRow(card: ApiPlaceCard, p: FincasProduct) {
    val service = BusinessPageLogic.isService(p, card.category)
    val cover = p.coverUrl ?: BusinessPageLogic.shown(p).firstOrNull()?.ownPhoto
    Row(
        Modifier.fillMaxWidth().pressable { PlaceNav.openProduct(card, p) }.padding(12.dp)
            .semantics(mergeDescendants = true) {}.testTag("businessProductRow"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(60.dp).clip(RoundedCornerShape(14.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
            if (cover != null) AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else BuddyIcon(if (service) BuddyIconName.Eventos else BuddyIconName.Productos, size = 24.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (service) Text("Servicio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Terracota600)
            Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 2,
                 overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
            BusinessPageLogic.rowDetail(p, service)?.let { Text(it, fontSize = 13.sp, color = BuddyColor.InkMuted) }
        }
        BusinessPageLogic.rowPrice(p)?.let { price ->
            Column(horizontalAlignment = Alignment.End) {
                Text(price, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, maxLines = 1)
                BusinessPageLogic.rowUnit(p, service)?.let { Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1) }
            }
        }
    }
}

/** «Cómo es por dentro» («Cómo es el lugar» si es turístico): solo las fotos del negocio; las de viajeros van en Comunidad. */
@Composable
private fun InsidePhotos(spotId: String, urls: List<String>, title: String, onOpen: (Int) -> Unit) {
    val side = ((LocalConfiguration.current.screenWidthDp - 40 - 16) / 3).dp
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title, eyebrow = "FOTOS",
                      link = if (urls.size > 3) "Ver ${urls.size}" else null,
                      linkLabel = "Ver las ${urls.size} fotos", onLink = { onOpen(0) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            urls.take(3).forEachIndexed { i, url ->
                Box(Modifier.size(side).clip(RoundedCornerShape(14.dp)).background(BuddyColor.PaleSage)
                        .pressable { onOpen(i) }.semantics { contentDescription = "Foto ${i + 1} de ${urls.size}" }) {
                    AsyncImage(url, null, contentScale = ContentScale.Crop,
                               modifier = Modifier.fillMaxSize().photoSource("inside|$spotId|$i"))
                    if (i == 2 && urls.size > 3) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                            Text("+${urls.size - 3}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Horario resumido (iOS, Keyla 3 Dic 2026): «Hoy» arriba y luego los días seguidos con el mismo
 * horario juntos («Lunes a viernes», «Sábado», «Todos los días»).
 */
@Composable
private fun HoursSection(hours: List<DayHours>) {
    val today = HoursSummary.today()
    val todayDay = hours.firstOrNull { it.day == today }
    val groups = remember(hours) { BusinessPageLogic.hoursGroups(hours) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceSectionTitle("Horario")
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Horario. ${HoursSummary.nowText(hours)}. ${HoursSummary.text(hours)}"
                }.testTag("businessHours"),
        ) {
            todayDay?.let { t ->
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp).background(Color(0xFFE3F0E6)).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(BusinessPageLogic.dayLabel(t.day, today), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                         color = BuddyColor.Verde900, modifier = Modifier.weight(1f))
                    Text(BusinessPageLogic.dayHoursText(t), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                }
            }
            groups.forEach { g ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEFEEE8)))
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(g.label, fontSize = 14.sp, color = BuddyColor.InkMuted, modifier = Modifier.weight(1f))
                    Text(g.value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                         color = if (g.open) BuddyColor.Verde900 else BuddyColor.InkMuted)
                }
            }
        }
    }
}

/** «Para tu visita»: quién atiende, formas de pago y que Buddy no cobra. */
@Composable
private fun VisitSection(card: ApiPlaceCard, info: SpotInfo) {
    val attendant = info.attendant?.takeIf { it.name != null || it.replyTime != null }
    if (info.paymentMethods.isEmpty() && attendant == null) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceSectionTitle("Para tu visita")
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            attendant?.let { a ->
                Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).background(BuddyColor.Salvia100, CircleShape), contentAlignment = Alignment.Center) {
                        Text(BusinessPageLogic.initials(a.name ?: card.name), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Te atiende ${a.name ?: BusinessPageLogic.readableName(card.name)}", fontSize = 15.sp,
                             fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                        a.replyTime?.let { Text(it, fontSize = 13.sp, color = BuddyColor.InkMuted) }
                    }
                }
            }
            if (info.paymentMethods.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Formas de pago", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                    OutlineTags(info.paymentMethods.map(BusinessPageLogic::paymentLabel))
                }
            }
            Text("Pagas directamente al negocio. Buddy no cobra.", fontSize = 13.sp, color = BuddyColor.InkMuted)
        }
    }
}

/**
 * «Ver N» productos (iOS BusinessProductsScreen): todo lo que ofrece el negocio en una
 * cuadrícula de 3, una tarjeta por presentación; tocar una abre su detalle.
 */
@Composable
fun BusinessProductsScreen(card: ApiPlaceCard, onClose: () -> Unit) {
    val services = rememberPlaceServices()
    val spotId = card.id.lowercase()
    var products by remember(spotId) { mutableStateOf<List<FincasProduct>?>(null) }
    var failed by remember(spotId) { mutableStateOf(false) }
    LaunchedEffect(spotId) {
        val page = runCatching { services.home.spotProducts(spotId) }.getOrNull()
        failed = page == null
        products = page?.items.orEmpty()
    }
    val entries = remember(products) { products.orEmpty().flatMap { p -> p.entries().map { p to it } } }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val side = ((LocalConfiguration.current.screenWidthDp - 40 - 16) / 3).dp

    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("businessProductsScreen")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = topInset + 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircleBackButton(onClick = onClose, label = "Volver")
            Text("Productos y servicios", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                 modifier = Modifier.semantics { heading() })
        }
        when {
            products == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.Verde900, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
            entries.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(if (failed) "No pudimos cargar los productos. Revisa tu conexión." else "Este negocio aún no muestra productos.",
                     fontSize = 15.sp, color = BuddyColor.InkMuted)
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp + bottomInset),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(entries, key = { (p, pr) -> "${p.id}-${pr?.id}" }) { (p, pr) ->
                    Box(Modifier.pressable { PlaceNav.openProduct(card, p, pr?.id) }
                            .semantics(mergeDescendants = true) {}.testTag("businessProductTile")) {
                        ProductCardFace(p, pr, side = side)
                    }
                }
            }
        }
    }
}
