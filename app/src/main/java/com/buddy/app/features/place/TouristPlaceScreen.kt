package com.buddy.app.features.place

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import com.buddy.app.features.home.inicio.pullUp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.PhotoViewerDialog
import com.buddy.app.core.designsystem.components.ViewerHeader
import com.buddy.app.core.designsystem.components.ViewerPages
import com.buddy.app.core.designsystem.components.photoSource
import com.buddy.app.features.community.rememberMySession
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.trips.map.ApiGalleryVisit
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Lugar turístico · Ficha completa (iOS TouristPlaceView, Keyla 1-3 Dic 2026): foto grande y el
 * cuerpo que sube sobre ella, datos de la visita, nota de entrada gratis, cómo llegar (con
 * «¿Necesitas transporte?»), qué llevar, negocios de paso (con su entrada si cobran) y lo que
 * dicen los viajeros. Sin «Ubicación» ni «Ve con un guía local» (Keyla, 3 Dic 2026).
 * Miradores, naturaleza y plaza abren esto; los negocios, su ficha. Las secciones sin datos no
 * se muestran.
 */
@Composable
fun TouristPlaceScreen(card: ApiPlaceCard, onClose: () -> Unit, onOpenPlace: (ApiPlaceCard) -> Unit) {
    val ctx = LocalContext.current
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val session by rememberMySession()
    val verified = session?.isVerified == true
    val spotId = card.id.lowercase()

    var visit by remember(spotId) { mutableStateOf<VisitInfo?>(null) }
    var about by remember(spotId) { mutableStateOf<String?>(null) }
    var visits by remember(spotId) { mutableStateOf<List<ApiGalleryVisit>>(emptyList()) }
    var nearby by remember(spotId) { mutableStateOf<List<ApiPlaceCard>>(emptyList()) }
    /** Negocios de «Cerca de aquí» que cobran su propia entrada: id → «Entrada S/ 10.00». */
    var nearbyFees by remember(spotId) { mutableStateOf<Map<String, String>>(emptyMap()) }
    /** El negocio real de «¿Necesitas transporte?»; sin uno, la fila no sale. */
    var transport by remember(spotId) { mutableStateOf<ApiPlaceCard?>(null) }
    var viewerStart by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(spotId) {
        coroutineScope {
            launch { visit = runCatching { services.place.visitInfo(spotId).info }.getOrNull() }
            launch { SpotSaves.load(services, spotId) }
            val dest = async {
                val id = card.destinationId ?: return@async emptyList()
                runCatching { services.matching.places(id) }.getOrNull().orEmpty()
            }
            val around = async {
                val la = card.lat ?: return@async emptyList()
                val lo = card.lng ?: return@async emptyList()
                runCatching { services.home.placeShares(limit = 12, lat = la, lng = lo).items }.getOrNull().orEmpty()
            }
            val destPlaces = dest.await()
            about = destPlaces.firstOrNull { it.id.lowercase() == spotId }?.description?.takeIf { it.isNotBlank() }
            val cards = around.await()
            transport = TouristPlaceLogic.transport(cards, destPlaces, card.destinationName)
            nearby = TouristPlaceLogic.nearby(card, cards)
            // ¿Cuáles de esos negocios cobran entrada? (en paralelo, máx. 6)
            nearbyFees = nearby.map { n ->
                async { TouristPlaceLogic.nearbyFee(runCatching { services.business.spotInfo(n.id.lowercase()) }.getOrNull()?.entry)?.let { n.id to it } }
            }.awaitAll().filterNotNull().toMap()
        }
    }
    // La galería se vuelve a pedir al publicar una foto aquí o en «Ver N».
    LaunchedEffect(spotId, PlaceNav.galleryVersion) {
        runCatching { services.map.spotGallery(spotId).visits }.onSuccess { visits = it }
    }

    val photos = remember(card, visits) { TouristPlaceLogic.heroPhotos(card, visits) }
    val pager = rememberPagerState { photos.size.coerceAtLeast(1) }
    val scroll = rememberScrollState()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    /** Dónde empieza «Cerca de aquí» dentro de la página: «Ver cuáles» baja hasta ahí. */
    var nearbyTop by remember { mutableStateOf(0) }
    val openCommunity = { PlaceNav.openCommunity(PlaceNav.CommunityRoute(spotId, card.name, verified)) }

    Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("touristPlaceScreen")) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("touristPlaceList")) {
            // ── Foto grande ─────────────────────────────────────────────────
            // Foto entera, con sus proporciones reales, sobre la misma foto desenfocada, como en la
            // página del negocio (iOS, Keyla 4 Dic 2026). 430 dp, como la galería del negocio.
            Box(Modifier.fillMaxWidth().height(DetailGalleryHeight).background(BuddyColor.Arena)) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
                    val url = photos.getOrNull(i)
                    if (url != null) {
                        Box(Modifier.fillMaxSize()) {
                            BlurredPhotoFill(url)
                            AsyncImage(
                                model = url, contentDescription = "Foto de ${card.name}", contentScale = ContentScale.Fit,
                                // Bajo los botones de arriba y sobre la hoja que sube 28 dp.
                                modifier = Modifier.fillMaxSize().padding(top = 54.dp, bottom = 28.dp)
                                    .photoSource("tourist|$spotId|$i").pressable { viewerStart = i },
                            )
                        }
                    }
                }
                if (photos.size > 1) {
                    // Sobre la parte de la foto que el cuerpo no tapa.
                    Text("${pager.currentPage + 1} / ${photos.size} fotos", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                         color = Color.White,
                         modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 44.dp)
                             .background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }

            // El cuerpo sube sobre la foto con las esquinas de arriba redondas, como en el diseño.
            Column(
                Modifier.fillMaxWidth().pullUp(28.dp)
                    .background(BuddyColor.Lienzo, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 40.dp + bottomInset),
                verticalArrangement = Arrangement.spacedBy(30.dp),
            ) {
                TitleBlock(card, visit)
                visit?.takeIf { it.hasFacts }?.let { TouristFactsGrid(it) }
                visit?.takeIf { it.isFree }?.let {
                    FreeEntryNote(someNearbyCharge = nearbyFees.isNotEmpty(), onSeeWhich = {
                        val bar = with(density) { (topInset + 60.dp).roundToPx() }
                        scope.launch { scroll.animateScrollTo((nearbyTop - bar).coerceAtLeast(0)) }
                    })
                }
                about?.let { text ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlaceSectionTitle("Sobre el lugar")
                        Text(text, fontSize = 15.sp, color = BuddyColor.Ink, lineHeight = 21.sp)
                    }
                }
                visit?.let { v ->
                    TouristHowToGet(v, card.name, eyebrow = "PASO A PASO", signalAnswer = false,
                                    onTransport = transport?.let { t -> { onOpenPlace(t) } })
                }
                visit?.let { TouristBring(it) }
                if (nearby.isNotEmpty()) {
                    NearbySection(card, nearby, nearbyFees, onOpenPlace,
                                  Modifier.onGloballyPositioned { nearbyTop = it.positionInRoot().y.toInt() + scroll.value })
                }
                // Sin fotos y sin poder subir no queda nada que mostrar: la sección no sale.
                if (TouristPlaceLogic.withPhoto(visits).isNotEmpty() || verified) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val posts = TouristPlaceLogic.withPhoto(visits).size
                        SectionHeader("Lo que dicen los viajeros", eyebrow = "COMUNIDAD",
                                      link = if (posts > 3) "Ver $posts" else null,
                                      linkLabel = "Ver las $posts publicaciones de viajeros", onLink = openCommunity)
                        CommunityPhotoRow(visits = visits, spotId = spotId, canUpload = verified, grid = true, onOpenAll = openCommunity)
                    }
                }
                visit?.reviewedAt?.let {
                    Text(TouristPlaceLogic.reviewedText(it), fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
            }
        }

        // Volver, guardar y compartir quedan fijos arriba al desplazar (iOS).
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = topInset + 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircleBackButton(onClick = onClose, label = "Volver")
            Spacer(Modifier.weight(1f))
            if (verified) {
                val saved = SpotSaves.isSaved(spotId)
                CircleAction(if (saved) "Guardado" else "Guardar", Modifier.testTag("touristSave"), onClick = {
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
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, TouristPlaceLogic.shareText(card))
                ctx.startActivity(Intent.createChooser(send, null))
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
            headerFor = { ViewerHeader(title = card.name, plain = true) },
            sourceKey = { p -> "tourist|$spotId|${p.index}" },
            // La foto grande sigue al visor: al cerrar vuelve a la que se estaba viendo.
            onShowing = { p -> scope.launch { pager.scrollToPage(p.index) } },
        )
    }
}

@Composable
private fun TitleBlock(card: ApiPlaceCard, visit: VisitInfo?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(TouristPlaceLogic.eyebrow(card), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp,
             color = BuddyColor.Terracota600)
        Text(card.name, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp,
             color = BuddyColor.Verde900, lineHeight = 35.sp,
             modifier = Modifier.semantics { heading() }.testTag("touristName"))
        // «A 3,1 km de Villa Rica», en línea recta desde la plaza (no desde quien mira).
        Text(TouristPlaceLogic.locationText(card), fontSize = 14.sp, color = BuddyColor.InkMuted,
             modifier = Modifier.testTag("touristFromTown"))
        TouristPlaceLogic.hoursLine(visit)?.let { (open, text) ->
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).background(if (open) BuddyColor.Success else BuddyColor.ErrorRed, CircleShape))
                Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (open) BuddyColor.Success else BuddyColor.InkMuted)
            }
        }
    }
}

/** «Cerca de aquí · DE PASO»: negocios a 1 km o menos, con la distancia desde el lugar y su entrada si cobran. */
@Composable
private fun NearbySection(card: ApiPlaceCard, nearby: List<ApiPlaceCard>, fees: Map<String, String>,
                          onOpenPlace: (ApiPlaceCard) -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceSectionTitle("Cerca de aquí", eyebrow = "DE PASO")
        LazyRow(Modifier.bleed(20.dp), contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(nearby, key = { it.id }) { n ->
                Column(
                    Modifier.width(168.dp).pressable { onOpenPlace(n) }.semantics(mergeDescendants = true) {}.testTag("nearbyCard"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(168.dp, 110.dp).clip(RoundedCornerShape(16.dp)).background(BuddyColor.Arena)) {
                        AsyncImage(model = n.coverUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Text(n.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                         maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(TouristPlaceLogic.nearbySubtitle(card, n), fontSize = 12.sp, color = BuddyColor.InkMuted,
                         maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // Precio de entrada del negocio, si cobra (Keyla, 3 Dic 2026).
                    fees[n.id]?.let { fee ->
                        Row(Modifier.background(TouristTone.FeeBg, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("nearbyFee"),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.ConfirmationNumber, null, tint = TouristTone.FeeText, modifier = Modifier.size(14.dp))
                            Text(fee, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TouristTone.FeeText, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
