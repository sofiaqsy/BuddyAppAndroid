package com.buddy.app.features.place

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SignalCellularOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.soles
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.features.home.inicio.pressable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * «Transporte · Para llegar a X» (iOS TransportListView, 041729a, Keyla 3 Dic 2026): los servicios de
 * los negocios de transporte de la zona con la tarjeta de servicio de «Productos y servicios». Una
 * acción por tarjeta: «Pedir reserva», que abre Pedir reserva con la ruta. Tocar la tarjeta abre el
 * detalle del servicio.
 */
@Composable
fun TransportListScreen(route: PlaceNav.TransportRoute, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var offers by remember { mutableStateOf<List<TransportLogic.Offer>?>(null) }
    LaunchedEffect(route) {
        val services = PlaceServices.get(ctx)
        offers = coroutineScope {
            route.businesses.map { b ->
                async { runCatching { services.home.spotProducts(b.id.lowercase()).items }.getOrNull().orEmpty().let { TransportLogic.offers(b, it) } }
            }.awaitAll().flatten()
        }.let(TransportLogic::sorted)
    }
    val noSignal = route.visit?.hasSignal == false
    TransportListContent(
        placeName = route.placeName, offers = offers, visit = route.visit, onClose = onClose,
        onOpenDetail = { o -> PlaceNav.openProduct(o.card, o.product, o.pres.id) },
        onReserve = { o ->
            PlaceNav.open(PlaceNav.Screen.Reserve(PlaceNav.ReserveRoute(o.card, o.product, o.pres,
                trip = TransportLogic.Trip(destination = route.placeName, noSignal = noSignal))))
        },
    )
}

/** La pantalla sin red: [offers] null = cargando. */
@Composable
internal fun TransportListContent(
    placeName: String,
    offers: List<TransportLogic.Offer>?,
    visit: VisitInfo?,
    onClose: () -> Unit,
    onOpenDetail: (TransportLogic.Offer) -> Unit,
    onReserve: (TransportLogic.Offer) -> Unit,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val companies = remember(offers) { TransportLogic.companies(offers.orEmpty()) }
    val shown = remember(offers, filter) { TransportLogic.filtered(offers.orEmpty(), filter) }

    Column(
        Modifier.fillMaxSize().background(BuddyColor.Hueso).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = top + 8.dp, bottom = bottom + 32.dp)
            .testTag("transportScreen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircleBackButton(onClick = onClose, label = "Volver")
            Column {
                Text("PARA LLEGAR A ${placeName.uppercase(java.util.Locale("es", "PE"))}", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                     letterSpacing = 1.1.sp, color = BuddyColor.Terracota600, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Transporte", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                     modifier = Modifier.semantics { heading() })
            }
        }
        if (companies.size > 1) Row(Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp)
                                        .testTag("transportChips"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Todos", filter == null, { filter = null }, height = 36.dp)
            companies.forEach { c -> FilterPill(c, filter == c, { filter = if (filter == c) null else c }, height = 36.dp) }
        }
        if (visit?.hasSignal == false) {
            NoSignalNote("En $placeName no hay señal de celular. Acuerda la hora de regreso antes de ir.")
        }
        when {
            offers == null -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
            offers.isEmpty() -> {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(androidx.compose.ui.graphics.Color.White)
                           .padding(16.dp).testTag("transportEmpty"),
                       verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Aún no hay transporte en Buddy para este lugar", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                         color = BuddyColor.Verde900)
                    Text("Mientras tanto, estos son los pasos para llegar.", fontSize = 13.sp, color = BuddyColor.InkMuted)
                }
                if (visit != null && visit.steps.isNotEmpty()) TouristHowToGet(visit, placeName)
            }
            else -> {
                shown.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { o -> OfferCard(o, Modifier.weight(1f), { onOpenDetail(o) }, { onReserve(o) }) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text("Pagas directamente al conductor. Buddy no cobra.", fontSize = 12.sp, color = BuddyColor.InkMuted,
                     textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
    }
}

/** La tarjeta de servicio de «Productos y servicios» + negocio, precio con su unidad y «Pedir reserva». */
@Composable
private fun OfferCard(o: TransportLogic.Offer, modifier: Modifier, onOpen: () -> Unit, onReserve: () -> Unit) {
    val cover = BusinessPageLogic.presCover(o.product, o.pres)
    Column(modifier.testTag("transportOffer"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().pressable(onOpen).semantics(mergeDescendants = true) { role = Role.Button },
               verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(BuddyColor.PaleSage),
                contentAlignment = Alignment.Center) {
                if (cover != null) AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else BuddyIcon(BuddyIconName.Eventos, size = 28.dp)
                Box(Modifier.align(Alignment.TopStart).padding(8.dp).height(24.dp).background(TouristTone.FeeBg, CircleShape)
                        .padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text("Servicio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TouristTone.FeeText)
                }
            }
            Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(o.product.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 2,
                     overflow = TextOverflow.Ellipsis)
                TransportLogic.companyLine(o)?.let {
                    Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                o.pres.price?.let { price ->
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(soles(price), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                             modifier = Modifier.alignByBaseline())
                        Text(TransportLogic.unitText(o.pres.unit), fontSize = 12.sp, color = BuddyColor.InkMuted,
                             modifier = Modifier.alignByBaseline())
                    }
                }
            }
        }
        PrimaryPill("Pedir reserva", Modifier.fillMaxWidth().testTag("transportReserve"), minHeight = 40.dp, fontSize = 14.sp,
                    onClick = onReserve)
    }
}

/** Aviso naranja: el lugar marcó «Sin señal de celular» (iOS NoSignalNote). */
@Composable
internal fun NoSignalNote(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TouristTone.FeeBg).padding(14.dp)
            .semantics(mergeDescendants = true) {}.testTag("noSignalNote"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.SignalCellularOff, null, tint = TouristTone.FeeText, modifier = Modifier.size(16.dp).padding(top = 1.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TouristTone.FeeText, lineHeight = 18.sp)
    }
}

// ── Pedir reserva con ruta (iOS ServiceReserveView.tripRoute / tripReturn) ─────────────

/** «Ruta»: dónde te recoge (editable, «Plaza de Villa Rica» por defecto) y el destino. */
@Composable
internal fun TripRouteSection(trip: TransportLogic.Trip, pickup: String, onPickup: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Ruta", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
             modifier = Modifier.semantics { heading() })
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(androidx.compose.ui.graphics.Color.White)
                   .padding(horizontal = 16.dp).testTag("tripRoute")) {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Te recoge en", fontSize = 12.sp, color = BuddyColor.InkMuted)
                val style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                BasicTextField(pickup, onPickup, singleLine = true, textStyle = style, cursorBrush = SolidColor(BuddyColor.Verde900),
                               modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Te recoge en" }.testTag("tripPickup"),
                               decorationBox = { inner ->
                                   Box {
                                       if (pickup.isEmpty()) Text("Dónde te recoge", style = style.copy(color = BuddyColor.InkMuted))
                                       inner()
                                   }
                               })
            }
            HorizontalDivider(color = BuddyColor.Verde900.copy(alpha = 0.08f))
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
                   verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Destino", fontSize = 12.sp, color = BuddyColor.InkMuted)
                Text(trip.destination, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            }
        }
    }
}

/** «¿Te recoge de vuelta?»: Solo ida / Ida y vuelta, la hora de regreso y el aviso sin señal. */
@Composable
internal fun TripReturnSection(
    trip: TransportLogic.Trip, roundTrip: Boolean, onRoundTrip: (Boolean) -> Unit,
    retHour: Int, retMinute: Int, onReturnTime: (Int, Int) -> Unit,
) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("¿Te recoge de vuelta?", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
             modifier = Modifier.semantics { heading() })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Solo ida", !roundTrip, { onRoundTrip(false) }, Modifier.testTag("tripOneWay"))
            FilterPill("Ida y vuelta", roundTrip, { onRoundTrip(true) }, Modifier.testTag("tripRoundTrip"))
        }
        if (roundTrip) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(androidx.compose.ui.graphics.Color.White)
                               .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Hora de regreso", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                 modifier = Modifier.weight(1f))
            val text = BusinessPageLogic.timeText(retHour, retMinute)
            Box(Modifier.defaultMinSize(minHeight = 44.dp).clip(RoundedCornerShape(10.dp)).background(BuddyColor.Lienzo)
                    .pressable { android.app.TimePickerDialog(ctx, { _, h, m -> onReturnTime(h, m) }, retHour, retMinute, true).show() }
                    .padding(horizontal = 14.dp)
                    .semantics { contentDescription = "Hora de regreso, $text"; role = Role.Button }
                    .testTag("tripReturnTime"),
                contentAlignment = Alignment.Center) {
                Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
            }
        }
        if (trip.noSignal) NoSignalNote("En ${trip.destination} no hay señal: deja el regreso acordado.")
    }
}
