package com.buddy.app.features.trips.register

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.House
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.focus.onFocusChanged
import com.buddy.app.core.designsystem.components.photoSource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceContext
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.Radius
import com.buddy.app.core.designsystem.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Espejo 1:1 de RegisterTripView (iOS): eyebrow dinámico, búsqueda con
 * populares, resultados en vivo, community card por estado, llegada
 * (Ya estoy aquí / Hoy / Mañana / otra fecha), toggles de planificación
 * y CTA cápsula "Crear trip →".
 */
@Composable
fun RegisterTripScreen(
    onCreated: (ApiJourney) -> Unit,
    onBack: () -> Unit,
    /** Al publicar un borrador se usa este mismo formulario (Keyla, 28 Nov 2026). */
    heading: String? = null,
    submitTitle: String = "Crear publicación",
    /** Pre-visualización al publicar: cada página como se verá (iOS, 28 Nov 2026). */
    previewPages: List<String> = emptyList(),
    viewModel: RegisterTripViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    BackHandler(onBack = onBack)

    var viewerIndex by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    // imePadding: con el teclado abierto la pantalla se acorta y el botón fijo
    // queda encima del teclado, no encima del campo (Keyla, 28 Nov 2026).
    Column(Modifier.fillMaxSize().background(BuddyColor.Canvas).imePadding()) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        // Back (adaptación Android: barra con flecha; iOS usa el nav stack).
        // Bajo la barra de estado: la pantalla de publicar es de borde a borde.
        Row(Modifier.statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = BuddyColor.Ink)
            }
        }

        // Eyebrow solo al planificar: si ya está en el lugar el campo viene
        // prellenado y no hace falta título (iOS quitó "DÓNDE ESTÁS AHORA").
        if (state.quickOption != QuickOption.Here) {
            Text(
                "TU PRÓXIMO TRIP",
                style = BuddyType.Eyebrow.copy(letterSpacing = 2.sp),
                color = BuddyColor.InkMuted,
                modifier = Modifier.padding(horizontal = Spacing.edge, vertical = Spacing.md),
            )
        }

        if (heading != null) {
            PublishHeader(heading, previewPages) { viewerIndex = it }
            IconSectionLabel("Destino", Icons.Filled.Place, optional = false)
        } else {
            SectionLabel("¿DÓNDE ESTÁS?")
        }

        // ── Search field ──────────────────────────────────────────────────
        Row(
            Modifier
                .padding(horizontal = Spacing.edge)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.md))
                .background(BuddyColor.Surface)
                .border(1.dp, BuddyColor.Border, RoundedCornerShape(Radius.md))
                .padding(horizontal = Spacing.md, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (state.isSearching) {
                CircularProgressIndicator(Modifier.size(15.dp), color = BuddyColor.Brand, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.Search, contentDescription = null, Modifier.size(16.dp), tint = BuddyColor.InkMuted)
            }
            Box(Modifier.weight(1f)) {
                if (state.searchText.isEmpty()) {
                    Text("¿A dónde vas?", style = BuddyType.Callout, color = BuddyColor.InkFaint)
                }
                BasicTextField(
                    value = state.searchText,
                    onValueChange = viewModel::onSearchTextChange,
                    textStyle = BuddyType.Callout.copy(color = BuddyColor.Ink),
                    cursorBrush = SolidColor(BuddyColor.Brand),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.searchText.isNotEmpty()) {
                Icon(
                    Icons.Filled.Cancel, contentDescription = "Limpiar",
                    Modifier.size(17.dp).clickable(onClick = viewModel::clearSearch),
                    tint = BuddyColor.InkMuted,
                )
            }
        }

        val hasTyped = state.searchText.trim().isNotEmpty()

        // ── Resultados en vivo / populares ────────────────────────────────
        if (hasTyped && !state.hasSelection) {
            if (!state.isSearching && state.searchResults.isEmpty()) {
                Row(
                    Modifier.padding(horizontal = Spacing.edge, vertical = Spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.LocationOff, contentDescription = null, Modifier.size(15.dp), tint = BuddyColor.InkMuted)
                    Text("Sin resultados para \"${state.searchText}\"", style = BuddyType.Callout, color = BuddyColor.InkMuted)
                }
            } else if (state.searchResults.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.sm))
                Column(
                    Modifier
                        .padding(horizontal = Spacing.edge)
                        .clip(RoundedCornerShape(Radius.md))
                        .background(BuddyColor.Surface)
                        .border(1.dp, BuddyColor.Border, RoundedCornerShape(Radius.md)),
                ) {
                    state.searchResults.take(8).forEachIndexed { idx, place ->
                        if (idx > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.md), color = BuddyColor.Hairline)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectPlace(place) }
                                .padding(horizontal = Spacing.md, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            Icon(Icons.Filled.Place, contentDescription = null, Modifier.size(14.dp), tint = BuddyColor.InkMuted)
                            Column {
                                Text(place.title, style = BuddyType.Callout, color = BuddyColor.Ink)
                                if (!place.subtitle.isNullOrEmpty()) {
                                    Text(place.subtitle, style = BuddyType.Caption1, color = BuddyColor.InkMuted)
                                }
                            }
                        }
                    }
                }
            }
        } else if (!hasTyped && state.popularDests.isNotEmpty()) {
            Text(
                "POPULARES",
                style = BuddyType.Eyebrow.copy(letterSpacing = 1.5.sp),
                color = BuddyColor.InkMuted,
                modifier = Modifier.padding(start = Spacing.edge, top = Spacing.lg, bottom = Spacing.sm),
            )
            // ChipFlow — wrap de chips de destinos (FlowLayout de iOS)
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.padding(horizontal = Spacing.edge),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.popularDests.forEach { dest ->
                    DestinationChip(
                        name = dest.name,
                        isSelected = state.selectedDest?.id == dest.id,
                        onTap = { viewModel.selectDest(dest) },
                    )
                }
            }
        } else if (!hasTyped && state.popularLoadFailed) {
            TextButton(onClick = viewModel::loadPopular, modifier = Modifier.padding(horizontal = Spacing.edge)) {
                Text("Reintentar destinos populares", style = BuddyType.Caption1, color = BuddyColor.InkMuted)
            }
        }

        // ── Community context card ────────────────────────────────────────
        if (com.buddy.app.core.Features.SHOWS_BUDDY_TOOLS && state.hasSelection) {
            Spacer(Modifier.height(Spacing.sm))
            PlaceCommunityCard(
                context = state.placeContext,
                isLoading = state.isLoadingContext,
                modifier = Modifier.padding(horizontal = Spacing.edge),
            )
        }

        if (heading == null) {
        // ── Arrival ───────────────────────────────────────────────────────
        Spacer(Modifier.height(Spacing.xl))
        SectionLabel("¿CUÁNDO LLEGAS?")
        val tomorrow = LocalDate.now().plusDays(1)
        Row(
            Modifier.padding(horizontal = Spacing.edge),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            QuickOptionCard(Icons.Filled.LocationOn, "Ya estoy\naquí", "", state.quickOption == QuickOption.Here, Modifier.weight(1f)) {
                viewModel.selectQuick(QuickOption.Here)
            }
            QuickOptionCard(Icons.Filled.WbTwilight, "Hoy", shortDate(LocalDate.now()), state.quickOption == QuickOption.Today, Modifier.weight(1f)) {
                viewModel.selectQuick(QuickOption.Today)
            }
            QuickOptionCard(Icons.Filled.NightsStay, "Mañana", shortDate(tomorrow), state.quickOption == QuickOption.Tomorrow, Modifier.weight(1f)) {
                viewModel.selectQuick(QuickOption.Tomorrow)
            }
        }

        // Fecha específica — camino alternativo
        Spacer(Modifier.height(Spacing.sm))
        val customDate = state.quickOption == null
        Row(
            Modifier
                .padding(horizontal = Spacing.edge)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.md))
                .background(BuddyColor.Surface)
                .border(
                    if (customDate) 1.5.dp else 1.dp,
                    if (customDate) BuddyColor.Brand else BuddyColor.Border,
                    RoundedCornerShape(Radius.md),
                )
                .clickable(onClick = viewModel::toggleDatePicker)
                .padding(horizontal = Spacing.md, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.CalendarMonth, contentDescription = null, Modifier.size(15.dp),
                tint = if (customDate) BuddyColor.Brand else BuddyColor.InkMuted,
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                if (customDate) formattedDate(state.selectedDate) else "O elige otra fecha",
                style = BuddyType.Callout,
                color = if (customDate) BuddyColor.Ink else BuddyColor.InkMuted,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (state.showDatePicker) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null, Modifier.size(14.dp), tint = BuddyColor.InkMuted,
            )
        }
        if (state.showDatePicker) {
            DatePickerModal(
                initial = state.selectedDate,
                onSelect = viewModel::selectDate,
                onDismiss = viewModel::toggleDatePicker,
            )
        }

        // ── Planning questions ────────────────────────────────────────────
        if (state.showPlanningQuestions) {
            Spacer(Modifier.height(Spacing.md))
            SectionLabel("¿YA LO TIENES RESUELTO?")
            Column(
                Modifier.padding(horizontal = Spacing.edge),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PlanningToggleCard(Icons.Filled.DirectionsBus, "Cómo llegar", "Bus, vuelo, ruta", state.knowsHowToGet, viewModel::setKnowsHowToGet)
                PlanningToggleCard(Icons.Filled.House, "Dónde hospedarte", "Hotel, hostal, casa", state.hasLodging, viewModel::setHasLodging)
            }
        }

        } else {
            val destId = state.selectedDest?.id ?: state.selectedPlace?.takeIf { it.source == "destination" }?.id
            androidx.compose.runtime.LaunchedEffect(destId) { viewModel.loadSpots(destId) }
            PublishExtras(state, viewModel)
        }

        if (heading == null) {
        // ── CTA "Crear trip →" ────────────────────────────────────────────
        Spacer(Modifier.height(Spacing.lg))
        Row(
            Modifier
                .padding(horizontal = Spacing.edge)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(if (state.canCreate) BuddyColor.Ink else BuddyColor.InkMuted.copy(alpha = 0.25f))
                .clickable(enabled = state.canCreate && !state.isCreating) {
                    viewModel.createTrip(publishMode = heading != null, onCreated = onCreated)
                }
                .padding(vertical = 17.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.isCreating) {
                CircularProgressIndicator(Modifier.size(18.dp), color = BuddyColor.InkInverse, strokeWidth = 2.dp)
            } else {
                Text(
                    submitTitle,
                    style = BuddyType.FootnoteBold,
                    color = if (state.canCreate) BuddyColor.InkInverse else BuddyColor.InkMuted,
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null,
                    Modifier.size(13.dp),
                    tint = if (state.canCreate) BuddyColor.InkInverse else BuddyColor.InkMuted,
                )
            }
        }
        Spacer(Modifier.height(Spacing.xl + 60.dp))
        } else {
            Spacer(Modifier.height(Spacing.lg))
        }
    }
    // Al publicar, el botón siempre a la vista (iOS, 28 Nov 2026).
    if (heading != null) {
        Box(Modifier.fillMaxWidth().background(BuddyColor.Canvas).padding(vertical = Spacing.sm).navigationBarsPadding()) {
        // ── CTA "Crear trip →" ────────────────────────────────────────────
                Row(
            Modifier
                .padding(horizontal = Spacing.edge)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(if (state.canCreate) BuddyColor.Brand else BuddyColor.InkMuted.copy(alpha = 0.25f))
                .clickable(enabled = state.canCreate && !state.isCreating) {
                    viewModel.createTrip(publishMode = heading != null, onCreated = onCreated)
                }
                .padding(vertical = 17.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.isCreating) {
                CircularProgressIndicator(Modifier.size(18.dp), color = BuddyColor.InkInverse, strokeWidth = 2.dp)
            } else {
                Text(
                    submitTitle,
                    style = BuddyType.FootnoteBold,
                    color = if (state.canCreate) BuddyColor.InkInverse else BuddyColor.InkMuted,
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null,
                    Modifier.size(13.dp),
                    tint = if (state.canCreate) BuddyColor.InkInverse else BuddyColor.InkMuted,
                )
            }
        }
        }
    }
    }
    viewerIndex?.let { start ->
        // El mismo visor de Comunidad: así se verá de verdad (Keyla, 28 Nov 2026).
        androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.loadMe() }
        val pages = previewPages.mapIndexed { i, u -> com.buddy.app.core.designsystem.components.ViewerPage(0, i, u) }
        com.buddy.app.core.designsystem.components.PhotoViewerDialog(
            pages = pages,
            startPage = start,
            onDismiss = { viewerIndex = null },
            sourceKey = { "preview|${it.index}" },
            headerFor = {
                com.buddy.app.core.designsystem.components.ViewerHeader(
                    title = com.buddy.app.features.community.CommunityLogic.capitalized(state.me?.fullName) ?: "Tú",
                    subtitle = viewModel.previewPlaceName(),
                    avatarUrl = state.me?.avatarUrl,
                    caption = state.description,
                )
            },
        )
    }

    // Alert "No pudimos crear tu trip" — misma copy que iOS
    if (state.showCreateError) {
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            containerColor = BuddyColor.Surface,
            title = { Text("No pudimos crear tu publicación", style = BuddyType.Headline, color = BuddyColor.Ink) },
            text = { Text("Revisa tu conexión e inténtalo de nuevo.", style = BuddyType.Subhead, color = BuddyColor.InkMuted) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissError(); viewModel.createTrip(publishMode = heading != null, onCreated = onCreated) }) {
                    Text("Reintentar", color = BuddyColor.Brand, style = BuddyType.FootnoteBold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissError) {
                    Text("Cancelar", color = BuddyColor.InkMuted, style = BuddyType.FootnoteBold)
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = BuddyType.Eyebrow.copy(letterSpacing = 1.5.sp),
        color = BuddyColor.InkMuted,
        modifier = Modifier.padding(start = Spacing.edge, bottom = Spacing.sm),
    )
}

/** Espejo de DestinationChip (iOS): cápsula con pin, brand al seleccionar. */
@Composable
private fun DestinationChip(name: String, isSelected: Boolean, onTap: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (isSelected) BuddyColor.Brand.copy(alpha = 0.10f) else BuddyColor.Surface)
            .border(
                if (isSelected) 1.5.dp else 1.dp,
                if (isSelected) BuddyColor.Brand else BuddyColor.Border,
                RoundedCornerShape(50),
            )
            .clickable(onClick = onTap)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            Icons.Filled.Place, contentDescription = null, Modifier.size(12.dp),
            tint = if (isSelected) BuddyColor.Brand else BuddyColor.Ink,
        )
        Text(name, style = BuddyType.Callout, color = if (isSelected) BuddyColor.Brand else BuddyColor.Ink)
    }
}

/** Espejo de QuickOptionCard (iOS). */
@Composable
private fun QuickOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(Radius.md))
            .background(if (isSelected) BuddyColor.Brand.copy(alpha = 0.07f) else BuddyColor.Surface)
            .border(
                if (isSelected) 1.5.dp else 1.dp,
                if (isSelected) BuddyColor.Brand else BuddyColor.Border,
                RoundedCornerShape(Radius.md),
            )
            .clickable(onClick = onTap)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, Modifier.size(20.dp), tint = if (isSelected) BuddyColor.Brand else BuddyColor.InkMuted)
        Text(title, style = BuddyType.FootnoteBold, color = BuddyColor.Ink, minLines = 2, maxLines = 2)
        Text(subtitle.ifEmpty { " " }, style = BuddyType.Caption1, color = BuddyColor.InkMuted)
    }
}

/** Espejo de PlanningToggleCard (iOS). */
@Composable
private fun PlanningToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(if (isOn) BuddyColor.Brand.copy(alpha = 0.06f) else BuddyColor.Surface)
            .border(1.dp, if (isOn) BuddyColor.Brand.copy(alpha = 0.4f) else BuddyColor.Border, RoundedCornerShape(Radius.md))
            .padding(horizontal = Spacing.md, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(icon, contentDescription = null, Modifier.size(18.dp), tint = if (isOn) BuddyColor.Brand else BuddyColor.InkMuted)
        Column(Modifier.weight(1f)) {
            Text(title, style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
            Text(subtitle, style = BuddyType.Caption1, color = BuddyColor.InkMuted)
        }
        Switch(
            checked = isOn,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = BuddyColor.Brand),
        )
    }
}

/** Espejo de PlaceCommunityCard (iOS) — misma copy y semántica de colores. */
@Composable
fun PlaceCommunityCard(context: ApiPlaceContext?, isLoading: Boolean, modifier: Modifier = Modifier) {
    val ctx = context
    if (isLoading || ctx == null) {
        Box(
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.md))
                .background(BuddyColor.Surface)
                .border(1.dp, BuddyColor.Border, RoundedCornerShape(Radius.md))
                .padding(Spacing.md)
                .height(56.dp),
        )
        return
    }
    val (dot, bg, borderC) = when (ctx.status) {
        "active" -> Triple(BuddyColor.Accent, BuddyColor.Accent.copy(alpha = 0.06f), BuddyColor.Accent.copy(alpha = 0.3f))
        "growing" -> Triple(BuddyColor.WarningAmber, BuddyColor.WarningAmber.copy(alpha = 0.06f), BuddyColor.WarningAmber.copy(alpha = 0.3f))
        else -> Triple(BuddyColor.InkMuted, BuddyColor.Surface, BuddyColor.Border)
    }
    val headline = when (ctx.status) {
        "active" -> "Comunidad activa"
        "growing" -> "Comunidad creciendo"
        else -> "Sé el primero aquí"
    }
    val copy = when (ctx.status) {
        "active" -> "Siempre encontrarás alguien que te ayude."
        "growing" -> "Ya hay personas ayudando en esta zona."
        else -> "Todavía no hay buddies en este lugar. Puedes crear la primera publicación."
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(bg)
            .border(1.dp, borderC, RoundedCornerShape(Radius.md))
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(headline, style = BuddyType.FootnoteBold, color = BuddyColor.Ink)
        }
        Text(copy, style = BuddyType.Callout, color = BuddyColor.InkMuted)
        if (ctx.buddies > 0 || ctx.stories > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (ctx.buddies > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.People, contentDescription = null, Modifier.size(12.dp), tint = BuddyColor.InkMuted)
                        Text("${ctx.buddies} buddy${if (ctx.buddies == 1) "" else "s"}", style = BuddyType.Caption1, color = BuddyColor.InkMuted)
                    }
                }
                if (ctx.stories > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, Modifier.size(12.dp), tint = BuddyColor.InkMuted)
                        Text("${ctx.stories} histori${if (ctx.stories == 1) "a" else "as"}", style = BuddyType.Caption1, color = BuddyColor.InkMuted)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(initial: LocalDate, onSelect: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let {
                    onSelect(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate())
                }
            }) { Text("Aceptar", color = BuddyColor.Brand) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = BuddyColor.InkMuted) } },
    ) {
        DatePicker(state = pickerState)
    }
}

private val esLocale = Locale("es", "PE")
private fun shortDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM", esLocale))
private fun formattedDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", esLocale)).replaceFirstChar { it.uppercase() }


/** Sitio y descripción opcionales al publicar (iOS publishExtras). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PublishExtras(state: RegisterTripViewModel.State, viewModel: RegisterTripViewModel) {
    Spacer(Modifier.height(Spacing.xl))
    IconSectionLabel("Descripción", Icons.Filled.Edit)
    Column(Modifier.padding(horizontal = Spacing.edge)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BuddyColor.Surface)
                .border(1.dp, BuddyColor.InkMuted.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 30.dp),
        ) {
            if (state.description.isEmpty()) Text("Cuenta en pocas palabras cómo fue tu viaje…", style = BuddyType.Body, color = BuddyColor.InkMuted)
            BasicTextField(
                value = state.description,
                onValueChange = viewModel::setDescription,
                textStyle = BuddyType.Body.copy(color = BuddyColor.Ink),
                minLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("${state.description.length}/280", style = BuddyType.Caption1, color = BuddyColor.InkMuted,
                modifier = Modifier.align(Alignment.BottomEnd).padding(top = 0.dp).offset(y = 20.dp))
        }
    }
    // Sitios destacados (Keyla, 28 Nov 2026): buscador como iOS. Sugiere los
    // sitios de Buddy del destino (más cercanos primero); si no está,
    // "Agregar «…»" lo guarda como etiqueta solo de este trip.
    Spacer(Modifier.height(Spacing.xl))
    IconSectionLabel("Sitios destacados", Icons.Filled.Storefront)
    val chosen = state.selectedSpotIds.mapNotNull { id -> state.spots.firstOrNull { it.id == id } }
    if (chosen.isNotEmpty() || state.customSpotLabels.isNotEmpty()) {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.padding(horizontal = Spacing.edge).padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chosen.forEach { sp -> SelectedSpotChip(sp.name) { viewModel.toggleSpot(sp.id) } }
            state.customSpotLabels.forEach { l -> SelectedSpotChip(l) { viewModel.removeSpotLabel(l) } }
        }
    }
    if (state.spotCount < 10) {
        var focused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        // Las sugerencias quedan a la vista al escribir (como iOS).
        val bring = androidx.compose.runtime.remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
        androidx.compose.runtime.LaunchedEffect(focused, state.spotQuery) {
            if (focused) { kotlinx.coroutines.delay(300); bring.bringIntoView() }
        }
        Column(Modifier.bringIntoViewRequester(bring)) {
        Row(
            Modifier.padding(horizontal = Spacing.edge).fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50)).background(BuddyColor.Surface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = BuddyColor.InkMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (state.spotQuery.isEmpty()) Text("Busca o agrega un sitio", style = BuddyType.Body, color = BuddyColor.InkMuted)
                BasicTextField(
                    value = state.spotQuery,
                    onValueChange = viewModel::setSpotQuery,
                    singleLine = true,
                    textStyle = BuddyType.Body.copy(color = BuddyColor.Ink),
                    // Nombres de lugares: sin autocorrector y con mayúscula por palabra.
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                        autoCorrectEnabled = false,
                        capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { viewModel.addTypedSpot() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                )
            }
            if (state.spotQuery.isNotEmpty()) {
                Icon(Icons.Filled.Cancel, contentDescription = "Borrar búsqueda", tint = BuddyColor.InkMuted,
                    modifier = Modifier.size(20.dp).clickable { viewModel.setSpotQuery("") })
            }
        }
        if (focused || state.spotQuery.isNotEmpty()) {
            val matches = viewModel.spotMatches()
            val canAdd = viewModel.canAddTyped()
            if (matches.isNotEmpty() || canAdd) {
                Column(
                    Modifier.padding(horizontal = Spacing.edge).padding(top = 10.dp).fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp)).background(BuddyColor.Surface),
                ) {
                    matches.forEachIndexed { i, sp ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 44.dp), color = BuddyColor.Border)
                        Row(
                            Modifier.fillMaxWidth().clickable { viewModel.toggleSpot(sp.id); viewModel.setSpotQuery("") }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Place, contentDescription = null, tint = BuddyColor.Brand, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(sp.name, style = BuddyType.Body, color = BuddyColor.Ink, maxLines = 1)
                        }
                    }
                    if (canAdd) {
                        if (matches.isNotEmpty()) HorizontalDivider(Modifier.padding(start = 44.dp), color = BuddyColor.Border)
                        Row(
                            Modifier.fillMaxWidth().clickable { viewModel.addTypedSpot() }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = BuddyColor.Brand, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Agregar «${state.spotQuery.trim()}»", style = BuddyType.FootnoteBold, color = BuddyColor.Brand, maxLines = 1)
                        }
                    }
                }
            }
        }
        }
    } else {
        Text("Llegaste al máximo de 10 sitios.", style = BuddyType.Caption1, color = BuddyColor.InkMuted,
            modifier = Modifier.padding(horizontal = Spacing.edge))
    }
}


/** Título de sección como en iOS: ícono en cuadro pale sage + título. */
@Composable
private fun IconSectionLabel(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, optional: Boolean = true) {
    Row(
        Modifier.padding(start = Spacing.edge, end = Spacing.edge, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = BuddyColor.Brand, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Text(title, style = BuddyType.Title3, color = BuddyColor.Ink,
            modifier = Modifier.semantics { heading() })
        if (optional) {
            Spacer(Modifier.width(8.dp))
            Text("(opcional)", style = BuddyType.Footnote, color = BuddyColor.InkMuted)
        }
    }
}

@Composable
private fun PublishHeader(heading: String, pages: List<String>, onOpen: (Int) -> Unit) {
    // Título grande sin ícono, como iOS (Keyla, 28 Nov 2026).
    Column(Modifier.padding(horizontal = Spacing.edge, vertical = Spacing.sm)) {
        Text(heading, style = BuddyType.Title1, color = BuddyColor.Brand, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(4.dp))
        Text("Comparte tu viaje con la comunidad.", style = BuddyType.Subhead, color = BuddyColor.InkMuted)
    }
    if (pages.isNotEmpty()) {
        Spacer(Modifier.height(Spacing.lg))
        // Centrado cuando cabe; si hay más portadas, se desliza.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.edge),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pages.forEachIndexed { i, url ->
                    coil.compose.AsyncImage(
                        model = url, contentDescription = "Ver portada ${i + 1}",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        // Como Comunidad: la foto crece desde esta tarjeta y vuelve a
                        // ella al cerrar; la sombra queda fuera de la fuente.
                        modifier = Modifier.size(width = 168.dp, height = 210.dp)
                            .shadow(6.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .photoSource("preview|$i")
                            .clickable { onOpen(i) },
                    )
                }
            }
        }
        Text("Así se verá en Comunidad", style = BuddyType.Caption1, color = BuddyColor.InkMuted,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(Spacing.lg))
    }
}


@Composable
private fun SelectedSpotChip(title: String, onRemove: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(BuddyColor.Brand)
            .clickable(onClick = onRemove)
            .semantics { contentDescription = "Quitar $title" }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = BuddyType.FootnoteBold, color = BuddyColor.InkInverse, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Filled.Close, contentDescription = null, tint = BuddyColor.InkInverse, modifier = Modifier.size(14.dp))
    }
}
