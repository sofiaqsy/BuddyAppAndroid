package com.buddy.app.features.community

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.Spacing
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.core.designsystem.components.LocationPin
import kotlinx.coroutines.launch

// Comunidad rediseñada (iOS CommunityRedesign.swift, Keyla 1 Dic 2026): tableros
// «Comunidad · Inicio» y «Comunidad · Ciudad». Las piezas de aquí las usan la
// pestaña, la página de la ciudad y la publicación.

private val CardShape = RoundedCornerShape(16.dp)
internal val Heavy = FontWeight.ExtraBold

/** Antetítulo terracota de las secciones («LO ÚLTIMO», «FOTOS DE»). */
@Composable
internal fun Eyebrow(text: String) {
    Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600)
}

/** Encabezado de sección del rediseño: antetítulo, título, subtítulo y algo a la derecha. */
@Composable
internal fun CommunitySectionHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(Modifier.padding(horizontal = Spacing.edge).fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Eyebrow(eyebrow)
            Text(title, fontSize = 20.sp, fontWeight = Heavy, color = BuddyColor.Verde900,
                 maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = BuddyColor.InkMuted)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

/** «Ver todos» en píldora, como el diseño. */
@Composable
internal fun SeeAllPill(onClick: () -> Unit, label: String, title: String = "Ver todos") {
    Box(Modifier.defaultMinSize(minHeight = 48.dp).clickable(role = Role.Button, onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = label }, contentAlignment = Alignment.Center) {
        Row(Modifier.height(34.dp).background(BuddyColor.Pildora, CircleShape).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.Verde900, modifier = Modifier.size(16.dp))
        }
    }
}

/** Chip del rediseño de Comunidad: blanco sin borde, 36 de alto. */
@Composable
internal fun CommunityChip(title: String, selected: Boolean, onClick: () -> Unit) =
    FilterPill(title, selected = selected, onClick = onClick, height = 36.dp)

/** Avatar redondo con la inicial mientras carga la foto. */
@Composable
internal fun PersonAvatar(url: String?, name: String, size: Dp, background: Color = BuddyColor.PaleSage,
                          initialColor: Color = BuddyColor.Brand) {
    Box(Modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(name.take(1), fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold, color = initialColor)
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Portada de una publicación; sin foto, fondo salvia con el nombre del lugar (iOS TripCoverImage). */
@Composable
internal fun TripCover(url: String?, place: String, modifier: Modifier = Modifier) {
    Box(modifier.background(BuddyColor.PaleSage)) {
        if (url != null) AsyncImage(
            model = coil.request.ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
            contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(place, style = BuddyType.Title3, color = BuddyColor.Brand, maxLines = 3,
                  modifier = Modifier.align(Alignment.BottomStart).padding(16.dp))
    }
}

/**
 * Tarjeta compacta de una publicación (150 × 190 en las filas, media pantalla × 220 en
 * la cuadrícula): foto y autor. La foto abre la publicación; el autor, su perfil.
 */
@Composable
internal fun CompactTripCard(
    j: ApiJourney,
    width: Dp = 150.dp,
    height: Dp = 190.dp,
    onOpen: () -> Unit,
    onOpenProfile: (String, String?, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val author = CommunityLogic.capitalized(j.users?.fullName)
    Column(modifier.width(width).testTag("compactTripCard"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TripCover(CommunityLogic.cover(j), j.destination?.name ?: "",
            Modifier.width(width).height(height).clip(RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics { contentDescription = "Publicación de $author" })
        val uid = j.users?.id
        Row(Modifier.fillMaxWidth()
                .then(if (uid != null) Modifier.clickable { onOpenProfile(uid, j.users?.fullName, j.users?.avatarUrl) } else Modifier)
                .semantics(mergeDescendants = true) { if (uid != null) contentDescription = "$author. Abre el perfil" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PersonAvatar(j.users?.avatarUrl, author, 22.dp, BuddyColor.Terracotta, Color.White)
            Text(author, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BuddyColor.Verde900,
                 maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Tarjeta grande de «Recientes» (iOS StoryCarouselCard con showsAgo, 270 × 320): foto,
 * lugar, autor con «Hace 2 días», me gusta y comentarios.
 */
@Composable
internal fun RecentTripCard(
    j: ApiJourney,
    onOpen: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenProfile: (String, String?, String?) -> Unit,
    width: Dp = 270.dp,
    height: Dp = 320.dp,
) {
    val place = j.destination?.name ?: j.place?.name ?: j.title ?: "Publicación"
    val author = CommunityLogic.capitalized(j.users?.fullName)
    val photos = j.pageThumbs?.size ?: 0
    Column(Modifier.width(width)
        .shadow(6.dp, CardShape, ambientColor = Color.Black.copy(alpha = 0.05f), spotColor = Color.Black.copy(alpha = 0.05f))
        .clip(CardShape).background(BuddyColor.Surface).testTag("storyCard")) {
        Box(Modifier.width(width).height(height).clickable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = "Publicación de $author en $place" }) {
            TripCover(CommunityLogic.cover(j), place, Modifier.fillMaxSize())
            Row(Modifier.padding(10.dp).height(28.dp).background(BuddyColor.Surface, CircleShape).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LocationPin(height = 13.dp)
                Text(place, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (photos > 1) {
                Text("$photos fotos", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                     modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 10.dp)
                         .background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val uid = j.users?.id
            Row(Modifier.weight(1f).height(48.dp)
                    .then(if (uid != null) Modifier.clickable { onOpenProfile(uid, j.users?.fullName, j.users?.avatarUrl) } else Modifier)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PersonAvatar(j.users?.avatarUrl, author, 26.dp)
                Column {
                    Text(author, style = BuddyType.FootnoteBold, color = BuddyColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    CommunityLogic.relativeAgo(j.createdAt)?.let { Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted) }
                }
            }
            TripReactionButtons(j, alwaysShowCount = true)
            val comments = CommentCounts.of(j)
            Row(Modifier.defaultMinSize(minWidth = 36.dp, minHeight = 48.dp).clickable(role = Role.Button, onClick = onOpenComments)
                    .semantics(mergeDescendants = true) { contentDescription = "Comentarios, $comments" }
                    .padding(start = 10.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BuddyIcon(BuddyIconName.Consultar, size = 20.dp, color = BuddyColor.Ink, duotone = false)
                Text("$comments", style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
            }
        }
    }
}

/** Una fila «FOTOS DE <ciudad>» con tarjetas compactas y «Ver todos» a la página de la ciudad. */
@Composable
internal fun CityRow(
    name: String,
    items: List<ApiJourney>,
    eyebrow: String = "FOTOS DE",
    linkable: Boolean = true,
    onOpenProfile: (String, String?, String?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CommunitySectionHeader(eyebrow, name, CommunityLogic.cityRowSubtitle(items)) {
            if (linkable) SeeAllPill(onClick = { CommunityNav.openCity(name, items) }, label = "Ver todos en $name")
        }
        LazyRow(contentPadding = PaddingValues(horizontal = Spacing.edge), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.id }) { j ->
                CompactTripCard(j, onOpen = { CommunityNav.openPost(j) }, onOpenProfile = onOpenProfile)
            }
        }
    }
}

/** Botón Seguir / Siguiendo (iOS FollowButton). Cambia al instante; si falla, «Sin conexión». */
@Composable
internal fun FollowButton(
    travelerId: String,
    /** Píldora de 28, como Editar en Yo (perfil de otra persona, iOS 3 Dic 2026). */
    compact: Boolean = false,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var failed by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (!FollowStore.loaded) FollowStore.load(ctx) }
    val on = FollowStore.isFollowing(travelerId)
    // Compacta: sin el alto mínimo de 48 para no estirar la fila del encabezado; Compose ya
    // amplía la zona de toque de lo que mide menos de 48.
    Box(Modifier.then(if (compact) Modifier.clip(CircleShape) else Modifier.defaultMinSize(minHeight = 48.dp))
            .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch { failed = !FollowStore.toggle(ctx, travelerId) }
        }.semantics { contentDescription = if (on) "Siguiendo. Toca para dejar de seguir" else "Seguir" }
            .testTag("followButton"),
        contentAlignment = Alignment.Center) {
        Box(Modifier.height(if (compact) 28.dp else 40.dp)
                .background(if (on) Color.White else BuddyColor.Verde900, CircleShape)
                .then(if (on) Modifier.border(1.dp, BuddyColor.Border, CircleShape) else Modifier)
                .padding(horizontal = if (compact) 12.dp else 22.dp), contentAlignment = Alignment.Center) {
            Text(if (failed) "Sin conexión" else if (on) "Siguiendo" else "Seguir",
                 fontSize = if (compact) 13.sp else 15.sp, fontWeight = if (compact) FontWeight.Bold else FontWeight.SemiBold,
                 color = if (on) BuddyColor.Verde900 else Color.White)
        }
    }
}
