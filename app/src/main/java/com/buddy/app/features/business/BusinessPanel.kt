package com.buddy.app.features.business

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.LocationPin
import com.buddy.app.features.profile.dashed
import com.buddy.app.features.business.BusinessPanelLogic as P

// «Negocio · Panel de mi negocio» (iOS BusinessProfileEditor.businessBody, Keyla 2 Dic 2026): la
// «TU FICHA» con el paso que sigue, una fila por sección (cada una abre su pantalla) y el WhatsApp privado.

private val WarmTint = Color(0xFF8F4318)
private val WarmIconBg = Color(0xFFF6DDCB)
private val WarmRowBg = Color(0xFFFBF3EC)
private val FichaAccent = Color(0xFFE8894E)
private val FichaHint = Color(0xFFD5DDD8)

@Composable
internal fun BusinessPanel(
    s: BusinessHomeViewModel.State,
    isLinked: Boolean,
    onShowProducts: () -> Unit,
    onOpenSection: (BusinessSection) -> Unit,
    onOpenHours: (FarmSpot) -> Unit,
    onEditEntry: () -> Unit,
    onEditTourist: () -> Unit,
    businessName: String = "",
    /** «Quitar negocio» al final del panel (iOS, Keyla 4 Dic 2026); null = sin el botón. */
    onRemoveBusiness: (() -> Unit)? = null,
) {
    val main = s.categories?.main
    val items = P.checklist(
        hasLocations = s.spots.isNotEmpty(),
        hasCategory = !s.categoriesLoaded || main != null,
        about = s.about, contact = s.contact, isLinked = isLinked, hasProducts = s.products.isNotEmpty(),
        allHaveHours = s.spots.all { s.hours[it.id] != null },
        // La ficha cuenta una foto; la fila «Fotos» pide 3 (iOS).
        hasPhotos = !s.photosLoaded || s.spots.any { s.photos[it.id].orEmpty().isNotEmpty() } || s.phonePhotos.isNotEmpty(),
    )
    Column(Modifier.fillMaxWidth().testTag("businessPanel"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // Mientras cargan productos y ficha no se muestra un paso falso; completa, desaparece.
        if (!s.loading && !s.profileLoading) items.firstOrNull { !it.done }?.let { next ->
            FichaCard(items, onAction = {
                when {
                    next.target == P.Target.Products -> onShowProducts()
                    "horario" in next.label -> s.spots.firstOrNull { s.hours[it.id] == null }?.let(onOpenHours)
                        ?: onOpenSection(P.fichaSection(next.label))
                    else -> onOpenSection(P.fichaSection(next.label))
                }
            })
        }
        PanelRows(s, isLinked, onOpenSection, onOpenHours, onEditEntry, onEditTourist)
        PrivateContactCard(s.contact) { onOpenSection(BusinessSection.Contacto) }
        s.profileSaveError?.let { Text(it, fontSize = 14.sp, color = BuddyColor.ErrorRed) }
        if (onRemoveBusiness != null) RemoveBusinessButton(businessName, s.removingBusiness, s.removeBusinessError, onRemoveBusiness)
    }
}

/**
 * «Quitar negocio» (iOS BusinessProfileEditor, Keyla 4 Dic 2026): pide confirmación y quita el
 * negocio de esta cuenta. El negocio sigue en Apartalo.
 */
@Composable
private fun RemoveBusinessButton(name: String, removing: Boolean, error: String?, onRemove: () -> Unit) {
    val confirm = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        error?.let { Text(it, fontSize = 14.sp, color = BuddyColor.ErrorRed, modifier = Modifier.testTag("removeBusinessError")) }
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                .clickable(enabled = !removing) { confirm.value = true }.semantics { role = Role.Button }.testTag("removeBusiness"),
            contentAlignment = Alignment.Center) {
            Text("Quitar negocio", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                 color = BuddyColor.ErrorRed.copy(alpha = if (removing) 0.4f else 1f))
        }
    }
    if (confirm.value) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm.value = false },
        title = { Text("¿Quitar «${name.ifBlank { "este negocio" }}»?") },
        text = { Text("Deja de verse en tu cuenta y ya no podrás administrarlo desde Buddy.") },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { confirm.value = false; onRemove() },
                                                  modifier = Modifier.testTag("removeBusinessConfirm")) {
                Text("Quitar negocio", color = BuddyColor.ErrorRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm.value = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun FichaCard(items: List<P.Item>, onAction: () -> Unit) {
    val next = items.first { !it.done }
    val done = items.count { it.done }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(BuddyColor.Verde900).padding(18.dp)
               .testTag("fichaCard"),
           verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TU FICHA", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = FichaAccent)
            Spacer(Modifier.weight(1f))
            Text("$done de ${items.size} listos", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                .semantics(mergeDescendants = true) {
                    contentDescription = "Ficha completa: $done de ${items.size}"
                    progressBarRangeInfo = ProgressBarRangeInfo(done.toFloat(), 0f..items.size.toFloat())
                }) {
            Box(Modifier.fillMaxWidth(done / items.size.toFloat()).fillMaxHeight().clip(CircleShape).background(FichaAccent))
        }
        Text(P.fichaHeadline(items).orEmpty(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White,
             modifier = Modifier.testTag("fichaNext"))
        Text(P.fichaHint(next.label), fontSize = 13.sp, color = FichaHint)
        Box(Modifier.height(40.dp).clip(CircleShape).background(Color.White).clickable(onClick = onAction)
                .semantics { role = Role.Button }.padding(horizontal = 16.dp).testTag("fichaButton"),
            contentAlignment = Alignment.Center) {
            Text(P.fichaButton(next.label), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
        }
    }
}

@Composable
private fun PanelRows(
    s: BusinessHomeViewModel.State, isLinked: Boolean, onOpenSection: (BusinessSection) -> Unit,
    onOpenHours: (FarmSpot) -> Unit, onEditEntry: () -> Unit, onEditTourist: () -> Unit,
) {
    val loading = s.profileLoading
    val hasLoc = s.spots.isNotEmpty()
    val main = s.categories?.main
    val hours = s.spots.map { s.hours[it.id] }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).testTag("panelRows")) {
        // La gota de Ubicación queda verde aunque la fila pida atención (iOS).
        PanelRow("Ubicación", if (loading) "Cargando…" else P.locationSummary(s.spots.size, s.spots.firstOrNull()?.let { s.cities[it.id] }),
                 done = hasLoc, required = !loading, tag = "panelUbicacion",
                 icon = { LocationPin(height = 20.dp) }) { onOpenSection(BusinessSection.Ubicacion) }
        Divider()
        PanelRow("Fotos", if (loading) "Cargando…" else P.photosSummary(hasLoc, s.photosLoaded, s.photoCount, s.phonePhotos.size),
                 done = !loading && hasLoc && P.photosDone(s.photosLoaded, s.photoCount),
                 required = !loading && P.photosRequired(hasLoc, s.photosLoaded), tag = "panelFotos",
                 icon = { BuddyIcon(BuddyIconName.Fotos, size = 22.dp, color = it) }) { onOpenSection(BusinessSection.Fotos) }
        Divider()
        PanelRow("Descripción y categoría",
                 P.descriptionSummary(s.catalog.firstOrNull { it.id == main }?.name, s.about),
                 done = P.descriptionDone(s.about, s.categoriesLoaded, main),
                 required = P.descriptionRequired(s.categoriesLoaded, main), tag = "panelDescripcion",
                 icon = { Icon(Icons.AutoMirrored.Outlined.Notes, null, tint = it, modifier = Modifier.size(20.dp)) }) {
            onOpenSection(BusinessSection.Descripcion)
        }
        Divider()
        // Con una sola ubicación, Horario abre su horario; si no, la lista (iOS hoursPanelRow).
        PanelRow("Horario", if (loading) "Cargando…" else P.hoursSummary(hours), done = P.hoursDone(hours), required = false,
                 tag = "panelHorario", icon = { BuddyIcon(BuddyIconName.Horario, size = 22.dp, color = it) }) {
            if (s.spots.size == 1) onOpenHours(s.spots[0]) else onOpenSection(BusinessSection.Horario)
        }
        if (hasLoc) {
            Divider()
            PanelRow("Entrada", OwnerEditorsLogic.entryRowSummary(s.panelEntry), done = s.panelEntry != null, required = false,
                     tag = "panelEntry", icon = { Icon(Icons.Outlined.ConfirmationNumber, null, tint = it, modifier = Modifier.size(20.dp)) },
                     onClick = onEditEntry)
            Divider()
            PanelRow("Lugar turístico", OwnerEditorsLogic.touristRowSummary(s.panelTouristKind), done = s.panelTouristKind != null,
                     required = false, tag = "panelTourist",
                     icon = { Icon(Icons.Outlined.Terrain, null, tint = it, modifier = Modifier.size(20.dp)) }, onClick = onEditTourist)
        }
        if (isLinked) {
            val visitor = P.visitorSummary(s.details)
            Divider()
            PanelRow("Para el visitante", visitor ?: "Formas de pago y quién atiende", done = visitor != null, required = false,
                     tag = "panelVisitante", icon = { BuddyIcon(BuddyIconName.Yo, size = 22.dp, color = it) }) {
                onOpenSection(BusinessSection.Visitante)
            }
            val tags = s.details?.tags.orEmpty()
            Divider()
            PanelRow("Etiquetas", P.tagsSummary(tags), done = tags.isNotEmpty(), required = false, tag = "panelEtiquetas",
                     icon = { Icon(Icons.Outlined.LocalOffer, null, tint = it, modifier = Modifier.size(20.dp)) }) {
                onOpenSection(BusinessSection.Etiquetas)
            }
        }
    }
}

@Composable
private fun Divider() = HorizontalDivider(thickness = 1.dp, color = BuddyColor.LineaSuave)

/**
 * Una fila del panel (iOS panelRowLabel). Pide atención cuando es obligatoria y falta: fondo
 * cálido y «Obligatorio»; lista, un check verde; si no, la flecha.
 */
@Composable
private fun PanelRow(title: String, summary: String, done: Boolean, required: Boolean, tag: String,
                     icon: @Composable (Color) -> Unit, onClick: () -> Unit) {
    val warm = required && !done
    Row(Modifier.fillMaxWidth().background(if (warm) WarmRowBg else Color.Transparent).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.Button }.padding(horizontal = 16.dp, vertical = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (warm) WarmIconBg else BuddyColor.PaleSage),
            contentAlignment = Alignment.Center) { icon(if (warm) WarmTint else BuddyColor.Verde900) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            Text(summary, fontSize = 13.sp, fontWeight = if (warm) FontWeight.SemiBold else FontWeight.Normal,
                 color = if (warm) WarmTint else BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            done -> Icon(Icons.Filled.CheckCircle, "Completo", tint = BuddyColor.Success, modifier = Modifier.size(20.dp))
            warm -> Text("Obligatorio", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White,
                         modifier = Modifier.clip(CircleShape).background(BuddyColor.Terracota600).padding(horizontal = 10.dp, vertical = 5.dp))
            else -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(18.dp))
        }
    }
}

/** «WhatsApp privado» (iOS privateContactCard): solo los 3 últimos dígitos; «Agregar» o «Cambiar». */
@Composable
private fun PrivateContactCard(contact: String, onOpen: () -> Unit) {
    val empty = contact.none(Char::isDigit)
    Row(Modifier.fillMaxWidth().dashed(20.dp).padding(horizontal = 16.dp, vertical = 6.dp).testTag("privateContact"),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.Lock, null, tint = BuddyColor.Verde900, modifier = Modifier.padding(top = 10.dp).size(17.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(P.privateContactTitle(contact), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            Text("Solo lo usamos para avisarte de mensajes nuevos. Los viajeros no lo ven.", fontSize = 12.sp, color = BuddyColor.InkMuted)
        }
        Box(Modifier.heightIn(min = 44.dp).widthIn(min = 44.dp).clickable(onClick = onOpen).semantics { role = Role.Button }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center) {
            Text(if (empty) "Agregar" else "Cambiar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
        }
    }
}

/** Para las pantallas: un recuadro blanco como los de iOS (radio 22, margen 16). */
@Composable
internal fun WhiteCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(16.dp),
           verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
}

/** Un título con ícono dentro de un recuadro (iOS subsection). */
@Composable
internal fun Subsection(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
        }
        content()
    }
}
