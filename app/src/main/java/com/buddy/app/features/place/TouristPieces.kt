package com.buddy.app.features.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.features.home.inicio.pressable

// Secciones del lugar turístico (iOS TouristPlaceView y, para un negocio que también es lugar
// turístico, TouristFactsGrid / TouristHowToGet / TouristBring / TouristDivider, Keyla 3 Dic
// 2026). Un solo dibujo para las dos fichas.

/** Colores del tablero «Lugar turístico» que no son del sistema de diseño. */
internal object TouristTone {
    val FreeBg = Color(0xFFE3ECE4)
    val StepLine = Color(0xFFE4E2DA)
    val EndPin = Color(0xFFC8642F)
    val SafetyBg = Color(0xFFFBEFE6)
    val SafetyIcon = Color(0xFF8F4318)
    val SafetyText = Color(0xFF6E3412)
    val FeeBg = Color(0xFFFBE7DA)
    val FeeText = Color(0xFF8A3F14)
    val DividerText = Color(0xFFA8521F)
    val DividerLine = Color(0xFFDAD8CF)
}

/**
 * Entrada, caminata, dificultad y mejor momento en dos columnas de recuadros blancos.
 * [entryText]: la entrada del negocio cuando la ficha es de un negocio (una sola fuente).
 */
@Composable
internal fun TouristFactsGrid(v: VisitInfo, entryText: String? = null) {
    val facts = listOfNotNull(
        (entryText ?: v.entryFee)?.let { Triple("Entrada", it, Icons.Outlined.ConfirmationNumber) },
        v.walkMinutes?.let { Triple("Caminata", "$it min", Icons.AutoMirrored.Outlined.DirectionsWalk) },
        v.difficulty?.let { Triple("Dificultad", TouristPlaceLogic.difficultyLabel(it), Icons.Outlined.Terrain) },
        v.bestTime?.let { Triple("Mejor momento", it, Icons.Outlined.WbSunny) },
    )
    if (facts.isEmpty()) return
    // La entrada gratis va en verde.
    val free = if (entryText != null) entryText == "Gratis" else v.isFree
    Column(Modifier.testTag("touristFacts"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        facts.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value, icon) ->
                    FactCell(label, value, icon, green = label == "Entrada" && free, modifier = Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FactCell(label: String, value: String, icon: ImageVector, green: Boolean, modifier: Modifier) {
    Row(
        modifier.fillMaxHeight().defaultMinSize(minHeight = 68.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
            .padding(12.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, fontSize = 12.sp, color = BuddyColor.InkMuted)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 19.sp,
                 color = if (green) BuddyColor.Success else BuddyColor.Verde900)
        }
    }
}

/**
 * Nota verde de entrada gratis. Si algún negocio de «Cerca de aquí» cobra su propia entrada,
 * lo dice y «Ver cuáles» baja a esa sección (Keyla, 3 Dic 2026).
 */
@Composable
internal fun FreeEntryNote(someNearbyCharge: Boolean, onSeeWhich: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TouristTone.FreeBg).padding(16.dp)
            .testTag("touristFreeNote"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.Check, null, tint = BuddyColor.Success, modifier = Modifier.padding(top = 2.dp).size(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Este lugar es gratis y de libre acceso", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            if (someNearbyCharge) {
                Text("Algunos negocios de los alrededores cobran su propia entrada. Son opcionales: no tienes que pagarles para llegar aquí.",
                     fontSize = 14.sp, color = BuddyColor.Ink, lineHeight = 19.sp)
                Text("Ver cuáles", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                     textDecoration = TextDecoration.Underline,
                     modifier = Modifier.defaultMinSize(minHeight = 32.dp).pressable(onSeeWhich)
                         .semantics { role = Role.Button }.padding(top = 4.dp).testTag("touristSeeWhich"))
            }
        }
    }
}

/**
 * «Cómo llegar»: pasos numerados unidos por una línea y, al final, el lugar con su referencia,
 * si hay señal de celular y (en un negocio) el mapa pequeño que abre el mapa con el lugar
 * elegido. Debajo, «¿Necesitas transporte?» si hay transporte en Buddy.
 *
 * [signalAnswer]: «Hay señal de celular: sí/no» (ficha del negocio) o «Hay / No hay señal de
 * celular» (ficha turística), como en iOS.
 */
@Composable
internal fun TouristHowToGet(
    v: VisitInfo,
    placeName: String,
    eyebrow: String? = null,
    signalAnswer: Boolean = true,
    reference: String? = null,
    mapCard: ApiPlaceCard? = null,
    onMap: () -> Unit = {},
    onTransport: (() -> Unit)? = null,
    /** «Así lo verán» del editor del dueño muestra la tarjeta sin el título (iOS showsTitle). */
    showsTitle: Boolean = true,
) {
    if (v.steps.isEmpty() && v.hasSignal == null && mapCard == null) return
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (showsTitle) PlaceSectionTitle("Cómo llegar", eyebrow = eyebrow)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp)
                   .testTag("touristHowToGet")) {
            // «Desde Plaza de Villa Rica» arriba de los pasos (iOS, 4 Dic 2026).
            v.startPoint?.trim()?.takeIf { it.isNotEmpty() && v.steps.isNotEmpty() }?.let { start ->
                Text("Desde $start", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted,
                     modifier = Modifier.padding(bottom = 10.dp).testTag("howToGetStart"))
            }
            v.steps.forEachIndexed { i, s ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.width(28.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally,
                           verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(28.dp).background(BuddyColor.Verde900, CircleShape), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                        Box(Modifier.width(2.dp).weight(1f).background(TouristTone.StepLine))
                    }
                    Column(Modifier.weight(1f).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                        s.summary?.let { Text(it, fontSize = 13.sp, color = BuddyColor.InkMuted, lineHeight = 17.sp) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp).background(TouristTone.EndPin, CircleShape), contentAlignment = Alignment.Center) {
                    BuddyIcon(BuddyIconName.Distancia, size = 14.dp, color = Color.White, duotone = false)
                }
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(placeName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                    reference?.trim()?.takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 13.sp, color = BuddyColor.InkMuted) }
                    v.hasSignal?.let { sig ->
                        val text = if (signalAnswer) "Hay señal de celular: ${if (sig) "sí" else "no"}"
                                   else if (sig) "Hay señal de celular" else "No hay señal de celular"
                        Text(text, fontSize = 13.sp, color = BuddyColor.InkMuted, modifier = Modifier.testTag("touristSignal"))
                    }
                }
                if (mapCard?.lat != null && mapCard.lng != null) {
                    // Mapa pequeño junto al último paso: tocarlo abre el mapa con el lugar elegido.
                    Box(Modifier.size(84.dp).clip(RoundedCornerShape(14.dp))) {
                        SmallPinMap(mapCard, Modifier.fillMaxSize())
                        // Encima del mapa: el toque es de la ficha, no del mapa.
                        Box(Modifier.fillMaxSize().pressable(onMap)
                                .semantics { contentDescription = "Ver en el mapa"; role = Role.Button }.testTag("touristSmallMap"))
                    }
                }
            }
            onTransport?.let { TransportRow(it, Modifier.padding(top = 16.dp)) }
        }
    }
}

/** «¿Necesitas transporte?»: abre los servicios de transporte de Buddy. */
@Composable
internal fun TransportRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BuddyColor.Hueso).pressable(onClick)
            .padding(14.dp).semantics(mergeDescendants = true) { role = Role.Button }.testTag("touristTransport"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BuddyIcon(BuddyIconName.Transporte, size = 22.dp, color = BuddyColor.Verde900)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("¿Necesitas transporte?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
            Text("Ve servicios de transporte en Buddy", fontSize = 13.sp, color = BuddyColor.InkMuted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(20.dp))
    }
}

/** «Qué llevar» y la nota de cuidado. */
@Composable
internal fun TouristBring(v: VisitInfo) {
    if (v.bring.isEmpty() && v.safetyNote == null) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlaceSectionTitle("Qué llevar")
        if (v.bring.isNotEmpty()) OutlineTags(v.bring)
        v.safetyNote?.let { note ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TouristTone.SafetyBg)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.WarningAmber, null, tint = TouristTone.SafetyIcon, modifier = Modifier.size(18.dp))
                Text(note, fontSize = 13.sp, color = TouristTone.SafetyText, lineHeight = 18.sp)
            }
        }
    }
}

/** Separador con antetítulo («TU VISITA», «DEL NEGOCIO»); TalkBack lo salta. */
@Composable
internal fun TouristDivider(text: String) {
    // La sección siguiente queda más cerca del separador (iOS padding bottom -14).
    Row(Modifier.fillMaxWidth().semantics { invisibleToUser() }.pullUpNext(14),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = TouristTone.DividerText)
        Box(Modifier.weight(1f).height(1.dp).background(TouristTone.DividerLine))
    }
}

/** Ocupa [dp] menos de alto: lo que viene después sube (iOS .padding(.bottom, -n)). */
private fun Modifier.pullUpNext(dp: Int): Modifier = this.layout { m, c ->
    val p = m.measure(c)
    val px = dp.dp.roundToPx()
    layout(p.width, (p.height - px).coerceAtLeast(0)) { p.place(0, 0) }
}
