package com.buddy.app.features.place

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.photoSource
import com.buddy.app.features.home.inicio.pressable

/** Gris del tablero detrás de las fotos enteras (iOS #EDEDEA). */
internal val GalleryGray = Color(0xFFEDEDEA)
/** Alto de la galería del negocio y del producto. */
internal val DetailGalleryHeight = 430.dp

/**
 * Fondo de la foto entera en las fichas (iOS BlurredPhotoFill, Keyla 4 Dic 2026, «relleno
 * desenfocado»): la misma foto, agrandada y desenfocada, llena el espacio que la foto entera deja
 * libre. Android 11 o anterior no desenfoca: ahí queda el gris de siempre.
 */
@Composable
internal fun BlurredPhotoFill(url: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().clipToBounds().background(GalleryGray).clearAndSetSemantics {}) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop,
                       modifier = Modifier.fillMaxSize().blur(26.dp, BlurredEdgeTreatment.Rectangle))
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.12f)))
        }
    }
}

/**
 * Galería grande de la ficha del negocio y del detalle de producto (iOS, 2 Dic 2026):
 * cada foto entera, con sus proporciones reales, sobre la misma foto desenfocada; abajo «2 / 5».
 */
@Composable
internal fun DetailGallery(
    photos: List<String>,
    pager: PagerState,
    sourcePrefix: String,
    onOpen: (Int) -> Unit,
    placeholder: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().height(DetailGalleryHeight)
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(GalleryGray),
    ) {
        if (photos.isEmpty()) {
            Box(Modifier.fillMaxSize().background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) { placeholder() }
        } else {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
                Box(Modifier.fillMaxSize()) {
                    BlurredPhotoFill(photos[i])
                    Box(Modifier.fillMaxSize().padding(top = 54.dp)
                            .pressable { onOpen(i) }
                            .semantics { contentDescription = "Foto ${i + 1} de ${photos.size}" }) {
                        AsyncImage(model = photos[i], contentDescription = null, contentScale = ContentScale.Fit,
                                   modifier = Modifier.fillMaxSize().photoSource("$sourcePrefix|$i"))
                    }
                }
            }
            if (photos.size > 1) {
                Text("${pager.currentPage + 1} / ${photos.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White,
                     modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp)
                         .background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
    }
}

/** Fondo detrás de la hora cuando la foto ya subió (iOS photoGone). */
@Composable
internal fun StatusScrim(visible: Boolean) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth().height(top).alpha(if (visible) 1f else 0f).background(BuddyColor.Lienzo))
}

/** Círculo blanco de 44 dp en un área de 48, como el botón de volver. */
@Composable
internal fun CircleAction(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier.size(48.dp).then(if (enabled) Modifier.pressable(onClick) else Modifier)
            .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(44.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.12f))
                .background(Color.White.copy(alpha = 0.94f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/** Barra blanca fija abajo, con las esquinas de arriba redondas (iOS bottomBar). */
@Composable
internal fun DetailBottomBar(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        modifier.fillMaxWidth()
            .shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.04f), spotColor = Color.Black.copy(alpha = 0.06f))
            .background(Color.White, shape)
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 8.dp + bottom),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** El botón grande verde de las barras de abajo. */
@Composable
internal fun PrimaryPill(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, minHeight: Dp = 52.dp,
                         fontSize: TextUnit = 16.sp, onClick: () -> Unit) {
    Box(
        modifier.defaultMinSize(minHeight = minHeight).clip(CircleShape)
            .background(if (enabled) BuddyColor.Verde900 else BuddyColor.Verde900.copy(alpha = 0.4f))
            .then(if (enabled) Modifier.pressable(onClick) else Modifier)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = fontSize, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** − n + sobre fondo claro: cantidad de un pedido o personas de una reserva. */
@Composable
internal fun QuantityStepper(
    value: Int, range: IntRange, label: String, onChange: (Int) -> Unit,
    lessLabel: String = "Menos", moreLabel: String = "Más", height: Dp = 52.dp,
) {
    Row(
        Modifier.clip(CircleShape).background(BuddyColor.Lienzo)
            .semantics { stateDescription = "$label: $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp, height).pressable { if (value > range.first) onChange(value - 1) }
                .semantics { contentDescription = lessLabel }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Remove, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
        }
        Text("$value", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
             modifier = Modifier.defaultMinSize(minWidth = 22.dp))
        Box(Modifier.size(44.dp, height).pressable { if (value < range.last) onChange(value + 1) }
                .semantics { contentDescription = moreLabel }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
        }
    }
}

/** Antetítulo terracota en mayúsculas (iOS ProductEyebrow). */
@Composable
internal fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
         color = BuddyColor.Terracota600, modifier = modifier)
}

/** Fila con el título de sección y, si hay, la píldora «Ver N». */
@Composable
internal fun SectionHeader(title: String, eyebrow: String? = null, link: String? = null, linkLabel: String? = null, onLink: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.Bottom) {
        PlaceSectionTitle(title, eyebrow = eyebrow, modifier = Modifier.weight(1f))
        if (link != null && onLink != null) {
            com.buddy.app.features.community.SeeAllPill(onClick = onLink, label = linkLabel ?: link, title = link)
        }
    }
}

/** Una fila que llega a los bordes de la pantalla dentro de una columna con margen de [x]. */
internal fun Modifier.bleed(x: Dp): Modifier = this.layout { measurable, constraints ->
    val extra = x.roundToPx() * 2
    val p = measurable.measure(constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(p.width - extra, p.height) { p.place(-x.roundToPx(), 0) }
}
