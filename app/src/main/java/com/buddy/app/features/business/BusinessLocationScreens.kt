package com.buddy.app.features.business

import android.Manifest
import android.content.Context
import android.location.Geocoder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Festival
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.LocationPin
import com.buddy.app.core.location.UserLocation
import com.buddy.app.features.home.data.ApiNearbySpot
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.trips.map.ElegirLugarEnMapa
import com.buddy.app.features.trips.map.anclaVerticalDelPin
import com.buddy.app.features.trips.map.pinDeLugar
import com.buddy.app.features.trips.map.usarTonosBuddy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.util.Locale
import kotlin.coroutines.resume
import com.buddy.app.features.business.LocationPickerLogic as LP

// Mi negocio → Ubicación, lo que faltaba del paso 16 (iOS 2 Dic 2026): la ubicación con punto
// («Mover el punto», «Editar referencia»), «Sin local físico» y «Agregar ubicación» en 2 pasos.

private val Naranja = Color(0xFFE8894E)
private val VerdeListo = Color(0xFF2F7A4F)

// ── Ubicación con punto (iOS BusinessLocationMapScreen) ─────────────────────

@Composable
fun BusinessLocationMapScreen(route: PlaceNav.BusinessLocationRoute, onClose: () -> Unit,
                              vm: BusinessHomeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsState()
    val ctx = LocalContext.current
    val sp = s.spots.firstOrNull { it.id == route.spotId }
    LaunchedEffect(route.spotId) { vm.loadPlaceInfo(route.spotId) }
    val lat = sp?.lat ?: LP.VillaRicaLat
    val lng = sp?.lng ?: LP.VillaRicaLng
    var address by remember(lat, lng) { mutableStateOf<String?>(null) }
    LaunchedEffect(lat, lng) { address = streetLine(ctx, lat, lng, withLocality = false) }
    var moving by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val name = sp?.name ?: route.businessName
    fun save(newLat: Double?, newLng: Double?, reference: String?, after: (Boolean) -> Unit = {}) {
        if (reference != null) LP.referenceError(reference)?.let { error = it; return }
        saving = true; error = null
        vm.savePlace(route.farmId, route.spotId, newLat, newLng, reference?.trim()) { ok ->
            saving = false
            if (!ok) error = LP.PlaceSaveFailed
            after(ok)
        }
    }
    if (moving) {
        BackHandler { moving = false }
        ElegirLugarEnMapa(
            initialLat = lat, initialLng = lng, categories = emptyList(), isSubmitting = saving, errorMessage = error,
            onBack = { moving = false },
            // iOS no hace nada al tocar un lugar de Buddy aquí; en Android «Guardar aquí» pone el punto en ese lugar.
            onPickSpot = { spot ->
                val a = spot.lat; val b = spot.lng
                if (a != null && b != null) save(a, b, null) { ok -> if (ok) moving = false }
            },
            onProposeAt = { _, _, a, b -> save(a, b, null) { ok -> if (ok) moving = false } },
            title = "Mover el punto", fixedName = name, proposeTitle = "Guardar aquí", pickTitle = "Guardar aquí",
            newEyebrow = "MOVER EL PUNTO",
        )
        return
    }
    LocationMapContent(
        businessName = route.businessName, title = LP.mapTitle(s.spots.size, sp?.name), name = name, lat = lat, lng = lng,
        address = address, reference = s.references[route.spotId], error = error, saving = saving, onClose = onClose,
        onMove = { error = null; moving = true }, onSaveReference = { save(null, null, it) },
        // Ubicación → Cómo llegar (iOS 5f2a600): para cualquier negocio con un lugar.
        onHowToGet = if (sp != null && route.spotId.isNotEmpty()) ({
            PlaceNav.open(PlaceNav.Screen.BusinessHowToGet(PlaceNav.HowToGetRoute(route.farmId, route.spotId, name, sp.lat, sp.lng)))
        }) else null,
    )
}

/** La pantalla sin ViewModel: el mapa con el punto y la tarjeta de abajo. */
@Composable
internal fun LocationMapContent(
    businessName: String, title: String, name: String, lat: Double, lng: Double, address: String?, reference: String?,
    error: String?, saving: Boolean, onClose: () -> Unit, onMove: () -> Unit, onSaveReference: (String) -> Unit,
    showMap: Boolean = true,
    onHowToGet: (() -> Unit)? = null,
) {
    var editingRef by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (editingRef) AlertDialog(
        onDismissRequest = { editingRef = false },
        title = { Text("Referencia") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Ayuda a los viajeros a encontrar la entrada. Máximo 140 letras.", fontSize = 14.sp, color = BuddyColor.InkMuted)
                CapsuleField(draft, { draft = it }, "Ej. Frente a la plaza, puerta verde", tag = "referenceField")
            }
        },
        confirmButton = { TextButton(onClick = { editingRef = false; onSaveReference(draft) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = { editingRef = false }) { Text("Cancelar") } },
        modifier = Modifier.testTag("referenceDialog"),
    )
    Box(Modifier.fillMaxSize().background(BuddyColor.Arena).testTag("locationMap")) {
        if (showMap) PointMap(lat, lng, name, Modifier.fillMaxSize())
        MapHeader(businessName, title, onClose, Modifier.padding(top = top))
        Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp).padding(bottom = 12.dp + bottom).fillMaxWidth()
                   .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
                   .clip(RoundedCornerShape(24.dp)).background(Color.White).padding(18.dp),
               verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(address ?: "Tu punto en el mapa", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                    Text("Villa Rica, Oxapampa, Pasco", fontSize = 13.sp, color = BuddyColor.InkMuted)
                }
                Spacer(Modifier.width(8.dp))
                Text("En el mapa", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                     modifier = Modifier.clip(CircleShape).background(BuddyColor.PaleSage).padding(horizontal = 10.dp, vertical = 5.dp))
            }
            if (!reference.isNullOrBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("locationReference")) {
                Icon(Icons.Filled.TurnRight, null, tint = BuddyColor.Terracota600, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                Text(reference, fontSize = 14.sp, color = BuddyColor.Ink)
            }
            if (error != null) Text(error, fontSize = 13.sp, color = BuddyColor.ErrorRed)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Mover el punto", filled = true, enabled = true, height = 48, modifier = Modifier.weight(1f).testTag("moveButton"),
                           onClick = onMove)
                PillButton(if (saving) "Guardando…" else "Editar referencia", filled = false, enabled = !saving, height = 48,
                           modifier = Modifier.weight(1f).testTag("editReference")) { draft = reference.orEmpty(); editingRef = true }
            }
            onHowToGet?.let { HowToGetLinkRow("Opcional · paso a paso desde un punto conocido", "locationHowToGet", it) }
        }
    }
}

/** Mapa que se puede mover, con el punto del negocio y su nombre (iOS BuddyDropPin «storefront»). */
@Composable
private fun PointMap(lat: Double, lng: Double, name: String, modifier: Modifier) {
    val mapRef = remember { mutableStateOf<MapView?>(null) }
    DisposableEffect(Unit) { onDispose { mapRef.value?.onDetach() } }
    AndroidView(
        modifier = modifier.clipToBounds().background(BuddyColor.Arena).clearAndSetSemantics { },
        factory = { ctx ->
            Configuration.getInstance().userAgentValue = ctx.packageName
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                usarTonosBuddy()
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(17.5)
                mapRef.value = this
            }
        },
        update = { map ->
            val key = "$lat,$lng,$name"
            if (map.tag == key) return@AndroidView
            map.tag = key
            map.overlays.removeAll { it is Marker }
            map.overlays.add(Marker(map).apply {
                position = GeoPoint(lat, lng)
                icon = pinDeLugar(map.context, name, seleccionado = true, conNombre = true, iconoSinCategoria = Icons.Outlined.Storefront)
                setAnchor(Marker.ANCHOR_CENTER, anclaVerticalDelPin(map.context, true, conNombre = true))
                infoWindow = null
            })
            // El punto queda un poco arriba del centro: la tarjeta de abajo tapa parte del mapa.
            map.controller.setCenter(GeoPoint(lat - 0.0005, lng))
            map.invalidate()
        },
    )
}

// ── Sin local físico (iOS BusinessNoPlaceScreen) ────────────────────────────

@Composable
fun BusinessNoPlaceScreen(route: PlaceNav.BusinessLocationRoute, onClose: () -> Unit,
                          vm: BusinessHomeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsState()
    val existing = s.spots.firstOrNull { it.noPlace == true }
    LaunchedEffect(existing?.id) { existing?.id?.let { vm.loadPlaceInfo(it); vm.loadCoverage(it) } }
    val stored = existing?.let { s.reachModes[it.id] }
    var modes by rememberSaveable { mutableStateOf(LP.initialModes(stored).toList()) }
    var saved by remember { mutableStateOf(existing?.let { stored.orEmpty().toSet() }) }
    // Lo del servidor gana a lo del teléfono, salvo que el dueño ya haya cambiado algo (iOS loadModes).
    LaunchedEffect(stored) {
        val server = stored?.takeIf { it.isNotEmpty() }?.toSet() ?: return@LaunchedEffect
        if (modes.toSet() == saved || saved == null) modes = server.sorted()
        saved = server
    }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val cities = existing?.let { s.coverage[it.id] }.orEmpty().mapNotNull { it.name }
    NoPlaceContent(
        businessName = route.businessName, citiesText = LP.citiesText(cities), modes = modes.toSet(),
        changed = LP.noPlaceChanged(existing != null, modes.toSet(), saved), saving = saving, error = error,
        onToggle = { id -> modes = if (id in modes) modes - id else modes + id },
        onHasPlace = {
            // «Ya tengo un local»: esta pantalla se cierra y se abre «Agregar ubicación» (iOS onHasPlace).
            onClose()
            PlaceNav.open(PlaceNav.Screen.BusinessAddLocation(PlaceNav.BusinessLocationRoute(route.farmId, route.businessName)))
        },
        onSave = {
            saving = true; error = null
            val sorted = modes.sorted()
            val done: (Boolean) -> Unit = { ok ->
                saving = false
                if (ok) { saved = sorted.toSet(); onClose() } else error = LP.NoPlaceSaveFailed
            }
            if (existing != null) vm.savePlace(route.farmId, existing.id, reachModes = sorted, done = done)
            else vm.createNoPlaceInVillaRica(route.farmId, route.businessName, sorted, done)
        },
        onClose = onClose,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NoPlaceContent(
    businessName: String, citiesText: String, modes: Set<String>, changed: Boolean, saving: Boolean, error: String?,
    onToggle: (String) -> Unit, onHasPlace: () -> Unit, onSave: () -> Unit, onClose: () -> Unit, showMap: Boolean = true,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize().background(BuddyColor.Arena).testTag("noPlaceScreen")) {
        val h = maxHeight
        if (showMap) SpotsMap(emptyList(), Modifier.fillMaxSize(), zoom = 14.5)
        Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo.copy(alpha = 0.35f)))
        // El área donde atiende: un círculo punteado con «Atiendes en …» (iOS, 280 al 36 % del alto).
        Box(Modifier.fillMaxWidth().offset(y = h * 0.36f - 140.dp).height(280.dp).clearAndSetSemantics { }, Alignment.Center) {
            Canvas(Modifier.size(280.dp)) {
                drawCircle(BuddyColor.Terracota600.copy(alpha = 0.12f))
                drawCircle(BuddyColor.Terracota600, radius = size.minDimension / 2 - 1.dp.toPx(),
                           style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))))
            }
            Text("Atiendes en $citiesText", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, maxLines = 1,
                 overflow = TextOverflow.Ellipsis,
                 modifier = Modifier.padding(horizontal = 24.dp)
                     .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.15f), spotColor = Color.Black.copy(alpha = 0.15f))
                     .clip(CircleShape).background(Color.White).height(30.dp).padding(horizontal = 12.dp).padding(top = 6.dp))
        }
        MapHeader(businessName, "Ubicación", onClose, Modifier.padding(top = top))
        Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = 16.dp + bottom).fillMaxWidth()
                   .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                   .clip(RoundedCornerShape(24.dp)).background(Color.White).padding(18.dp),
               verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Sin local físico", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                         modifier = Modifier.semantics { heading() })
                    Text("Apareces en listas y búsquedas de $citiesText, no como un punto en el mapa.", fontSize = 13.sp,
                         color = BuddyColor.InkMuted)
                }
                Box(Modifier.height(26.dp).clip(CircleShape).background(BuddyColor.Terracota600.copy(alpha = 0.14f)).padding(horizontal = 9.dp),
                    Alignment.Center) {
                    Text("Solo listas", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Terracota600)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("¿Cómo te encuentran los viajeros?", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("reachModes")) {
                    LP.reachModes.forEach { m -> ReachChip(m, on = m.id in modes) { onToggle(m.id) } }
                }
            }
            if (error != null) Text(error, fontSize = 13.sp, color = BuddyColor.ErrorRed)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Ya tengo un local", filled = false, enabled = true, height = 44, fontSize = 14,
                           modifier = Modifier.weight(1f).testTag("hasPlace"), onClick = onHasPlace)
                PillButton(if (saving) "Guardando…" else "Guardar", filled = true, enabled = changed && !saving, height = 44, fontSize = 14,
                           modifier = Modifier.weight(1f).testTag("noPlaceSave"), onClick = onSave)
            }
        }
    }
}

@Composable
private fun ReachChip(m: LP.ReachMode, on: Boolean, onClick: () -> Unit) {
    val icon: ImageVector = when (m.id) {
        "delivery" -> Icons.Outlined.LocalShipping
        "ferias" -> Icons.Outlined.Festival
        else -> Icons.Outlined.Home
    }
    Row(Modifier.height(36.dp).clip(CircleShape).background(if (on) BuddyColor.Verde900 else Color.White)
            .border(1.dp, if (on) Color.Transparent else BuddyColor.Border, CircleShape)
            .clickable(onClick = onClick).semantics(mergeDescendants = true) { role = Role.Checkbox; selected = on }
            .padding(horizontal = 13.dp).testTag("reach_${m.id}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = if (on) Color.White else BuddyColor.Verde900, modifier = Modifier.size(15.dp))
        Text(m.label, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
             color = if (on) Color.White else BuddyColor.Verde900, maxLines = 1)
    }
}

/** Botón en píldora: verde lleno o con borde verde de 1.5 (iOS, alto 44-52). Apagado: sin acción. */
@Composable
private fun PillButton(text: String, filled: Boolean, enabled: Boolean, height: Int, modifier: Modifier = Modifier,
                       fontSize: Int = 15, onClick: () -> Unit) {
    val base = modifier.height(height.dp).clip(CircleShape)
    val styled = if (filled) base.background(if (enabled) BuddyColor.Verde900 else BuddyColor.Verde900.copy(alpha = 0.35f))
                 else base.border(1.5.dp, BuddyColor.Verde900, CircleShape)
    Box((if (enabled) styled.clickable(onClick = onClick) else styled).semantics(mergeDescendants = true) { role = Role.Button }
            .padding(horizontal = 10.dp), Alignment.Center) {
        Text(text, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, color = if (filled) Color.White else BuddyColor.Verde900,
             maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ── Agregar ubicación en 2 pasos (iOS BusinessLocationPicker, modo Mi negocio) ─────

@Composable
fun BusinessAddLocationScreen(route: PlaceNav.BusinessLocationRoute, onClose: () -> Unit,
                              vm: BusinessHomeViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    AddLocationFlow(
        businessName = route.businessName,
        currentLocation = { if (vm.hasLocationPermission()) vm.currentLocation() else null },
        businessesNear = vm::businessesNear,
        resolveCity = vm::resolveCity,
        searchCities = vm::searchCities,
        streetAt = { lat, lng -> streetLine(ctx, lat, lng, withLocality = true) },
        onSavePlace = { p, done ->
            vm.claimLocation(route.farmId, p.spotId, p.name, p.lat, p.lng) { err -> done(err); if (err == null) onClose() }
        },
        onSaveNoPlace = { cities, done ->
            vm.createNoPlace(route.farmId, route.businessName, cities.map { it.id }, null) { ok ->
                done(if (ok) null else LP.NoPlaceFailed); if (ok) onClose()
            }
        },
        onClose = onClose,
    )
}

internal enum class AddStep { Where, Map, ConfirmNew, Confirm }

/**
 * Paso 1 «¿Dónde está X?», el mapa, «¿Tu negocio ya está en Buddy?» y paso 2 «Confirma tu ubicación».
 * Sin ViewModel: lo de la red llega en funciones, para probar la pantalla sin tocar datos reales.
 * [onSavePlace] / [onSaveNoPlace] devuelven el aviso de error, o null si quedó guardada.
 */
@Composable
internal fun AddLocationFlow(
    businessName: String,
    currentLocation: suspend () -> UserLocation?,
    businessesNear: suspend (Double, Double) -> List<ApiNearbySpot>,
    resolveCity: suspend (Double, Double) -> CoverageDestination?,
    searchCities: suspend (String) -> List<CoverageDestination>,
    streetAt: suspend (Double, Double) -> String?,
    onSavePlace: (LP.Pick.Place, (String?) -> Unit) -> Unit,
    onSaveNoPlace: (List<CoverageDestination>, (String?) -> Unit) -> Unit,
    onClose: () -> Unit,
    initialStep: AddStep = AddStep.Where,
    showMap: Boolean = true,
    /** El paso «Buscar en el mapa» (nombre, lat, lng al confirmar). Null = ElegirLugarEnMapa; las
     *  pruebas ponen uno simple porque el mapa real necesita Hilt. */
    mapPicker: (@Composable (onPropose: (String, Double, Double) -> Unit, onBack: () -> Unit) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf(initialStep) }
    var pick by remember { mutableStateOf<LP.Pick?>(null) }
    var pendingNew by remember { mutableStateOf<LP.Pick.Place?>(null) }
    var closeToNew by remember { mutableStateOf<List<ApiNearbySpot>>(emptyList()) }
    var address by remember { mutableStateOf<String?>(null) }
    var here by remember { mutableStateOf<UserLocation?>(null) }
    var hereAddress by remember { mutableStateOf<String?>(null) }
    var cities by remember { mutableStateOf<List<CoverageDestination>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    // El aviso de un paso no pasa al siguiente (iOS).
    fun go(to: AddStep) { error = null; step = to }
    fun back() = when (step) {
        AddStep.Where -> onClose()
        AddStep.Map, AddStep.Confirm -> go(AddStep.Where)
        AddStep.ConfirmNew -> go(AddStep.Map)
    }
    BackHandler(enabled = step != AddStep.Where) { back() }
    LaunchedEffect(Unit) {
        here = currentLocation()
        here?.let { hereAddress = streetAt(it.lat, it.lng) }
    }
    // Elegir solo guarda la elección; «Guardar ubicación» la confirma (iOS add en coverFirst).
    fun choose(p: LP.Pick.Place) {
        pick = p.copy(name = p.name.trim()); address = null
        if (p.spotId == null) scope.launch { address = streetAt(p.lat, p.lng) }
        go(AddStep.Confirm)
    }
    fun checkBeforeNew(name: String, lat: Double, lng: Double) {
        if (checking) return
        checking = true
        scope.launch {
            val close = businessesNear(lat, lng)
            checking = false
            if (close.isEmpty()) choose(LP.Pick.Place(name, lat, lng, null))
            else { pendingNew = LP.Pick.Place(name, lat, lng, null); closeToNew = close; go(AddStep.ConfirmNew) }
        }
    }
    fun prefillCity() {
        if (cities.isNotEmpty()) return
        scope.launch {
            val c = here ?: currentLocation() ?: return@launch
            val r = resolveCity(c.lat, c.lng) ?: return@launch
            if (cities.isEmpty()) cities = listOf(r)
        }
    }
    var askedPermission by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) scope.launch {
            here = currentLocation()
            here?.let { hereAddress = streetAt(it.lat, it.lng) }
        }
    }
    fun useCurrentLocation() {
        val c = here
        if (c == null) {
            error = LP.NoLocation
            if (!askedPermission) {
                askedPermission = true
                permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            return
        }
        if (businessName.isBlank()) { go(AddStep.Map); return }
        checkBeforeNew(businessName, c.lat, c.lng)
    }
    when (step) {
        AddStep.Map -> if (mapPicker != null) mapPicker({ n, a, b -> checkBeforeNew(n.ifBlank { businessName }, a, b) }, { back() })
        else ElegirLugarEnMapa(
            initialLat = here?.lat ?: LP.VillaRicaLat, initialLng = here?.lng ?: LP.VillaRicaLng,
            categories = emptyList(), isSubmitting = checking, errorMessage = error,
            onBack = { back() },
            onPickSpot = { sp -> val a = sp.lat; val b = sp.lng; if (a != null && b != null) choose(LP.Pick.Place(sp.name, a, b, sp.id)) },
            onProposeAt = { nombre, _, a, b -> checkBeforeNew(nombre.ifBlank { businessName }, a, b) },
            title = "Agregar ubicación", fixedName = businessName, proposeTitle = "Confirmar este punto", pickTitle = "Es mi negocio",
            newEyebrow = "",
        )
        else -> Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag("addLocationFlow")) {
            PickerBar(onBack = { back() })
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                       .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 40.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())) {
                when (step) {
                    AddStep.Where -> WhereStep(businessName, hereAddress, error, busy = checking,
                        onHere = { useCurrentLocation() },
                        onMap = { go(AddStep.Map) },
                        onNoPlace = { pick = LP.Pick.NoPlace; prefillCity(); go(AddStep.Confirm) })
                    AddStep.ConfirmNew -> ConfirmNewStep(closeToNew, pendingNew,
                        onMine = { sp -> val a = sp.lat; val b = sp.lng; if (a != null && b != null) choose(LP.Pick.Place(sp.name, a, b, sp.id)) },
                        onOther = { p -> choose(p) })
                    else -> ConfirmStep(businessName, pick, LP.pickLabel(pick, address), cities, error, saving,
                        searchCities = searchCities,
                        onCities = { cities = it },
                        onChange = { go(AddStep.Where) },
                        onSave = {
                            val p = pick ?: return@ConfirmStep
                            saving = true; error = null
                            val done: (String?) -> Unit = { err -> saving = false; error = err }
                            if (p is LP.Pick.Place) onSavePlace(p, done) else onSaveNoPlace(cities, done)
                        })
                }
            }
        }
    }
}

/** La barra de «Agregar ubicación»: solo el botón redondo sobre el Lienzo, sin barra blanca
 *  ni título (iOS, Keyla 4 Dic 2026: «parece otra ventana encima»). */
@Composable
private fun PickerBar(onBack: () -> Unit) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth().background(BuddyColor.Lienzo).padding(top = top).padding(horizontal = 20.dp, vertical = 6.dp)) {
        CircleBackButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart), label = "Volver")
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "Paso $current de $total" },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        (1..total).forEach { i ->
            Box(Modifier.size(28.dp, 6.dp).clip(CircleShape).background(if (i <= current) BuddyColor.Verde900 else Color(0xFFD8D6CD)))
        }
    }
}

@Composable
private fun StepTitle(eyebrow: String, title: String, subtitle: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(eyebrow, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600)
        Text(title, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.7).sp,
             color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
        if (subtitle != null) Text(subtitle, fontSize = 14.sp, color = BuddyColor.InkMuted)
    }
}

@Composable
private fun WhereStep(businessName: String, hereAddress: String?, error: String?, busy: Boolean,
                      onHere: () -> Unit, onMap: () -> Unit, onNoPlace: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.testTag("whereStep")) {
        StepDots(1, 2)
        StepTitle("PASO 1 DE 2 · UBICACIÓN", "¿Dónde está ${businessName.ifBlank { "tu negocio" }}?",
                  "Los viajeros llegarán a este punto, así que marca la entrada.")
        // «Estoy en mi negocio ahora» quitado (iOS, Keyla 4 Dic 2026). useCurrentLocation y
        // LP.hereSubtitle siguen en el código, como en iOS.
        WhereOption(BuddyIconName.Explorar, filled = false, title = "Buscar en el mapa", badge = null,
                    subtitle = "Mueve el mapa hasta la entrada de tu negocio", chevron = true, busy = busy, tag = "whereMap", onClick = onMap)
        WhereOption(BuddyIconName.Productos, filled = false, title = "No tengo local físico", badge = null,
                    subtitle = "Vendo por delivery o en ferias. Aparecerás en las listas, no en el mapa.", chevron = true,
                    duotone = false, tag = "whereNoPlace", onClick = onNoPlace)
        if (error != null) Text(error, fontSize = 13.sp, color = BuddyColor.ErrorRed, modifier = Modifier.testTag("whereError"))
    }
}

@Composable
private fun WhereOption(icon: BuddyIconName, filled: Boolean, title: String, badge: String?, subtitle: String, chevron: Boolean,
                        tag: String, busy: Boolean = false, duotone: Boolean = true, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
            .then(if (filled) Modifier.border(2.dp, BuddyColor.Verde900, RoundedCornerShape(20.dp)) else Modifier)
            .clickable(enabled = !busy, onClick = onClick).semantics(mergeDescendants = true) { role = Role.Button }
            .padding(16.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(if (filled) BuddyColor.Verde900 else BuddyColor.PaleSage), Alignment.Center) {
            if (busy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            else BuddyIcon(icon, size = 24.dp, color = if (filled) Color.White else BuddyColor.Verde900, duotone = duotone)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, modifier = Modifier.weight(1f, fill = false))
                if (badge != null) Box(Modifier.height(20.dp).clip(CircleShape).background(Naranja).padding(horizontal = 7.dp), Alignment.Center) {
                    Text(badge, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                }
            }
            Text(subtitle, fontSize = 13.sp, color = BuddyColor.InkMuted)
        }
        if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(20.dp))
    }
}

/** «Antes de seguir · ¿Tu negocio ya está en Buddy?»: solo si hay negocios a 60 m del punto nuevo. */
@Composable
private fun ConfirmNewStep(close: List<ApiNearbySpot>, pendingNew: LP.Pick.Place?, onMine: (ApiNearbySpot) -> Unit,
                           onOther: (LP.Pick.Place) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.testTag("confirmNewStep")) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ANTES DE SEGUIR", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600)
            Text("¿Tu negocio ya está en Buddy?", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold,
                 letterSpacing = (-0.6).sp, color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
            Text(LP.beforeNewText(close), fontSize = 14.sp, color = BuddyColor.InkMuted)
        }
        close.take(3).forEach { sp ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp).testTag("nearbyBusiness"),
                   verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage), Alignment.Center) {
                        Icon(Icons.Outlined.Storefront, null, tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(sp.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                        Text(sp.distanciaLabel, fontSize = 13.sp, color = BuddyColor.InkMuted)
                        Text("Agregado por la comunidad", fontSize = 12.sp, color = BuddyColor.InkMuted)
                    }
                }
                PillButton("Es mi negocio: pedir acceso", filled = true, enabled = true, height = 48, modifier = Modifier.fillMaxWidth()) { onMine(sp) }
                Text("Si es tuyo, te pediremos una prueba (por ejemplo, tu RUC o una foto del local) antes de darte acceso.",
                     fontSize = 12.sp, color = BuddyColor.InkMuted)
            }
        }
        Text("Solo te mostramos negocios cercanos. Plazas, miradores y otros lugares públicos no aparecen aquí.",
             fontSize = 12.sp, color = BuddyColor.InkMuted)
        if (pendingNew != null) Box(Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).border(1.dp, BuddyColor.Verde900, CircleShape)
                .clickable { onOther(pendingNew) }.semantics(mergeDescendants = true) { role = Role.Button }.padding(horizontal = 12.dp)
                .testTag("otherBusiness"), Alignment.Center) {
            Text("No, ${pendingNew.name} es otro negocio", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                 maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Paso 2 «Confirma tu ubicación»: lo elegido (tocarlo vuelve al paso 1) y, sin local, sus ciudades. */
@Composable
private fun ConfirmStep(businessName: String, pick: LP.Pick?, label: String?, cities: List<CoverageDestination>, error: String?,
                        saving: Boolean, searchCities: suspend (String) -> List<CoverageDestination>,
                        onCities: (List<CoverageDestination>) -> Unit, onChange: () -> Unit, onSave: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.testTag("confirmStep")) {
        StepDots(2, 2)
        StepTitle("PASO 2 DE 2 · CONFIRMAR", "Confirma tu ubicación", "Después podrás poner tu foto de portada en Fotos.")
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BuddyColor.Surface).clickable(onClick = onChange)
                .semantics(mergeDescendants = true) { role = Role.Button }.padding(12.dp).testTag("pickRow"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(BuddyColor.PaleSage), Alignment.Center) { LocationPin(height = 16.dp) }
            Text(label ?: "Elegir ubicación", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                 color = if (label == null) BuddyColor.Brand else BuddyColor.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                 modifier = Modifier.weight(1f))
            if (label != null) Text("Cambiar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Brand)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.Brand, modifier = Modifier.size(18.dp))
        }
        if (pick is LP.Pick.NoPlace) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                Text("¿EN QUÉ CIUDADES ATIENDES?", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = BuddyColor.InkMuted)
                Text("Agrega otras si también atiendes allí.", fontSize = 13.sp, color = BuddyColor.InkMuted)
                CityChipsPicker(cities, searchCities, onCities)
            }
        }
        if (error != null) Text(error, fontSize = 12.sp, color = BuddyColor.ErrorRed, modifier = Modifier.testTag("confirmError"))
        val ready = LP.ready(pick, cities, saving)
        if (ready && pick != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Check, null, tint = VerdeListo, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(LP.confirmLine(businessName, pick, cities), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = VerdeListo,
                 textAlign = TextAlign.Center)
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(52.dp).clip(CircleShape)
                .background(if (ready) BuddyColor.Ink else BuddyColor.InkMuted.copy(alpha = 0.4f))
                .then(if (ready) Modifier.clickable(onClick = onSave) else Modifier)
                .semantics(mergeDescendants = true) { role = Role.Button }.testTag("saveLocation"),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (saving) { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
            Text("Guardar ubicación", style = BuddyType.Headline, color = BuddyColor.InkInverse)
        }
    }
}

/** Ciudades donde atiende: chips con «x» y el buscador de destinos (iOS DestinationChipsPicker). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CityChipsPicker(selection: List<CoverageDestination>, search: suspend (String) -> List<CoverageDestination>,
                            onChange: (List<CoverageDestination>) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<CoverageDestination>>(emptyList()) }
    var job by remember { mutableStateOf<Job?>(null) }
    fun onQuery(q: String) {
        query = q
        job?.cancel()
        val t = q.trim()
        if (t.length < 2) { results = emptyList(); return }
        job = scope.launch { delay(300); results = search(t) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selection.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.testTag("cityChips")) {
            selection.forEach { d ->
                Row(Modifier.clip(CircleShape).background(BuddyColor.SageTint).padding(start = 12.dp, end = 4.dp).height(34.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(d.name.orEmpty(), fontSize = 13.sp, color = BuddyColor.Brand)
                    Box(Modifier.size(30.dp).clip(CircleShape).clickable { onChange(selection.filter { it.id != d.id }) }
                            .semantics { contentDescription = "Quitar ${d.name.orEmpty()}"; role = Role.Button }, Alignment.Center) {
                        Icon(Icons.Filled.Close, null, tint = BuddyColor.Brand, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(BuddyColor.Surface).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Search, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(18.dp))
            BasicTextField(query, ::onQuery, singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = BuddyColor.Ink), cursorBrush = SolidColor(BuddyColor.Ink),
                modifier = Modifier.weight(1f).semantics { contentDescription = "Agrega un lugar, ej. Breña" }.testTag("citySearch"),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Agrega un lugar, ej. Breña", fontSize = 16.sp, color = BuddyColor.InkFaint)
                        inner()
                    }
                })
        }
        LP.visibleCityResults(results, selection).forEach { d ->
            Row(Modifier.fillMaxWidth().clickable { query = ""; results = emptyList(); onChange(selection + d) }
                    .semantics(mergeDescendants = true) { role = Role.Button }.padding(vertical = 8.dp).testTag("cityResult"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LocationPin(height = 13.dp)
                Text(d.name.orEmpty(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Ink, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.Add, null, tint = BuddyColor.Brand, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ── Calle de un punto ───────────────────────────────────────────────────────

/** «Calle 123» o, con [withLocality], «Calle 123, Villa Rica»; null sin red, sin geocodificador o tras 6 s. */
internal suspend fun streetLine(ctx: Context, lat: Double, lng: Double, withLocality: Boolean): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(ctx, Locale("es", "PE"))
    val a = withTimeoutOrNull(6_000) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }
                        override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(null) }
                    })
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        } else withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull() }.getOrNull()
        }
    } ?: return null
    val street = a.thoroughfare?.let { t -> a.subThoroughfare?.let { "$t $it" } ?: t }
    val text = (if (withLocality) listOfNotNull(street, a.locality) else listOfNotNull(street)).joinToString(", ")
    return text.ifBlank { null }
}
