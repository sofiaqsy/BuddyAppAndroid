package com.buddy.app.features.trips

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Recomienda un lugar" en una sola pantalla (iOS RecomendarLugarView, 28 Nov 2026):
 * Lugar, Fotos, Comentario (opcional) y el botón fijo abajo. El lugar se elige con
 * la hoja de siempre (cercanos, mapa, "no encontramos este lugar"); nada se crea
 * hasta tocar "Recomendar".
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RecomendarLugarScreen(
    placeName: String?,
    nearbySpots: List<com.buddy.app.features.home.data.ApiNearbySpot>,
    selectedSpotId: String?,
    onToggleSpot: (com.buddy.app.features.home.data.ApiNearbySpot) -> Unit,
    onPickPlace: () -> Unit,
    onClose: () -> Unit,
    onRecommend: (List<ByteArray>, String, (Boolean) -> Unit) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val fotos = remember { mutableStateListOf<android.net.Uri>() }
    var comentario by remember { mutableStateOf("") }
    var enviando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val max = 10
    val picker = com.buddy.app.core.designsystem.components.rememberPhotoCapture(max) { uris ->
        fotos.addAll(uris.take(max - fotos.size))
    }
    BackHandler(enabled = !enviando) { onClose() }
    val listo = placeName != null && fotos.isNotEmpty() && !enviando

    Column(Modifier.fillMaxSize().background(BuddyColor.Canvas).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            IconButton(onClick = onClose, enabled = !enviando) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = BuddyColor.Ink)
            }
            // Rediseño "diario de viaje" (iOS, 28 Nov 2026): sin íconos decorativos.
            Column(Modifier.padding(horizontal = Spacing.edge, vertical = Spacing.sm)) {
                Text("Recomienda un lugar", style = BuddyType.Title1, color = BuddyColor.Brand,
                    modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(6.dp))
                Text("Comparte ese lugar que vale la pena descubrir.", style = BuddyType.Body, color = BuddyColor.InkMuted)
            }

            // 1. El lugar
            Spacer(Modifier.height(36.dp))
            SectionTitle("¿Qué lugar quieres recomendar?")
            if (placeName != null) {
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append("Recomiendas ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = BuddyColor.Brand,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                        append(placeName); pop()
                    },
                    style = BuddyType.Subhead, color = BuddyColor.InkMuted, maxLines = 1,
                    modifier = Modifier.padding(horizontal = Spacing.edge).padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            if (nearbySpots.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.edge),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    nearbySpots.take(8).forEach { spot ->
                        val on = spot.id == selectedSpotId
                        Box(
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .then(if (on) Modifier.border(2.dp, BuddyColor.Brand, RoundedCornerShape(10.dp)) else Modifier)
                                .alpha(if (selectedSpotId != null && !on) 0.6f else 1f)
                                .clickable(enabled = !enviando) { onToggleSpot(spot) }
                                .semantics { selected = on },
                        ) {
                            com.buddy.app.features.home.inicio.PlaceCard(
                                card = com.buddy.app.core.data.model.ApiPlaceCard(
                                    id = spot.id, name = spot.name,
                                    destinationId = spot.destinationId,
                                    destinationName = spot.destination?.name,
                                    lat = spot.lat, lng = spot.lng,
                                    distanceMeters = spot.distanceMeters,
                                    coverUrl = spot.coverUrl, status = spot.status,
                                ),
                                large = false, tall = true, showsDistance = false,
                            )
                            if (on) Box(
                                Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape)
                                    .background(BuddyColor.Brand),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.Check, null, tint = BuddyColor.InkInverse, modifier = Modifier.size(14.dp)) }
                        }
                    }
                }
            }
            Row(
                Modifier.padding(horizontal = Spacing.edge).heightIn(min = 48.dp)
                    .clickable(enabled = !enviando) { onPickPlace() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (nearbySpots.isEmpty()) "Buscar el lugar en el mapa" else "Buscar otro lugar en el mapa",
                    style = BuddyType.FootnoteBold, color = BuddyColor.Brand)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = BuddyColor.Brand, modifier = Modifier.size(14.dp))
            }

            // 2. Las fotos: cuadrícula de 3, la tile de agregar del mismo tamaño.
            Spacer(Modifier.height(28.dp))
            SectionTitle("Tus fotos")
            if (fotos.isEmpty()) Text("Las fotos reales ayudan a otros a decidir.", style = BuddyType.Subhead,
                color = BuddyColor.InkMuted, modifier = Modifier.padding(horizontal = Spacing.edge).padding(top = 4.dp))
            Spacer(Modifier.height(14.dp))
            val celdas: List<android.net.Uri?> = fotos.toList() + if (fotos.size < max) listOf(null) else emptyList()
            Column(Modifier.padding(horizontal = Spacing.edge), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                celdas.chunked(3).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fila.forEach { uri ->
                            val celda = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                            if (uri == null) {
                                Column(
                                    celda.border(1.dp, BuddyColor.Border, RoundedCornerShape(12.dp))
                                        .clickable(enabled = !enviando) { picker() }
                                        .semantics { contentDescription = "Agregar fotos" },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Filled.Add, null, tint = BuddyColor.Brand)
                                    Text(if (fotos.isEmpty()) "Agregar" else "Más", style = BuddyType.Caption1, color = BuddyColor.Brand)
                                }
                            } else {
                                val i = fotos.indexOf(uri)
                                Box(celda) {
                                    AsyncImage(uri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    if (!enviando) Box(
                                        Modifier.align(Alignment.TopEnd).size(44.dp).clickable { fotos.removeAt(i) }
                                            .semantics { contentDescription = "Quitar foto ${i + 1}" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(Modifier.size(24.dp).clip(CircleShape).background(BuddyColor.Ink.copy(alpha = 0.5f)),
                                            contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Close, null, tint = BuddyColor.InkInverse, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }
                            }
                        }
                        repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // 3. Comentario (opcional): se guarda como descripción de la recomendación.
            Spacer(Modifier.height(36.dp))
            Row(Modifier.padding(horizontal = Spacing.edge), verticalAlignment = Alignment.Bottom) {
                Text("Cuéntanos más", style = BuddyType.Title3, color = BuddyColor.Ink, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.width(6.dp))
                Text("opcional", style = BuddyType.Footnote, color = BuddyColor.InkMuted)
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.padding(horizontal = Spacing.edge).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(BuddyColor.Surface).border(1.dp, BuddyColor.Border, RoundedCornerShape(14.dp))
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            ) {
                if (comentario.isEmpty()) Text("Qué te gustó de este lugar…", style = BuddyType.Body, color = BuddyColor.InkMuted)
                BasicTextField(
                    value = comentario,
                    onValueChange = { comentario = it.take(280) },
                    textStyle = BuddyType.Body.copy(color = BuddyColor.Ink),
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (comentario.isNotEmpty()) Text("${comentario.length}/280", style = BuddyType.Caption1, color = BuddyColor.InkMuted,
                    modifier = Modifier.align(Alignment.BottomEnd).offset(y = 18.dp))
            }
            error?.let {
                Text(it, style = BuddyType.Footnote, color = BuddyColor.ErrorRed,
                    modifier = Modifier.padding(horizontal = Spacing.edge, vertical = Spacing.md))
            }
            Spacer(Modifier.height(Spacing.lg))
        }

        // Botón fijo abajo, como "Publicar trip".
        Column(Modifier.fillMaxWidth().background(BuddyColor.Canvas).padding(vertical = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally) {
            val falta = when {
                placeName == null && fotos.isEmpty() -> "Elige un lugar y agrega al menos una foto"
                placeName == null -> "Elige el lugar que quieres recomendar"
                fotos.isEmpty() -> "Agrega al menos una foto"
                else -> null
            }
            if (falta != null) {
                Text(falta, style = BuddyType.Caption1, color = BuddyColor.InkMuted)
                Spacer(Modifier.height(6.dp))
            }
            Row(
                Modifier.padding(horizontal = Spacing.edge).fillMaxWidth().clip(RoundedCornerShape(50))
                    .background(if (listo) BuddyColor.Brand else BuddyColor.InkMuted.copy(alpha = 0.25f))
                    .clickable(enabled = listo) {
                        enviando = true; error = null
                        scope.launch {
                            val jpegs = withContext(Dispatchers.IO) {
                                fotos.mapNotNull { runCatching { com.buddy.app.features.business.Jpeg.from(ctx, it) }.getOrNull() }
                            }
                            onRecommend(jpegs, comentario) { ok ->
                                enviando = false
                                if (!ok) error = "No pudimos recomendar el lugar. Revisa tu conexión e intenta de nuevo."
                            }
                        }
                    }
                    .padding(vertical = 17.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (enviando) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = BuddyColor.InkInverse, strokeWidth = 2.dp)
                } else {
                    Text("Recomendar lugar", style = BuddyType.FootnoteBold,
                        color = if (listo) BuddyColor.InkInverse else BuddyColor.InkMuted)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = BuddyType.Title3, color = BuddyColor.Ink,
        modifier = Modifier.padding(horizontal = Spacing.edge).semantics { heading() })
}
