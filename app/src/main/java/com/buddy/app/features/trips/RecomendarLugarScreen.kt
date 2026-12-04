package com.buddy.app.features.trips

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.home.data.ApiNearbySpot
import com.buddy.app.features.profile.dashed
import kotlinx.coroutines.delay

/** Gris del borde punteado y de los círculos sin marcar (iOS #BDBBB2 / #CFCDC4). */
private val Punteado = Color(0xFFBDBBB2)
private val CirculoVacio = Color(0xFFCFCDC4)
private val TipFondo = Color(0xFFE3ECE4)
private val EtiquetaFondo = Color(0xFFDDE5DC)
private val Naranja = Color(0xFFE8894E)
private val TextoClaro = Color(0xFFD5DDD8)

/**
 * «Recomendar un lugar» en 3 pasos y «Listo» (iOS RecomendarLugarView, 2-3 Dic 2026):
 * 1 el lugar (cerca de ti, buscar, o el mapa), 2 las fotos (máx. 5), 3 qué te gustó y un
 * comentario. «Recomendar» pasa a Listo al instante y la subida sigue en segundo plano con el
 * aviso de arriba (RecommendUpload). Nada se crea antes de ese toque.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecomendarLugarScreen(
    firstName: String?,
    nearbySpots: List<ApiNearbySpot>,
    /** El lugar elegido (de la lista, la búsqueda o el mapa) y el lugar nuevo nombrado en el mapa. */
    chosenSpot: ApiNearbySpot?,
    chosenNewName: String?,
    onToggleSpot: (ApiNearbySpot) -> Unit,
    onPickOnMap: () -> Unit,
    search: suspend (String) -> List<ApiNearbySpot>,
    onClose: () -> Unit,
    /** «Recomendar otro lugar»: se olvida el lugar elegido. */
    onReset: () -> Unit,
    onRecommend: (photos: List<Uri>, picked: List<String>, comment: String) -> Unit,
    /** Solo pruebas: fotos ya elegidas. */
    initialPhotos: List<Uri> = emptyList(),
) {
    var step by rememberSaveable { mutableIntStateOf(1) }   // 1, 2, 3; 4 = Listo
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ApiNearbySpot>>(emptyList()) }
    val photos = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        initialPhotos.toMutableStateList()
    }
    val picked = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        mutableStateListOf<String>()
    }
    var comment by rememberSaveable { mutableStateOf("") }
    // Lo que se mostró en Listo: el lugar puede olvidarse antes de «Recomendar otro lugar».
    var listoPlace by rememberSaveable { mutableStateOf<String?>(null) }

    val placeName = chosenSpot?.name ?: chosenNewName
    val placeCover = chosenSpot?.coverUrl
    val restantes = RecommendText.MAX_PHOTOS - photos.size

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(300)
        results = runCatching { search(q) }.getOrDefault(emptyList())
    }

    val camera = com.buddy.app.core.designsystem.components.rememberPhotoCapture(restantes.coerceAtLeast(1)) { uris ->
        photos.addAll(uris.take(RecommendText.MAX_PHOTOS - photos.size))
    }
    val galleryMany = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(RecommendText.MAX_PHOTOS)) { uris ->
        photos.addAll(uris.take(RecommendText.MAX_PHOTOS - photos.size))
    }
    val galleryOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && photos.size < RecommendText.MAX_PHOTOS) photos.add(uri)
    }
    val openGallery = {
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (restantes > 1) galleryMany.launch(req) else galleryOne.launch(req)
    }

    BackHandler { if (step in 2..3) step-- else onClose() }

    if (step == 4) {
        Listo(
            firstName = firstName, place = listoPlace, cover = photos.firstOrNull(),
            summary = RecommendText.summary(picked, photos.size),
            onProfile = onClose,
            onAnother = {
                photos.clear(); picked.clear(); comment = ""; query = ""; listoPlace = null
                onReset(); step = 1
            },
        )
        return
    }

    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).statusBarsPadding().imePadding().testTag("recomendarScreen")) {
        // Cerrar o volver + las 3 barras.
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Zona de toque más grande y vibración suave, como el botón volver de iOS (4 Dic 2026).
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            com.buddy.app.core.designsystem.components.BackHitArea {
                Box(Modifier.size(48.dp).pressable {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            if (step == 1) onClose() else step--
                        }
                        .semantics { contentDescription = if (step == 1) "Cancelar" else "Volver"; role = Role.Button },
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(44.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (step == 1) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack, null,
                             tint = BuddyColor.Verde900, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Paso $step de 3" },
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..3).forEach { i ->
                    Box(Modifier.size(28.dp, 6.dp).background(if (i <= step) BuddyColor.Verde900 else BuddyColor.BordeChip, CircleShape))
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(48.dp))
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            when (step) {
                1 -> PasoLugar(
                    step, query, { query = it }, nearbySpots, results, chosenSpot, chosenNewName, placeCover,
                    onToggleSpot, onPickOnMap,
                )
                2 -> {
                    LugarElegido(placeName.orEmpty(), placeCover) { step = 1 }
                    Titulo(step, "Muestra cómo es", "Las fotos reales ayudan a otros a decidir. Agrega al menos una.")
                    Row(Modifier.alpha(if (restantes <= 0) 0.5f else 1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AddTile(Icons.Outlined.CameraAlt, "Tomar foto", dark = true, enabled = restantes > 0, modifier = Modifier.weight(1f)) { camera() }
                        AddTile(Icons.Outlined.PhotoLibrary, "Elegir de galería", dark = false, enabled = restantes > 0, modifier = Modifier.weight(1f)) { openGallery() }
                    }
                    if (photos.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Tus fotos · ${photos.size} de ${RecommendText.MAX_PHOTOS}", fontSize = 13.sp,
                             fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
                        // Por posición y no por Uri: la misma foto puede estar dos veces.
                        val celdas: List<Int> = photos.indices.toList() + if (restantes > 0) listOf(-1) else emptyList()
                        celdas.chunked(3).forEach { fila ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                fila.forEach { i ->
                                    val celda = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp))
                                    if (i < 0) Box(
                                        celda.dashed(14.dp, Punteado, 5f, 4f).pressable { camera() }
                                            .semantics { contentDescription = "Agregar otra foto"; role = Role.Button },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900) }
                                    else Box(celda.background(BuddyColor.PaleSage).testTag("recomendarPhoto")) {
                                        AsyncImage(photos[i], null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        if (i == 0) Text("Portada", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White,
                                            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                                .background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 7.dp, vertical = 3.dp))
                                        Box(Modifier.align(Alignment.TopEnd).size(40.dp).pressable { photos.removeAt(i) }
                                                .semantics { contentDescription = "Quitar foto ${i + 1}"; role = Role.Button },
                                            contentAlignment = Alignment.Center) {
                                            Box(Modifier.size(24.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    }
                                }
                                repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().background(TipFondo, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Info, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
                        Text("Tip: una foto de la entrada ayuda a que otros lo encuentren al llegar.", fontSize = 13.sp, color = BuddyColor.Verde900)
                    }
                }
                else -> {
                    Titulo(step, "¿Qué te gustó?", "Elige lo que aplique. Puedes elegir varias.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RecommendText.tags.forEach { t ->
                            val on = t in picked
                            Row(
                                Modifier.height(40.dp).clip(CircleShape).background(if (on) BuddyColor.Verde900 else Color.White)
                                    .pressable { if (on) picked.remove(t) else picked.add(t) }
                                    .semantics { selected = on; role = Role.Checkbox }
                                    .padding(horizontal = 14.dp).testTag("recomendarTag"),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text(t, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else BuddyColor.Verde900)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                           verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)) { append("Cuéntalo con tus palabras ") }
                            withStyle(SpanStyle(color = BuddyColor.InkMuted)) { append("(opcional)") }
                        }, fontSize = 13.sp)
                        Box {
                            if (comment.isEmpty()) Text("Ej. La dueña nos recomendó dónde comer y el cuarto tenía vista al cerro.",
                                fontSize = 15.sp, color = BuddyColor.InkFaint)
                            BasicTextField(
                                value = comment, onValueChange = { comment = it.take(RecommendText.MAX_COMMENT) },
                                textStyle = BuddyType.Body.copy(fontSize = 15.sp, color = BuddyColor.Verde900),
                                cursorBrush = SolidColor(BuddyColor.Verde900), minLines = 3, maxLines = 6,
                                modifier = Modifier.fillMaxWidth().testTag("recomendarComment")
                                    .semantics { contentDescription = "Cuéntalo con tus palabras (opcional)" },
                            )
                        }
                        Text("${comment.length}/${RecommendText.MAX_COMMENT}", fontSize = 12.sp, color = BuddyColor.InkMuted,
                             modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Así se verá en tu perfil", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
                        Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AsyncImage(photos.firstOrNull() ?: placeCover, null, contentScale = ContentScale.Crop,
                                       modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(placeName.orEmpty(), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                                Text("Recomendado por ti", fontSize = 12.sp, color = BuddyColor.InkMuted)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    picked.forEach { t ->
                                        Text(t, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                                             modifier = Modifier.background(EtiquetaFondo, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Barra de abajo: un solo botón por paso (iOS bottomBar).
        val (titulo, listo) = when (step) {
            1 -> "Siguiente: agregar fotos" to (placeName != null)
            2 -> "Siguiente" to photos.isNotEmpty()
            else -> "Recomendar ${placeName.orEmpty()}" to (placeName != null && photos.isNotEmpty())
        }
        Box(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Color.White, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                // El blanco sigue bajo la barra de gestos (iOS ignoresSafeArea abajo).
                .navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 8.dp)) {
            Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape)
                    .background(if (listo) BuddyColor.Verde900 else BuddyColor.Pista)
                    .then(if (listo) Modifier.pressable {
                        when (step) {
                            1 -> step = 2
                            2 -> step = 3
                            else -> {
                                listoPlace = placeName
                                onRecommend(photos.toList(), picked.toList(), comment)
                                step = 4
                            }
                        }
                    } else Modifier)
                    .semantics { role = Role.Button }.testTag("recomendarNext"),
                contentAlignment = Alignment.Center) {
                Text(titulo, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                     color = if (listo) Color.White else BuddyColor.InkMuted, modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Composable
private fun Titulo(step: Int, title: String, sub: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("PASO $step DE 3", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600)
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.7).sp, color = BuddyColor.Verde900,
             lineHeight = 32.sp, modifier = Modifier.semantics { heading() })
        if (sub != null) Text(sub, fontSize = 14.sp, color = BuddyColor.InkMuted)
    }
}

@Composable
private fun PasoLugar(
    step: Int, query: String, onQuery: (String) -> Unit,
    nearby: List<ApiNearbySpot>, results: List<ApiNearbySpot>,
    chosen: ApiNearbySpot?, chosenNewName: String?, chosenCover: String?,
    onToggle: (ApiNearbySpot) -> Unit, onMap: () -> Unit,
) {
    val buscando = query.isNotBlank()
    val shown = if (buscando) results else nearby.take(6)
    Titulo(step, "¿Qué lugar recomiendas?")
    // Buscar (iOS SearchPill).
    Row(Modifier.fillMaxWidth().height(48.dp).background(Color.White, CircleShape).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.Search, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Busca un negocio o lugar", style = BuddyType.Body, color = BuddyColor.InkFaint)
            BasicTextField(query, onQuery, singleLine = true, textStyle = BuddyType.Body.copy(color = BuddyColor.Ink),
                cursorBrush = SolidColor(BuddyColor.Verde900),
                modifier = Modifier.fillMaxWidth().testTag("recomendarSearch").semantics { contentDescription = "Busca un negocio o lugar" })
        }
        if (query.isNotEmpty()) Icon(Icons.Filled.Cancel, "Borrar búsqueda", tint = BuddyColor.InkFaint,
            modifier = Modifier.size(22.dp).clip(CircleShape).pressable { onQuery("") })
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (buscando) "Resultados" else "Cerca de ti", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
            Spacer(Modifier.weight(1f))
            Text("Ver en el mapa", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                 modifier = Modifier.heightIn(min = 40.dp).pressable(onMap).wrapContentHeight().semantics { role = Role.Button })
        }
        // El lugar elegido en el mapa o propuesto, aunque no esté en la lista.
        val fuera = chosenNewName != null || (chosen != null && shown.none { it.id == chosen.id })
        if (fuera) SpotRow(chosen?.name ?: chosenNewName.orEmpty(), if (chosenNewName != null) "Lugar nuevo" else "Elegido en el mapa",
                           chosenCover, on = true) {}
        shown.forEach { s ->
            SpotRow(s.name, if (s.estaPendiente) "Por aprobar · ${s.distanciaLabel}" else s.distanciaLabel, s.coverUrl,
                    on = chosen?.id == s.id) { onToggle(s) }
        }
        if (shown.isEmpty() && buscando) Text("No lo encontramos en Buddy.", fontSize = 13.sp, color = BuddyColor.InkMuted)
    }
    Row(Modifier.fillMaxWidth().dashed(16.dp, Punteado, 5f, 4f).clip(RoundedCornerShape(16.dp)).pressable(onMap)
            .semantics(mergeDescendants = true) { role = Role.Button }.padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
        Text(buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)) { append("¿No está en Buddy? ") }
            withStyle(SpanStyle(color = BuddyColor.InkMuted)) { append("Sugiérelo y lo invitamos a unirse.") }
        }, fontSize = 13.sp)
    }
}

@Composable
private fun SpotRow(title: String, subtitle: String, cover: String?, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
            .then(if (on) Modifier.border(2.dp, BuddyColor.Verde900, RoundedCornerShape(18.dp)) else Modifier)
            .pressable(onClick).semantics(mergeDescendants = true) { selected = on; role = Role.Button }
            .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp).testTag("recomendarSpot"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
            com.buddy.app.core.designsystem.components.LocationPin(height = 18.dp)
            if (cover != null) AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(24.dp).then(if (on) Modifier.background(BuddyColor.Verde900, CircleShape)
                else Modifier.border(2.dp, CirculoVacio, CircleShape)), contentAlignment = Alignment.Center) {
            if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
        }
    }
}

/** «Recomiendas … Cambiar» arriba del paso de fotos. */
@Composable
private fun LugarElegido(name: String, cover: String?, onChange: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AsyncImage(cover, null, contentScale = ContentScale.Crop,
                   modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(BuddyColor.PaleSage))
        Column(Modifier.weight(1f)) {
            Text("Recomiendas", fontSize = 12.sp, color = BuddyColor.InkMuted)
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("Cambiar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
             modifier = Modifier.heightIn(min = 44.dp).pressable(onChange).wrapContentHeight().padding(horizontal = 8.dp)
                 .semantics { role = Role.Button })
    }
}

@Composable
private fun AddTile(icon: ImageVector, title: String, dark: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(if (dark) BuddyColor.Verde900 else Color.White)
            .then(if (enabled) Modifier.pressable(onClick) else Modifier)
            .semantics(mergeDescendants = true) { role = Role.Button }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val c = if (dark) Color.White else BuddyColor.Verde900
        Icon(icon, null, tint = c, modifier = Modifier.size(24.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c)
    }
}

/** «Listo» (iOS): la recomendación ya va en camino; el aviso de arriba cuenta la subida. */
@Composable
private fun Listo(firstName: String?, place: String?, cover: Uri?, summary: String, onProfile: () -> Unit, onAnother: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(BuddyColor.Verde900).systemBarsPadding().padding(horizontal = 28.dp).testTag("recomendarListo"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(60.dp))
        Box(Modifier.size(88.dp).background(Naranja, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(44.dp))
        }
        Text("RECOMENDACIÓN ENVIADA", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = Naranja)
        Text(RecommendText.thanks(firstName), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp,
             color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text("Ayudas a que más viajeros descubran ${place ?: "este lugar"}. La verás en tu perfil en un momento.",
             fontSize = 15.sp, color = TextoClaro, textAlign = TextAlign.Center)
        Row(Modifier.padding(top = 8.dp).fillMaxWidth().background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(cover, null, contentScale = ContentScale.Crop,
                       modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.1f)))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(place.orEmpty(), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(summary, fontSize = 12.sp, color = TextoClaro, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(Color.White).pressable(onProfile)
                    .semantics { role = Role.Button }.testTag("recomendarVerPerfil"), contentAlignment = Alignment.Center) {
                Text("Ver mi perfil", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            }
            Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    .pressable(onAnother).semantics { role = Role.Button }, contentAlignment = Alignment.Center) {
                Text("Recomendar otro lugar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
