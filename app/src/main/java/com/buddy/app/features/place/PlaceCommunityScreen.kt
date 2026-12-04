package com.buddy.app.features.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.PhotoViewerDialog
import com.buddy.app.core.designsystem.components.ViewerHeader
import com.buddy.app.core.designsystem.components.ViewerPages
import com.buddy.app.core.designsystem.components.photoSource
import com.buddy.app.core.designsystem.components.rememberPhotoCapture
import com.buddy.app.features.community.CommunityLogic
import com.buddy.app.features.community.CommunityNav
import com.buddy.app.features.home.inicio.InicioRowsLogic
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.trips.map.ApiGalleryVisit
import kotlinx.coroutines.launch

/**
 * Ficha · Lo que comparten los viajeros («Ver N», iOS PlaceCommunityView, 2 Dic 2026): una
 * tarjeta por publicación de la galería del lugar, en dos columnas; tocar abre la
 * Publicación de siempre. Con cuenta verificada, la barra «Subir» abajo.
 */
@Composable
fun PlaceCommunityScreen(route: PlaceNav.CommunityRoute, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var gallery by remember(route.spotId) { mutableStateOf<List<ApiGalleryVisit>?>(null) }
    var opening by remember { mutableStateOf<String?>(null) }
    var fallback by remember { mutableStateOf<ApiGalleryVisit?>(null) }
    var working by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(route.spotId, PlaceNav.galleryVersion) {
        runCatching { services.map.spotGallery(route.spotId).visits }
            .onSuccess { gallery = it }
            .onFailure { if (gallery == null) gallery = emptyList() }
    }
    val visits = remember(gallery) { TouristPlaceLogic.communityOrder(gallery.orEmpty()) }
    val placeName = InicioRowsLogic.readableBusinessName(route.placeName)
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val capture = rememberPhotoCapture(10) { uris ->
        if (uris.isEmpty()) return@rememberPhotoCapture
        working = true; failed = false
        scope.launch {
            val ok = TravelerPhotoUpload.upload(ctx, services, route.spotId, uris)
            working = false; failed = !ok
            if (ok) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); PlaceNav.galleryChanged() }
        }
    }

    Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("placeCommunityScreen")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = topInset + 8.dp, bottom = 24.dp + if (route.canUpload) 96.dp else bottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircleBackButton(onClick = onClose, label = "Volver")
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${placeName.uppercase()} · COMUNIDAD", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                             letterSpacing = 1.1.sp, color = BuddyColor.Terracota600, maxLines = 1)
                        Text("Lo que comparten los viajeros", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                             color = BuddyColor.Verde900, lineHeight = 27.sp, modifier = Modifier.semantics { heading() })
                    }
                }
                // Sin «Más gustadas»: la galería no trae me gusta (iOS igual).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recientes", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                         modifier = Modifier.heightIn(min = 34.dp).background(BuddyColor.Verde900, CircleShape)
                             .padding(horizontal = 14.dp, vertical = 8.dp).semantics { selected = true })
                    Spacer(Modifier.weight(1f))
                    if (visits.isNotEmpty()) {
                        Text(CommunityLogic.publicationsText(visits.size), fontSize = 13.sp, color = BuddyColor.InkMuted)
                    }
                }
            }
            when {
                gallery == null -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BuddyColor.Verde900)
                }
                visits.isEmpty() -> Text("Todavía no hay publicaciones de viajeros aquí.", fontSize = 15.sp,
                                         color = BuddyColor.InkMuted, modifier = Modifier.padding(top = 20.dp))
                else -> BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val colW = (maxWidth - 12.dp) / 2
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (col in 0..1) {
                            Column(Modifier.width(colW), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                visits.filterIndexed { i, _ -> i % 2 == col }.forEach { v ->
                                    PostCard(v, colW, opening == v.journeyId) {
                                        if (opening != null) return@PostCard
                                        opening = v.journeyId
                                        scope.launch {
                                            val post = openVisitPost(services, v)
                                            opening = null
                                            if (post != null) CommunityNav.openPost(post) else fallback = v
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // La barra de estado no se mezcla con el contenido al desplazar (iOS statusBarScrim).
        Box(Modifier.fillMaxWidth().height(topInset).background(BuddyColor.Lienzo))

        if (route.canUpload) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), ambientColor = Color.Black.copy(alpha = 0.06f),
                            spotColor = Color.Black.copy(alpha = 0.06f))
                    .background(Color.White, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp + bottomInset)
                    .testTag("placeCommunityUpload"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(44.dp).background(BuddyColor.Salvia50, CircleShape), contentAlignment = Alignment.Center) {
                    BuddyIcon(BuddyIconName.Fotos, size = 20.dp, duotone = false)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("¿Pasaste por aquí?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                    Text(if (failed) "No se pudo subir. Intenta de nuevo." else "Tu foto queda etiquetada en $placeName",
                         fontSize = 12.sp, color = if (failed) BuddyColor.ErrorRed else BuddyColor.InkMuted)
                }
                Box(Modifier.heightIn(min = 48.dp).background(BuddyColor.Verde900, CircleShape)
                        .pressable { if (!working) capture() }.padding(horizontal = 22.dp)
                        .semantics { contentDescription = "Subir fotos" },
                    contentAlignment = Alignment.Center) {
                    if (working) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("Subir", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }

    fallback?.let { v ->
        val pages = remember(v.journeyId) { ViewerPages.make(listOf(v.photos)) }
        PhotoViewerDialog(pages = pages, startPage = 0, onDismiss = { fallback = null },
                          headerFor = { ViewerHeader(title = v.traveler?.fullName ?: "Viajero", avatarUrl = v.traveler?.avatarUrl) },
                          // Crece desde la foto tocada y vuelve a ella (iOS PhotoFrames, 3 Dic 2026).
                          sourceKey = { "placeCommunity|${v.journeyId}" })
    }
}

/** Foto entera con su proporción real, y abajo quién la publicó y cuándo. */
@Composable
private fun PostCard(v: ApiGalleryVisit, width: Dp, opening: Boolean, onClick: () -> Unit) {
    val name = v.traveler?.fullName ?: "Viajero"
    Column(
        Modifier.width(width).pressable(onClick).semantics(mergeDescendants = true) { contentDescription = "Publicación de $name" }
            .testTag("placeCommunityCard"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).photoSource("placeCommunity|${v.journeyId}")) {
            SubcomposeAsyncImage(
                model = v.coverPhoto, contentDescription = null, contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
                loading = { Box(Modifier.fillMaxWidth().height(width * 1.2f).background(BuddyColor.PaleSage)) },
                error = { Box(Modifier.fillMaxWidth().height(width * 1.2f).background(BuddyColor.PaleSage)) },
            )
            if (opening) CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), color = Color.White, strokeWidth = 2.dp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TravelerAvatar(v, 24, border = false)
            Column {
                Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900, maxLines = 1)
                CommunityLogic.relativeAgo(v.createdAt)?.let {
                    Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1)
                }
            }
        }
    }
}
