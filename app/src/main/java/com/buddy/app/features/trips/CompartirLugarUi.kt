package com.buddy.app.features.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Place
import com.buddy.app.features.home.data.ApiNearbySpot
import com.buddy.app.features.home.data.ApiSpotCategoryRef
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.buddy.app.core.data.model.ApiPlaceResult
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.Spacing
import com.buddy.app.core.designsystem.components.BuddyCard
import com.buddy.app.core.designsystem.components.BuddyGroupedRow
import com.buddy.app.core.designsystem.components.BuddyTextField

// Fase 2 de "Buddy Community Places": el CTA en Tu Trip para que un buddy
// aprobado documente un lugar suelto, sin que eso toque su trip personal —
// reutiliza TripsViewModel.shareCurrentLocation/shareSearchResult
// (createJourney con attachToTrip=false) y el mismo editor Memoir del flujo
// normal. Espejo 1:1 de CompartirLugarView.swift. Deliberadamente discreta:
// si el uso confirma la idea, se le da más protagonismo en una segunda versión.

@Composable
fun CompartirLugarCard(onTap: () -> Unit, modifier: Modifier = Modifier) {
    BuddyCard(modifier = modifier, onClick = onTap) {
        Text("¿ERES BUDDY?", style = BuddyType.Eyebrow, color = BuddyColor.InkMuted)
        Spacer(Modifier.height(Spacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🌍", style = BuddyType.Headline) // 🌍
            Spacer(Modifier.width(Spacing.sm))
            Text("Compartir un lugar", style = BuddyType.Headline, color = BuddyColor.Ink)
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            "Ayuda a futuros viajeros compartiendo fotos de un lugar que conoces.",
            style = BuddyType.Footnote,
            color = BuddyColor.InkMuted,
        )
        Spacer(Modifier.height(Spacing.sm))
        Text("Compartir", style = BuddyType.FootnoteBold, color = BuddyColor.Brand)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompartirLugarSheet(
    step: ShareLugarStep,
    /** Spots curados a la redonda. SON las opciones del primer paso: si la fila
     *  ya dice el nombre del local, tocarla ES la elección — una segunda
     *  pantalla preguntando "¿en cuál estás?" repetiría lo que esa fila ya
     *  respondió. */
    nearbySpots: List<ApiNearbySpot>,
    isPrefetchingNearby: Boolean,
    /** Dónde está el buddy: el mapa de "Buscar en el mapa" nace centrado ahí. */
    userLat: Double?,
    userLng: Double?,
    categories: List<ApiSpotCategoryRef>,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onStep: (ShareLugarStep) -> Unit,
    onPickSpot: (ApiNearbySpot) -> Unit,
    onPropose: (nombre: String, categoriaId: String?) -> Unit,
    /** Un lugar nuevo en el punto que el buddy marcó en el mapa. */
    onProposeAt: (nombre: String, categoriaId: String?, lat: Double, lng: Double) -> Unit,
    /** Desde «Recomendar un lugar» (iOS onDraft): el mapa solo elige, nada se publica
     *  aquí, y se dibuja encima del formulario, sin ventana aparte. */
    enFormulario: Boolean = false,
) {
    // El mapa es una pantalla completa, no un paso más dentro de la hoja: una
    // hoja a media altura deja el mapa sin espacio para moverse.
    if (step == ShareLugarStep.Map && enFormulario) {
        androidx.activity.compose.BackHandler { onStep(ShareLugarStep.Choose) }
        // pointerInput: los toques no pasan al formulario de abajo.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
            com.buddy.app.features.trips.map.ElegirLugarEnMapa(
                initialLat = userLat,
                initialLng = userLng,
                categories = categories,
                isSubmitting = isSubmitting,
                errorMessage = errorMessage,
                onBack = { onStep(ShareLugarStep.Choose) },
                onPickSpot = onPickSpot,
                onProposeAt = onProposeAt,
                proposeTitle = "Sugerir este lugar",
                newEyebrow = "¿NO ESTÁ EN BUDDY? SUGIÉRELO",
            )
        }
        return
    }
    if (step == ShareLugarStep.Map) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { onStep(ShareLugarStep.Choose) },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            com.buddy.app.features.trips.map.ElegirLugarEnMapa(
                initialLat = userLat,
                initialLng = userLng,
                categories = categories,
                isSubmitting = isSubmitting,
                errorMessage = errorMessage,
                onBack = { onStep(ShareLugarStep.Choose) },
                onPickSpot = onPickSpot,
                onProposeAt = onProposeAt,
            )
        }
        return
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = Spacing.edge).padding(bottom = Spacing.lg)) {
            Text("Recomendar un lugar", style = BuddyType.Title3, color = BuddyColor.Ink)
            Spacer(Modifier.height(Spacing.md))

            when (step) {
                ShareLugarStep.Choose -> {
                    // Pregunta en positivo y la tarjeta de "Cerca de ti" (iOS, 25 Nov 2026).
                    Text("¿Qué lugar te encantó?", style = BuddyType.Title3, color = BuddyColor.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text("Recomienda un sitio donde tuviste una buena experiencia.",
                         style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                    Spacer(Modifier.height(Spacing.md))
                    if (nearbySpots.isNotEmpty()) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            nearbySpots.take(5).forEach { spot ->
                                Box(Modifier.clickable(enabled = !isSubmitting) { onPickSpot(spot) }) {
                                    com.buddy.app.features.home.inicio.PlaceCard(
                                        card = com.buddy.app.core.data.model.ApiPlaceCard(
                                            id = spot.id, name = spot.name,
                                            destinationId = spot.destinationId,
                                            destinationName = spot.destination?.name,
                                            lat = spot.lat, lng = spot.lng,
                                            distanceMeters = spot.distanceMeters,
                                            coverUrl = spot.coverUrl, status = spot.status,
                                        ),
                                        large = false, tall = true, showsDistance = true,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(Spacing.md))
                    }
                    optionRow(
                        icon = Icons.Filled.Map,
                        title = "Buscar en el mapa",
                        subtitle = "elige un punto o un lugar existente",
                        isLoading = false,
                        enabled = !isSubmitting,
                        onClick = { onStep(ShareLugarStep.Map) },
                    )
                }

                // El paso Map no se dibuja aquí: es pantalla completa (arriba).
                ShareLugarStep.Map -> Unit

                // Sin spots cerca: el buddy NOMBRA el lugar. Queda pendiente de
                // aprobación en el admin, pero puede documentarlo desde ya.
                ShareLugarStep.Propose -> {
                    var nombre by remember { mutableStateOf("") }
                    var categoriaId by remember { mutableStateOf<String?>(null) }

                    Text("NO ENCONTRAMOS ESTE LUGAR", style = BuddyType.Eyebrow, color = BuddyColor.InkMuted)
                    Spacer(Modifier.height(Spacing.sm))
                    Text("¿Cómo se llama?", style = BuddyType.Title3, color = BuddyColor.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Escríbelo y lo agregamos al mapa de la comunidad después de revisarlo.",
                        style = BuddyType.Footnote, color = BuddyColor.InkMuted,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    BuddyTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        placeholder = "Ej. Cafetería Rosal",
                        // Todo el ancho: sin esto el campo quedaba en el
                        // ancho mínimo de Material, la mitad de la pantalla.
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // La categoría la elige quien está viendo el local, así la
                    // propuesta llega clasificada al admin en vez de tener que
                    // adivinarla.
                    if (categories.isNotEmpty()) {
                        Spacer(Modifier.height(Spacing.md))
                        Text("¿QUÉ TIPO DE LUGAR ES?", style = BuddyType.Eyebrow, color = BuddyColor.InkMuted)
                        Spacer(Modifier.height(Spacing.sm))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            categories.forEach { categoria ->
                                val elegida = categoriaId == categoria.id
                                Text(
                                    categoria.name,
                                    style = BuddyType.Footnote,
                                    color = if (elegida) BuddyColor.InkInverse else BuddyColor.Ink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (elegida) BuddyColor.Ink else BuddyColor.Surface)
                                        .border(
                                            1.dp,
                                            if (elegida) Color.Transparent else BuddyColor.Border,
                                            RoundedCornerShape(50),
                                        )
                                        // Volver a tocar la misma categoría la deselecciona.
                                        .clickable { categoriaId = if (elegida) null else categoria.id }
                                        .padding(horizontal = Spacing.md, vertical = 9.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(Spacing.md))
                    val listo = nombre.trim().isNotEmpty() && !isSubmitting
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(if (listo) BuddyColor.Ink else BuddyColor.InkMuted)
                            .clickable(enabled = listo) { onPropose(nombre, categoriaId) }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                Modifier.size(16.dp), strokeWidth = 2.dp, color = BuddyColor.InkInverse,
                            )
                            Spacer(Modifier.width(Spacing.sm))
                        }
                        Text("Compartir aquí", style = BuddyType.FootnoteBold, color = BuddyColor.InkInverse)
                    }
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        "Buscar en el mapa",
                        style = BuddyType.Footnote, color = BuddyColor.InkMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStep(ShareLugarStep.Map) }
                            .padding(vertical = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }

            errorMessage?.let {
                Spacer(Modifier.height(Spacing.sm))
                Text(it, style = BuddyType.Caption1, color = BuddyColor.ErrorRed)
            }
        }
    }
}

@Composable
private fun optionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    BuddyGroupedRow(modifier = Modifier.fillMaxWidth(), onClick = if (enabled) onClick else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = BuddyColor.Brand, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(Spacing.md))
                Column {
                    Text(title, style = BuddyType.Headline, color = BuddyColor.Ink)
                    subtitle?.let { Text(it, style = BuddyType.Caption1, color = BuddyColor.InkMuted) }
                }
            }
            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp))
        }
    }
}

enum class ShareLugarStep { Choose, Map, Propose }
