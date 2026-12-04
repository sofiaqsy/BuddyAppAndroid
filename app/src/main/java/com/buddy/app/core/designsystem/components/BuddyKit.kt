package com.buddy.app.core.designsystem.components

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.CategoryIcons

// Piezas compartidas del rediseño (iOS BuddyIcon.swift, BuddyComponents.swift y
// BuddyKit.swift; Keyla, 1 Dic 2026). Una sola versión de cada pieza: todas las
// pantallas de Android las usan, con los mismos tamaños y colores que iOS.

// ── Íconos ──────────────────────────────────────────────────────────

/**
 * Un ícono de Buddy: hasta tres capas (relleno, trazo, semilla) apiladas con los
 * colores de la marca. Decorativo: el botón o la fila que lo contiene lleva la etiqueta.
 *
 * @param color trazo y relleno. Verde Buddy por defecto; blanco sobre fotos o verde oscuro.
 * @param seedColor semilla: terracota; sobre verde oscuro, [BuddyColor.Terracota300].
 * @param duotone false = sin el relleno al 16 % (íconos blancos sobre un pin o un chip activo).
 */
@Composable
fun BuddyIcon(
    name: BuddyIconName,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = BuddyColor.Verde900,
    seedColor: Color = BuddyColor.Terracotta,
    duotone: Boolean = true,
) {
    Box(modifier.size(size)) {
        val fill = name.fill
        if (fill != null && (duotone || !name.isCategory)) Layer(fill, color.copy(alpha = color.alpha * name.fillAlpha))
        Layer(name.line, color)
        name.seed?.let { Layer(it, seedColor) }
    }
}

@Composable
private fun BoxScope.Layer(@DrawableRes id: Int, tint: Color) {
    Image(painterResource(id), contentDescription = null, modifier = Modifier.matchParentSize(),
          colorFilter = ColorFilter.tint(tint))
}

/**
 * Ícono de una categoría de lugar: el propio de Buddy cuando existe; si no, el
 * Material de siempre (actividades, recreación, plaza y cultura aún no tienen dibujo).
 */
@Composable
fun CategoryGlyph(
    category: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = BuddyColor.Verde900,
    seedColor: Color = BuddyColor.Terracotta,
    duotone: Boolean = true,
) {
    val icon = remember(category) { CategoryIcons.buddyIcon(category) }
    if (icon != null) {
        BuddyIcon(icon, modifier, size, color, seedColor, duotone)
    } else {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(CategoryIcons.material(category), contentDescription = null, tint = color,
                 modifier = Modifier.size(size * 0.8f))
        }
    }
}

/** Ícono a partir de una clave ya resuelta (CategoryIcons.key): pines que guardan solo la clave. */
@Composable
fun GlyphIcon(key: String, modifier: Modifier = Modifier, size: Dp = 20.dp, color: Color = BuddyColor.Verde900) {
    val icon = CategoryIcons.buddyIconForKey(key)
    if (icon != null) {
        BuddyIcon(icon, modifier, size, color)
    } else {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(CategoryIcons.materialForKey(key), contentDescription = null, tint = color, modifier = Modifier.size(size * 0.8f))
        }
    }
}

/**
 * El ícono de ubicación de toda la app: gota con hueco (iOS LocationPin). [height] es
 * la altura; el ancho sigue la proporción 11:14. Verde Buddy; blanco solo sobre color.
 */
@Composable
fun LocationPin(modifier: Modifier = Modifier, height: Dp = 14.dp, color: Color = BuddyColor.Brand) {
    Canvas(modifier.size(width = height * 11f / 14f, height = height)) {
        val w = size.width; val h = size.height; val r = w / 2
        val cy = r
        val p = Path().apply {
            fillType = PathFillType.EvenOdd
            moveTo(w / 2, h)
            cubicTo(w / 2 - w * 0.18f, h - h * 0.2f, 0f, cy + r * 0.75f, 0f, cy)
            arcTo(Rect(Offset(w / 2, cy), r), 180f, 180f, false)
            cubicTo(w, cy + r * 0.75f, w / 2 + w * 0.18f, h - h * 0.2f, w / 2, h)
            close()
            addOval(Rect(Offset(w / 2, cy), r * 0.42f))
        }
        drawPath(p, color)
    }
}

// ── Botón de volver ─────────────────────────────────────────────────

/**
 * El botón de volver de toda la app: círculo blanco con la flecha de Buddy (iOS
 * CircleBackButton, «el mismo botón en toda la app»). Círculo de 44 dp dentro de un
 * área táctil de 48 dp; se achica un poco al tocarlo.
 */
@Composable
fun CircleBackButton(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = "Atrás") {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "backScale")
    Box(
        modifier
            .size(48.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { role = Role.Button; contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(44.dp).scale(scale)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.10f))
                .background(Color.White.copy(alpha = 0.94f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BuddyIcon(BuddyIconName.Atras, size = 20.dp, color = BuddyColor.Verde900)
        }
    }
}

// ── Pin del mapa ────────────────────────────────────────────────────

/** Gota del pin (retícula 48 × 56 del diseño). La punta queda abajo al centro. */
val DropShape = GenericShape { size, _ ->
    val sx = size.width / 48f; val sy = size.height / 56f
    moveTo(24 * sx, 54 * sy)
    cubicTo(24 * sx, 54 * sy, 42 * sx, 38.5f * sy, 42 * sx, 24 * sy)
    arcTo(Rect(Offset(24 * sx, 24 * sy), 18 * sx), 0f, -180f, false)
    cubicTo(6 * sx, 38.5f * sy, 24 * sx, 54 * sy, 24 * sx, 54 * sy)
    close()
}

/**
 * Pin de mapa de Buddy: gota verde Buddy, ícono en blanco y semilla terracota.
 * Seleccionado: gota terracota, más grande y con su nombre encima. La punta marca el lugar.
 * @param category categoría del lugar (se usa su ícono de Buddy si existe).
 * @param alwaysShowsLabel muestra el nombre aunque no esté seleccionado (p. ej. al elegir dónde recomendar).
 */
@Composable
fun BuddyDropPin(
    category: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    label: String? = null,
    alwaysShowsLabel: Boolean = false,
) {
    val width by animateDpAsState(if (selected) 54.dp else 40.dp, spring(dampingRatio = 0.8f, stiffness = 400f), label = "pinWidth")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!label.isNullOrEmpty() && (selected || alwaysShowsLabel)) {
            val shape = RoundedCornerShape(if (selected) 12.dp else 9.dp)
            Text(
                label,
                style = TextStyle(fontSize = if (selected) 13.sp else 11.sp, fontWeight = FontWeight.SemiBold),
                color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 170.dp)
                    .shadow(5.dp, shape, spotColor = BuddyColor.Verde900.copy(alpha = 0.14f))
                    .background(Color.White, shape)
                    .padding(horizontal = if (selected) 12.dp else 8.dp, vertical = if (selected) 7.dp else 4.dp),
            )
        }
        Box(
            Modifier.size(width = width, height = width * 56f / 48f)
                .shadow(3.dp, DropShape, spotColor = BuddyColor.Verde950.copy(alpha = 0.25f))
                .background(if (selected) BuddyColor.Terracotta else BuddyColor.Verde900, DropShape),
            contentAlignment = Alignment.TopCenter,
        ) {
            val icon = remember(category) { CategoryIcons.buddyIcon(category) }
            Box(Modifier.padding(top = width * 0.25f)) {
                if (icon != null) {
                    BuddyIcon(icon, size = width * 0.5f, color = Color.White,
                              seedColor = if (selected) BuddyColor.Verde900 else BuddyColor.Terracota300, duotone = false)
                } else {
                    Box(Modifier.size(width * 0.5f), contentAlignment = Alignment.Center) {
                        Icon(CategoryIcons.material(category), null, tint = Color.White, modifier = Modifier.size(width * 0.4f))
                    }
                }
            }
        }
    }
}

// ── Chips, pestañas y etiquetas ─────────────────────────────────────

/** Chip de filtro: blanco con borde; activo, verde oscuro con ícono blanco (iOS FilterChip). */
@Composable
fun BuddyFilterChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Categoría para el ícono (el de Buddy si existe). null = sin ícono. */
    category: String? = null,
) {
    val view = LocalView.current
    Row(
        modifier
            .defaultMinSize(minHeight = 40.dp)
            .background(if (selected) BuddyColor.Verde900 else Color.White, CircleShape)
            .border(1.dp, if (selected) BuddyColor.Verde900 else BuddyColor.Border, CircleShape)
            .clickable { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onClick() }
            .semantics { role = Role.Button; this.selected = selected }
            .padding(start = if (category == null) 16.dp else 12.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (category != null) {
            CategoryGlyph(category, size = 18.dp, color = if (selected) Color.White else BuddyColor.Verde900,
                          seedColor = if (selected) BuddyColor.Terracota300 else BuddyColor.Terracotta, duotone = !selected)
        }
        Text(title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
             color = if (selected) Color.White else BuddyColor.Verde900, maxLines = 1)
    }
}

/**
 * Chip de filtro sin ícono (Comunidad, Conexiones, Guardados; iOS FilterPill).
 * [badge] muestra un número en terracota (p. ej. «Sin leer 1»).
 */
@Composable
fun FilterPill(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int? = null,
    height: Dp = 34.dp,
    /** Borde gris cuando no está elegido (chips de los editores del negocio, iOS chip). */
    outlined: Boolean = false,
    /** Check delante del texto cuando está elegido (selección múltiple: «Qué incluye», «Qué llevar»). */
    check: Boolean = false,
) {
    val view = LocalView.current
    val big = height > 34.dp
    Row(
        modifier
            .height(height)
            .background(if (selected) BuddyColor.Verde900 else Color.White, CircleShape)
            .then(if (outlined && !selected) Modifier.border(1.dp, BuddyColor.BordeChip, CircleShape) else Modifier)
            .clickable { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onClick() }
            .semantics { role = Role.Button; this.selected = selected }
            .padding(horizontal = if (big) 16.dp else 14.dp),
        horizontalArrangement = Arrangement.spacedBy(if (check && selected) 5.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (check && selected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
        Text(title, style = TextStyle(fontSize = if (big) 14.sp else 13.sp, fontWeight = FontWeight.SemiBold),
             color = if (selected) Color.White else BuddyColor.Verde900, maxLines = 1)
        if (badge != null && badge > 0) {
            Box(
                Modifier.defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                    .background(BuddyColor.Terracotta, CircleShape).padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$badge", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = Color.White)
            }
        }
    }
}

/** Una opción de [SegmentedTabs]. */
data class SegmentOption(val id: String, val label: String)

/** Pestañas en píldora: la elegida en blanco con sombra suave (iOS SegmentedTabs, «Mis fotos | Guardados»). */
@Composable
fun SegmentedTabs(
    options: List<SegmentOption>,
    selection: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    Row(modifier.background(BuddyColor.Pista, CircleShape).padding(4.dp)) {
        options.forEach { o ->
            val on = selection == o.id
            val bg by animateColorAsState(if (on) Color.White else Color.Transparent, tween(180), label = "segBg")
            Box(
                Modifier.weight(1f).height(38.dp)
                    .then(if (on) Modifier.shadow(1.5.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.08f)) else Modifier)
                    .background(bg, CircleShape)
                    .clickable { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onSelect(o.id) }
                    .semantics { role = Role.Tab; selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(o.label, style = TextStyle(fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold),
                     color = if (on) BuddyColor.Verde900 else BuddyColor.InkMuted, maxLines = 1)
            }
        }
    }
}

/** Etiqueta de distancia sobre la foto de una tarjeta («A 796 m»). [dark] = verde Buddy con texto blanco. */
@Composable
fun DistanceTag(text: String, modifier: Modifier = Modifier, dark: Boolean = false) {
    Row(
        modifier
            .height(26.dp)
            .then(if (dark) Modifier else Modifier.shadow(2.dp, CircleShape, spotColor = BuddyColor.Verde900.copy(alpha = 0.12f)))
            .background(if (dark) BuddyColor.Verde900 else Color.White, CircleShape)
            .padding(start = 7.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BuddyIcon(BuddyIconName.Distancia, size = 14.dp, color = if (dark) Color.White else BuddyColor.Verde900, duotone = false)
        Text(text, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
             color = if (dark) Color.White else BuddyColor.Verde900, maxLines = 1)
    }
}

/** Categoría bajo el título de una tarjeta: ícono y nombre en gris (texto secundario). */
@Composable
fun CategoryTag(category: String, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryGlyph(category, size = size, color = BuddyColor.InkMuted)
        Text(category, style = BuddyType.Caption1, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
