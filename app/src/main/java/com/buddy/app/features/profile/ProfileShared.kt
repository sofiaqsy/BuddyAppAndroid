package com.buddy.app.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.PhotoViewerDialog
import com.buddy.app.core.designsystem.components.ViewerHeader
import com.buddy.app.core.designsystem.components.ViewerPages
import com.buddy.app.core.designsystem.components.photoSource
import com.buddy.app.features.community.Eyebrow
import com.buddy.app.features.community.Heavy
import com.buddy.app.features.home.inicio.pressable

// Piezas del perfil compartidas (iOS ProfileSharedViews, Keyla 3 Dic 2026): Yo · Tu perfil y el
// perfil de otra persona usan el mismo encabezado, la misma píldora de estado, «Lo que más
// recomienda(s)» y el mismo título de sección. Las tarjetas de lugares (RecommendedPlaceTile) y
// la grilla de fotos (ProfileTripsGrid) ya eran compartidas.

internal val StatusPillBg = Color(0xFFFBE7DA)
internal val StatusPillText = Color(0xFF8A3F14)

/**
 * Foto, nombre, una línea bajo el nombre, seguidores y una fila de acciones (en Yo: estado +
 * Editar; en otra persona: estado + Seguir). Tocar la foto la abre en grande y vuelve a su
 * lugar al cerrar; sin foto llama a [onEmptyAvatarTap]. [onChangePhoto]: insignia de cámara (Yo).
 */
@Composable
internal fun ProfileIdentityHeader(
    avatarUrl: String?,
    name: String,
    subtitle: String?,
    /** null: no se muestra (el servidor solo lo envía para el propio perfil). */
    followers: Int?,
    uploading: Boolean = false,
    onEmptyAvatarTap: (() -> Unit)? = null,
    onChangePhoto: (() -> Unit)? = null,
    nameTestTag: String = "profileName",
    actions: @Composable () -> Unit,
) {
    val hasPhoto = !avatarUrl.isNullOrEmpty()
    var viewer by remember { mutableStateOf(false) }
    val sourceKey = "avatar|$avatarUrl"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(96.dp)) {
            val tap: (() -> Unit)? = when {
                uploading -> null
                hasPhoto -> ({ viewer = true })
                else -> onEmptyAvatarTap
            }
            Box(Modifier.fillMaxSize().clip(CircleShape).background(BuddyColor.PaleSage)
                    .then(if (hasPhoto) Modifier.photoSource(sourceKey) else Modifier)
                    .then(if (tap != null) Modifier.pressable(tap) else Modifier)
                    .semantics {
                        contentDescription = if (hasPhoto) "Ver foto de perfil" else "Agregar foto de perfil"
                        if (tap != null) role = Role.Button
                    }
                    .testTag("profileAvatar"),
                contentAlignment = Alignment.Center) {
                if (hasPhoto) AsyncImage(avatarUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Text(name.take(1).uppercase(), fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Brand)
                if (uploading) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            }
            if (onChangePhoto != null) Box(
                Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(32.dp)
                    .clip(CircleShape).background(Color.White).border(3.dp, BuddyColor.Canvas, CircleShape)
                    .pressable { if (!uploading) onChangePhoto() }
                    .semantics { contentDescription = "Cambiar foto de perfil"; role = Role.Button }
                    .testTag("profileChangePhoto"),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.PhotoCamera, null, tint = BuddyColor.Verde900, modifier = Modifier.size(15.dp)) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, fontSize = 24.sp, fontWeight = Heavy, letterSpacing = (-0.5).sp, color = BuddyColor.Verde900,
                 maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }.testTag(nameTestTag))
            subtitle?.let { Text(it, fontSize = 13.sp, color = BuddyColor.InkMuted) }
            followers?.let { Text(YoLogic.followersText(it), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900) }
            Box(Modifier.padding(top = 2.dp)) { actions() }
        }
    }
    if (viewer && hasPhoto) {
        val pages = remember(avatarUrl) { ViewerPages.make(listOf(listOf(avatarUrl!!))) }
        PhotoViewerDialog(pages = pages, startPage = 0, onDismiss = { viewer = false },
                          headerFor = { ViewerHeader(title = name, avatarUrl = avatarUrl) },
                          sourceKey = { sourceKey })
    }
}

/** La píldora de estado («Curioseando»), la misma en los dos perfiles. */
@Composable
internal fun ProfileStatusPill(text: String, modifier: Modifier = Modifier) {
    Box(modifier.height(28.dp).clip(CircleShape).background(StatusPillBg).padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StatusPillText, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** «Lo que más recomienda(s)»: las 3 categorías que más se repiten; nada si no hay. */
@Composable
internal fun ProfileTopCategoriesRow(title: String, categories: List<String>, modifier: Modifier = Modifier) {
    if (categories.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
        Row(Modifier.horizontalScroll(rememberScrollState()).testTag("profileTopCategories"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c ->
                Box(Modifier.height(32.dp).background(Color.White, CircleShape).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900, maxLines = 1)
                }
            }
        }
    }
}

/** Antetítulo terracota + título, con algo a la derecha (la píldora «Ver N»). */
@Composable
internal fun ProfileSectionHeader(eyebrow: String?, title: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            eyebrow?.let { Eyebrow(it) }
            Text(title, fontSize = 20.sp, fontWeight = Heavy, color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
        }
        trailing()
    }
}
