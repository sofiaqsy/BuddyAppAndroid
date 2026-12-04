package com.buddy.app.features.place

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.location.Geocoder
import android.os.Build
import android.view.MotionEvent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.PhotoViewerDialog
import com.buddy.app.core.designsystem.components.photoSource
import com.buddy.app.core.designsystem.components.ViewerHeader
import com.buddy.app.core.designsystem.components.ViewerPages
import com.buddy.app.core.designsystem.components.rememberPhotoCapture
import com.buddy.app.core.navigation.ExternalNavigation
import com.buddy.app.features.community.CommunityNav
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.trips.map.ApiGalleryVisit
import com.buddy.app.features.trips.map.anclaVerticalDelPin
import com.buddy.app.features.trips.map.pinDeLugar
import com.buddy.app.features.trips.map.usarTonosBuddy
import kotlinx.coroutines.Dispatchers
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

/** Antetítulo terracota y título de sección de la ficha (iOS sectionTitle). */
@Composable
internal fun PlaceSectionTitle(title: String, eyebrow: String? = null, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (eyebrow != null) {
            Text(eyebrow, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, color = BuddyColor.Terracota600)
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp, color = BuddyColor.Verde900,
             modifier = Modifier.semantics { heading() })
    }
}

/**
 * Etiquetas en varias líneas si no caben (iOS FlowLayoutTags): con borde sobre blanco
 * («Qué llevar», formas de pago) o rellenas de salvia (etiquetas del negocio).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OutlineTags(tags: List<String>, filled: Boolean = false) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { t ->
            Text(t, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BuddyColor.Verde900,
                 modifier = (if (filled) Modifier.background(BuddyColor.Salvia100, CircleShape)
                             else Modifier.background(androidx.compose.ui.graphics.Color.White, CircleShape)
                                 .border(1.dp, BuddyColor.Border, CircleShape))
                     .padding(horizontal = 12.dp, vertical = 7.dp))
        }
    }
}

/** Cómo llegar en coche con la app de mapas del teléfono (iOS openInMaps). */
internal fun openDirections(ctx: Context, card: ApiPlaceCard) {
    val la = card.lat ?: return; val lo = card.lng ?: return
    ExternalNavigation.openGoogleMaps(ctx, la, lo, card.name)
}

/**
 * Mapa pequeño con el pin, la dirección, «Cómo llegar» y «Copiar dirección» (iOS
 * PlaceLocationCardView). La misma tarjeta en la ficha turística y en la del negocio.
 */
@Composable
internal fun PlaceLocationCard(card: ApiPlaceCard) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lat = card.lat ?: return; val lng = card.lng ?: return
    var address by remember(card.id) { mutableStateOf<String?>(null) }
    var copied by remember(card.id) { mutableStateOf(false) }
    LaunchedEffect(card.id) { if (address == null) address = TouristPlaceLogic.addressFrom(streetAt(ctx, lat, lng)) }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
            .border(1.dp, BuddyColor.Border, RoundedCornerShape(20.dp)).testTag("placeLocationCard"),
    ) {
        SmallPinMap(card, Modifier.fillMaxWidth().height(120.dp))
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(address ?: "Villa Rica, Oxapampa, Pasco", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.heightIn(min = 48.dp).pressable { openDirections(ctx, card) }
                        .semantics { contentDescription = "Cómo llegar" }, contentAlignment = Alignment.Center) {
                    Text("Cómo llegar", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                         modifier = Modifier.heightIn(min = 40.dp).background(BuddyColor.Verde900, CircleShape)
                             .padding(horizontal = 18.dp, vertical = 10.dp))
                }
                Box(Modifier.heightIn(min = 48.dp).pressable {
                        val text = address ?: "$lat, $lng"
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                            ?.setPrimaryClip(ClipData.newPlainText("Dirección", text))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        copied = true
                    }.semantics { contentDescription = if (copied) "Dirección copiada" else "Copiar dirección" },
                    contentAlignment = Alignment.Center) {
                    Text(if (copied) "Copiada" else "Copiar dirección", fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                         color = BuddyColor.Verde900,
                         modifier = Modifier.heightIn(min = 40.dp).border(1.dp, BuddyColor.Border, CircleShape)
                             .padding(horizontal = 18.dp, vertical = 10.dp))
                }
            }
        }
    }
}

/** Mapa fijo de 600 m alrededor del lugar: no se mueve ni roba el desplazamiento de la ficha. */
@Composable
internal fun SmallPinMap(card: ApiPlaceCard, modifier: Modifier) {
    val lat = card.lat ?: return; val lng = card.lng ?: return
    val mapRef = remember { mutableStateOf<MapView?>(null) }
    DisposableEffect(Unit) { onDispose { mapRef.value?.onDetach() } }
    AndroidView(
        // clipToBounds: osmdroid pinta teselas fuera de su caja y tapaba la dirección.
        modifier = modifier.clipToBounds().background(BuddyColor.Arena).clearAndSetSemantics { },
        factory = { ctx ->
            Configuration.getInstance().userAgentValue = ctx.packageName
            // Sin toques: el dedo sobre el mapa desplaza la ficha, como iOS (allowsHitTesting false).
            object : MapView(ctx) {
                override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false
            }.apply {
                setTileSource(TileSourceFactory.MAPNIK)
                usarTonosBuddy()
                setMultiTouchControls(false)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(16.0)
                controller.setCenter(GeoPoint(lat, lng))
                overlays.add(Marker(this).apply {
                    position = GeoPoint(lat, lng)
                    // Gota verde, como iOS (BusinessPageView: BuddyDropPin selected: false).
                    icon = pinDeLugar(ctx, card.name, seleccionado = false, conNombre = false, categoria = card.category)
                    setAnchor(Marker.ANCHOR_CENTER, anclaVerticalDelPin(ctx, false, conNombre = false))
                    infoWindow = null
                })
                mapRef.value = this
            }
        },
    )
}

/** La calle del punto, o null (sin red, sin geocodificador o si tarda más de 6 s). */
private suspend fun streetAt(ctx: Context, lat: Double, lng: Double): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(ctx, Locale("es", "PE"))
    return withTimeoutOrNull(6_000) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull()?.thoroughfare)
                        }
                        override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(null) }
                    })
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        } else withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.thoroughfare }.getOrNull()
        }
    }
}

/**
 * Fotos de viajeros en la ficha (iOS CommunityPhotoRow): hasta 3 publicaciones con el
 * avatar de quien la subió; con cuenta verificada, 2 y «¿Fuiste? Recomiéndalo» del mismo
 * tamaño. Tocar una foto abre ESA publicación; sin señal, al menos sus fotos.
 */
@Composable
internal fun CommunityPhotoRow(
    visits: List<ApiGalleryVisit>,
    spotId: String,
    canUpload: Boolean,
    onUploaded: () -> Unit = { PlaceNav.galleryChanged() },
    /** Diseño «Lugar turístico · Ficha completa» (iOS grid, Keyla 3 Dic 2026): 3 fotos 3:4, la
     *  tercera con «+N» si hay más (abre [onOpenAll]) y debajo «¿Fuiste? Comparte tu foto». */
    grid: Boolean = false,
    onOpenAll: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var opening by remember { mutableStateOf<String?>(null) }
    var fallback by remember { mutableStateOf<ApiGalleryVisit?>(null) }
    var working by remember { mutableStateOf(false) }

    val withPhoto = TouristPlaceLogic.withPhoto(visits)
    val shown = withPhoto.take(if (grid) 3 else TouristPlaceLogic.tilesShown(canUpload))
    if (shown.isEmpty() && !canUpload) return
    val side = ((LocalConfiguration.current.screenWidthDp - 40 - 16) / 3).dp

    val capture = rememberPhotoCapture(10) { uris ->
        if (uris.isEmpty()) return@rememberPhotoCapture
        working = true
        scope.launch {
            val ok = TravelerPhotoUpload.upload(ctx, services, spotId, uris)
            working = false
            if (ok) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onUploaded() }
            else Toast.makeText(ctx, "No se pudo subir. Revisa tu conexión e intenta de nuevo.", Toast.LENGTH_LONG).show()
        }
    }

    val openPost: (ApiGalleryVisit) -> Unit = { v ->
        if (opening == null) {
            opening = v.journeyId
            scope.launch {
                val post = openVisitPost(services, v)
                opening = null
                if (post != null) CommunityNav.openPost(post) else fallback = v
            }
        }
    }

    if (grid) {
        Column(Modifier.testTag("communityPhotoGrid"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (shown.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0 until 3) {
                        val v = shown.getOrNull(i)
                        if (v == null) { Spacer(Modifier.weight(1f)); continue }
                        val more = if (i == 2 && withPhoto.size > 3) withPhoto.size - 2 else 0
                        Box(
                            Modifier.weight(1f).aspectRatio(3f / 4f).clip(RoundedCornerShape(14.dp)).background(BuddyColor.PaleSage)
                                .photoSource("community|${v.journeyId}")
                                .pressable { if (more > 0) onOpenAll() else openPost(v) }
                                .semantics { contentDescription = if (more > 0) "Ver ${withPhoto.size} fotos" else "Foto de ${v.traveler?.fullName ?: "un viajero"}" }
                                .testTag("communityTile"),
                        ) {
                            AsyncImage(model = v.coverPhoto, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            if (more > 0) {
                                Box(Modifier.fillMaxSize().background(Color(0xFFD9D7CE)), contentAlignment = Alignment.Center) {
                                    Text("+$more", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)
                                }
                            }
                            if (opening == v.journeyId) {
                                CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), color = Color.White, strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
            if (canUpload) {
                Row(
                    Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).border(1.dp, BuddyColor.Verde900, CircleShape)
                        .pressable { if (!working) capture() }
                        .semantics(mergeDescendants = true) { role = Role.Button }.testTag("communityUpload"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    if (working) CircularProgressIndicator(Modifier.size(18.dp), color = BuddyColor.Verde900, strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.PhotoCamera, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
                    Text("¿Fuiste? Comparte tu foto", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                }
            }
        }
    } else Row(Modifier.testTag("communityPhotoRow"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { v ->
            val name = v.traveler?.fullName ?: "un viajero"
            Box(
                Modifier.size(side).clip(RoundedCornerShape(14.dp)).background(BuddyColor.PaleSage)
                    .photoSource("community|${v.journeyId}")
                    .pressable { openPost(v) }
                    .semantics { contentDescription = "Foto de $name" }
                    .testTag("communityTile"),
            ) {
                AsyncImage(model = v.coverPhoto, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                TravelerAvatar(v, 34, Modifier.align(Alignment.BottomStart).padding(6.dp))
                if (opening == v.journeyId) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), color = Color.White, strokeWidth = 2.dp)
                }
            }
        }
        if (canUpload) {
            Column(
                Modifier.size(side).dashedBorder()
                    .pressable { if (!working) capture() }
                    .semantics(mergeDescendants = true) { contentDescription = "¿Fuiste? Recomiéndalo" }
                    .padding(6.dp)
                    .testTag("communityUpload"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            ) {
                Box(Modifier.size(36.dp).background(BuddyColor.Salvia50, CircleShape), contentAlignment = Alignment.Center) {
                    if (working) CircularProgressIndicator(Modifier.size(20.dp), color = BuddyColor.Verde900, strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(20.dp))
                }
                Text("¿Fuiste? Recomiéndalo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                     textAlign = TextAlign.Center, lineHeight = 15.sp)
            }
        }
    }

    fallback?.let { v ->
        val pages = remember(v.journeyId) { ViewerPages.make(listOf(v.photos)) }
        PhotoViewerDialog(pages = pages, startPage = 0, onDismiss = { fallback = null },
                          headerFor = { ViewerHeader(title = v.traveler?.fullName ?: "Viajero", avatarUrl = v.traveler?.avatarUrl) },
                          // Crece desde la foto tocada y vuelve a ella (iOS PhotoFrames, 3 Dic 2026).
                          sourceKey = { "community|${v.journeyId}" })
    }
}

/** Avatar de quien subió la foto, con borde blanco (iOS avatar de CommunityPhotoRow). */
@Composable
internal fun TravelerAvatar(v: ApiGalleryVisit, size: Int, modifier: Modifier = Modifier, border: Boolean = true) {
    val name = v.traveler?.fullName ?: "V"
    Box(
        modifier.size(size.dp).clip(CircleShape).background(BuddyColor.Salvia100)
            .then(if (border) Modifier.border(2.dp, Color.White, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), fontSize = (size * 0.38f).sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
        val url = v.traveler?.avatarUrl
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Borde punteado de 1.5 dp, radio 14 (iOS StrokeStyle dash [5, 4]). */
private fun Modifier.dashedBorder(): Modifier = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(
        color = BuddyColor.Border,
        cornerRadius = CornerRadius(14.dp.toPx()),
        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
        topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
    )
}
