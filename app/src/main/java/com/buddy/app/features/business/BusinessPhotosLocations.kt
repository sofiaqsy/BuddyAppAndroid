package com.buddy.app.features.business

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.core.designsystem.components.LocationPin
import com.buddy.app.core.designsystem.components.rememberPhotoCapture
import com.buddy.app.features.place.Eyebrow
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.profile.dashed
import com.buddy.app.features.trips.map.anclaVerticalDelPin
import com.buddy.app.features.trips.map.pinDeLugar
import com.buddy.app.features.trips.map.usarTonosBuddy
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

// Mi negocio → Fotos (iOS BusinessPhotosScreen) y Ubicación (iOS BusinessLocationEmptyScreen y
// locationsMapList), 2 Dic 2026. La ubicación con punto, «Sin local físico» y «Agregar ubicación»
// están en BusinessLocationScreens.kt.

private const val MaxPhotos = 10
private const val VillaRicaLat = -10.7351432
private const val VillaRicaLng = -75.2676019

// ── Fotos ───────────────────────────────────────────────────────────────────

/** Una foto de la galería: subida (photoId) o guardada en el teléfono (file). */
private data class Tile(val key: String, val url: String, val photoId: String?, val file: java.io.File?)

@Composable
internal fun BusinessPhotosSection(
    businessName: String,
    s: BusinessHomeViewModel.State,
    onClose: () -> Unit,
    onAdd: (spotId: String?, uris: List<android.net.Uri>, asCover: Boolean) -> Unit,
    onSetCover: (spotId: String, photoId: String) -> Unit,
    onDelete: (spotId: String, photoId: String) -> Unit,
    onPhoneToFront: (java.io.File) -> Unit,
    onPhoneRemove: (java.io.File) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    // La elegida, si no la principal. Sin ubicación, las fotos quedan en el teléfono.
    val current = s.spots.firstOrNull { it.id == chosen } ?: s.spots.firstOrNull()
    val spotId = current?.id
    val tiles = if (spotId != null) s.photos[spotId].orEmpty().map { Tile(it.id, it.url, it.id, null) }
                else s.phonePhotos.map { Tile(it.path, "file://${it.path}?v=${it.lastModified()}", null, it) }
    val loadingPhotos = spotId != null && spotId !in s.photos
    val count = tiles.size
    val add = rememberPhotoCapture(maxCount = (MaxPhotos - count).coerceAtLeast(1)) { uris -> if (uris.isNotEmpty()) onAdd(spotId, uris, false) }
    val cover = rememberPhotoCapture(maxCount = 1) { uris -> if (uris.isNotEmpty()) onAdd(spotId, uris.take(1), true) }
    var confirmDelete by remember { mutableStateOf<Tile?>(null) }
    confirmDelete?.let { t ->
        AlertDialog(onDismissRequest = { confirmDelete = null },
            title = { Text("¿Eliminar esta foto?") }, text = { Text("Deja de verse en tu ficha.") },
            confirmButton = { TextButton(onClick = { confirmDelete = null; if (spotId != null && t.photoId != null) onDelete(spotId, t.photoId) }) {
                Text("Eliminar", color = BuddyColor.ErrorRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") } })
    }
    BusinessScreenFrame(businessName, BusinessSection.Fotos.title, "photosSection", onClose) {
        // Primera lectura: aún no se sabe si hay ubicación (no mostrar «en tu teléfono» por error).
        if (s.profileLoading && s.spots.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
            return@BusinessScreenFrame
        }
        if (spotId != null && s.spots.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).testTag("photoLocations"),
                                                     horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            s.spots.forEach { sp ->
                FilterPill(if (sp.noPlace == true) "${sp.name} · Sin local" else sp.name, selected = sp.id == spotId,
                           height = 36.dp, onClick = { chosen = sp.id })
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Foto de portada", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                 modifier = Modifier.semantics { heading() })
            Text("Es la que ven los viajeros en Inicio y en el mapa. La entrada o el local funcionan mejor.",
                 fontSize = 13.sp, color = BuddyColor.InkMuted)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.testTag("coverPreview")) {
                    com.buddy.app.features.home.inicio.PlaceCard(
                        ApiPlaceCard(id = spotId ?: "preview", name = current?.name ?: businessName, coverUrl = tiles.firstOrNull()?.url,
                                     category = s.catalog.firstOrNull { it.id == s.categories?.main }?.name),
                        large = false, city = spotId?.let { s.cities[it] })
                    if (s.photoBusy) Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.5f)), Alignment.Center) {
                        CircularProgressIndicator(color = BuddyColor.Verde900, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Así te ven en Inicio", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted)
                    if (count == 0 && !loadingPhotos) Text("Agrega una foto para aparecer en Inicio.", fontSize = 13.sp,
                                                           fontWeight = FontWeight.SemiBold, color = BuddyColor.Terracota600)
                    Box(Modifier.height(44.dp).clip(CircleShape).border(1.5.dp, BuddyColor.Verde900, CircleShape)
                            .clickable(enabled = !s.photoBusy, onClick = cover).semantics { role = Role.Button }
                            .padding(horizontal = 16.dp).testTag("coverButton"), Alignment.Center) {
                        Text(if (count == 0) "Poner portada" else "Cambiar portada", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                             color = BuddyColor.Verde900)
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tus fotos", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                     modifier = Modifier.weight(1f).semantics { heading() })
                Text("$count de $MaxPhotos", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted)
            }
            if (loadingPhotos) Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } else {
                val cells: List<Tile?> = tiles + if (count < MaxPhotos) listOf(null) else emptyList()
                Column(Modifier.testTag("photoGrid"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cells.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { t ->
                                Box(Modifier.weight(1f).aspectRatio(1f)) {
                                    if (t == null) AddTile(enabled = !s.photoBusy, onClick = add)
                                    else PhotoTile(t, isCover = t == tiles.first(), busy = s.photoBusy,
                                        onCover = { if (t.file != null) onPhoneToFront(t.file) else if (spotId != null && t.photoId != null) onSetCover(spotId, t.photoId) },
                                        onDelete = { if (t.file != null) onPhoneRemove(t.file) else confirmDelete = t })
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                if (count < 3) {
                    val n = 3 - count
                    Text("Agrega $n ${if (n > 1) "fotos" else "foto"} más. Los lugares con 3 o más fotos reciben más visitas.",
                         fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                         modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BuddyColor.PaleSage).padding(12.dp)
                             .testTag("photosNote"))
                }
                if (count > 0) {
                    if (spotId == null) Text("Guardadas en tu teléfono. Se publican cuando guardes tu ubicación.",
                                             fontSize = 12.sp, color = BuddyColor.InkMuted, modifier = Modifier.testTag("phonePhotosNote"))
                    Text("Usa ⋯ en una foto para ponerla de portada o eliminarla.", fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
            }
        }
        if (!s.photoBusy) s.photoError?.let { ErrorText(it) }
    }
}

@Composable
private fun PhotoTile(t: Tile, isCover: Boolean, busy: Boolean, onCover: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(BuddyColor.Arena).testTag("photoTile")) {
        AsyncImage(t.url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (isCover) Text("PORTADA", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp, color = Color.White,
                          modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(CircleShape).background(BuddyColor.Verde900)
                              .padding(horizontal = 6.dp, vertical = 3.dp))
        Box(Modifier.align(Alignment.TopEnd).size(44.dp).clickable(enabled = !busy) { menu = true }
                .semantics { contentDescription = "Opciones de la foto"; role = Role.Button }, Alignment.Center) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)), Alignment.Center) {
                Icon(Icons.Filled.MoreHoriz, null, tint = BuddyColor.Verde900, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (!isCover) DropdownMenuItem(text = { Text("Poner de portada") },
                    leadingIcon = { Icon(Icons.Outlined.StarOutline, null) }, onClick = { menu = false; onCover() })
                DropdownMenuItem(text = { Text("Eliminar foto", color = BuddyColor.ErrorRed) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = BuddyColor.ErrorRed) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun AddTile(enabled: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxSize().dashed(12.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick)
               .semantics(mergeDescendants = true) { role = Role.Button }.testTag("addPhoto"),
           verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(20.dp))
        Text("Agregar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
    }
}

// ── Ubicación ───────────────────────────────────────────────────────────────

/** Ubicación: la tarjeta vacía o la lista. Agregar, abrir y editar abren sus pantallas encima (iOS 2 Dic 2026). */
@Composable
internal fun BusinessLocationsSection(
    farmId: String, businessName: String, s: BusinessHomeViewModel.State, vm: BusinessHomeViewModel,
    onClose: () -> Unit, @Suppress("UNUSED_PARAMETER") onOpenPlace: (ApiPlaceCard) -> Unit,
) {
    val route = PlaceNav.BusinessLocationRoute(farmId, businessName)
    // Las ciudades de las ubicaciones sin local, para su fila (iOS loadCities).
    val noPlaceIds = s.spots.filter { it.noPlace == true }.map { it.id }
    LaunchedEffect(noPlaceIds) { noPlaceIds.forEach(vm::loadCoverage) }
    // Sin ubicaciones: directo a «¿Dónde está tu negocio?». La tarjeta «Aún no estás en el
    // mapa» repetía las mismas opciones (iOS, Keyla 4 Dic 2026); sigue en LocationsContent.
    if (s.spots.isEmpty() && !s.profileLoading) {
        BusinessAddLocationScreen(route, onClose = onClose, vm = vm)
        return
    }
    // Tocar la fila o «Editar»: la ubicación con punto o «Sin local físico» (iOS locationEditor).
    val open: (FarmSpot) -> Unit = { sp ->
        PlaceNav.open(if (sp.noPlace == true) PlaceNav.Screen.BusinessNoPlace(route)
                      else PlaceNav.Screen.BusinessLocationMap(route.copy(spotId = sp.id)))
    }
    LocationsContent(businessName, s, onClose,
        onAdd = { PlaceNav.open(PlaceNav.Screen.BusinessAddLocation(route)) },
        onNoPlace = { PlaceNav.open(PlaceNav.Screen.BusinessNoPlace(route)) },
        onOpen = open, onSetMain = { vm.setMain(farmId, it.id) }, onRemove = { vm.removeLocation(farmId, it.id) })
}

@Composable
internal fun LocationsContent(
    businessName: String, s: BusinessHomeViewModel.State, onClose: () -> Unit, onAdd: () -> Unit,
    onOpen: (FarmSpot) -> Unit, onSetMain: (FarmSpot) -> Unit, onRemove: (FarmSpot) -> Unit,
    onNoPlace: () -> Unit = {},
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (s.spots.isEmpty() && s.profileLoading) {
        BusinessScreenFrame(businessName, BusinessSection.Ubicacion.title, "locationsLoading", onClose) {
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
        }
        return
    }
    if (s.spots.isEmpty()) {
        // «Aún no estás en el mapa» (iOS BusinessLocationEmptyScreen).
        Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("locationsEmpty")) {
            SpotsMap(emptyList(), Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo.copy(alpha = 0.55f)))
            MapHeader(businessName, "Ubicación", onClose, Modifier.padding(top = top))
            Column(Modifier.align(Alignment.Center).padding(horizontal = 20.dp).fillMaxWidth()
                       .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
                       .clip(RoundedCornerShape(24.dp)).background(Color.White).padding(22.dp),
                   horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(BuddyColor.Terracota600.copy(alpha = 0.14f)), Alignment.Center) {
                    LocationPin(height = 28.dp)
                }
                Text("Aún no estás en el mapa", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                     textAlign = TextAlign.Center)
                Text("Marca la entrada de tu negocio para que los viajeros te encuentren y sepan cómo llegar.", fontSize = 14.sp,
                     color = BuddyColor.InkMuted, textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(BuddyColor.Verde900).clickable(onClick = onAdd)
                        .semantics(mergeDescendants = true) { role = Role.Button }.testTag("addLocation"),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Agregar ubicación", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Box(Modifier.heightIn(min = 44.dp).clickable(onClick = onNoPlace).semantics(mergeDescendants = true) { role = Role.Button }
                        .padding(horizontal = 12.dp).testTag("emptyNoPlace"), Alignment.Center) {
                    Text("No tengo local físico", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                         textDecoration = TextDecoration.Underline)
                }
            }
        }
        return
    }
    // «Ubicaciones»: el mapa con todas y la lista encima (iOS locationsMapList).
    BoxWithConstraints(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("locationsList")) {
        val screenH = maxHeight
        SpotsMap(s.spots.filter { it.noPlace != true }, Modifier.fillMaxWidth().height(440.dp + top))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(360.dp + top))
            Column(Modifier.fillMaxWidth().heightIn(min = screenH - 360.dp - top)
                       .shadow(10.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), ambientColor = Color.Black.copy(alpha = 0.12f))
                       .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(BuddyColor.Lienzo)
                       .padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 40.dp + bottom),
                   verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 5.dp).clip(CircleShape).background(BuddyColor.Border))
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                    Text("Tus ubicaciones", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                         modifier = Modifier.weight(1f).semantics { heading() })
                    Text("Cada una aparece en el mapa", fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
                s.spots.forEachIndexed { i, sp -> LocationRow(sp, isMain = i == 0, s, onOpen, onSetMain, onRemove) }
                Row(Modifier.fillMaxWidth().height(46.dp).dashed(23.dp, dash = 5f).clip(CircleShape).clickable(onClick = onAdd)
                        .semantics(mergeDescendants = true) { role = Role.Button }.testTag("addLocation"),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Agregar otra ubicación", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                }
            }
        }
        MapHeader(businessName, "Ubicaciones", onClose, Modifier.padding(top = top))
    }
}

@Composable
private fun LocationRow(sp: FarmSpot, isMain: Boolean, s: BusinessHomeViewModel.State, onOpen: (FarmSpot) -> Unit,
                        onSetMain: (FarmSpot) -> Unit, onRemove: (FarmSpot) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("¿Quitar esta ubicación?") }, text = { Text("También se borra su horario y deja de verse en Inicio.") },
        confirmButton = { TextButton(onClick = { confirm = false; onRemove(sp) }) { Text("Quitar", color = BuddyColor.ErrorRed) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } })
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).clickable { onOpen(sp) }
            .padding(12.dp).testTag("locationRow"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(BuddyColor.Arena), Alignment.Center) {
            val cover = s.covers[sp.id]
            if (cover != null) AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Outlined.Storefront, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(sp.name, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, maxLines = 1,
                     overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (isMain) Text("PRINCIPAL", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                                 modifier = Modifier.clip(CircleShape).background(BuddyColor.PaleSage).padding(horizontal = 8.dp, vertical = 4.dp))
            }
            Text(if (sp.noPlace == true) LocationPickerLogic.noPlaceSubtitle(s.coverage[sp.id]) else s.cities[sp.id] ?: "Punto en el mapa", fontSize = 12.sp,
                 color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Sin horario no se muestra nada (iOS, 4 Dic 2026).
            s.hours[sp.id]?.let { h ->
                Text(HoursSummary.text(h), fontSize = 12.sp, color = BuddyColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.size(44.dp).clickable { menu = true }.semantics { contentDescription = "Opciones de ${sp.name}"; role = Role.Button },
            Alignment.Center) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(BuddyColor.Lienzo), Alignment.Center) {
                Icon(Icons.Filled.MoreHoriz, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Editar") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                 onClick = { menu = false; onOpen(sp) })
                if (!isMain) DropdownMenuItem(text = { Text("Hacer principal") }, leadingIcon = { Icon(Icons.Outlined.StarOutline, null) },
                                              onClick = { menu = false; onSetMain(sp) })
                DropdownMenuItem(text = { Text("Quitar ubicación", color = BuddyColor.ErrorRed) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = BuddyColor.ErrorRed) }, onClick = { menu = false; confirm = true })
            }
        }
    }
}

/** El encabezado en tarjeta blanca sobre el mapa (iOS BusinessMapHeader). */
@Composable
internal fun MapHeader(businessName: String, title: String, onClose: () -> Unit, modifier: Modifier) {
    Row(modifier.padding(horizontal = 16.dp).padding(top = 8.dp).fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
            .clip(RoundedCornerShape(20.dp)).background(Color.White).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircleBackButton(onClick = onClose, label = "Volver")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (businessName.isNotBlank()) Eyebrow(businessName)
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, color = BuddyColor.Verde900,
                 modifier = Modifier.semantics { heading() })
        }
    }
}

/** Mapa quieto con un pin con nombre por ubicación; sin ubicaciones, Villa Rica. Las de arriba quedan visibles. */
@Composable
internal fun SpotsMap(spots: List<FarmSpot>, modifier: Modifier, zoom: Double = 15.0) {
    val mapRef = remember { mutableStateOf<MapView?>(null) }
    DisposableEffect(Unit) { onDispose { mapRef.value?.onDetach() } }
    val key = spots.joinToString { "${it.id}:${it.lat}:${it.lng}" }
    AndroidView(
        modifier = modifier.clipToBounds().background(BuddyColor.Arena).clearAndSetSemantics { },
        factory = { ctx ->
            Configuration.getInstance().userAgentValue = ctx.packageName
            object : MapView(ctx) {
                override fun dispatchTouchEvent(event: android.view.MotionEvent?): Boolean = false
            }.apply {
                setTileSource(TileSourceFactory.MAPNIK)
                usarTonosBuddy()
                setMultiTouchControls(false)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(zoom)
                controller.setCenter(GeoPoint(VillaRicaLat, VillaRicaLng))
                mapRef.value = this
            }
        },
        update = { map ->
            if (map.tag == key) return@AndroidView
            map.tag = key
            map.overlays.removeAll { it is Marker }
            spots.forEach { sp ->
                map.overlays.add(Marker(map).apply {
                    position = GeoPoint(sp.lat, sp.lng)
                    icon = pinDeLugar(map.context, sp.name, seleccionado = false, conNombre = true)
                    setAnchor(Marker.ANCHOR_CENTER, anclaVerticalDelPin(map.context, false, conNombre = true))
                    infoWindow = null
                })
            }
            if (spots.size == 1) { map.controller.setZoom(16.0); map.controller.setCenter(GeoPoint(spots[0].lat - 0.0012, spots[0].lng)) }
            else if (spots.size > 1) {
                val n = spots.maxOf { it.lat }; val sLat = spots.minOf { it.lat }
                val e = spots.maxOf { it.lng }; val w = spots.minOf { it.lng }
                // Los pines quedan entre el encabezado (arriba) y la lista (abajo), que tapan el mapa.
                val r = maxOf(n - sLat, 0.002)
                val padLng = maxOf((e - w) * 0.2, 0.001)
                // El pin y su nombre suben ~70 dp sobre su punto: arriba hace falta más margen que abajo.
                val box = BoundingBox(n + r * 1.2, e + padLng, sLat - r * 0.5, w - padLng)
                map.addOnFirstLayoutListener { _, _, _, _, _ -> map.zoomToBoundingBox(box, false) }
                if (map.width > 0) map.zoomToBoundingBox(box, false)
            }
            map.invalidate()
        },
    )
}

