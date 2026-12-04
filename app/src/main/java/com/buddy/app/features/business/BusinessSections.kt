package com.buddy.app.features.business

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.features.place.DetailBottomBar
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.PrimaryPill
import com.buddy.app.features.business.BusinessPanelLogic as P

// Las pantallas de cada fila del panel «Mi negocio» (iOS BusinessProfileEditor.sectionBody, 2 Dic 2026).
// Comparten el ViewModel del negocio (el de la pestaña): lo guardado se ve al volver al panel.

private val ChipBorder = Color(0xFFDAD8CF)

/** Mi negocio → una sección. Solo cierra sola si sigue arriba (el dueño pudo volver antes). */
@Composable
fun BusinessSectionScreen(
    route: PlaceNav.BusinessSectionRoute,
    onClose: () -> Unit,
    onOpenPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit,
    vm: BusinessHomeViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsState()
    val farmId = route.farmId
    val me = PlaceNav.Screen.BusinessSection(route)
    val closeIfTop = { if (PlaceNav.stack.lastOrNull() == me) onClose() }
    when (route.section) {
        BusinessSection.Descripcion -> DescriptionSection(route.businessName, s, onClose) { about, main, done ->
            vm.saveDescription(farmId, about, main) { ok -> done(ok); if (ok) closeIfTop() }
        }
        BusinessSection.Contacto -> ContactSection(route.businessName, s.contact, s.profileSaveError, onClose) { c, done ->
            vm.saveContact(farmId, c, done)
        }
        BusinessSection.Visitante, BusinessSection.Etiquetas ->
            DetailsSection(route.section, route.businessName, s.details, s.profileLoading, onClose) { d, done ->
                vm.saveDetails(farmId, d, done)
            }
        BusinessSection.Horario -> HoursListSection(route.businessName, s.spots, s.hours, onClose) { sp ->
            PlaceNav.open(PlaceNav.Screen.BusinessHours(PlaceNav.BusinessHoursRoute(farmId, sp.id, sp.name, route.businessName)))
        }
        BusinessSection.Fotos -> BusinessPhotosSection(route.businessName, s, onClose,
            onAdd = { spot, uris, cover -> vm.addPhotos(farmId, spot, uris, cover) },
            onSetCover = { spot, id -> vm.setCover(farmId, spot, id) },
            onDelete = { spot, id -> vm.deletePhoto(farmId, spot, id) },
            onPhoneToFront = { vm.phonePhotoToFront(farmId, it) },
            onPhoneRemove = { vm.removePhonePhoto(farmId, it) })
        BusinessSection.Ubicacion -> BusinessLocationsSection(farmId, route.businessName, s, vm, onClose, onOpenPlace)
    }
}

// ── Descripción y categoría (iOS editBusinessBody) ───────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DescriptionSection(
    businessName: String, s: BusinessHomeViewModel.State, onClose: () -> Unit,
    onSave: (about: String, main: String?, done: (Boolean) -> Unit) -> Unit,
) {
    var about by remember(s.about) { mutableStateOf(s.about) }
    var main by remember(s.categories) { mutableStateOf(s.categories?.main) }
    var saving by remember { mutableStateOf(false) }
    val changed = about.trim() != s.about || main != s.categories?.main
    BusinessScreenFrame(businessName, "Editar negocio", "descriptionSection", onClose, bottomBar = {
        DetailBottomBar {
            PrimaryPill(if (saving) "Guardando…" else "Guardar cambios", Modifier.fillMaxWidth().testTag("sectionSave"),
                        enabled = changed && !saving) {
                saving = true
                onSave(about.trim(), main) { saving = false }
            }
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BlockTitle("Categoría")
                Text("Así te encuentran en los filtros de Inicio.", fontSize = 12.sp, color = BuddyColor.InkMuted)
            }
            if (s.catalog.isEmpty()) Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } else FlowRow(Modifier.testTag("categoryChips"), horizontalArrangement = Arrangement.spacedBy(8.dp),
                           verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Una sola categoría (iOS): elegirla borra las extra.
                s.catalog.forEach { c -> FilterPill(c.name, selected = main == c.id, onClick = { main = c.id }, height = 36.dp, outlined = true) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BlockTitle("Descripción")
            var focused by remember { mutableStateOf(false) }
            BasicTextField(about, { about = it.take(P.MaxAbout) }, minLines = 4,
                textStyle = TextStyle(fontSize = 15.sp, color = BuddyColor.Verde900), cursorBrush = SolidColor(BuddyColor.Verde900),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                    .border(if (focused) 2.dp else 1.dp, if (focused) BuddyColor.Verde900 else ChipBorder, RoundedCornerShape(16.dp))
                    .onFocusChanged { focused = it.isFocused }.padding(horizontal = 16.dp, vertical = 14.dp)
                    .semantics { contentDescription = "Descripción" }.testTag("aboutField"))
            Row(verticalAlignment = Alignment.Top) {
                Text("Cuenta qué ofreces y qué hace especial tu lugar.", fontSize = 12.sp, color = BuddyColor.InkMuted,
                     modifier = Modifier.weight(1f))
                Text("${about.length} / ${P.MaxAbout}", fontSize = 12.sp,
                     color = if (about.length >= P.MaxAbout) BuddyColor.ErrorRed else BuddyColor.InkMuted)
            }
        }
        s.profileSaveError?.let { ErrorText(it) }
    }
}

// ── WhatsApp privado (iOS sectionBodyRows(.contacto)) ───────────────────────

@Composable
internal fun ContactSection(
    businessName: String, saved: String, error: String?, onClose: () -> Unit,
    onSave: (String, done: (Boolean) -> Unit) -> Unit,
) {
    var contact by remember(saved) { mutableStateOf(saved) }
    var saving by remember { mutableStateOf(false) }
    var savedNote by remember { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current
    LaunchedEffect(savedNote) { if (savedNote > 0) { kotlinx.coroutines.delay(3000); savedNote = 0 } }
    BusinessScreenFrame(businessName, BusinessSection.Contacto.title, "contactSection", onClose) {
        WhiteCard {
            Subsection("Contacto", Icons.Outlined.Phone) {
                CapsuleField(contact, { contact = it }, "WhatsApp, ej. 987654321", tag = "contactField",
                             keyboard = KeyboardType.Phone)
            }
            Text("Solo lo usamos para avisarte de mensajes nuevos. Los viajeros no lo ven.", fontSize = 12.sp, color = BuddyColor.InkMuted)
            if (contact.trim() != saved) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPill("Cancelar", dark = false, Modifier.weight(1f)) { contact = saved; focus.clearFocus() }
                SmallPill(if (saving) "Guardando…" else "Guardar cambios", dark = true, Modifier.weight(1f).testTag("sectionSave")) {
                    if (saving) return@SmallPill
                    saving = true; focus.clearFocus()
                    onSave(contact.trim()) { ok -> saving = false; if (ok) savedNote++ }
                }
            }
            if (savedNote > 0) Text("Cambios guardados.", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Success)
        }
        error?.let { ErrorText(it) }
    }
}

// ── Para el visitante y Etiquetas (iOS visitorDetailsContent) ───────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailsSection(
    section: BusinessSection, businessName: String, saved: VisitorDetails?, loading: Boolean, onClose: () -> Unit,
    onSave: (VisitorDetails, done: (Boolean) -> Unit) -> Unit,
) {
    var draft by remember(saved) { mutableStateOf(saved ?: VisitorDetails()) }
    var saving by remember { mutableStateOf(false) }
    var savedNote by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val changed = P.detailsChanged(saved, draft)
    fun edit(d: VisitorDetails) { draft = d; savedNote = false }
    BusinessScreenFrame(businessName, section.title, if (section == BusinessSection.Visitante) "visitorSection" else "tagsSection",
                        onClose, bottomBar = {
        DetailBottomBar {
            if (savedNote && !changed) Text("Guardado.", fontSize = 12.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth())
            PrimaryPill(if (saving) "Guardando…" else "Guardar cambios", Modifier.fillMaxWidth().testTag("sectionSave"),
                        enabled = changed && !saving) {
                saving = true; error = null
                onSave(draft) { ok -> saving = false; if (ok) savedNote = true else error = "No pudimos guardar. Revisa tu conexión." }
            }
        }
    }) {
        when {
            loading -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
            // Sin lo guardado no se puede comparar: se dice en vez de dejar un botón apagado sin razón.
            saved == null -> WhiteCard(Modifier.testTag("editorLoadError")) {
                Text("No se pudo cargar lo que guardaste. Revisa tu conexión y vuelve a abrir esta pantalla.",
                     fontSize = 14.sp, color = BuddyColor.Verde900)
            }
            section == BusinessSection.Visitante -> WhiteCard {
                Subsection("Formas de pago", Icons.Outlined.CreditCard) {
                    FlowRow(Modifier.testTag("paymentChips"), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        P.paymentOrder.forEach { k ->
                            FilterPill(P.paymentLabel(k), selected = k in draft.payments, height = 36.dp, outlined = true, onClick = {
                                edit(draft.copy(payments = if (k in draft.payments) draft.payments - k else draft.payments + k))
                            })
                        }
                    }
                }
                Subsection("Quién te atiende", Icons.Outlined.Person) {
                    CapsuleField(draft.attendantName, { edit(draft.copy(attendantName = it.take(P.MaxAttendantName))) },
                                 "Nombre, ej. Rosa", tag = "attendantName")
                    CapsuleField(draft.attendantNote, { edit(draft.copy(attendantNote = it.take(P.MaxAttendantNote))) },
                                 "Una línea, ej. Dueña de la finca", tag = "attendantNote")
                    Text("Cuánto tardas en responder se calcula solo, con tus chats.", fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
            }
            else -> WhiteCard {
                Subsection("Etiquetas", Icons.Outlined.LocalOffer) {
                    Text("Lo que te distingue, ej. «Café de la zona», «Miel». Hasta ${P.MaxTags}.", fontSize = 12.sp, color = BuddyColor.InkMuted)
                    if (draft.tags.isNotEmpty()) FlowRow(Modifier.testTag("tagChips"), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                         verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        draft.tags.forEach { t ->
                            Row(Modifier.height(32.dp).clip(CircleShape).background(BuddyColor.PaleSage)
                                    .clickable { edit(draft.copy(tags = draft.tags - t)) }
                                    .semantics(mergeDescendants = true) { contentDescription = "Quitar $t"; role = Role.Button }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(t, fontSize = 14.sp, color = BuddyColor.Verde900)
                                Icon(Icons.Filled.Close, null, tint = BuddyColor.Verde900, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                    if (draft.tags.size < P.MaxTags) {
                        var text by remember { mutableStateOf("") }
                        val add = { edit(draft.copy(tags = P.addTag(draft.tags, text))); text = "" }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CapsuleField(text, { text = it.take(P.MaxTagLength) }, "Nueva etiqueta", Modifier.weight(1f), tag = "tagField",
                                         imeAction = ImeAction.Done, onDone = add)
                            SmallPill("Agregar", dark = false, Modifier.testTag("tagAdd"), onClick = add)
                        }
                    }
                }
            }
        }
        error?.let { ErrorText(it) }
    }
}

// ── Horario: la lista (varias ubicaciones) y el editor de una ───────────────

@Composable
internal fun HoursListSection(
    businessName: String, spots: List<FarmSpot>, hours: Map<String, List<DayHours>>, onClose: () -> Unit,
    onOpen: (FarmSpot) -> Unit,
) {
    BusinessScreenFrame(businessName, BusinessSection.Horario.title, "hoursListSection", onClose) {
        WhiteCard {
            if (spots.isEmpty()) Text("Agrega una ubicación para poner su horario.", fontSize = 14.sp, color = BuddyColor.InkMuted)
            spots.forEachIndexed { i, sp ->
                if (i > 0) HorizontalDivider(color = BuddyColor.Hairline)
                val h = hours[sp.id]
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onOpen(sp) }.semantics(mergeDescendants = true) {}
                        .testTag("hoursRow"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(sp.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                        // Sin horario no se muestra nada, como en la lista de ubicaciones (iOS, 4 Dic 2026).
                        if (h != null) Text(HoursSummary.text(h), fontSize = 14.sp, color = BuddyColor.InkMuted)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** El horario de una ubicación desde el panel o la lista (iOS locationBody). */
@Composable
fun BusinessHoursScreen(route: PlaceNav.BusinessHoursRoute, onClose: () -> Unit, vm: BusinessHomeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsState()
    BusinessHoursEditor(
        eyebrow = if (s.spots.size > 1) route.spotName else route.businessName,
        saved = s.hours[route.spotId], onClose = onClose,
    ) { hours, done -> vm.saveHours(route.farmId, route.spotId, hours, done) }
}

@Composable
internal fun BusinessHoursEditor(
    eyebrow: String, saved: List<DayHours>?, onClose: () -> Unit,
    onSave: (List<DayHours>, done: (Boolean) -> Unit) -> Unit,
) {
    val start = remember { (saved ?: DayHours.defaults()).sortedBy { it.day } }
    val draft = remember { mutableStateListOf<DayHours>().apply { addAll(start) } }
    var preset by remember { mutableStateOf(P.detectPreset(start)) }
    val firstOpen = start.firstOrNull { it.open }
    var from by remember { mutableIntStateOf(firstOpen?.from ?: 8 * 60) }
    var to by remember { mutableIntStateOf(firstOpen?.to ?: 18 * 60) }
    var saving by remember { mutableStateOf(false) }
    var savedOnce by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    fun apply() { draft.clear(); draft.addAll(P.applyPreset(preset, from, to)) }
    fun pickTime(current: Int, set: (Int) -> Unit) {
        android.app.TimePickerDialog(ctx, { _, h, m -> set(h * 60 + m) }, current / 60, current % 60, false).show()
    }
    BusinessScreenFrame(eyebrow, "Horario de atención", "hoursEditor", onClose, bottomBar = {
        DetailBottomBar {
            Text(P.hoursNote(savedOnce, saved != null), fontSize = 12.sp, textAlign = TextAlign.Center,
                 color = if (!savedOnce && saved == null) BuddyColor.Terracota600 else BuddyColor.InkMuted,
                 modifier = Modifier.fillMaxWidth().testTag("hoursNote"))
            PrimaryPill(if (saving) "Guardando…" else "Guardar cambios", Modifier.fillMaxWidth().testTag("sectionSave"), enabled = !saving) {
                error = P.hoursError(draft)
                if (error != null) return@PrimaryPill
                saving = true
                onSave(draft.toList()) { ok ->
                    saving = false
                    if (ok) savedOnce = true else error = "No pudimos publicar el horario. Revisa tu conexión."
                }
            }
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BlockTitle("¿Cuándo atiendes?")
            // Los tres del mismo ancho, en una línea (iOS: 13 semibold, alto 38).
            Row(Modifier.fillMaxWidth().testTag("hoursPresets"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                P.Preset.entries.forEach { p ->
                    val on = preset == p
                    Box(Modifier.weight(1f).height(38.dp).clip(CircleShape).background(if (on) BuddyColor.Verde900 else Color.White)
                            .clickable { preset = p; if (p != P.Preset.Personalizado) apply() }
                            .semantics { role = Role.Button; selected = on }.padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center) {
                        Text(p.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                             color = if (on) Color.White else BuddyColor.Verde900)
                    }
                }
            }
            if (preset != P.Preset.Personalizado) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeBox("Abre", from, Modifier.weight(1f)) { pickTime(from) { from = it; apply() } }
                TimeBox("Cierra", to, Modifier.weight(1f)) { pickTime(to) { to = it; apply() } }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                BlockTitle("Por día")
                Spacer(Modifier.weight(1f))
                Text("Apaga los días que no abres", fontSize = 12.sp, color = BuddyColor.InkMuted)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)) {
                draft.forEachIndexed { i, d ->
                    val name = DayHours.names[d.day]
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).testTag("day${d.day}"),
                           verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, modifier = Modifier.width(92.dp))
                            Text(if (d.open) "${HoursSummary.time(d.from)} – ${HoursSummary.time(d.to)}" else "Cerrado",
                                 fontSize = 14.sp, color = BuddyColor.InkMuted, modifier = Modifier.weight(1f))
                            Switch(d.open, { on -> draft[i] = d.copy(open = on); preset = P.Preset.Personalizado },
                                   colors = SwitchDefaults.colors(checkedTrackColor = BuddyColor.Success),
                                   modifier = Modifier.semantics { contentDescription = "$name abierto" })
                        }
                        if (preset == P.Preset.Personalizado && d.open) Row(verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("De", fontSize = 12.sp, color = BuddyColor.InkMuted)
                            TimeChip(d.from, "$name abre") { pickTime(d.from) { m -> draft[i] = draft[i].copy(from = m) } }
                            Text("a", fontSize = 12.sp, color = BuddyColor.InkMuted)
                            TimeChip(d.to, "$name cierra") { pickTime(d.to) { m -> draft[i] = draft[i].copy(to = m) } }
                        }
                    }
                    if (d.day < 6) HorizontalDivider(thickness = 1.dp, color = BuddyColor.LineaSuave)
                }
            }
        }
        error?.let { ErrorText(it, Modifier.testTag("hoursError")) }
    }
}

@Composable
private fun TimeBox(label: String, minutes: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick)
               .semantics(mergeDescendants = true) { role = Role.Button }.padding(horizontal = 14.dp, vertical = 10.dp),
           verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 12.sp, color = BuddyColor.InkMuted)
        Text(HoursSummary.time(minutes), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
    }
}

@Composable
private fun TimeChip(minutes: Int, label: String, onClick: () -> Unit) {
    Text(HoursSummary.time(minutes), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
         modifier = Modifier.clip(CircleShape).background(BuddyColor.Lienzo).clickable(onClick = onClick)
             .semantics { contentDescription = label; role = Role.Button }.padding(horizontal = 12.dp, vertical = 8.dp))
}

// ── Piezas comunes de las secciones ─────────────────────────────────────────

@Composable
internal fun BlockTitle(text: String) =
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)

@Composable
internal fun ErrorText(text: String, modifier: Modifier = Modifier) =
    Text(text, fontSize = 14.sp, color = BuddyColor.ErrorRed, modifier = modifier)

/** Un campo de una línea en píldora (iOS: fondo canvas, alto 44). */
@Composable
internal fun CapsuleField(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, tag: String,
    keyboard: KeyboardType = KeyboardType.Text, imeAction: ImeAction = ImeAction.Default, onDone: (() -> Unit)? = null,
) {
    BasicTextField(value, onChange, singleLine = true,
        textStyle = TextStyle(fontSize = 16.sp, color = BuddyColor.Verde900), cursorBrush = SolidColor(BuddyColor.Verde900),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(BuddyColor.Canvas)
            .semantics { contentDescription = placeholder }.testTag(tag),
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, fontSize = 16.sp, color = BuddyColor.InkFaint)
                inner()
            }
        })
}

/** Botón de 44 en píldora: verde lleno o salvia (Cancelar, Agregar). */
@Composable
internal fun SmallPill(text: String, dark: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.height(44.dp).clip(CircleShape).background(if (dark) BuddyColor.Verde900 else BuddyColor.SageTint)
            .clickable(onClick = onClick).semantics { role = Role.Button }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color.White else BuddyColor.Verde900)
    }
}
