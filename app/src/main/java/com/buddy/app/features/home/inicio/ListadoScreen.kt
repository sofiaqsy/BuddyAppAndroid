package com.buddy.app.features.home.inicio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.BuddyFilterChip
import com.buddy.app.core.designsystem.components.CategoryTag
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.DistanceTag
import com.buddy.app.features.trips.map.anclaVerticalDelPin
import com.buddy.app.features.trips.map.pinDeLugar
import com.buddy.app.features.trips.map.usarTonosBuddy
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

/**
 * Listado con filtros (iOS ListadoView, Keyla 1 Dic 2026): una sola pantalla para todo lo
 * que lista lugares («Ver todos», los accesos por categoría de Inicio y las categorías de
 * Buscar). Chips por categoría, Lista o Mapa.
 */
@Composable
fun ListadoScreen(
    route: InicioNav.ListadoRoute,
    onClose: () -> Unit,
    onOpenPlace: (ApiPlaceCard) -> Unit,
    onOpenSearch: () -> Unit,
) {
    var filter by rememberSaveable(route) { mutableStateOf(route.category) }
    var showsMap by rememberSaveable { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val categories = remember(route) { ListadoLogic.categories(route.places, route.category) }
    val shown = remember(route, filter) { ListadoLogic.shown(route.places, filter) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(Modifier.fillMaxSize().background(BuddyColor.Hueso).padding(top = top).testTag("listadoScreen")) {
        // Encabezado: volver, antetítulo, título que sigue al filtro y la lupa.
        Column(Modifier.padding(start = HomeEdge - 6.dp, end = HomeEdge - 6.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircleBackButton(onClose, label = "Volver")
                Column(Modifier.weight(1f)) {
                    Text(route.eyebrow.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp,
                         color = BuddyColor.Terracota600)
                    Text(ListadoLogic.title(route, filter), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                         maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                }
                SearchCircle(onOpenSearch)
            }
            route.subtitle?.let { Text(it, fontSize = 14.sp, color = BuddyColor.InkMuted, modifier = Modifier.padding(start = 6.dp)) }
        }
        LazyRow(Modifier.padding(top = 14.dp), contentPadding = PaddingValues(horizontal = HomeEdge),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "todos") { BuddyFilterChip("Todos", filter == null, { filter = null; selectedId = null }) }
            items(categories, key = { it }) { c ->
                BuddyFilterChip(c, filter == c, { filter = if (filter == c) null else c; selectedId = null }, category = c)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = HomeEdge, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(ListadoLogic.countLabel(shown.size), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                 modifier = Modifier.weight(1f))
            Row(Modifier.background(Color.White, CircleShape).padding(4.dp)) {
                ToggleButton("Lista", Icons.AutoMirrored.Filled.List, !showsMap) { showsMap = false }
                ToggleButton("Mapa", Icons.Outlined.Map, showsMap) { showsMap = true }
            }
        }
        if (showsMap) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))) {
                ListadoMap(shown, selectedId, onTapPin = { id -> selectedId = if (selectedId == id) null else id },
                           onTapEmpty = { selectedId = null })
                SelectedPlace(shown.firstOrNull { it.id == selectedId }, Modifier.align(Alignment.BottomCenter)
                    .padding(start = HomeEdge, end = HomeEdge, bottom = HomeEdge + bottom), onOpenPlace)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().testTag("listadoList"),
                       contentPadding = PaddingValues(start = HomeEdge, end = HomeEdge, top = 4.dp, bottom = 40.dp + bottom),
                       verticalArrangement = Arrangement.spacedBy(22.dp)) {
                items(shown, key = { it.id }) { card ->
                    Box(Modifier.pressable { onOpenPlace(card) }) { ListadoCard(card) }
                }
            }
        }
    }
}

/** La fila del pin elegido, abajo del mapa; se queda la última mientras se va. */
@Composable
internal fun SelectedPlace(card: ApiPlaceCard?, modifier: Modifier, onOpen: (ApiPlaceCard) -> Unit) {
    val last = remember { mutableStateOf(card) }
    if (card != null) last.value = card
    AnimatedVisibility(card != null, modifier, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        last.value?.let { c -> BusinessRow(c, Modifier.pressable { onOpen(c) }, background = Color.White) }
    }
}

@Composable
private fun ToggleButton(title: String, icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    val c = if (on) Color.White else BuddyColor.Verde900
    Row(Modifier.height(36.dp).clip(CircleShape).background(if (on) BuddyColor.Verde900 else Color.Transparent)
            .clickable(onClick = onClick).semantics { role = Role.Button; selected = on }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = c, modifier = Modifier.size(16.dp))
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c, maxLines = 1)
    }
}

/** Tarjeta del listado: foto ancha con la distancia (o «A domicilio»), nombre y categoría. */
@Composable
internal fun ListadoCard(card: ApiPlaceCard) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("listadoCard"),
           verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(22.dp)).background(BuddyColor.Arena)) {
            AsyncImage(card.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (card.delivers == true) DeliveryBadge(Modifier.padding(12.dp))
            else plainDistance(card)?.let { DistanceTag(it, Modifier.padding(12.dp)) }
        }
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(card.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1,
                 overflow = TextOverflow.Ellipsis)
            card.category?.takeIf { it.isNotEmpty() }?.let { CategoryTag(it) }
        }
    }
}

/** Mapa del listado: los mismos pines del mapa del destino; tocar uno muestra su fila abajo. */
@Composable
internal fun ListadoMap(places: List<ApiPlaceCard>, selectedId: String?, onTapPin: (String) -> Unit, onTapEmpty: () -> Unit) {
    val withCoords = remember(places) { places.filter { it.lat != null && it.lng != null } }
    val mapRef = remember { mutableStateOf<MapView?>(null) }
    // El encuadre se hace una vez por lista (al filtrar), no al elegir un pin.
    val framedFor = remember { mutableStateOf<List<String>?>(null) }
    DisposableEffect(Unit) { onDispose { mapRef.value?.onDetach() } }
    AndroidView(
        modifier = Modifier.fillMaxSize().background(BuddyColor.Arena).testTag("listadoMap"),
        factory = { ctx ->
            Configuration.getInstance().userAgentValue = ctx.packageName
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                usarTonosBuddy()
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(14.0)
                controller.setCenter(GeoPoint(InicioRowsLogic.VILLA_RICA_LAT, InicioRowsLogic.VILLA_RICA_LNG))
                mapRef.value = this
            }
        },
        update = { map ->
            map.overlays.removeAll { it is Marker || it is MapEventsOverlay }
            map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean { onTapEmpty(); return true }
                override fun longPressHelper(p: GeoPoint?) = false
            }))
            // El elegido al final: osmdroid pinta en orden y el más grande no puede quedar debajo.
            withCoords.sortedBy { it.id == selectedId }.forEach { card ->
                val on = card.id == selectedId
                map.overlays.add(Marker(map).apply {
                    position = GeoPoint(card.lat!!, card.lng!!)
                    title = card.name
                    icon = pinDeLugar(map.context, card.name, on, categoria = card.category)
                    setAnchor(Marker.ANCHOR_CENTER, anclaVerticalDelPin(map.context, on))
                    infoWindow = null
                    setOnMarkerClickListener { _, _ -> onTapPin(card.id); true }
                })
            }
            val ids = withCoords.map { it.id }
            if (framedFor.value != ids && withCoords.isNotEmpty()) {
                framedFor.value = ids
                map.post {
                    if (withCoords.size == 1) {
                        map.controller.setZoom(16.0)
                        map.controller.setCenter(GeoPoint(withCoords[0].lat!!, withCoords[0].lng!!))
                    } else {
                        val box = BoundingBox.fromGeoPointsSafe(withCoords.map { GeoPoint(it.lat!!, it.lng!!) })
                        map.zoomToBoundingBox(box.increaseByScale(1.3f), false, 80)
                    }
                }
            }
            map.invalidate()
        },
    )
}

/**
 * El mapa del listado con UN lugar ya elegido: su pin con nombre y su tarjeta abajo (iOS
 * PlaceFocusMapScreen, Keyla 3 Dic 2026). Lo abre el mapa pequeño de «Cómo llegar» en la
 * ficha; volver o tocar la tarjeta regresan a la ficha.
 */
@Composable
fun PlaceFocusMapScreen(card: ApiPlaceCard, onClose: () -> Unit) {
    var selectedId by remember(card.id) { mutableStateOf<String?>(card.id) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val places = remember(card) { listOf(card) }
    Box(Modifier.fillMaxSize().testTag("placeFocusMap")) {
        ListadoMap(places, selectedId, onTapPin = { id -> selectedId = if (selectedId == id) null else id },
                   onTapEmpty = { selectedId = null })
        CircleBackButton(onClose, label = "Volver", modifier = Modifier.padding(start = HomeEdge - 4.dp, top = top + 8.dp))
        SelectedPlace(places.firstOrNull { it.id == selectedId },
                      Modifier.align(Alignment.BottomCenter).padding(start = HomeEdge, end = HomeEdge, bottom = HomeEdge + bottom),
                      onOpen = { onClose() })
    }
}
