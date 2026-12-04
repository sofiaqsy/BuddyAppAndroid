package com.buddy.app.features.home.inicio

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.features.businesschat.BusinessPhotos
import com.buddy.app.R
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.soles
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CategoryTag
import com.buddy.app.core.designsystem.components.DistanceTag

// Inicio rediseñado (iOS InicioRedesign.swift, Keyla 1-2 Dic 2026): piezas del tablero
// «Home rediseñada». Usan los datos de siempre (ApiPlaceCard, LocalProductTile) y los
// componentes compartidos (BuddyIcon, DistanceTag, CategoryTag, BuddyFilterChip).

internal val HomeEdge = 20.dp

/** Distancia real desde el teléfono, sin «A » (iOS plainDistance). Sin ubicación real, nada. */
@Composable
internal fun plainDistance(card: ApiPlaceCard): String? {
    val fix = LocalRealFix.current ?: return null
    val lat = card.lat ?: return null
    val lng = card.lng ?: return null
    val r = FloatArray(1)
    android.location.Location.distanceBetween(fix.first, fix.second, lat, lng, r)
    return InicioRowsLogic.distanceText(r[0].toInt())
}

/** Sube la pieza [by] sobre la anterior sin dejar hueco abajo (iOS .padding(.top, -n)). */
internal fun Modifier.pullUp(by: Dp): Modifier = layout { m, c ->
    val p = m.measure(c)
    val px = by.roundToPx()
    layout(p.width, (p.height - px).coerceAtLeast(0)) { p.place(0, -px) }
}

/** Encabezado verde: logo, píldora de ubicación, «Tu destino», nombre, frase y buscador. */
@Composable
internal fun HomeHeader(
    topInset: Dp,
    placeName: String,
    slogan: String?,
    locationLabel: String,
    onTapLocation: () -> Unit,
    onOpenSearch: () -> Unit,
    /** «Tu destino» (Villa Rica + la ciudad del usuario). Vacío: la píldora es un botón simple. */
    destinationOptions: List<InicioRowsLogic.DestinationOption> = emptyList(),
    onPickDestination: (String) -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth()
            .background(BuddyColor.Verde900, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .padding(start = HomeEdge, end = HomeEdge, top = topInset + 8.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.buddy_logo_white), contentDescription = "Buddy", modifier = Modifier.height(28.dp))
            Spacer(Modifier.weight(1f))
            LocationPill(locationLabel, onTapLocation, destinationOptions, onPickDestination)
        }
        Column(Modifier.padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("TU DESTINO", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = BuddyColor.Terracota300)
            Text(placeName, fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                 overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (!slogan.isNullOrBlank()) {
                Text(slogan, fontSize = 15.sp, color = BuddyColor.Verde300, maxLines = 2)
            }
        }
        HomeSearchButton(onOpenSearch, Modifier.padding(top = 20.dp))
    }
}

@Composable
private fun LocationPill(
    label: String,
    onClick: () -> Unit,
    options: List<InicioRowsLogic.DestinationOption>,
    onPick: (String) -> Unit,
) {
    var menuOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // 48 dp para tocar; la píldora se ve de 34 (iOS).
    Box(
        Modifier.heightIn(min = 48.dp).widthIn(max = 230.dp)
            .pressable { if (options.isEmpty()) onClick() else menuOpen = true }
            .semantics { role = Role.Button; contentDescription = "$label. ${if (options.isEmpty()) "Ubicación" else "Elige tu destino"}" }
            .testTag("locationPill"),
        contentAlignment = Alignment.Center,
    ) {
        // Lejos de Villa Rica: Villa Rica o tu ciudad (iOS Menu con check, 2 Dic 2026).
        androidx.compose.material3.DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = Color.White,
        ) {
            options.forEach { o ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(o.title, fontSize = 15.sp, fontWeight = if (o.selected) FontWeight.Bold else FontWeight.Normal, color = BuddyColor.Verde900) },
                    onClick = { menuOpen = false; onPick(o.id) },
                    leadingIcon = {
                        if (o.selected) Icon(Icons.Filled.Check, contentDescription = "Elegido", tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
                        else Spacer(Modifier.size(18.dp))
                    },
                    modifier = Modifier.semantics { selected = o.selected },
                )
            }
        }
        Row(
            Modifier.height(34.dp)
                .background(Color.White.copy(alpha = 0.06f), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BuddyIcon(BuddyIconName.Distancia, size = 15.dp, color = BuddyColor.Terracota300, duotone = false)
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Salvia100, maxLines = 1,
                 overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = BuddyColor.Salvia100, modifier = Modifier.size(14.dp))
        }
    }
}

/** El buscador de Inicio es un botón que abre Buscar (iOS searchField, 1 Dic 2026). */
@Composable
private fun HomeSearchButton(onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().height(56.dp)
            .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f))
            .background(BuddyColor.Surface, CircleShape)
            .clip(CircleShape)
            .pressable(onClick)
            .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = "Buscar" }
            .testTag("inicioSearch")
            .padding(start = 22.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("¿Qué quieres descubrir?", style = BuddyType.Body, color = BuddyColor.InkFaint, modifier = Modifier.weight(1f))
        Box(Modifier.size(44.dp).background(BuddyColor.Verde900, CircleShape), contentAlignment = Alignment.Center) {
            BuddyIcon(BuddyIconName.Buscar, size = 20.dp, color = Color.White, duotone = false)
        }
    }
}

/** Encabezado de sección: antetítulo terracota, título, frase y «Ver todos» (iOS HomeSectionHeader). */
@Composable
internal fun HomeSectionHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    onDark: Boolean = false,
    onSeeAll: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = HomeEdge), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(eyebrow.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp,
                 color = if (onDark) BuddyColor.Terracota300 else BuddyColor.Terracota600)
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (onDark) Color.White else BuddyColor.Verde900,
                 modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Text(subtitle, fontSize = 13.sp, color = if (onDark) BuddyColor.Verde300 else BuddyColor.InkMuted, maxLines = 2)
            }
        }
        if (onSeeAll != null) {
            Box(Modifier.heightIn(min = 48.dp).pressable(onSeeAll).semantics { role = Role.Button; contentDescription = "Ver todos: $title" },
                contentAlignment = Alignment.Center) {
                Row(Modifier.height(36.dp).background(if (onDark) BuddyColor.Verde700 else BuddyColor.Salvia100, CircleShape)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val c = if (onDark) Color.White else BuddyColor.Verde900
                    Text("Ver todos", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** Accesos por categoría (Miradores, Cataratas, Fincas…): solo las que tienen lugares. */
@Composable
internal fun CategoryShortcutRow(items: List<InicioRowsLogic.Shortcut>, onTap: (String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = HomeEdge), horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top) {
        // Sin clave: si llega una categoría que va antes (Miradores llega con los lugares
        // turísticos), la fila sigue mostrando el principio y no se queda en «Fincas».
        items(items) { item ->
            Column(
                Modifier.width(74.dp).pressable { onTap(item.name) }
                    .semantics(mergeDescendants = true) { role = Role.Button }
                    .testTag("categoryShortcut"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier.size(58.dp)
                        .shadow(2.dp, RoundedCornerShape(18.dp), spotColor = BuddyColor.Verde900.copy(alpha = 0.10f))
                        .background(Color.White, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) { BuddyIcon(item.icon, size = 26.dp) }
                Text(item.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = BuddyColor.Verde900, maxLines = 1,
                     overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Tarjeta grande de lugar turístico: foto 280 × 196, distancia encima, nombre y categoría debajo.
 * Un negocio con «Lugar turístico» ([touristKind]) muestra su tipo («Mirador») en vez de su
 * categoría y la portada que subió el dueño (iOS, Keyla 3 Dic 2026).
 */
@Composable
internal fun TouristCard(card: ApiPlaceCard, touristKind: String? = null) {
    val isBusiness = card.category !in InicioRowsViewModel.TOURIST_CATEGORIES
    OwnerCoverLoader(card, isBusiness)
    val photo = (if (isBusiness) BusinessPhotos.photo(card.id, null) else null) ?: card.coverUrl
    Column(Modifier.width(280.dp).semantics(mergeDescendants = true) {}.testTag("touristCard"),
           verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(280.dp, 196.dp).clip(RoundedCornerShape(22.dp)).background(BuddyColor.Arena)) {
            AsyncImage(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            plainDistance(card)?.let { DistanceTag(it, Modifier.padding(10.dp)) }
        }
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(InicioRowsLogic.readableBusinessName(card.name), fontSize = 17.sp, fontWeight = FontWeight.Bold,
                 color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            (touristKind ?: card.category)?.takeIf { it.isNotEmpty() }?.let { CategoryTag(it) }
        }
    }
}

/** Pide una vez la portada que subió el dueño del negocio (la misma de su ficha). */
@Composable
private fun OwnerCoverLoader(card: ApiPlaceCard, enabled: Boolean = true) {
    if (!enabled) return
    val services = com.buddy.app.features.place.rememberPlaceServices()
    androidx.compose.runtime.LaunchedEffect(card.id) { BusinessPhotos.loadIfNeeded(services, card.id) }
}

/** Fila de negocio: foto cuadrada, nombre, categoría y distancia, con flecha (iOS BusinessRow). */
@Composable
internal fun BusinessRow(card: ApiPlaceCard, modifier: Modifier = Modifier, background: Color = BuddyColor.Hueso) {
    Row(
        modifier.fillMaxWidth().background(background, RoundedCornerShape(18.dp)).padding(10.dp)
            .semantics(mergeDescendants = true) {}.testTag("businessRow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Portada del dueño primero, como la ficha del negocio (iOS, Keyla 3 Dic 2026).
        OwnerCoverLoader(card)
        AsyncImage(BusinessPhotos.photo(card.id, null) ?: card.coverUrl, null, contentScale = ContentScale.Crop,
                   modifier = Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)).background(BuddyColor.Arena))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(InicioRowsLogic.readableBusinessName(card.name), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                 color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            card.category?.takeIf { it.isNotEmpty() }?.let { CategoryTag(it) }
            plainDistance(card)?.let { DistanceTag(it) }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(20.dp))
    }
}

/** Fila de servicio: foto, servicio, «por <negocio>», categoría y precio (iOS ServiceRow). */
@Composable
internal fun ServiceRow(tile: InicioRowsViewModel.LocalProductTile) {
    Row(
        Modifier.fillMaxWidth().background(BuddyColor.Hueso, RoundedCornerShape(18.dp)).padding(10.dp)
            .semantics(mergeDescendants = true) {}.testTag("serviceRow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AsyncImage(BuscarLogic.tileCover(tile), null, contentScale = ContentScale.Crop,
                   modifier = Modifier.size(88.dp).clip(RoundedCornerShape(14.dp)).background(BuddyColor.Arena))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tile.product.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 2,
                 overflow = TextOverflow.Ellipsis)
            Text(buildAnnotatedString {
                withStyle(SpanStyle(color = BuddyColor.InkMuted)) { append("por ") }
                withStyle(SpanStyle(color = BuddyColor.Verde900, fontWeight = FontWeight.SemiBold)) {
                    append(InicioRowsLogic.readableBusinessName(tile.card.name))
                }
            }, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            tile.card.category?.takeIf { it.isNotEmpty() }?.let { CategoryTag(it, size = 14.dp) }
            BuscarLogic.tilePrice(tile)?.let { PriceLine(it, tile.pres?.label, BuddyColor.Verde900, BuddyColor.InkMuted) }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(20.dp))
    }
}

/** «S/ 40 · 1 L»: el precio grande y el tamaño chico. */
@Composable
private fun PriceLine(price: Double, label: String?, strong: Color, soft: Color) {
    Text(buildAnnotatedString {
        withStyle(SpanStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = strong)) { append(soles(price)) }
        if (!label.isNullOrEmpty()) withStyle(SpanStyle(fontSize = 13.sp, color = soft)) { append(" · $label") }
    }, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Tarjeta de «Descubre más negocios»: foto cuadrada, «A domicilio», nombre y categoría. */
@Composable
internal fun DiscoverGridCard(card: ApiPlaceCard, width: Dp = 170.dp) {
    Column(Modifier.width(width).semantics(mergeDescendants = true) {}.testTag("discoverCard"),
           verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(BuddyColor.Arena)) {
            AsyncImage(card.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (card.delivers == true) DeliveryBadge(Modifier.padding(10.dp), height = 24.dp)
        }
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(InicioRowsLogic.readableBusinessName(card.name), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                 color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            card.category?.takeIf { it.isNotEmpty() }?.let { CategoryTag(it, size = 14.dp) }
        }
    }
}

/** «A domicilio» en verde sobre la foto (los que entregan no muestran distancia). */
@Composable
internal fun DeliveryBadge(modifier: Modifier = Modifier, height: Dp = 26.dp) {
    Box(modifier.height(height).background(BuddyColor.Verde900, CircleShape).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center) {
        Text("A domicilio", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
    }
}

/** Tarjeta de producto sobre verde («Productos locales», iOS SourceProductCard). */
@Composable
internal fun SourceProductCard(tile: InicioRowsViewModel.LocalProductTile) {
    Column(Modifier.width(156.dp).semantics(mergeDescendants = true) {}.testTag("sourceProductCard"),
           verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AsyncImage(BuscarLogic.tileCover(tile), null, contentScale = ContentScale.Crop,
                   modifier = Modifier.size(156.dp).clip(RoundedCornerShape(18.dp)).background(Color.White))
        Text(tile.product.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
             overflow = TextOverflow.Ellipsis)
        Text("de ${InicioRowsLogic.readableBusinessName(tile.card.name)}", fontSize = 13.sp, color = BuddyColor.Verde300,
             maxLines = 1, overflow = TextOverflow.Ellipsis)
        BuscarLogic.tilePrice(tile)?.let { PriceLine(it, tile.pres?.label, Color.White, BuddyColor.Verde300) }
    }
}

/** Píldora con check sobre verde («Sin intermediarios», «Precio local»). */
@Composable
internal fun ClaimPill(text: String) {
    Row(Modifier.height(32.dp).background(BuddyColor.Verde700, CircleShape).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BuddyIcon(BuddyIconName.Listo, size = 14.dp, color = BuddyColor.Terracota300, duotone = false)
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

/** Botón redondo verde con la lupa (Listado). */
@Composable
internal fun SearchCircle(onClick: () -> Unit, size: Dp = 48.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(BuddyColor.Verde900).clickable(onClick = onClick)
            .semantics { role = Role.Button; contentDescription = "Buscar" },
        contentAlignment = Alignment.Center) {
        BuddyIcon(BuddyIconName.Buscar, size = 20.dp, color = Color.White, duotone = false)
    }
}
