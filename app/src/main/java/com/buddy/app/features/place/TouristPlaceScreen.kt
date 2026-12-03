package com.buddy.app.features.place

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.WarningAmber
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
import com.buddy.app.features.community.SeeAllPill
import com.buddy.app.features.community.rememberMySession
import com.buddy.app.features.home.inicio.plainDistance
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.trips.map.ApiGalleryVisit
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Lugar turístico · Ficha completa (iOS TouristPlaceView, Keyla 1-2 Dic 2026): foto grande,
 * datos de la visita, cómo llegar, ubicación, qué llevar, negocios de paso y fotos de
 * viajeros. Miradores, naturaleza y plaza abren esto; los negocios, su ficha. Las
 * secciones sin datos no se muestran.
 */
@Composable
fun TouristPlaceScreen(card: ApiPlaceCard, onClose: () -> Unit, onOpenPlace: (ApiPlaceCard) -> Unit) {
    val ctx = LocalContext.current
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val session by rememberMySession()
    val verified = session?.isVerified == true
    val spotId = card.id.lowercase()

    var visit by remember(spotId) { mutableStateOf<VisitInfo?>(null) }
    var about by remember(spotId) { mutableStateOf<String?>(null) }
    var visits by remember(spotId) { mutableStateOf<List<ApiGalleryVisit>>(emptyList()) }
    var nearby by remember(spotId) { mutableStateOf<List<ApiPlaceCard>>(emptyList()) }
    var viewerStart by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(spotId) {
        coroutineScope {
            launch { visit = runCatching { services.place.visitInfo(spotId).info }.getOrNull() }
            launch {
                val dest = card.destinationId ?: return@launch
                about = runCatching { services.matching.places(dest) }.getOrNull()
                    ?.firstOrNull { it.id.lowercase() == spotId }?.description?.takeIf { it.isNotBlank() }
            }
            launch {
                val la = card.lat ?: return@launch; val lo = card.lng ?: return@launch
                val cards = runCatching { services.home.placeShares(limit = 12, lat = la, lng = lo).items }.getOrNull().orEmpty()
                nearby = TouristPlaceLogic.nearby(card, cards)
            }
            launch { SpotSaves.load(services, spotId) }
        }
    }
    // La galería se vuelve a pedir al publicar una foto aquí o en «Ver N».
    LaunchedEffect(spotId, PlaceNav.galleryVersion) {
        runCatching { services.map.spotGallery(spotId).visits }.onSuccess { visits = it }
    }

    val photos = remember(card, visits) { TouristPlaceLogic.heroPhotos(card, visits) }
    val pager = rememberPagerState { photos.size.coerceAtLeast(1) }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(Color.White).testTag("touristPlaceScreen")) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("touristPlaceList")) {
            // ── Foto grande ─────────────────────────────────────────────────
            Box(Modifier.fillMaxWidth().height(360.dp).background(BuddyColor.Arena)) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
                    val url = photos.getOrNull(i)
                    if (url != null) {
                        AsyncImage(
                            model = url, contentDescription = "Foto de ${card.name}", contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().photoSource("tourist|$spotId|$i").pressable { viewerStart = i },
                        )
                    }
                }
                if (photos.size > 1) {
                    Text("${pager.currentPage + 1} / ${photos.size} fotos", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                         color = Color.White,
                         modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp)
                             .background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 40.dp + bottomInset),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                TitleBlock(card, visit)
                visit?.takeIf { it.hasFacts }?.let { FactsGrid(it) }
                about?.let { text ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlaceSectionTitle("Sobre el lugar")
                        Text(text, fontSize = 15.sp, color = BuddyColor.Ink, lineHeight = 21.sp)
                    }
                }
                if (TouristPlaceLogic.showsHowToGet(visit)) HowToGet(card, visit!!)
                if (card.lat != null && card.lng != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlaceSectionTitle("Ubicación")
                        PlaceLocationCard(card)
                    }
                }
                visit?.takeIf { it.bring.isNotEmpty() || it.safetyNote != null }?.let { BringSection(it) }
                if (nearby.isNotEmpty()) NearbySection(card, nearby, onOpenPlace)
                // Sin fotos y sin poder subir no queda nada que mostrar: la sección no sale.
                if (TouristPlaceLogic.withPhoto(visits).isNotEmpty() || verified) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            PlaceSectionTitle("Fotos de viajeros", eyebrow = "COMUNIDAD", modifier = Modifier.weight(1f))
                            if (TouristPlaceLogic.showsSeeAll(visits, verified)) {
                                val posts = TouristPlaceLogic.withPhoto(visits).size
                                SeeAllPill(onClick = { PlaceNav.openCommunity(PlaceNav.CommunityRoute(spotId, card.name, verified)) },
                                           label = "Ver las $posts publicaciones de viajeros", title = "Ver $posts")
                            }
                        }
                        CommunityPhotoRow(visits = visits, spotId = spotId, canUpload = verified)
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

/** Círculo blanco de 44 dp en un área de 48, como el botón de volver. */
@Composable
private fun CircleAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier.size(48.dp).pressable(onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(44.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.10f))
                .background(Color.White.copy(alpha = 0.94f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun TitleBlock(card: ApiPlaceCard, visit: VisitInfo?) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(TouristPlaceLogic.eyebrow(card), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp,
             color = BuddyColor.Terracota600)
        Text(card.name, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, lineHeight = 33.sp,
             modifier = Modifier.semantics { heading() }.testTag("touristName"))
        Text(TouristPlaceLogic.locationText(plainDistance(card)), fontSize = 14.sp, color = BuddyColor.InkMuted)
        TouristPlaceLogic.hoursLine(visit)?.let { (open, text) ->
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).background(if (open) BuddyColor.Success else BuddyColor.ErrorRed, CircleShape))
                Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (open) BuddyColor.Success else BuddyColor.InkMuted)
            }
        }
        if (card.lat != null && card.lng != null) {
            Box(Modifier.padding(top = 6.dp).pressable { openDirections(ctx, card) }
                    .semantics(mergeDescendants = true) {}.testTag("touristDirections")) {
                Row(Modifier.height(48.dp).background(BuddyColor.Verde900, CircleShape).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BuddyIcon(BuddyIconName.ComoLlegar, size = 18.dp, color = Color.White, duotone = false)
                    Text("Cómo llegar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

/** Entrada, caminata, dificultad y mejor momento en dos columnas. */
@Composable
private fun FactsGrid(v: VisitInfo) {
    Column(Modifier.testTag("touristFacts"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TouristPlaceLogic.facts(v).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (label, value) ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().background(BuddyColor.Hueso, RoundedCornerShape(14.dp)).padding(14.dp)
                            .semantics(mergeDescendants = true) {},
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(label, fontSize = 12.sp, color = BuddyColor.InkMuted)
                        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** «Cómo llegar · PASO A PASO»: pasos numerados y, al final, el lugar con la señal de celular. */
@Composable
private fun HowToGet(card: ApiPlaceCard, v: VisitInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PlaceSectionTitle("Cómo llegar", eyebrow = "PASO A PASO")
        Column(
            Modifier.fillMaxWidth().background(BuddyColor.Hueso, RoundedCornerShape(18.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            v.steps.forEachIndexed { i, s ->
                Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(28.dp).background(BuddyColor.Verde900, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                        s.detail?.let { Text(it, fontSize = 13.sp, color = BuddyColor.InkMuted) }
                    }
                }
            }
            Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    BuddyIcon(BuddyIconName.Distancia, size = 20.dp, color = BuddyColor.Terracota600, duotone = false)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(card.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                    v.hasSignal?.let {
                        Text(if (it) "Hay señal de celular" else "No hay señal de celular", fontSize = 13.sp, color = BuddyColor.InkMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun BringSection(v: VisitInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceSectionTitle("Qué llevar")
        if (v.bring.isNotEmpty()) OutlineTags(v.bring)
        v.safetyNote?.let { note ->
            Row(
                Modifier.fillMaxWidth().background(BuddyColor.Terracota50, RoundedCornerShape(14.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.WarningAmber, null, tint = BuddyColor.Terracota600, modifier = Modifier.size(20.dp))
                Text(note, fontSize = 14.sp, color = BuddyColor.Ink)
            }
        }
    }
}

/** «Cerca de aquí · DE PASO»: negocios a 1 km o menos, con la distancia desde el lugar. */
@Composable
private fun NearbySection(card: ApiPlaceCard, nearby: List<ApiPlaceCard>, onOpenPlace: (ApiPlaceCard) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceSectionTitle("Cerca de aquí", eyebrow = "DE PASO")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(nearby, key = { it.id }) { n ->
                Column(
                    Modifier.width(150.dp).pressable { onOpenPlace(n) }.semantics(mergeDescendants = true) {}.testTag("nearbyCard"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(150.dp, 110.dp).clip(RoundedCornerShape(14.dp)).background(BuddyColor.Arena)) {
                        AsyncImage(model = n.coverUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Text(n.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                         maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(TouristPlaceLogic.nearbySubtitle(card, n), fontSize = 12.sp, color = BuddyColor.InkMuted,
                         maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
