package com.buddy.app.features.trips.memoir

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceResult
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.CategoryIcons
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.LocationPin
import com.buddy.app.core.designsystem.components.SearchPill
import com.buddy.app.core.location.LocationProvider
import com.buddy.app.features.home.data.ApiNearbySpot
import com.buddy.app.features.home.data.CreateJourneyBody
import com.buddy.app.features.home.data.HomeApi
import com.buddy.app.features.home.data.ResolveRequest
import com.buddy.app.features.home.inicio.pressable
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

// Crear publicación · 3. Detalles y publicar (iOS CrearPublicarView, tablero «CrearPublicar»,
// Keyla 1 Dic 2026): texto (300), «¿Dónde fue?» obligatorio (desde tu ubicación, «Cambiar»),
// «Etiqueta un lugar» opcional (cerca de ti + búsqueda), «Guardar borrador» y «Publicar».

/** Reglas del paso 3, sin pantalla, para probarlas. */
object CrearPublicarLogic {
    const val MAX_CAPTION = 300
    const val PUBLISH_ERROR = "No pudimos publicar. Revisa tu conexión e intenta de nuevo."

    /** Lo que se manda al crear (iOS publish()): destino, o lugar de la búsqueda, o coordenadas. */
    fun body(destinationId: String?, picked: ApiPlaceResult?, spotIds: List<String>, caption: String): CreateJourneyBody? {
        var dest = destinationId
        var placeId: String? = null
        var osmId: String? = null
        var lat: Double? = null
        var lng: Double? = null
        if (picked != null) when (picked.source) {
            "place" -> placeId = picked.id
            "destination" -> dest = dest ?: picked.id
            else -> {
                lat = picked.lat; lng = picked.lng
                if (picked.id.firstOrNull() in listOf('N', 'W', 'R')) osmId = picked.id
            }
        }
        if (dest == null && placeId == null && (lat == null || lng == null)) return null
        return CreateJourneyBody(
            destinationId = dest, placeId = placeId, osmId = osmId, lat = lat, lng = lng,
            spotIds = spotIds.ifEmpty { null },
            description = caption.trim().ifEmpty { null },
        )
    }

    /** Lo elegido siempre a la vista, primero; después los cercanos o lo buscado (máx. 8). */
    fun spotList(query: String, nearby: List<ApiNearbySpot>, results: List<ApiNearbySpot>,
                 selected: List<ApiNearbySpot>): List<ApiNearbySpot> {
        val base = if (query.isBlank()) nearby else results
        return (selected.filter { s -> base.none { it.id == s.id } } + base).take(8)
    }

    /** «187 m» o «1.3 km», como iOS. */
    fun distance(m: Int?): String? = m?.let { if (it < 1000) "$it m" else String.format(Locale.US, "%.1f km", it / 1000.0) }

    /** Los cercanos que coinciden van antes que lo que trae el servidor, sin repetir. */
    fun mergeSearch(q: String, nearby: List<ApiNearbySpot>, remote: List<ApiNearbySpot>): List<ApiNearbySpot> {
        val t = CategoryIcons.fold(q.trim())
        val local = nearby.filter { CategoryIcons.fold(it.name).contains(t) }
        return local + remote.filter { r -> local.none { it.id == r.id } }
    }
}

@HiltViewModel
class CrearPublicarViewModel @Inject constructor(
    private val api: HomeApi,
    private val location: LocationProvider,
) : ViewModel() {
    data class State(
        val caption: String = "",
        val cityName: String? = null,
        val destinationId: String? = null,
        val picked: ApiPlaceResult? = null,
        val resolvingCity: Boolean = true,
        val changingCity: Boolean = false,
        val cityQuery: String = "",
        val cityResults: List<ApiPlaceResult> = emptyList(),
        val nearby: List<ApiNearbySpot> = emptyList(),
        val spotQuery: String = "",
        val spotResults: List<ApiNearbySpot> = emptyList(),
        val selected: List<ApiNearbySpot> = emptyList(),
        val publishing: Boolean = false,
        val error: String? = null,
    ) {
        val hasCity: Boolean get() = destinationId != null || picked != null
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private var here: com.buddy.app.core.location.UserLocation? = null
    private var citySearch: Job? = null
    private var spotSearch: Job? = null

    init {
        viewModelScope.launch {
            // Sin permiso o sin señal de GPS: el viajero elige la ciudad.
            val loc = if (location.hasPermission()) runCatching { location.currentLocation() }.getOrNull() else null
            here = loc
            if (loc == null) { _state.update { it.copy(resolvingCity = false) }; return@launch }
            launch {
                val list = runCatching { api.nearbySpots(loc.lat, loc.lng, radius = 1500).spots }.getOrDefault(emptyList())
                _state.update { it.copy(nearby = list.take(5)) }
            }
            val r = runCatching { api.resolveLocation(ResolveRequest(loc.lat, loc.lng)).body() }.getOrNull()
            _state.update { it.copy(destinationId = r?.destinationId, cityName = r?.destinationName, resolvingCity = false) }
        }
    }

    fun setCaption(t: String) = _state.update { it.copy(caption = t.take(CrearPublicarLogic.MAX_CAPTION)) }
    fun changeCity() = _state.update { it.copy(changingCity = true) }

    fun setCityQuery(q: String) {
        _state.update { it.copy(cityQuery = q) }
        citySearch?.cancel()
        val t = q.trim()
        if (t.length < 2) { _state.update { it.copy(cityResults = emptyList()) }; return }
        citySearch = viewModelScope.launch {
            delay(300)
            val r = runCatching { api.searchPlaces(t).items }.getOrDefault(emptyList())
            _state.update { it.copy(cityResults = r.take(6)) }
        }
    }

    fun pickCity(r: ApiPlaceResult) = _state.update {
        it.copy(picked = r, destinationId = if (r.source == "destination") r.id else null, cityName = r.title,
                changingCity = false, cityQuery = "", cityResults = emptyList())
    }

    fun setSpotQuery(q: String) {
        _state.update { it.copy(spotQuery = q) }
        spotSearch?.cancel()
        val t = q.trim()
        if (t.length < 2) { _state.update { it.copy(spotResults = emptyList()) }; return }
        spotSearch = viewModelScope.launch {
            delay(300)
            val remote = runCatching { api.searchCuratedSpots(t, here?.lat, here?.lng).spots }.getOrDefault(emptyList())
            _state.update { it.copy(spotResults = CrearPublicarLogic.mergeSearch(t, it.nearby, remote)) }
        }
    }

    fun toggleSpot(s: ApiNearbySpot) = _state.update {
        if (it.selected.any { x -> x.id == s.id }) it.copy(selected = it.selected.filterNot { x -> x.id == s.id })
        else it.copy(selected = it.selected + s)
    }

    /** Crea la publicación; las fotos suben después, con el aviso de arriba. */
    fun publish(onCreated: (ApiJourney) -> Unit) {
        val s = _state.value
        if (!s.hasCity || s.publishing) return
        val body = CrearPublicarLogic.body(s.destinationId, s.picked, s.selected.map { it.id }, s.caption) ?: return
        _state.update { it.copy(publishing = true, error = null) }
        viewModelScope.launch {
            runCatching { api.createJourney(body) }
                .onSuccess { j -> _state.update { it.copy(publishing = false) }; onCreated(j) }
                .onFailure { e ->
                    android.util.Log.e("CrearPublicar", "createJourney falló", e)
                    _state.update { it.copy(publishing = false, error = CrearPublicarLogic.PUBLISH_ERROR) }
                }
        }
    }
}

/** El paso 3 con su ViewModel (uno por borrador: volver a editar conserva el texto). */
@Composable
fun CrearPublicarScreen(
    draftId: String,
    previewPages: List<String>,
    onBack: () -> Unit,
    onSaveDraft: () -> Unit,
    onCreated: (ApiJourney) -> Unit,
) {
    val vm: CrearPublicarViewModel = androidx.hilt.navigation.compose.hiltViewModel(key = "crearPublicar-$draftId")
    val state by vm.state.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    CrearPublicarContent(
        state = state, previewPages = previewPages, onBack = onBack,
        onCaption = vm::setCaption, onChangeCity = vm::changeCity, onCityQuery = vm::setCityQuery,
        onPickCity = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); vm.pickCity(it) },
        onSpotQuery = vm::setSpotQuery,
        onToggleSpot = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); vm.toggleSpot(it) },
        onSaveDraft = onSaveDraft,
        onPublish = { vm.publish { j -> haptic.performHapticFeedback(HapticFeedbackType.LongPress); onCreated(j) } },
    )
}

@Composable
fun CrearPublicarContent(
    state: CrearPublicarViewModel.State,
    previewPages: List<String>,
    onBack: () -> Unit,
    onCaption: (String) -> Unit,
    onChangeCity: () -> Unit,
    onCityQuery: (String) -> Unit,
    onPickCity: (ApiPlaceResult) -> Unit,
    onSpotQuery: (String) -> Unit,
    onToggleSpot: (ApiNearbySpot) -> Unit,
    onSaveDraft: () -> Unit,
    onPublish: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).statusBarsPadding().imePadding().testTag("crearPublicar")) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Encabezado
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircleBackButton(onClick = onBack, label = "Volver a editar")
                Column {
                    Text("PASO 3 DE 3", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600)
                    Text("Nueva publicación", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp,
                         color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
                }
            }
            CaptionCard(state.caption, previewPages, onCaption)
            CitySection(state, onChangeCity, onCityQuery, onPickCity)
            SpotSection(state, onSpotQuery, onToggleSpot)
        }
        BottomBar(state, onSaveDraft, onPublish)
    }
}

@Composable
private fun CaptionCard(caption: String, previewPages: List<String>, onCaption: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(width = 84.dp, height = 112.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage)
                .semantics { contentDescription = "Portada de la publicación" }) {
            previewPages.firstOrNull()?.let {
                AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (previewPages.size > 1) {
                Text("1/${previewPages.size}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
                     modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                         .background(Color.Black.copy(alpha = 0.65f), CircleShape).padding(horizontal = 7.dp, vertical = 3.dp))
            }
        }
        Column(Modifier.weight(1f).height(112.dp), horizontalAlignment = Alignment.End) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val style = TextStyle(fontSize = 15.sp, color = BuddyColor.Verde900)
                if (caption.isEmpty()) Text("Escribe algo sobre tus fotos…", style = style.copy(color = BuddyColor.InkMuted))
                BasicTextField(caption, onCaption, textStyle = style, cursorBrush = SolidColor(BuddyColor.Verde900),
                               maxLines = 6, modifier = Modifier.fillMaxSize().testTag("crearCaption")
                                   .semantics { contentDescription = "Escribe algo sobre tus fotos" })
            }
            Text("${caption.length}/${CrearPublicarLogic.MAX_CAPTION}", fontSize = 12.sp, color = BuddyColor.InkMuted)
        }
    }
}

@Composable
private fun SectionTitle(title: String, tag: String, required: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, modifier = Modifier.weight(1f))
        Text(tag, fontSize = 12.sp, fontWeight = if (required) FontWeight.Bold else FontWeight.Normal,
             color = if (required) BuddyColor.Terracota600 else BuddyColor.InkMuted)
    }
}

@Composable
private fun CitySection(
    state: CrearPublicarViewModel.State,
    onChangeCity: () -> Unit,
    onCityQuery: (String) -> Unit,
    onPickCity: (ApiPlaceResult) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("¿Dónde fue?", "Obligatorio", required = true)
        if (state.changingCity || (!state.resolvingCity && !state.hasCity)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchPill(state.cityQuery, onCityQuery, "Busca la ciudad o el pueblo", testTag = "crearCitySearch")
                state.cityResults.forEach { r ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White)
                            .pressable { onPickCity(r) }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LocationPin(height = 16.dp)
                        Column(Modifier.weight(1f)) {
                            Text(r.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                            r.subtitle?.takeIf { it.isNotEmpty() }?.let {
                                Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                    .border(2.dp, BuddyColor.Verde900, RoundedCornerShape(18.dp))
                    .then(if (state.resolvingCity) Modifier else Modifier.pressable(onChangeCity))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("crearCity"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(40.dp).background(BuddyColor.Salvia100, CircleShape), contentAlignment = Alignment.Center) {
                    LocationPin(height = 18.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (state.resolvingCity) "Buscando dónde estás…" else state.cityName.orEmpty(),
                         fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                    // Solo dice «tu ubicación» si de ahí salió; si la eligió, su región y país.
                    Text(state.picked?.let { p -> p.subtitle?.takeIf { it.isNotEmpty() } ?: "Elegido por ti" } ?: "Lo tomamos de tu ubicación",
                         fontSize = 12.sp, color = BuddyColor.InkMuted)
                }
                Text("Cambiar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
            }
        }
    }
}

@Composable
private fun SpotSection(
    state: CrearPublicarViewModel.State,
    onSpotQuery: (String) -> Unit,
    onToggleSpot: (ApiNearbySpot) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Etiqueta un lugar", "Opcional", required = false)
        Text("Un negocio o lugar turístico. Así otros viajeros pueden encontrarlo.", fontSize = 13.sp, color = BuddyColor.InkMuted)
        SearchPill(state.spotQuery, onSpotQuery, state.cityName?.let { "Buscar en $it" } ?: "Buscar un lugar", testTag = "crearSpotSearch")
        if (state.spotQuery.isEmpty() && state.nearby.isNotEmpty()) {
            Text("Cerca de ti", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CrearPublicarLogic.spotList(state.spotQuery, state.nearby, state.spotResults, state.selected).forEach { s ->
                val on = state.selected.any { it.id == s.id }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                        .border(2.dp, if (on) BuddyColor.Verde900 else Color.Transparent, RoundedCornerShape(16.dp))
                        .pressable { onToggleSpot(s) }
                        .semantics { selected = on }
                        .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                        .testTag("crearSpot"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(BuddyColor.PaleSage)) {
                        s.coverUrl?.let { AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(s.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
                             maxLines = 1, overflow = TextOverflow.Ellipsis)
                        (CrearPublicarLogic.distance(s.distanceMeters) ?: s.destination?.name)?.let {
                            Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted)
                        }
                    }
                    Box(
                        Modifier.size(24.dp).then(
                            if (on) Modifier.background(BuddyColor.Verde900, CircleShape)
                            else Modifier.border(2.dp, BuddyColor.BordeChip, CircleShape)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(state: CrearPublicarViewModel.State, onSaveDraft: () -> Unit, onPublish: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
            .background(Color.White, shape).navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            state.error != null -> Text(state.error, fontSize = 12.sp, color = BuddyColor.ErrorRed, textAlign = TextAlign.Center,
                                        modifier = Modifier.testTag("crearError"))
            !state.hasCity && !state.resolvingCity -> Text("Elige dónde fue para publicar.", fontSize = 12.sp, color = BuddyColor.InkMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(52.dp).clip(CircleShape).border(1.dp, BuddyColor.Verde900, CircleShape)
                    .pressable(onSaveDraft).testTag("crearDraft"),
                contentAlignment = Alignment.Center) {
                Text("Guardar borrador", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1)
            }
            val enabled = state.hasCity && !state.publishing
            Row(
                Modifier.weight(1f).height(52.dp).clip(CircleShape)
                    .background(if (enabled) BuddyColor.Verde900 else BuddyColor.InkMuted.copy(alpha = 0.4f))
                    .then(if (enabled) Modifier.pressable(onPublish) else Modifier)
                    .semantics { if (!enabled) contentDescription = "Publicar, no disponible" }
                    .testTag("crearPublish"),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.publishing) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.Filled.ArrowUpward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Publicar", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
