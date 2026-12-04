package com.buddy.app.features.business

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.core.designsystem.components.SegmentOption
import com.buddy.app.core.designsystem.components.SegmentedTabs
import com.buddy.app.features.place.DetailBottomBar
import com.buddy.app.features.place.Eyebrow
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.PlaceServices
import com.buddy.app.features.place.PrimaryPill
import com.buddy.app.features.place.TouristBusinesses
import com.buddy.app.features.place.TouristHowToGet
import com.buddy.app.features.place.VisitInfo
import com.buddy.app.features.place.VisitStep
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.business.HowToGetLogic as H
import com.buddy.app.features.profile.dashed
import com.buddy.app.features.home.inicio.pressable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.buddy.app.features.business.OwnerEditorsLogic as L

// «Negocio · Entrada» y «Negocio · Lugar turístico» (iOS BusinessEntryScreen y BusinessTouristScreen,
// 3fd4ed3, Keyla 3 Dic 2026). Las dos pantallas comparten encabezado, segmentado, chips, nota verde,
// «Así lo verán» y la barra de guardar. Al guardar vuelven solas al panel.

private val NoteBg = Color(0xFFE3ECE4)
private val TouristBg = Color(0xFFFBE7DA)
private val TouristPin = Color(0xFFE8894E)
private const val SaveError = "No se pudo guardar. Revisa tu conexión e inténtalo de nuevo."

private fun api(ctx: android.content.Context): BusinessApi =
    dagger.hilt.android.EntryPointAccessors.fromApplication(ctx.applicationContext, BusinessEntryPoint::class.java).businessApi()

/** Entrada de la sede principal: lee y guarda en el servidor. */
@Composable
fun BusinessEntryScreen(route: PlaceNav.OwnerEditorRoute, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val api = remember { api(ctx) }
    BusinessEntryEditor(
        businessName = route.businessName,
        load = { api.spotInfo(route.spotId).entry },
        save = { e -> api.saveSpotEntry(route.spotId, SpotEntryBody.of(route.farmId, e)) },
        onClose = onClose,
        onSaved = { route.onSaved(); onClose() },
    )
}

/** Lugar turístico de la sede principal: tipo (ficha) + datos de la visita. */
@Composable
fun BusinessTouristScreen(route: PlaceNav.OwnerEditorRoute, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val api = remember { api(ctx) }
    BusinessTouristEditor(
        businessName = route.businessName,
        load = {
            val services = PlaceServices.get(ctx)
            coroutineScope {
                val info = async { api.spotInfo(route.spotId) }
                val visit = async { services.place.visitInfo(route.spotId).info }
                val i = info.await(); val v = visit.await()
                TouristLoad(L.touristDraft(i.touristKind, v?.walkMinutes, v?.difficulty, v?.bestTime, v?.hasSignal,
                                           v?.bring.orEmpty(), v?.safetyNote), i.entry)
            }
        },
        save = { d ->
            api.saveSpotTourist(route.spotId, SpotTouristBody.of(route.farmId, d))
            // Inicio suma o quita el negocio de «Lugares turísticos» (iOS refreshInicioAfterOwnerChange).
            runCatching { TouristBusinesses.load(PlaceServices.get(ctx)) }
        },
        onClose = onClose,
        onSaved = { route.onSaved(); onClose() },
        onHowToGet = {
            PlaceNav.open(PlaceNav.Screen.BusinessHowToGet(PlaceNav.HowToGetRoute(route.farmId, route.spotId, route.businessName)))
        },
    )
}

// ── Entrada ───────────────────────────────────────────────────────────────

/** Sin red: [load] devuelve lo guardado (null = nunca lo indicó) o falla; [save] guarda o falla. */
@Composable
internal fun BusinessEntryEditor(
    businessName: String,
    load: suspend () -> EntryInfo?,
    save: suspend (EntryInfo) -> Unit,
    onClose: () -> Unit,
    onSaved: (EntryInfo) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<EntryInfo?>(null) }
    var charges by remember { mutableStateOf(false) }
    val rates = remember { mutableStateListOf<L.RateDraft>() }
    var includes by remember { mutableStateOf(emptyList<String>()) }
    var custom by remember { mutableStateOf(emptyList<String>()) }
    var nextKey by remember { mutableLongStateOf(0L) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var writingOther by remember { mutableStateOf(false) }

    LaunchedEffect(attempt) {
        loading = true
        runCatching { load() }
            .onSuccess { e ->
                saved = e; loadFailed = false
                if (e != null) {
                    charges = e.charges
                    rates.clear(); rates.addAll(e.rates.map { L.RateDraft(nextKey++, it.name, it.note.orEmpty(), L.priceText(it.price)) })
                    includes = e.includes
                    custom = e.includes.filter { it !in L.includesSuggested }
                }
            }
            .onFailure { loadFailed = true }
        loading = false
    }
    val current = L.entry(charges, rates, includes)
    val changed = L.entryChanged(saved, current)
    val canSave = L.entryCanSave(charges, rates)

    EditorScaffold(
        businessName, "Entrada", "businessEntryEditor", onClose,
        loading = loading, loadFailed = loadFailed, onRetry = { attempt++ },
        saveEnabled = changed && canSave && !saving && !loading && !loadFailed, saving = saving,
        hint = if (charges && rates.isEmpty()) "Agrega al menos una tarifa." else null,
        onSave = {
            saving = true; error = null
            scope.launch {
                runCatching { save(current) }
                    .onSuccess { saved = current; haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSaved(current) }
                    .onFailure { error = SaveError }
                saving = false
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("¿Cobras entrada a los visitantes?")
            SegmentedTabs(listOf(SegmentOption("no", "No, es gratis"), SegmentOption("si", "Sí, cobro entrada")),
                          if (charges) "si" else "no", { charges = it == "si" }, Modifier.fillMaxWidth().testTag("entryCharges"))
        }
        if (charges) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Tarifas", subtitle = "Puedes tener una sola o varias (adultos, niños, estudiantes…).")
                rates.forEachIndexed { i, r ->
                    RateRow(r, onChange = { rates[i] = it }, onRemove = { rates.removeAt(i) })
                }
                DashedAddButton("Agregar tarifa", Modifier.testTag("entryAddRate")) {
                    rates.add(L.RateDraft(nextKey++, name = if (rates.isEmpty()) "Adultos" else ""))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("¿Qué incluye?", optional = true)
                ChipFlow {
                    (L.includesSuggested + custom).forEach { t ->
                        FilterPill(t, t in includes, { includes = L.toggle(includes, t) }, outlined = true, check = true)
                    }
                    FilterPill("+ Escribir otro", false, { writingOther = true }, outlined = true)
                }
            }
        }
        EditorNote("La entrada se paga al llegar, sin reserva. Si tu visita necesita fecha y hora (por ejemplo, un tour guiado), créala como servicio en «Productos y servicios».")
        if (charges) L.previewFrom(current)?.let { from ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewEyebrow()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.height(28.dp).background(Color.White, CircleShape).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Outlined.ConfirmationNumber, null, tint = BuddyColor.Verde900, modifier = Modifier.size(14.dp))
                        Text(L.previewText(from), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                             modifier = Modifier.testTag("entryPreview"))
                    }
                    Text("en tu ficha", fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
            }
        }
        error?.let { Text(it, fontSize = 13.sp, color = BuddyColor.ErrorRed) }
    }
    if (writingOther) TextPrompt("¿Qué más incluye?", "Por ejemplo: degustación", onDismiss = { writingOther = false }) { t ->
        includes = L.addCustom(includes, t)
        if (t.trim() !in L.includesSuggested) custom = L.addCustom(custom, t)
    }
}

/** Una tarifa: nombre, para quién, precio y «⋯» con «Eliminar tarifa». */
@Composable
private fun RateRow(r: L.RateDraft, onChange: (L.RateDraft) -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("entryRate"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            PlainField(r.name, { onChange(r.copy(name = it.take(40))) }, "Nombre (Adultos, Niños…)",
                       TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900), Modifier.testTag("rateName"))
            PlainField(r.note, { onChange(r.copy(note = it.take(60))) }, "Para quién (opcional)",
                       TextStyle(fontSize = 12.sp, color = BuddyColor.InkMuted), Modifier.testTag("rateNote"))
        }
        Row(Modifier.height(40.dp).border(1.dp, BuddyColor.BordeChip, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("S/", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
            PlainField(r.price, { v -> onChange(r.copy(price = v.filter { it.isDigit() || it == '.' || it == ',' }.take(8))) }, "0.00",
                       TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, textAlign = TextAlign.End),
                       Modifier.width(64.dp).semantics { contentDescription = "Precio de ${r.name.ifBlank { "la tarifa" }}" }.testTag("ratePrice"),
                       keyboard = KeyboardType.Decimal)
        }
        Box {
            MoreButton("Opciones de ${r.name.ifBlank { "la tarifa" }}") { menu = true }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Eliminar tarifa", color = BuddyColor.ErrorRed) }, onClick = { menu = false; onRemove() })
            }
        }
    }
}

// ── Cómo llegar (iOS BusinessHowToGetScreen y BusinessHowToGetStepScreen, 5f2a600) ──

/** La fila que abre «Cómo llegar»: en el punto de la ubicación y en «Lugar turístico». */
@Composable
internal fun HowToGetLinkRow(subtitle: String, tag: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).pressable(onClick)
            .semantics(mergeDescendants = true) { role = Role.Button }.padding(14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Route, null, tint = BuddyColor.Verde900, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Cómo llegar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            Text(subtitle, fontSize = 12.sp, color = BuddyColor.InkMuted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(18.dp))
    }
}

/** Lo que el editor lee del servidor: la referencia (último paso) y lo guardado. */
internal data class HowToGetLoad(val reference: String?, val visit: VisitInfo?)

/** Cómo llegar de una ubicación: lee y guarda en el servidor. */
@Composable
fun BusinessHowToGetScreen(route: PlaceNav.HowToGetRoute, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val api = remember { api(ctx) }
    val mapCard = remember(route) {
        if (route.lat != null && route.lng != null) ApiPlaceCard(id = route.spotId, name = route.businessName, lat = route.lat, lng = route.lng)
        else null
    }
    BusinessHowToGetEditor(
        businessName = route.businessName, mapCard = mapCard,
        load = {
            coroutineScope {
                // La referencia es solo para el último paso: si falla, sigue sin ella. Lo guardado
                // sí tiene que llegar: guardar encima de una lectura fallida borraría los pasos.
                val info = async { runCatching { api.spotInfo(route.spotId) }.getOrNull() }
                val visit = async { PlaceServices.get(ctx).place.visitInfo(route.spotId).info }
                HowToGetLoad(info.await()?.reference, visit.await())
            }
        },
        save = { start, steps -> api.saveHowToGet(route.spotId, H.body(route.farmId, start, steps)) },
        openStep = { number, step, onSave ->
            PlaceNav.open(PlaceNav.Screen.BusinessHowToGetStep(PlaceNav.HowToGetStepRoute(route.businessName, number, step, onSave)))
        },
        onClose = onClose,
        onSaved = { route.onSaved(); onClose() },
    )
}

/**
 * «Cómo llegar» sin red: [load] trae lo guardado o falla; [save] guarda o falla; [openStep] abre la
 * pantalla de un paso (número, paso o null si es nuevo, y dónde devolverlo).
 */
@Composable
internal fun BusinessHowToGetEditor(
    businessName: String,
    mapCard: ApiPlaceCard?,
    load: suspend () -> HowToGetLoad,
    save: suspend (String?, List<VisitStep>) -> Unit,
    openStep: (Int, VisitStep?, (VisitStep) -> Unit) -> Unit,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var reference by remember { mutableStateOf<String?>(null) }
    var start by remember { mutableStateOf<String?>(null) }
    var steps by remember { mutableStateOf(emptyList<VisitStep>()) }
    var savedStart by remember { mutableStateOf<String?>(null) }
    var savedSteps by remember { mutableStateOf(emptyList<VisitStep>()) }
    var customStart by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var writingStart by remember { mutableStateOf(false) }

    // Una sola vez (y al reintentar): volver de «Paso» no vuelve a leer y no borra lo agregado.
    LaunchedEffect(attempt) {
        loading = true
        runCatching { load() }
            .onSuccess { l ->
                loadFailed = false
                reference = l.reference
                savedSteps = l.visit?.steps.orEmpty(); savedStart = H.savedStart(l.visit)
                customStart = H.customStart(savedStart)
                steps = savedSteps; start = savedStart
            }
            .onFailure { loadFailed = true }
        loading = false
    }
    val changed = start != savedStart || steps != savedSteps
    val missing = H.missing(start, steps)
    fun edit(i: Int) = openStep(i + 1, steps[i]) { st -> steps = steps.toMutableList().also { if (i in it.indices) it[i] = st } }

    EditorScaffold(
        businessName, "Cómo llegar", "businessHowToGet", onClose,
        loading = loading, loadFailed = loadFailed, onRetry = { attempt++ },
        saveEnabled = changed && missing == null && !saving && !loading && !loadFailed, saving = saving,
        hint = if (changed) missing else null,
        onSave = {
            saving = true; error = null
            val st = start; val list = steps
            scope.launch {
                runCatching { save(st, list) }
                    .onSuccess {
                        savedStart = st; savedSteps = list
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSaved()
                    }
                    .onFailure { error = H.SaveError }
                saving = false
            }
        },
    ) {
        Text("Explica a los viajeros cómo llegar, paso a paso. Es opcional: si tu negocio es fácil de encontrar, basta con tu ubicación.",
             fontSize = 14.sp, lineHeight = 19.sp, color = BuddyColor.InkMuted)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Punto de partida", subtitle = "Desde dónde empieza la explicación.")
            ChipFlow(Modifier.testTag("howToGetStarts")) {
                (H.Starts + listOfNotNull(customStart)).forEach { st ->
                    FilterPill(st, start == st, { start = if (start == st) null else st }, outlined = true)
                }
                FilterPill("+ Otro", false, { writingStart = true }, outlined = true)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Pasos")
            steps.forEachIndexed { i, st ->
                HowToGetStepRow(i, st, isFirst = i == 0, isLast = i == steps.lastIndex,
                    onEdit = { edit(i) },
                    onUp = { steps = H.swap(steps, i, i - 1) },
                    onDown = { steps = H.swap(steps, i, i + 1) },
                    onRemove = { steps = steps.filterIndexed { j, _ -> j != i } })
            }
            if (steps.size < H.MaxSteps) DashedAddButton("Agregar paso", Modifier.testTag("howToGetAddStep")) {
                openStep(steps.size + 1, null) { st -> if (steps.size < H.MaxSteps) steps = steps + st }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Último paso", subtitle = "Lo armamos con tu ubicación y referencia.")
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFFC8642F)), contentAlignment = Alignment.Center) {
                    com.buddy.app.core.designsystem.components.LocationPin(height = 13.dp, color = Color.White)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(businessName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                    Text(reference?.trim()?.takeIf { it.isNotEmpty() } ?: "Sin referencia todavía", fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
            }
        }
        EditorNote("El aviso de señal y lo que deben llevar se configuran en «Lugar turístico», solo si lo tienes activado.")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewEyebrow()
            Text("En tu ficha, sección «Cómo llegar», con el mapa pequeño.", fontSize = 12.sp, color = BuddyColor.InkMuted)
            // La misma tarjeta que ve el viajero, sin tocar nada.
            Box(Modifier.testTag("howToGetPreview")) {
                TouristHowToGet(VisitInfo.Empty.copy(startPoint = start, steps = steps), businessName,
                                reference = reference, mapCard = mapCard, showsTitle = false)
                Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
            }
        }
        error?.let { Text(it, fontSize = 13.sp, color = BuddyColor.ErrorRed) }
    }
    if (writingStart) TextPrompt("Punto de partida", "Por ejemplo: Mercado municipal", onDismiss = { writingStart = false },
                                 maxLength = H.MaxStart) { t ->
        H.otherStart(t)?.let { st ->
            if (st !in H.Starts) customStart = st
            start = st
        }
    }
}

/** Un paso en la lista: número, qué hace, su resumen y «⋯» (Editar, Subir, Bajar, Eliminar paso). */
@Composable
private fun HowToGetStepRow(i: Int, st: VisitStep, isFirst: Boolean, isLast: Boolean,
                            onEdit: () -> Unit, onUp: () -> Unit, onDown: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("howToGetStep"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(BuddyColor.Verde900), contentAlignment = Alignment.Center) {
            Text("${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(st.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            st.summary?.let { Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted) }
        }
        Box {
            MoreButton("Opciones del paso ${i + 1}") { menu = true }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Editar") }, onClick = { menu = false; onEdit() })
                if (!isFirst) DropdownMenuItem(text = { Text("Subir") }, onClick = { menu = false; onUp() })
                if (!isLast) DropdownMenuItem(text = { Text("Bajar") }, onClick = { menu = false; onDown() })
                DropdownMenuItem(text = { Text("Eliminar paso", color = BuddyColor.ErrorRed) }, onClick = { menu = false; onRemove() })
            }
        }
    }
}

/** «Paso N»: qué hace el viajero, cómo, tiempo y costo opcional. Pantalla completa (good-design-rules). */
@Composable
fun HowToGetStepScreen(route: PlaceNav.HowToGetStepRoute, onClose: () -> Unit) {
    HowToGetStepEditor(route.businessName, route.number, route.step, onSave = { route.onSave(it); onClose() }, onClose = onClose)
}

@Composable
internal fun HowToGetStepEditor(businessName: String, number: Int, step: VisitStep?, onSave: (VisitStep) -> Unit, onClose: () -> Unit) {
    var what by remember { mutableStateOf(step?.title.orEmpty()) }
    var mode by remember { mutableStateOf(step?.mode) }
    var minutes by remember { mutableStateOf(step?.minutes?.toString().orEmpty()) }
    var cost by remember { mutableStateOf(H.costText(step?.cost)) }
    val missing = H.stepMissing(what, minutes, cost)
    BusinessScreenFrame(businessName, "Paso $number", "howToGetStepScreen", onClose, bottomBar = {
        DetailBottomBar {
            // Recién abierto un paso nuevo no se regaña: el aviso sale al empezar a escribir.
            if (missing != null && !(what.isEmpty() && step == null)) {
                Text(missing, fontSize = 12.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            PrimaryPill(if (step == null) "Agregar paso" else "Guardar paso", Modifier.fillMaxWidth().testTag("stepSave"),
                        enabled = missing == null, onClick = { onSave(H.step(what, mode, minutes, cost)) })
        }
    }) {
        FieldLabel("¿Qué hace el viajero?") {
            PlainField(what, { what = it.take(H.MaxTitle) }, "Ej.: cruza el puente y sube 50 m",
                       TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900),
                       StepBox(Modifier.fillMaxWidth()).semantics { contentDescription = "Qué hace el viajero" }.testTag("stepWhat"),
                       singleLine = false)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("¿Cómo?")
            ChipFlow(Modifier.testTag("stepModes")) {
                VisitStep.Modes.forEach { (key, label) -> FilterPill(label, mode == key, { mode = if (mode == key) null else key }, outlined = true) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                FieldLabel("Tiempo") {
                    Row(StepBox(Modifier.fillMaxWidth()), verticalAlignment = Alignment.CenterVertically) {
                        PlainField(minutes, { v -> minutes = v.filter { it.isDigit() }.take(3) }, "0",
                                   TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900),
                                   Modifier.weight(1f).semantics { contentDescription = "Minutos" }.testTag("stepMinutes"),
                                   keyboard = KeyboardType.Number)
                        Text("min", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted)
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                FieldLabel("Costo (opcional)") {
                    Row(StepBox(Modifier.fillMaxWidth()), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("S/", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted)
                        PlainField(cost, { v -> cost = v.filter { it.isDigit() || it == '.' || it == ',' }.take(7) }, "—",
                                   TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900),
                                   Modifier.weight(1f).semantics { contentDescription = "Costo en soles" }.testTag("stepCost"),
                                   keyboard = KeyboardType.Decimal)
                    }
                }
            }
        }
    }
}

/** La caja blanca de los campos del paso (iOS field: 48 de alto, radio 16, borde). */
private fun StepBox(modifier: Modifier): Modifier =
    modifier.defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
        .border(1.dp, BuddyColor.BordeChip, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 12.dp)

// ── Lugar turístico ───────────────────────────────────────────────────────

/** Lo guardado del lugar turístico y la entrada (solo para «Así lo verán»). */
internal data class TouristLoad(val draft: L.TouristDraft, val entry: EntryInfo?)

@Composable
internal fun BusinessTouristEditor(
    businessName: String,
    load: suspend () -> TouristLoad,
    save: suspend (L.TouristDraft) -> Unit,
    onClose: () -> Unit,
    onSaved: (String?) -> Unit,
    /** «Cómo llegar» se edita en Ubicación, para cualquier negocio (iOS 5f2a600). */
    onHowToGet: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(L.TouristDraft()) }
    var d by remember { mutableStateOf(L.TouristDraft()) }
    var entry by remember { mutableStateOf<EntryInfo?>(null) }
    var walkText by remember { mutableStateOf("") }
    var customKinds by remember { mutableStateOf(emptyList<String>()) }
    var customBring by remember { mutableStateOf(emptyList<String>()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var writingKind by remember { mutableStateOf(false) }
    var writingBring by remember { mutableStateOf(false) }

    LaunchedEffect(attempt) {
        loading = true
        runCatching { load() }
            .onSuccess { l ->
                loadFailed = false
                saved = l.draft; d = l.draft; entry = l.entry
                walkText = l.draft.walkMinutes?.toString().orEmpty()
                customKinds = listOfNotNull(l.draft.kind).filter { it !in L.kinds }
                customBring = l.draft.bring.filter { it !in L.bringSuggested }
            }
            .onFailure { loadFailed = true }
        loading = false
    }
    val current = L.touristCurrent(d, walkText)

    EditorScaffold(
        businessName, "Lugar turístico", "businessTouristEditor", onClose,
        loading = loading, loadFailed = loadFailed, onRetry = { attempt++ },
        saveEnabled = current != saved && L.touristCanSave(d) && !saving && !loading && !loadFailed, saving = saving,
        hint = if (d.enabled && d.kind == null) "Elige el tipo de lugar." else null,
        onSave = {
            saving = true; error = null
            val c = current
            scope.launch {
                runCatching { save(c) }
                    .onSuccess { saved = c; haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSaved(if (c.enabled) c.kind else null) }
                    .onFailure { error = SaveError }
                saving = false
            }
        },
    ) {
        SwitchCard(d.enabled) { d = d.copy(enabled = it) }
        if (d.enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Tipo de lugar")
                ChipFlow(Modifier.testTag("touristKinds")) {
                    (L.kinds + customKinds).forEach { k -> FilterPill(k, d.kind == k, { d = d.copy(kind = k) }, outlined = true) }
                    FilterPill("+ Otro", false, { writingKind = true }, outlined = true)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionTitle("Datos para la visita", subtitle = "Aparecen como recuadros arriba de tu ficha.")
                FieldLabel("Caminata desde la entrada") {
                    Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .border(1.dp, BuddyColor.BordeChip, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        PlainField(walkText, { v -> walkText = v.filter { it.isDigit() }.take(3) }, "0",
                                   TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900),
                                   Modifier.weight(1f).semantics { contentDescription = "Minutos de caminata" }.testTag("touristWalk"),
                                   keyboard = KeyboardType.Number)
                        Text("min", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted)
                    }
                }
                FieldLabel("Dificultad") {
                    Toggleable(L.difficulties, d.difficulty, "touristDifficulty") { d = d.copy(difficulty = it) }
                }
                FieldLabel("Mejor momento") {
                    Toggleable(L.bestTimes.map { it to it }, d.bestTime, "touristBestTime") { d = d.copy(bestTime = it) }
                }
                FieldLabel("¿Hay señal de celular?") {
                    val sel = d.hasSignal?.let { if (it) "si" else "no" }
                    Toggleable(listOf("si" to "Sí", "no" to "No"), sel, "touristSignal") { v -> d = d.copy(hasSignal = v?.let { it == "si" }) }
                }
            }
            onHowToGet?.let { HowToGetLinkRow("Se edita en Ubicación, para cualquier negocio.", "touristHowToGetLink", it) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Qué llevar", optional = true)
                ChipFlow {
                    (L.bringSuggested + customBring).forEach { t ->
                        FilterPill(t, t in d.bring, { d = d.copy(bring = L.toggle(d.bring, t)) }, outlined = true, check = true)
                    }
                    FilterPill("+ Escribir otro", false, { writingBring = true }, outlined = true)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Aviso de seguridad", optional = true)
                PlainField(d.safetyNote.orEmpty(), { d = d.copy(safetyNote = it.take(200)) }, "Ej.: el sendero se pone resbaloso cuando llueve.",
                           TextStyle(fontSize = 14.sp, color = BuddyColor.Verde900),
                           Modifier.fillMaxWidth().defaultMinSize(minHeight = 72.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                               .border(1.dp, BuddyColor.BordeChip, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 12.dp)
                               .semantics { contentDescription = "Aviso de seguridad" }.testTag("touristSafety"),
                           singleLine = false)
            }
            // En Android la descripción vive en «Información general».
            EditorNote("La entrada se edita en «Entrada» y la descripción en «Información general». Aquí no se repiten.")
            TouristPreview(businessName, current, entry)
        } else {
            UnlocksCard()
            EditorNote("Mientras esté desactivado, apareces como negocio (pin verde). Tu entrada, productos y servicios no cambian.")
        }
        error?.let { Text(it, fontSize = 13.sp, color = BuddyColor.ErrorRed) }
    }
    if (writingKind) TextPrompt("Tipo de lugar", "Por ejemplo: bosque", onDismiss = { writingKind = false }) { t ->
        val k = t.trim()
        if (k.isNotEmpty()) {
            if (k !in L.kinds) customKinds = L.addCustom(customKinds, k)
            d = d.copy(kind = k)
        }
    }
    if (writingBring) TextPrompt("¿Qué más llevar?", "Por ejemplo: linterna", onDismiss = { writingBring = false }) { t ->
        d = d.copy(bring = L.addCustom(d.bring, t))
        if (t.trim() !in L.bringSuggested) customBring = L.addCustom(customBring, t)
    }
}

/** «Mi negocio es un lugar turístico» con su interruptor; borde verde cuando está activado. */
@Composable
private fun SwitchCard(enabled: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
               .then(if (enabled) Modifier.border(2.dp, BuddyColor.Success, RoundedCornerShape(20.dp)) else Modifier)
               .padding(16.dp),
           verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(TouristBg), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Terrain, null, tint = BuddyColor.Terracota600, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Mi negocio es un lugar turístico", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)
                Text(if (enabled) "Activado" else "Desactivado", fontSize = 12.sp,
                     fontWeight = if (enabled) FontWeight.Bold else FontWeight.Normal,
                     color = if (enabled) BuddyColor.Success else BuddyColor.InkMuted)
            }
            Switch(enabled, onChange,
                   colors = SwitchDefaults.colors(checkedTrackColor = BuddyColor.Success),
                   modifier = Modifier.semantics {
                       contentDescription = "Mi negocio es un lugar turístico"
                       stateDescription = if (enabled) "Activado" else "Desactivado"
                   }.testTag("touristSwitch"))
        }
        Text("Actívalo si los viajeros vienen a conocer el lugar, no solo a comprar. Por ejemplo, un mirador, una catarata o un sendero dentro de tu terreno.",
             fontSize = 13.sp, lineHeight = 18.sp, color = BuddyColor.InkMuted)
    }
}

/** Lo que se puede completar al activarlo. «Cómo llegar» ya no está aquí: vive en Ubicación. */
@Composable
private fun UnlocksCard() {
    Column(Modifier.fillMaxWidth().dashed(20.dp, BuddyColor.BordeChip).padding(16.dp).testTag("touristUnlocks"),
           verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Al activarlo podrás completar:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
        listOf("Tipo de lugar", "Caminata, dificultad y mejor momento", "Qué llevar y avisos de seguridad").forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(6.dp).background(BuddyColor.BordeChip, CircleShape))
                Text(t, fontSize = 14.sp, color = BuddyColor.InkMuted)
            }
        }
    }
}

/** «Así lo verán»: el título de la ficha y los cuatro recuadros, con «—» lo que falta. */
@Composable
private fun TouristPreview(businessName: String, c: L.TouristDraft, entry: EntryInfo?) {
    val facts = listOf(
        Triple(Icons.Outlined.ConfirmationNumber, "Entrada", L.entryFactText(entry)),
        Triple(Icons.AutoMirrored.Outlined.DirectionsWalk, "Caminata", c.walkMinutes?.let { "$it min" } ?: "—"),
        Triple(Icons.Outlined.Terrain, "Dificultad", c.difficulty?.let { com.buddy.app.features.place.TouristPlaceLogic.difficultyLabel(it) } ?: "—"),
        Triple(Icons.Outlined.WbSunny, "Mejor momento", c.bestTime ?: "—"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PreviewEyebrow()
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(14.dp).testTag("touristPreview"),
               verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("LUGAR TURÍSTICO · ${(c.kind ?: "[tipo]").uppercase(java.util.Locale("es", "PE"))}", fontSize = 11.sp,
                     fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600)
                Text(businessName, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)
            }
            facts.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (icon, label, value) -> PreviewFact(icon, label, value, Modifier.weight(1f)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(12.dp).background(TouristPin, CircleShape))
                Text("En el mapa, con pin de lugar turístico", fontSize = 12.sp, color = BuddyColor.InkMuted)
            }
        }
    }
}

@Composable
private fun PreviewFact(icon: ImageVector, label: String, value: String, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(BuddyColor.Lienzo).padding(10.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = BuddyColor.Verde900, modifier = Modifier.size(17.dp))
        Column {
            Text(label, fontSize = 11.sp, color = BuddyColor.InkMuted)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, maxLines = 1,
                 overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Segmentado que se puede dejar sin elegir: tocar la opción elegida la quita (iOS). */
@Composable
private fun Toggleable(options: List<Pair<String, String>>, selected: String?, tag: String, onChange: (String?) -> Unit) {
    SegmentedTabs(options.map { SegmentOption(it.first, it.second) }, selected.orEmpty(),
                  { id -> onChange(if (id == selected) null else id) }, Modifier.fillMaxWidth().testTag(tag))
}

// ── Piezas compartidas ────────────────────────────────────────────────────

/**
 * Encabezado (volver, nombre del negocio, título), contenido con scroll y la barra blanca de
 * «Guardar cambios». Mientras carga, un indicador; si no cargó, «Reintentar» y nada que guardar:
 * así un dato viejo nunca se pisa con el formulario vacío.
 */
@Composable
private fun EditorScaffold(
    businessName: String, title: String, tag: String, onClose: () -> Unit,
    loading: Boolean, loadFailed: Boolean, onRetry: () -> Unit,
    saveEnabled: Boolean, saving: Boolean, hint: String?, onSave: () -> Unit,
    content: @Composable () -> Unit,
) {
    BusinessScreenFrame(businessName, title, tag, onClose, bottomBar = {
        DetailBottomBar {
            hint?.let { Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
            PrimaryPill(if (saving) "Guardando…" else "Guardar cambios", Modifier.fillMaxWidth().testTag("editorSave"),
                        enabled = saveEnabled, onClick = onSave)
        }
    }) {
        when {
            loading -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
            loadFailed -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp)
                                     .testTag("editorLoadError"),
                                 verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("No se pudo cargar lo que guardaste. Revisa tu conexión e inténtalo de nuevo.",
                     fontSize = 14.sp, color = BuddyColor.Verde900)
                PrimaryPill("Reintentar", Modifier.fillMaxWidth(), minHeight = 44.dp, fontSize = 15.sp, onClick = onRetry)
            }
            else -> content()
        }
    }
}

/**
 * La pantalla de una sección de «Mi negocio» (iOS BusinessScreenHeader): volver, el nombre del
 * negocio, el título y lo de la sección con scroll; [bottomBar] fija abajo (guardar), si la hay.
 */
@Composable
internal fun BusinessScreenFrame(
    businessName: String, title: String, tag: String, onClose: () -> Unit,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = if (bottomBar == null) WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp
    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).testTag(tag)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                   .padding(horizontal = 20.dp).padding(top = top + 8.dp, bottom = 24.dp + bottom),
               verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircleBackButton(onClick = onClose, label = "Volver")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Eyebrow(businessName)
                    Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp,
                         color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
                }
            }
            content()
        }
        bottomBar?.invoke()
    }
}

@Composable
private fun SectionTitle(title: String, optional: Boolean = false, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(buildAnnotatedString {
            append(title)
            if (optional) withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = BuddyColor.InkMuted)) { append(" (opcional)") }
        }, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
        subtitle?.let { Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted) }
    }
}

@Composable
private fun FieldLabel(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

/** Nota verde con «i». */
@Composable
private fun EditorNote(text: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(NoteBg).padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.Info, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 13.sp, lineHeight = 18.sp, color = BuddyColor.Verde900)
    }
}

@Composable
private fun PreviewEyebrow() {
    Text("ASÍ LO VERÁN", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600)
}

/** «+ Agregar …» con borde punteado. */
@Composable
private fun DashedAddButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().height(46.dp).clip(CircleShape).dashed(23.dp, BuddyColor.BordeChip).pressable(onClick)
            .semantics(mergeDescendants = true) { role = Role.Button },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
    }
}

/** «⋯» de 32 en un área de 48. */
@Composable
private fun MoreButton(label: String, onClick: () -> Unit) {
    Box(Modifier.size(32.dp).clip(CircleShape).background(BuddyColor.Lienzo)
            .pressable(onClick)
            .semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.MoreHoriz, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
    }
}

/** Campo sin caja (la caja la pone quien lo usa) con su texto de ejemplo. */
@Composable
private fun PlainField(
    value: String, onChange: (String) -> Unit, placeholder: String, style: TextStyle, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true,
) {
    BasicTextField(value, onChange, modifier, textStyle = style, singleLine = singleLine,
                   keyboardOptions = KeyboardOptions(keyboardType = keyboard), cursorBrush = SolidColor(BuddyColor.Verde900),
                   decorationBox = { inner ->
                       Box(contentAlignment = if (style.textAlign == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart) {
                           if (value.isEmpty()) Text(placeholder, style = style.copy(color = BuddyColor.InkFaint, fontWeight = FontWeight.Normal))
                           inner()
                       }
                   })
}

/** El «Escribir otro» de iOS (alerta con un campo). */
@Composable
private fun TextPrompt(title: String, placeholder: String, onDismiss: () -> Unit, maxLength: Int = 40, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(text, { text = it.take(maxLength) }, singleLine = true, placeholder = { Text(placeholder) },
                              modifier = Modifier.fillMaxWidth().testTag("promptField"))
        },
        confirmButton = { TextButton(onClick = { onAdd(text); onDismiss() }, enabled = text.isNotBlank()) { Text("Agregar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
