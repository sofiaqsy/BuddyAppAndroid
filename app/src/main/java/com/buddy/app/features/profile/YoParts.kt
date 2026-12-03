package com.buddy.app.features.profile

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.profile.data.ApiUser
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.features.community.Eyebrow
import com.buddy.app.features.community.Heavy
import com.buddy.app.features.community.SeeAllPill
import com.buddy.app.features.home.inicio.pressable

/** Fondo y texto del chip de estado (iOS #FBE7DA / #8A3F14). */
private val StatusChipBg = Color(0xFFFBE7DA)
private val StatusChipText = Color(0xFF8A3F14)

/** Borde punteado redondo (tarjetas para agregar). */
internal fun Modifier.dashed(radius: Dp, color: Color = BuddyColor.Border, dash: Float = 6f, gap: Float = 4f): Modifier = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(color, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
                  cornerRadius = CornerRadius(radius.toPx()),
                  style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.dp.toPx(), gap.dp.toPx()))))
}

/** Botón redondo blanco de 44 en un área de 48 (Compartir, Ajustes). */
@Composable
internal fun WhiteCircle(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(48.dp).pressable(onClick).semantics { contentDescription = label; role = Role.Button }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(44.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { content() }
    }
}

/**
 * «Tu perfil» (abre Cambiar de cuenta si hay negocios), Compartir y Ajustes
 * (tablero «Yo · Tu perfil», 2 Dic 2026).
 */
@Composable
internal fun YoHeader(onAccounts: (() -> Unit)?, onShare: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).then(if (onAccounts != null) Modifier.pressable(onAccounts).semantics { contentDescription = "Tu perfil. Cambiar de cuenta" } else Modifier),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Tu perfil", fontSize = 32.sp, fontWeight = Heavy, letterSpacing = (-0.8).sp, color = BuddyColor.Verde900,
                 modifier = Modifier.semantics { heading() })
            if (onAccounts != null) Icon(Icons.Filled.KeyboardArrowDown, null, tint = BuddyColor.Verde900, modifier = Modifier.size(26.dp))
        }
        WhiteCircle("Compartir perfil", onShare) { BuddyIcon(BuddyIconName.Compartir, size = 22.dp, color = BuddyColor.Verde900, duotone = false) }
        WhiteCircle("Ajustes", onSettings) { Icon(Icons.Outlined.Settings, null, tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp)) }
    }
}

/**
 * Identidad abierta, sin tarjeta: foto, nombre, desde cuándo viaja, seguidores,
 * estado + Editar, y «Lo que más recomiendas».
 */
@Composable
internal fun ProfileIdentity(
    user: ApiUser?, memberSince: String?, followers: Int?, uploading: Boolean, topCategories: List<String>,
    onAvatar: () -> Unit, onStatus: () -> Unit, onEdit: () -> Unit, statusEditor: (@Composable () -> Unit)?,
) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(BuddyColor.PaleSage)
                    .then(if (!uploading) Modifier.pressable(onAvatar) else Modifier)
                    .semantics { contentDescription = "Cambiar foto de perfil"; role = Role.Button },
                contentAlignment = Alignment.Center) {
                if (user?.avatarUrl != null) AsyncImage(user.avatarUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Filled.Person, null, tint = BuddyColor.Brand, modifier = Modifier.size(40.dp))
                if (uploading) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(user?.fullName ?: "Tú", fontSize = 24.sp, fontWeight = Heavy, letterSpacing = (-0.5).sp, color = BuddyColor.Verde900,
                     maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("yoName"))
                memberSince?.let { Text("Viajando desde $it", fontSize = 13.sp, color = BuddyColor.InkMuted) }
                Text(YoLogic.followersText(followers), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                if (statusEditor == null) Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f, fill = false).height(28.dp).clip(CircleShape).background(StatusChipBg).pressable(onStatus)
                            .semantics { contentDescription = "Editar estado" }.padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center) {
                        Text(user?.bio?.takeIf { it.isNotEmpty() } ?: "Agrega tu estado", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                             color = StatusChipText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(Modifier.height(28.dp).clip(CircleShape).background(Color.White).pressable(onEdit)
                            .semantics(mergeDescendants = true) { contentDescription = "Editar perfil" }.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.Edit, null, tint = BuddyColor.Verde900, modifier = Modifier.size(12.dp))
                        Text("Editar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                    }
                }
            }
        }
        statusEditor?.invoke()
        if (topCategories.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Lo que más recomiendas", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                topCategories.forEach { c ->
                    Box(Modifier.height(32.dp).background(Color.White, CircleShape).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Foto cuadrada, nombre y categoría de un lugar que recomiendo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecommendedPlaceTile(card: ApiPlaceCard, modifier: Modifier, loading: Boolean, onOpen: () -> Unit, onLongPress: (() -> Unit)?) {
    Column(modifier.combinedClickable(onClick = onOpen, onLongClick = onLongPress)
               .semantics(mergeDescendants = true) {}.testTag("recommendedPlaceTile"),
           verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
            if (card.coverUrl != null) AsyncImage(card.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Outlined.Place, null, tint = BuddyColor.Brand, modifier = Modifier.size(24.dp))
            if (loading) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)), Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
        }
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(card.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            card.category?.takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 13.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** «Recomendar»: cuadro punteado del tamaño de la foto y el texto debajo, como una tarjeta más. */
@Composable
private fun AddRecommendTile(onClick: () -> Unit) {
    Column(Modifier.width(168.dp).pressable(onClick).semantics(mergeDescendants = true) { role = Role.Button }.testTag("recommendAddTile"),
           verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(168.dp).dashed(20.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(44.dp).background(BuddyColor.SageTint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Recomendar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            Text("Un lugar que te gustó", fontSize = 13.sp, color = BuddyColor.InkMuted, maxLines = 1)
        }
    }
}

/** TUS RECOMENDACIONES · Lugares que recomiendas: «Recomendar» primero y luego mis lugares. */
@Composable
internal fun RecommendationsSection(
    shares: List<ApiPlaceCard>, canRecommend: Boolean, openingId: String?,
    onRecommend: () -> Unit, onOpen: (ApiPlaceCard) -> Unit, onSeeAll: () -> Unit, onDelete: ((ApiPlaceCard) -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Eyebrow("TUS RECOMENDACIONES")
                Text("Lugares que recomiendas", fontSize = 20.sp, fontWeight = Heavy, color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
            }
            if (shares.size > 1) SeeAllPill(onClick = onSeeAll, label = "Ver los ${shares.size} lugares que recomiendas", title = "Ver ${shares.size}")
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (canRecommend) item(key = "add") { AddRecommendTile(onRecommend) }
            items(shares, key = { it.id }) { p ->
                RecommendedPlaceTile(p, Modifier.width(168.dp), loading = openingId == p.id, onOpen = { onOpen(p) }, onLongPress = onDelete?.let { d -> { d(p) } })
            }
        }
    }
}

/**
 * Publicaciones de un perfil (3 columnas, 3:4, esquinas 14; iOS ProfileTripsGrid). En Yo la
 * primera celda es «Subir foto» o la publicación en curso («Editar publicación») y se ven 5
 * con «Ver las N fotos»; en el perfil de otro viajero no hay celda para agregar ni borrar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ProfileTripsGrid(
    journeys: List<ApiJourney>, currentTrip: ApiJourney?, limit: Int?,
    onAdd: (() -> Unit)?, onCancelTrip: (ApiJourney) -> Unit, onOpen: (ApiJourney) -> Unit, onDelete: ((ApiJourney) -> Unit)?,
    thumb: @Composable (ApiJourney) -> Unit,
) {
    val shown = limit?.let { journeys.take(it) } ?: journeys
    val cells: List<ApiJourney?> = if (onAdd != null) listOf<ApiJourney?>(null) + shown else shown
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { j ->
                    val cell = Modifier.weight(1f).aspectRatio(3f / 4f).clip(RoundedCornerShape(14.dp))
                    when {
                        j == null && onAdd != null && currentTrip != null -> Box(cell.combinedClickable(onClick = onAdd, onLongClick = { onCancelTrip(currentTrip) })
                                .semantics { contentDescription = "Editar publicación en curso" }) {
                            thumb(currentTrip)
                            if (currentTrip.isPublic == false) PrivateBadge()
                            // En celdas angostas el texto pasa a dos líneas dentro de la píldora (como iOS).
                            Text("Editar publicación", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White,
                                 textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 16.sp,
                                 modifier = Modifier.align(Alignment.BottomCenter).padding(start = 6.dp, end = 6.dp, bottom = 10.dp)
                                     .background(BuddyColor.Brand, RoundedCornerShape(18.dp)).padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                        j == null && onAdd != null -> Column(cell.background(BuddyColor.Surface).dashed(14.dp, BuddyColor.Sage).pressable(onAdd)
                                .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = "Subir foto" },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                            Box(Modifier.size(44.dp).background(BuddyColor.SageTint, CircleShape), contentAlignment = Alignment.Center) {
                                BuddyIcon(BuddyIconName.Fotos, size = 22.dp, color = BuddyColor.Brand, duotone = false)
                            }
                            Text("Subir foto", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Brand)
                        }
                        j != null -> Box(cell.combinedClickable(onClick = { onOpen(j) }, onLongClick = onDelete?.let { d -> { d(j) } })
                                .semantics { contentDescription = "Publicación en ${j.destination?.name ?: j.place?.name ?: "un lugar"}"; role = Role.Button }
                                .testTag("yoPhotoCell")) {
                            thumb(j)
                            if (j.isPublic == false) PrivateBadge()
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** «Privado» con candado arriba a la izquierda (publicaciones que no se ven en la comunidad). */
@Composable
private fun PrivateBadge() {
    Row(Modifier.padding(6.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(Icons.Filled.Lock, null, tint = Color.White, modifier = Modifier.size(9.dp))
        Text("Privado", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

/** «Ver las N fotos» subrayado, debajo de la cuadrícula. */
@Composable
internal fun SeeAllPhotosButton(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).pressable(onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900, textDecoration = TextDecoration.Underline)
    }
}
