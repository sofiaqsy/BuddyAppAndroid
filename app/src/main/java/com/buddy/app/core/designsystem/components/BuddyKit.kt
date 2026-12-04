package com.buddy.app.core.designsystem.components

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.testTag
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.shape.RoundedCornerShape
import com.buddy.app.core.designsystem.Spacing
import androidx.compose.animation.core.animateFloat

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
 * área táctil de 48 dp que [BackHitArea] agranda; se achica un poco al tocarlo y vibra
 * suave (iOS Haptic.light, Keyla 4 Dic 2026).
 */
@Composable
fun CircleBackButton(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = "Atrás") {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "backScale")
    val haptic = LocalHapticFeedback.current
    BackHitArea {
        Box(
            modifier
                .size(48.dp)
                .clickable(interactionSource = interaction, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick()
                }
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
}

/** Lado de la zona de toque de volver: 48 dp + 20 dp a cada lado. */
val BackHitSize = 88.dp

/**
 * Zona de toque más grande para un botón volver, sin mover el diseño (iOS backHitArea, Keyla
 * 4 Dic 2026: «volver costaba acertar»). Un botón más chico que [BackHitSize] recibe también los
 * toques cercanos; un toque justo sobre otro botón vecino sigue siendo de ese botón.
 */
@Composable
fun BackHitArea(content: @Composable () -> Unit) {
    val base = LocalViewConfiguration.current
    val bigger = remember(base) {
        object : ViewConfiguration by base {
            override val minimumTouchTargetSize: DpSize get() = DpSize(BackHitSize, BackHitSize)
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides bigger, content = content)
}

// ── Pin del mapa ────────────────────────────────────────────────────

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

// ── Esqueletos de carga (iOS SkeletonBox + shimmer, 5f2a600, Keyla 3 Dic 2026) ─────────────

/** Bloque gris de un esqueleto, con un brillo que lo cruza cada 1,4 s (iOS ShimmerEffect). */
@Composable
fun SkeletonBox(modifier: Modifier = Modifier, cornerRadius: androidx.compose.ui.unit.Dp = 0.dp) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer")
    val phase by t.animateFloat(
        initialValue = -1f, targetValue = 1f, label = "phase",
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.LinearEasing)),
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(modifier.clip(shape).background(BuddyColor.GroupedBg, shape).drawWithContent {
        val band = size.width * 2.5f
        val x = phase * (size.width + band) - band / 2
        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(
            0f to Color.Transparent, 0.35f to Color.White.copy(alpha = 0.18f), 0.5f to Color.White.copy(alpha = 0.32f),
            0.65f to Color.White.copy(alpha = 0.18f), 1f to Color.Transparent,
            startX = x, endX = x + band,
        ))
    })
}

/**
 * Esqueleto de Yo con la forma de «Tu perfil» real (iOS ProfileSkeleton, Keyla 4 Dic 2026):
 * título y dos botones redondos, foto a la izquierda con nombre y chips, «Lo que más
 * recomiendas», la fila «Lugares que recomiendas», Mis fotos / Guardados y la cuadrícula.
 * Las filas anchas se cortan en el borde de la pantalla: nunca ensanchan la página.
 */
@Composable
fun ProfileSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clipToBounds().padding(horizontal = Spacing.edge).padding(top = Spacing.md)
               .clearAndSetSemantics { contentDescription = "Cargando tu perfil"; testTag = "profileSkeleton" }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(Modifier.size(170.dp, 34.dp), 8.dp)
            Spacer(Modifier.weight(1f))
            SkeletonBox(Modifier.size(44.dp), 22.dp)
            SkeletonBox(Modifier.size(44.dp), 22.dp)
        }
        Row(Modifier.padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SkeletonBox(Modifier.size(96.dp), 48.dp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBox(Modifier.size(150.dp, 22.dp), 6.dp)
                SkeletonBox(Modifier.size(160.dp, 12.dp), 4.dp)
                SkeletonBox(Modifier.size(90.dp, 12.dp), 4.dp)
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.size(110.dp, 28.dp), 14.dp)
                    SkeletonBox(Modifier.size(76.dp, 28.dp), 14.dp)
                }
            }
        }
        SkeletonBox(Modifier.padding(top = 26.dp).size(160.dp, 12.dp), 4.dp)
        Row(Modifier.padding(top = 12.dp).wrapContentWidth(Alignment.Start, unbounded = true), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(190, 90, 110).forEach { w -> SkeletonBox(Modifier.size(w.dp, 32.dp), 16.dp) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 30.dp), verticalAlignment = Alignment.Bottom) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBox(Modifier.size(130.dp, 10.dp), 4.dp)
                SkeletonBox(Modifier.size(220.dp, 22.dp), 6.dp)
            }
            Spacer(Modifier.weight(1f))
            SkeletonBox(Modifier.size(74.dp, 34.dp), 17.dp)
        }
        Row(Modifier.padding(top = 16.dp).wrapContentWidth(Alignment.Start, unbounded = true), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.size(168.dp), 20.dp)
                    SkeletonBox(Modifier.size(120.dp, 14.dp), 4.dp)
                    SkeletonBox(Modifier.size(80.dp, 11.dp), 4.dp)
                }
            }
        }
        SkeletonBox(Modifier.padding(top = 26.dp).fillMaxWidth().height(40.dp), 20.dp)
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { SkeletonBox(Modifier.weight(1f).aspectRatio(0.77f), 14.dp) }
        }
    }
}

/**
 * Esqueleto de la bandeja de conversaciones con negocios (iOS BusinessInboxSkeleton, Keyla 4 Dic
 * 2026): la misma forma que la lista real (buscador, Todas / Sin leer y filas en una tarjeta
 * blanca de radio 22).
 */
@Composable
fun BusinessInboxSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.edge).padding(top = 16.dp)
               .clearAndSetSemantics { contentDescription = "Cargando conversaciones"; testTag = "businessInboxSkeleton" },
           verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp).background(Color.White, CircleShape).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BuddyIcon(BuddyIconName.Buscar, size = 17.dp, color = BuddyColor.InkMuted.copy(alpha = 0.4f), duotone = false)
            SkeletonBox(Modifier.size(190.dp, 12.dp), 4.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBox(Modifier.size(66.dp, 34.dp), 17.dp)
            SkeletonBox(Modifier.size(76.dp, 34.dp), 17.dp)
        }
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp))) {
            repeat(3) { i ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeletonBox(Modifier.size(52.dp), 26.dp)
                    Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            SkeletonBox(Modifier.size(listOf(110, 140, 90)[i].dp, 14.dp), 4.dp)
                            Spacer(Modifier.weight(1f))
                            SkeletonBox(Modifier.size(34.dp, 10.dp), 4.dp)
                        }
                        SkeletonBox(Modifier.size(listOf(200, 170, 220)[i].dp, 10.dp), 4.dp)
                        SkeletonBox(Modifier.size(listOf(120, 150, 100)[i].dp, 12.dp), 4.dp)
                    }
                }
                if (i < 2) Box(Modifier.fillMaxWidth().height(1.dp).background(BuddyColor.LineaSuave))
            }
        }
    }
}

/** Esqueleto de la lista de conversaciones (iOS ChatListSkeleton). */
@Composable
fun ChatListSkeleton(modifier: Modifier = Modifier, showsSearch: Boolean = false) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.edge).padding(top = 8.dp)
               .clearAndSetSemantics { contentDescription = "Cargando conversaciones"; testTag = "chatListSkeleton" }) {
        if (showsSearch) SkeletonBox(Modifier.fillMaxWidth().height(48.dp).padding(bottom = 0.dp), 24.dp)
        if (showsSearch) Spacer(Modifier.height(14.dp))
        repeat(6) { i ->
            Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonBox(Modifier.size(52.dp), 26.dp)
                Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        SkeletonBox(Modifier.size(listOf(140, 110, 160)[i % 3].dp, 14.dp), 4.dp)
                        Spacer(Modifier.weight(1f))
                        SkeletonBox(Modifier.size(36.dp, 10.dp), 4.dp)
                    }
                    SkeletonBox(Modifier.size(listOf(220, 180, 240)[i % 3].dp, 12.dp), 4.dp)
                }
            }
        }
    }
}
