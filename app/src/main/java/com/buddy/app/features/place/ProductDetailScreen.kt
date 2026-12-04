package com.buddy.app.features.place

import android.app.TimePickerDialog
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.data.model.soles
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.PhotoViewerDialog
import com.buddy.app.core.designsystem.components.ViewerHeader
import com.buddy.app.core.designsystem.components.ViewerPages
import com.buddy.app.features.business.OwnerSpots
import com.buddy.app.features.businesschat.BusinessChatTarget
import com.buddy.app.features.community.rememberMySession
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.trips.map.ProductCardFace
import kotlinx.coroutines.launch

/**
 * Detalle de un producto o servicio (iOS ProductDetailView, tableros «Inicio · Detalle…»,
 * 2 Dic 2026). La misma pantalla desde Inicio, Buscar, la ficha del negocio y «Más de».
 * Un producto se pide por chat; un servicio, con «Pedir reserva».
 */
@Composable
fun ProductDetailScreen(route: PlaceNav.ProductRoute, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val session by rememberMySession()
    val verified = session?.isVerified == true
    val card = route.card
    val product = route.product
    val spotId = card.id.lowercase()
    val ownerSpots by OwnerSpots.map.collectAsState()
    // El negocio de este producto es de quien mira: no puede pedirse a sí misma.
    val own = ownerSpots.containsKey(spotId)

    val shown = remember(product) { BusinessPageLogic.shown(product) }
    val service = remember(product, card) { BusinessPageLogic.isService(product, card.category) }
    var presId by rememberSaveable(product.id) { mutableStateOf(route.presId ?: shown.firstOrNull()?.id) }
    val selected = BusinessPageLogic.selected(product, presId)
    var qty by rememberSaveable(product.id) { mutableIntStateOf(1) }
    var others by remember(product.id) { mutableStateOf<List<FincasProduct>>(emptyList()) }
    var viewerStart by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(product.id) {
        others = runCatching { services.home.spotProducts(spotId).items }.getOrNull().orEmpty().filter { it.id != product.id }
    }
    LaunchedEffect(verified) { if (verified && !SavedProducts.loaded) SavedProducts.load(services) }

    val photos = remember(product, selected) { BusinessPageLogic.productPhotos(product, selected) }
    val pager = rememberPagerState { photos.size.coerceAtLeast(1) }
    // Otra presentación: vuelve a la primera foto (la suya).
    LaunchedEffect(presId) { if (pager.currentPage != 0) pager.scrollToPage(0) }
    val scroll = rememberScrollState()
    val goneAt = with(LocalDensity.current) { (DetailGalleryHeight - 140.dp).toPx() }
    val photoGone by remember { derivedStateOf { scroll.value > goneAt } }
    val total = selected?.price?.let { it * qty }

    Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("productDetailScreen")) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailGallery(photos, pager, "product|${product.id}", onOpen = { viewerStart = it }) {
                        BuddyIcon(if (service) BuddyIconName.Eventos else BuddyIconName.Productos, size = 48.dp)
                    }
                    if (!service && photos.size > 1) Thumbnails(photos, pager.currentPage,
                        onPick = { i -> scope.launch { pager.animateScrollToPage(i) } }, onMore = { viewerStart = 5 })
                }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Eyebrow(BusinessPageLogic.productEyebrow(card, service))
                        Text(product.name, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp,
                             color = BuddyColor.Verde900, lineHeight = 31.sp,
                             modifier = Modifier.semantics { heading() }.testTag("productName"))
                        selected?.let { s ->
                            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                s.price?.let { Text(soles(it), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900) }
                                if (s.label.isNotEmpty()) Text(BusinessPageLogic.priceUnit(s.label, service), fontSize = 15.sp,
                                                                color = BuddyColor.InkMuted, modifier = Modifier.padding(bottom = 4.dp))
                            }
                        }
                    }
                    if (!service && shown.size > 1) PresentationPicker(product, shown, selected?.id) { id ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); presId = id
                    }
                    product.description?.trim()?.takeIf { it.isNotEmpty() }?.let { d ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Descripción", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                                 modifier = Modifier.semantics { heading() })
                            Text(d, fontSize = 15.sp, color = BuddyColor.Verde900, lineHeight = 21.sp)
                        }
                    }
                    SellerRow(card, service)
                    if (service) {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BuddyColor.PaleSage)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.Info, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
                            Text("Pides la reserva y el negocio la confirma por chat. Pagas directamente al negocio.",
                                 fontSize = 13.sp, color = BuddyColor.Verde900)
                        }
                    }
                    if (others.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Más de ${BusinessPageLogic.readableName(card.name)}", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                                 color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
                            LazyRow(Modifier.bleed(20.dp),
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(others, key = { it.id }) { p ->
                                    Box(Modifier.pressable { PlaceNav.openProduct(card, p) }
                                            .semantics(mergeDescendants = true) {}.testTag("moreProductTile")) {
                                        ProductCardFace(p, BusinessPageLogic.shown(p).firstOrNull(), side = 128.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            DetailBottomBar(Modifier.testTag("productBottomBar")) {
                when {
                    // Inicio nunca muestra «Editar producto»: se edita desde Negocio.
                    own -> Text("Es tu negocio: así lo ven los viajeros. Para editarlo, ve a Negocio.",
                                fontSize = 13.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    service -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column {
                            selected?.price?.let { Text(soles(it), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900) }
                            selected?.label?.takeIf { it.isNotEmpty() }?.let {
                                Text(BusinessPageLogic.priceUnit(it, true), fontSize = 12.sp, color = BuddyColor.InkMuted)
                            }
                        }
                        PrimaryPill("Pedir reserva", Modifier.weight(1f).testTag("productReserve"), enabled = selected != null) {
                            selected?.let { PlaceNav.open(PlaceNav.Screen.Reserve(PlaceNav.ReserveRoute(card, product, it))) }
                        }
                    }
                    else -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QuantityStepper(qty, 1..99, "Cantidad", onChange = { qty = it })
                            PrimaryPill("Pedir por chat" + (total?.let { " · " + BusinessPageLogic.money(it) } ?: ""),
                                        Modifier.weight(1f).testTag("productOrder")) {
                                PlaceNav.openChat(BusinessChatTarget(
                                    title = card.name, spotId = spotId,
                                    card = BusinessPageLogic.orderCard(product, selected, qty),
                                    photoUrl = card.coverUrl, category = card.category,
                                    draft = BusinessPageLogic.orderMessage(product, selected, qty),
                                ))
                            }
                        }
                        Text(BusinessPageLogic.orderNote(selected), fontSize = 12.sp, lineHeight = 16.sp, color = BuddyColor.InkMuted,
                             textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        StatusScrim(photoGone)
        val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = topInset + 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            CircleBackButton(onClick = onClose, label = "Volver")
            Spacer(Modifier.weight(1f))
            if (verified) {
                val on = SavedProducts.isSaved(product.id)
                CircleAction(if (on) "Quitar de guardados" else "Guardar", Modifier.testTag("productSave"), onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        if (!SavedProducts.toggle(services, BusinessPageLogic.savedCopy(product, selected, card))) {
                            Toast.makeText(ctx, "No se pudo guardar. Revisa tu conexión.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) {
                    Icon(if (on) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null,
                         tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
                }
            }
            CircleAction("Compartir", onClick = {
                val text = "${product.name} de ${BusinessPageLogic.readableName(card.name)} en Villa Rica"
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
            }) {
                BuddyIcon(BuddyIconName.Compartir, size = 20.dp, color = BuddyColor.Verde900, duotone = false)
            }
        }
    }

    viewerStart?.let { start ->
        val pages = remember(photos) { ViewerPages.make(listOf(photos)) }
        PhotoViewerDialog(
            pages = pages, startPage = start.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
            onDismiss = { viewerStart = null },
            headerFor = { ViewerHeader(title = product.name, subtitle = selected?.price?.let(::soles), plain = true) },
            sourceKey = { p -> "product|${product.id}|${p.index}" },
            onShowing = { p -> scope.launch { pager.scrollToPage(p.index) } },
        )
    }
}

/** Miniaturas debajo de la foto (máx. 5 y «+N»): tocar una la muestra arriba. */
@Composable
private fun Thumbnails(photos: List<String>, current: Int, onPick: (Int) -> Unit, onMore: () -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(photos.take(5)) { i, u ->
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage)
                    .border(2.dp, if (current == i) BuddyColor.Verde900 else Color.Transparent, RoundedCornerShape(12.dp))
                    .pressable { onPick(i) }.semantics { contentDescription = "Foto ${i + 1}" }) {
                AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        if (photos.size > 5) item {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).pressable(onMore)
                    .semantics { contentDescription = "Ver las ${photos.size} fotos" }, contentAlignment = Alignment.Center) {
                Text("+${photos.size - 5}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            }
        }
    }
}

/** «Elige una presentación»: cantidad y precio, como los cargó el negocio. */
@Composable
private fun PresentationPicker(product: FincasProduct, shown: List<FincasProduct.Presentation>, selectedId: String?, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Elige una presentación", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                 modifier = Modifier.semantics { heading() })
            Text("Cantidad y precio, tal como los cargó el negocio.", fontSize = 13.sp, color = BuddyColor.InkMuted)
        }
        shown.forEach { pr ->
            val on = pr.id == selectedId
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 64.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                    .border(2.dp, if (on) BuddyColor.Verde900 else Color.Transparent, RoundedCornerShape(16.dp))
                    .pressable { onPick(pr.id) }.padding(horizontal = 16.dp)
                    .semantics(mergeDescendants = true) { selected = on }.testTag("presentationRow"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(22.dp).border(2.dp, if (on) BuddyColor.Verde900 else Color(0xFFB9B7AE), CircleShape),
                    contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.size(12.dp).background(BuddyColor.Verde900, CircleShape))
                }
                // Foto de cada presentación: distingue dos «250 g».
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(BuddyColor.PaleSage)) {
                    AsyncImage(pr.ownPhoto ?: product.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Text(pr.label.ifEmpty { "Presentación" }, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                     modifier = Modifier.weight(1f))
                pr.price?.let { Text(BusinessPageLogic.money(it), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900) }
            }
        }
    }
}

/** «Lo vende» / «Lo ofrece»: abre la ficha del negocio. */
@Composable
private fun SellerRow(card: ApiPlaceCard, service: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
            .pressable { PlaceNav.openBusiness(card) }.padding(12.dp)
            .semantics(mergeDescendants = true) {}.testTag("productSeller"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
            if (card.coverUrl != null) AsyncImage(card.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else BuddyIcon(BuddyIconName.Fincas, size = 24.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (service) "Lo ofrece" else "Lo vende", fontSize = 12.sp, color = BuddyColor.InkMuted)
            Text(BusinessPageLogic.readableName(card.name), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                 color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            listOfNotNull(card.category, card.destinationName).filter { it.isNotEmpty() }.joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted)
    }
}

/**
 * Pedir reserva (iOS ServiceReserveView, tablero «Inicio · Pedir reserva de un servicio»):
 * fecha desde mañana, hora y personas o cantidad. Hasta tener reservas, envía UN mensaje
 * al chat del negocio con la solicitud.
 */
@Composable
fun ServiceReserveScreen(route: PlaceNav.ReserveRoute, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val days = remember { BusinessPageLogic.reserveDays() }
    var day by rememberSaveable { mutableIntStateOf(0) }
    var hour by rememberSaveable { mutableIntStateOf(9) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var people by rememberSaveable { mutableIntStateOf(1) }
    // Transporte (iOS 041729a): ruta, ida y vuelta (cobra dos viajes) y hora de regreso.
    val trip = route.trip
    var pickup by rememberSaveable { mutableStateOf(trip?.pickup.orEmpty()) }
    var roundTrip by rememberSaveable { mutableStateOf(false) }
    var retHour by rememberSaveable { mutableIntStateOf(16) }
    var retMinute by rememberSaveable { mutableIntStateOf(0) }
    val ret = if (trip != null && roundTrip) retHour to retMinute else null
    val perPerson = BusinessPageLogic.perPerson(route.pres)
    val unitPrice = route.pres.price ?: 0.0
    val total = TransportLogic.total(unitPrice, people, ret != null)
    val qtyLabel = if (perPerson) "Personas" else "Cantidad"
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("serviceReserveScreen")) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = topInset + 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircleBackButton(onClick = onClose, label = "Volver")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Eyebrow(listOfNotNull(route.card.name, route.card.category).joinToString(" · "))
                    Text("Pedir reserva", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp,
                         color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
                }
            }
            if (trip != null) TripRouteSection(trip, pickup) { pickup = it }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Fecha", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                     modifier = Modifier.semantics { heading() })
                LazyRow(Modifier.bleed(20.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(days) { i, d ->
                        val on = i == day
                        Column(
                            Modifier.width(56.dp).defaultMinSize(minHeight = 64.dp).clip(RoundedCornerShape(16.dp))
                                .background(if (on) BuddyColor.Verde900 else Color.White)
                                .border(1.dp, if (on) Color.Transparent else Color(0xFFDAD8CF), RoundedCornerShape(16.dp))
                                .pressable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); day = i }
                                .semantics(mergeDescendants = true) { contentDescription = BusinessPageLogic.dayLong(d); selected = on }
                                .testTag("reserveDay"),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            val c = if (on) Color.White else BuddyColor.Verde900
                            Text(BusinessPageLogic.dayName(d), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c)
                            Text("${d.get(java.util.Calendar.DAY_OF_MONTH)}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = c)
                        }
                    }
                }
            }
            // Hora libre: aún no hay horarios por servicio.
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val timeLabel = if (trip != null) "Hora de recojo" else "Hora"
                Text(timeLabel, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, modifier = Modifier.weight(1f))
                Box(Modifier.defaultMinSize(minHeight = 44.dp).clip(RoundedCornerShape(10.dp)).background(BuddyColor.Lienzo)
                        .pressable { TimePickerDialog(ctx, { _, h, m -> hour = h; minute = m }, hour, minute, true).show() }
                        .padding(horizontal = 14.dp)
                        .semantics { contentDescription = "$timeLabel, ${BusinessPageLogic.timeText(hour, minute)}" }
                        .testTag("reserveTime"),
                    contentAlignment = Alignment.Center) {
                    Text(BusinessPageLogic.timeText(hour, minute), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                }
            }
            if (trip != null) TripReturnSection(trip, roundTrip, { roundTrip = it }, retHour, retMinute) { h, m -> retHour = h; retMinute = m }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(qtyLabel, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)
                    Text("${soles(unitPrice)} ${if (perPerson) "por persona" else "c/u"}", fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
                QuantityStepper(people, 1..50, qtyLabel, onChange = { people = it },
                                lessLabel = if (perPerson) "Menos personas" else "Menos cantidad",
                                moreLabel = if (perPerson) "Más personas" else "Más cantidad", height = 44.dp)
            }
        }
        DetailBottomBar {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val summary = if (trip != null) TransportLogic.summary(days[day], hour, minute, ret, perPerson, people)
                              else BusinessPageLogic.reserveSummary(days[day], hour, minute, perPerson, people)
                Text(summary, fontSize = 14.sp,
                     fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, modifier = Modifier.weight(1f).testTag("reserveSummary"))
                Text(BusinessPageLogic.money(total), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                     modifier = Modifier.testTag("reserveTotal"))
            }
            Text("Aún no pagas nada. ${BusinessPageLogic.readableName(route.card.name)} confirma por chat y le pagas directamente.",
                 fontSize = 12.sp, lineHeight = 16.sp, color = BuddyColor.InkMuted)
            // Con ruta, sin punto de recojo no se envía.
            PrimaryPill("Enviar solicitud", Modifier.fillMaxWidth().testTag("reserveSend"),
                        enabled = trip == null || TransportLogic.canSend(pickup)) {
                PlaceNav.openChat(BusinessChatTarget(
                    title = route.card.name, spotId = route.card.id.lowercase(),
                    card = BusinessPageLogic.reserveCard(route.product, route.pres),
                    photoUrl = route.card.coverUrl, category = route.card.category,
                    draft = if (trip != null) TransportLogic.message(route.product, days[day], hour, minute, trip, pickup, ret,
                                                                     perPerson, people, unitPrice)
                            else BusinessPageLogic.reserveMessage(route.product, days[day], hour, minute, perPerson, people, unitPrice),
                    autoSend = true,
                ))
            }
        }
    }
}
