package com.buddy.app.features.home.inicio

import androidx.compose.material.icons.outlined.Place
import androidx.compose.ui.focus.focusRequester
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Hiking
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Museum
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.buddy.app.R
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.features.home.data.ProductHit

private val Edge = 20.dp
private val CardCorner = 10.dp

/**
 * Inicio rediseñado, espejo de HomeRowsView (iOS, Keyla 1-2 Dic 2026): encabezado verde
 * con «Tu destino» y el buscador (abre Buscar), accesos por categoría, Lugares
 * turísticos, una hoja blanca con Negocios, Servicios locales y Descubre más negocios,
 * y Productos locales sobre verde. «Ver todos» y los accesos abren el Listado.
 */
@Composable
fun InicioRows(
    cards: List<ApiPlaceCard>,
    placeName: String?,
    destinationId: String?,
    onOpenPlace: (ApiPlaceCard) -> Unit,
    modifier: Modifier = Modifier,
    activeBuddyName: String? = null,
    activeBuddyHasUnread: Boolean = false,
    onOpenBuddyChat: () -> Unit = {},
    locationPrompt: (@Composable () -> Unit)? = null,
    /** Sube cada vez que se toca Inicio estando en Inicio (iOS tabReselected). */
    reselectToken: Int = 0,
    /** Ubicación del usuario (se mantiene por compatibilidad; la distancia usa LocalRealFix). */
    @Suppress("UNUSED_PARAMETER") userLat: Double? = null,
    userInVillaRica: Boolean = true,
    @Suppress("UNUSED_PARAMETER") userLng: Double? = null,
    /** La píldora de ubicación sin ubicación: pedir el permiso (iOS tapLocationPill). */
    onRequestLocation: () -> Unit = {},
    /** «Tu destino»: true = la ciudad del usuario, false = Villa Rica (iOS, 2 Dic 2026). */
    onPickDestination: (Boolean) -> Unit = {},
    viewModel: InicioRowsViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    // Tiempo real hasta ver lugares (para medir el arranque).
    androidx.compose.runtime.LaunchedEffect(cards.isNotEmpty()) {
        if (cards.isNotEmpty()) com.buddy.app.core.perf.PerfLog.sinceStartOnce("inicio-con-lugares")
    }
    val fix = LocalRealFix.current
    // «Tu destino» (iOS, 2 Dic 2026): lejos de Villa Rica se puede elegir la ciudad donde está
    // el usuario; entonces todo se mide desde él y solo salen los lugares de allí.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(fix, userInVillaRica) {
        if (fix != null && !userInVillaRica) UserCityResolver.resolve(ctx, fix.first, fix.second)
    }
    val myCity = UserCityResolver.city
    val showingMyCity = HomeOriginChoice.useMyCity && fix != null && !userInVillaRica
    val centeredOnUser = userInVillaRica || showingMyCity
    val shownCards = remember(cards, showingMyCity, fix) {
        if (showingMyCity && fix != null) InicioRowsLogic.measuredFrom(fix.first, fix.second, cards) else cards
    }
    val local = remember(shownCards, showingMyCity) { InicioRowsLogic.local(shownCards, onlyHere = showingMyCity) }

    // Sin ubicación no hay destino resuelto: se usa el de la mayoría de los lugares (Villa Rica).
    // En su ciudad, el de la mayoría de los lugares de allí (iOS touristDestinationId).
    val destinoMayoria = remember(cards, local, showingMyCity) {
        (if (showingMyCity) local else cards).mapNotNull { it.destinationId }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }
    // Un destino sin lugares en la lista (p. ej. el de un trip viejo) no sirve de portada.
    val destinoConLugares = destinationId?.takeIf { id -> !showingMyCity && (cards.isEmpty() || cards.any { it.destinationId == id }) }
    val destino = destinoConLugares ?: destinoMayoria
    androidx.compose.runtime.LaunchedEffect(destino) { viewModel.loadHero(destino); viewModel.loadTouristPlaces(destino) }
    // Negocios que activaron «Lugar turístico» (iOS, Keyla 3 Dic 2026): también salen en esa fila.
    val placeServices = com.buddy.app.features.place.rememberPlaceServices()
    androidx.compose.runtime.LaunchedEffect(destino) { com.buddy.app.features.place.TouristBusinesses.load(placeServices) }
    val touristKinds = com.buddy.app.features.place.TouristBusinesses.kinds
    // En su ciudad no se mezclan los lugares turísticos de Villa Rica.
    val tourist = remember(ui.touristPlaces, showingMyCity, destino, local, touristKinds) {
        val base = if (showingMyCity) ui.touristPlaces.filter { destino != null && it.destinationId == destino } else ui.touristPlaces
        InicioRowsLogic.withTouristBusinesses(base, local, touristKinds)
    }
    val nearby = remember(local) { InicioRowsLogic.nearby(local) }
    // Productos de la zona; tocar Inicio otra vez (reselectToken) los vuelve a pedir.
    androidx.compose.runtime.LaunchedEffect(reselectToken) { if (reselectToken > 0) viewModel.reshuffle() }
    androidx.compose.runtime.LaunchedEffect(local.take(20).map { it.id }, ui.reshuffleToken) {
        viewModel.loadLocalProducts(local)
    }
    val allPlaces = remember(tourist, local) { InicioRowsLogic.allPlaces(tourist, local) }
    val shortcuts = remember(tourist, local) { InicioRowsLogic.shortcutItems(tourist, local) }
    val openListado: (String?) -> Unit = { InicioNav.openListado(it, local, allPlaces) }
    // Producto o servicio: su detalle, el mismo de Buscar y de la ficha del negocio (iOS, 2 Dic 2026).
    val openTile: (InicioRowsViewModel.LocalProductTile) -> Unit = { t ->
        com.buddy.app.features.place.PlaceNav.openProduct(t.card, t.product, t.pres?.id)
    }
    val openSearch = {
        InicioNav.openBuscar(InicioNav.BuscarRoute(shortcuts, tourist, local,
                                                   ui.localProducts + ui.localServices, allPlaces))
    }
    var serviceFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    // Tocar Inicio otra vez sube al principio (iOS, 24 Nov 2026).
    androidx.compose.runtime.LaunchedEffect(reselectToken) { if (reselectToken > 0) listState.animateScrollToItem(0) }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Desde Conexiones («Para empezar una conversación…»): baja a Negocios, con su título bajo
    // la hora (iOS pendingInicioNegocios, 3 Dic 2026). Negocios es lo primero de la hoja blanca
    // (72 dp bajo su borde); el índice cuenta los elementos de la lista de abajo, en su orden.
    val sheetIndex = 1 + (if (locationPrompt != null) 1 else 0) + (if (activeBuddyName != null) 1 else 0) +
                     (if (shortcuts.isNotEmpty()) 1 else 0) + (if (tourist.isNotEmpty()) 1 else 0)
    val canShowNegocios = cards.isNotEmpty() && nearby.isNotEmpty()
    // Se lee con snapshotFlow y no como clave: apagar la señal reiniciaba el efecto y cortaba el desplazamiento.
    androidx.compose.runtime.LaunchedEffect(canShowNegocios, sheetIndex) {
        if (!canShowNegocios) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { InicioNav.pendingNegocios }.collect { go ->
            if (!go) return@collect
            InicioNav.pendingNegocios = false
            kotlinx.coroutines.delay(450)   // después del cambio de pestaña
            val offset = with(density) { (72.dp - topInset - 12.dp).coerceAtLeast(0.dp).roundToPx() }
            listState.animateScrollToItem(sheetIndex, offset)
        }
    }
    val gonePx = with(density) { 200.dp.roundToPx() }
    val heroGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > gonePx } }
    androidx.compose.runtime.LaunchedEffect(heroGone) { InicioChrome.headerVisible = !heroGone }
    val headerName = if (showingMyCity) myCity ?: "Tu ubicación"
                     else (if (destinoConLugares != null) placeName else null) ?: ui.hero?.name ?: "Villa Rica"

    Box(modifier.fillMaxSize().background(BuddyColor.Canvas)) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag("inicioList")) {
            item(key = "hero") {
                HomeHeader(topInset, headerName, if (showingMyCity) null else ui.hero?.slogan,
                           InicioRowsLogic.locationLabel(fix != null, userInVillaRica, myCity),
                           onTapLocation = { if (fix == null) onRequestLocation() },
                           onOpenSearch = openSearch,
                           destinationOptions = InicioRowsLogic.destinationOptions(fix != null, userInVillaRica, myCity, HomeOriginChoice.useMyCity),
                           onPickDestination = { onPickDestination(it == InicioRowsLogic.MY_CITY_OPTION) })
            }
            locationPrompt?.let { p -> item(key = "prompt") { Box(Modifier.padding(start = Edge, end = Edge, top = 24.dp)) { p() } } }
            activeBuddyName?.let { n -> item(key = "buddy") { Box(Modifier.padding(top = 24.dp)) { BuddyRow(n, activeBuddyHasUnread, onOpenBuddyChat) } } }
            if (cards.isEmpty()) {
                item(key = "empty") { Box(Modifier.padding(top = 24.dp)) { EmptyState() } }
            } else {
                if (shortcuts.isNotEmpty()) item(key = "shortcuts") {
                    Box(Modifier.padding(top = 24.dp)) { CategoryShortcutRow(shortcuts) { openListado(it) } }
                }
                if (tourist.isNotEmpty()) item(key = "tourist") {
                    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HomeSectionHeader("Visita", "Lugares turísticos", "Cataratas, miradores y naturaleza")
                        LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top) {
                            items(InicioRowsLogic.rotated(tourist, ui.reshuffleToken), key = { it.id }) { card ->
                                Box(Modifier.pressable { onOpenPlace(card) }) { TouristCard(card, touristKinds[card.id.lowercase()]) }
                            }
                        }
                    }
                }
                // Hoja blanca: negocios, servicios y más para descubrir.
                item(key = "sheet") {
                    val hasProducts = ui.localProducts.isNotEmpty()
                    Column(
                        Modifier.padding(top = 40.dp).fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            // Sin productos, el blanco sigue hasta el final (iOS: bloque blanco de 96).
                            .padding(top = 32.dp, bottom = if (hasProducts) 40.dp else 136.dp),
                        verticalArrangement = Arrangement.spacedBy(36.dp),
                    ) {
                        if (nearby.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            HomeSectionHeader("Visita", "Negocios",
                                              if (centeredOnUser) "Fincas, tostadurías y tiendas cerca de ti"
                                              else "Fincas, tostadurías y tiendas que puedes visitar",
                                              onSeeAll = { openListado(InicioRowsLogic.NEARBY_ROUTE) })
                            Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                nearby.take(4).forEach { card -> BusinessRow(card, Modifier.pressable { onOpenPlace(card) }) }
                            }
                        }
                        if (ui.localServices.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            HomeSectionHeader("Contrata", "Servicios locales", "Transporte, guías, mecánica, traductores y más")
                            val types = remember(ui.localServices) { InicioRowsLogic.serviceTypes(ui.localServices.map { it.card.category }) }
                            if (types.size > 1) {
                                LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(types, key = { it }) { t ->
                                        com.buddy.app.core.designsystem.components.BuddyFilterChip(
                                            t, serviceFilter == t, { serviceFilter = if (serviceFilter == t) null else t }, category = t)
                                    }
                                }
                            }
                            Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ui.localServices.filter { serviceFilter == null || it.card.category == serviceFilter }.take(4).forEach { t ->
                                    Box(Modifier.pressable { openTile(t) }) { ServiceRow(t) }
                                }
                            }
                        }
                        val nearbyIds = nearby.map { it.id }.toSet()
                        val more = InicioRowsLogic.rotated(local.filter { it.id !in nearbyIds }, ui.reshuffleToken)
                        if (more.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            HomeSectionHeader("También", "Descubre más negocios", "Una selección distinta cada vez")
                            LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top) {
                                items(more, key = { it.id }) { card -> Box(Modifier.pressable { onOpenPlace(card) }) { DiscoverGridCard(card) } }
                            }
                        }
                    }
                }
                // Productos locales sobre verde (textos de Keyla, 1 Dic 2026), montado sobre la hoja.
                if (ui.localProducts.isNotEmpty()) item(key = "products") {
                    Column(
                        Modifier.pullUp(4.dp).fillMaxWidth()
                            .background(BuddyColor.Verde900, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .padding(top = 32.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        HomeSectionHeader("Compra", "Productos locales", "Directo de quien lo produce", onDark = true)
                        Row(Modifier.padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ClaimPill("Sin intermediarios"); ClaimPill("Precio local")
                        }
                        Text("Lo compras directo a quien lo cultiva o lo hace, a su precio real.", fontSize = 14.sp,
                             color = BuddyColor.Verde300, modifier = Modifier.padding(horizontal = Edge))
                        // Al tocar Inicio otra vez la fila vuelve al inicio (nueva clave).
                        androidx.compose.runtime.key(ui.reshuffleToken) {
                            LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top) {
                                items(ui.localProducts, key = { it.id }) { t -> Box(Modifier.pressable { openTile(t) }.testTag("productTile")) { SourceProductCard(t) } }
                            }
                        }
                    }
                }
            }
        }
        // Cuando el encabezado ya pasó, una franja tapa la zona de la hora.
        if (heroGone) Box(Modifier.fillMaxWidth().height(topInset).background(BuddyColor.Canvas))
    }
}

// ── Portada ─────────────────────────────────────────────────────────────────

@Composable
private fun Hero(topInset: Dp, title: String, slogan: String?, coverUrl: String?,
                 query: String, onQuery: (String) -> Unit, onSubmit: () -> Unit) {
    val photoHeight = topInset + 190.dp
    Box(Modifier.fillMaxWidth().padding(bottom = 26.dp)) {
        Box(Modifier.fillMaxWidth().height(photoHeight).background(BuddyColor.Brand)) {
            if (coverUrl != null) {
                AsyncImage(model = coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                           modifier = Modifier.fillMaxSize())
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            Column(Modifier.fillMaxSize().padding(start = Edge, end = Edge, top = topInset + 4.dp, bottom = 46.dp)) {
                Image(painterResource(R.drawable.buddy_logo_white), contentDescription = "Buddy",
                      modifier = Modifier.height(26.dp))
                Spacer(Modifier.weight(1f))
                Text(title, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold,
                     maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!slogan.isNullOrBlank()) {
                    Text(slogan, color = Color.White.copy(alpha = 0.95f), fontSize = 16.sp,
                         fontWeight = FontWeight.Medium, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        SearchField(query, onQuery, onSubmit,
                    Modifier.align(Alignment.BottomCenter).padding(horizontal = Edge).offset(y = 26.dp))
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onSubmit: () -> Unit, modifier: Modifier) {
    // Un toque en cualquier parte de la barra abre el teclado (Keyla, 25 Nov 2026).
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    Row(
        modifier.fillMaxWidth().height(52.dp)
            .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f))
            .background(BuddyColor.Surface, CircleShape)
            .clip(CircleShape)
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                       indication = null) { focus.requestFocus(); keyboard?.show() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = BuddyColor.InkMuted)
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("¿Qué quieres descubrir?", style = BuddyType.Body, color = BuddyColor.InkFaint)
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = BuddyType.Body.copy(color = BuddyColor.Ink),
                cursorBrush = SolidColor(BuddyColor.Brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("searchField")
                    .semantics { contentDescription = "¿Qué quieres descubrir?" },
            )
        }
        if (query.isNotEmpty()) {
            Icon(Icons.Filled.Cancel, contentDescription = "Borrar búsqueda", tint = BuddyColor.InkFaint,
                 modifier = Modifier.size(22.dp).clip(CircleShape).clickable { onQuery("") })
        }
    }
}

// ── Búsqueda ────────────────────────────────────────────────────────────────

@Composable
private fun SearchSection(query: String, results: List<ApiPlaceCard>, hits: Map<String, List<ProductHit>>,
                          onOpenPlace: (ApiPlaceCard) -> Unit) {
    if (results.isEmpty()) {
        Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Sin resultados para \"$query\"", style = BuddyType.Headline, color = BuddyColor.Ink)
            Text("Buscamos en lugares y en sus productos. Prueba con otra palabra, como café o miel.",
                 style = BuddyType.Footnote, color = BuddyColor.InkMuted)
        }
        return
    }
    // Rejilla de 2 columnas (iOS LazyVGrid), arriba alineada.
    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        results.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                pair.forEach { card ->
                    Column(Modifier.weight(1f).pressable { onOpenPlace(card) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PlaceCard(card, large = false, fillWidth = true)
                        hits[card.id.lowercase()]?.firstOrNull()?.let { p ->
                            Text(InicioRowsLogic.productLine(p.name, p.price), style = BuddyType.Caption1,
                                 color = BuddyColor.Brand, maxLines = 2, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ── Secciones ───────────────────────────────────────────────────────────────

/** "Productos locales": la cara de la tarjeta de producto del panel (foto
 *  cuadrada, nombre, precio y tamaño). Tocar abre el lugar en Productos. */
@Composable
private fun ProductsRow(tiles: List<InicioRowsViewModel.LocalProductTile>, token: Int,
                        title: String = "Productos locales", subtitle: String = "De los negocios de Villa Rica",
                        iconFor: String = "Productos locales",
                        onOpen: (InicioRowsViewModel.LocalProductTile) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RowHeader(title, subtitle, categoryIcon(iconFor))
        // Al tocar Inicio otra vez la fila vuelve al inicio (nueva clave).
        androidx.compose.runtime.key(token) {
            LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top) {
                items(tiles, key = { it.id }) { t ->
                    Box(Modifier.pressable { onOpen(t) }
                            .semantics { contentDescription = "${t.product.name}, de ${t.card.name}" }) {
                        com.buddy.app.features.trips.map.ProductCardFace(t.product, t.pres)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(title: String, subtitle: String?, items: List<ApiPlaceCard>, large: Boolean,
                     onSeeAll: (() -> Unit)?, onOpenPlace: (ApiPlaceCard) -> Unit,
                     icon: ImageVector? = null, capsuleAction: Boolean = false, tall: Boolean = false,
                     showsDistance: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RowHeader(title, subtitle, icon, onSeeAll, capsuleAction)
        LazyRow(contentPadding = PaddingValues(horizontal = Edge),
                horizontalArrangement = Arrangement.spacedBy(if (icon == null) 12.dp else 8.dp),
                verticalAlignment = Alignment.Top) {
            items(items, key = { it.id }) { card ->
                // En filas de categoría no se repite la categoría en cada tarjeta.
                Box(Modifier.pressable { onOpenPlace(card) }) {
                    PlaceCard(card, large = large, showsCategory = icon == null, tall = tall, showsDistance = showsDistance)
                }
            }
        }
    }
}

@Composable
private fun RowHeader(title: String, subtitle: String? = null, icon: ImageVector? = null,
                      onSeeAll: (() -> Unit)? = null, capsuleAction: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Edge), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) {
            Box(Modifier.size(40.dp).background(BuddyColor.PaleSage, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = BuddyColor.Brand, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = BuddyType.Title3, color = BuddyColor.Brand, modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, style = BuddyType.Footnote, color = BuddyColor.InkMuted, maxLines = 1,
                                       overflow = TextOverflow.Ellipsis)
        }
        if (onSeeAll != null) {
            if (capsuleAction) {
                Row(Modifier.heightIn(min = 44.dp).pressable(onSeeAll), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.height(34.dp).background(BuddyColor.SageTint, CircleShape).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Ver todos", style = BuddyType.FootnoteBold, color = BuddyColor.Brand)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.Brand, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                Box(Modifier.size(44.dp).pressable(onSeeAll).semantics { contentDescription = "Ver todo: $title" },
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp).background(BuddyColor.SageTint, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.Brand, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BuddyRow(name: String, unread: Boolean, onOpen: () -> Unit) {
    Row(Modifier.padding(horizontal = Edge).fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(CardCorner), ambientColor = Color.Black.copy(alpha = 0.05f), spotColor = Color.Black.copy(alpha = 0.05f))
            .background(BuddyColor.Surface, RoundedCornerShape(CardCorner)).pressable(onOpen).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Tu buddy: $name", style = BuddyType.Headline, color = BuddyColor.Ink)
            Text(if (unread) "Tienes un mensaje nuevo" else "Abrir conversación", style = BuddyType.Caption1, color = BuddyColor.InkMuted)
        }
        if (unread) Box(Modifier.size(8.dp).background(BuddyColor.Terracotta, CircleShape))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted)
    }
}

@Composable
private fun EmptyState() {
    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Todavía no hay lugares cerca", style = BuddyType.Headline, color = BuddyColor.Ink)
        Text("Cuando los negocios y lugares de la zona estén aprobados, aparecerán aquí.",
             style = BuddyType.Footnote, color = BuddyColor.InkMuted)
    }
}

/** Ubicación real del teléfono; null = sin ubicación → sin chip de km (Keyla, 29 Nov 2026). */
val LocalRealFix = androidx.compose.runtime.staticCompositionLocalOf<Pair<Double, Double>?> { null }

// ── Tarjeta ─────────────────────────────────────────────────────────────────

/** Foto primero; nombre en tinta; categoría con ícono; distancia solo en
 *  "Cerca de ti". Filas de categoría: foto vertical 4:5 de 150 dp. */
@Composable
fun PlaceCard(card: ApiPlaceCard, large: Boolean, showsCategory: Boolean = true, fillWidth: Boolean = false,
              /** Foto vertical 4:5 con categoría ("Más para descubrir", 23 Nov 2026). */
              tall: Boolean = false,
              /** Distancia también en tarjetas altas: "Cerca de ti" (Keyla, 24 Nov 2026). */
              showsDistance: Boolean = false,
              /** Ancho propio para filas compactas (perfil, Keyla 25 Nov 2026); misma forma 4:5. */
              widthOverride: androidx.compose.ui.unit.Dp? = null,
              /** Ciudad con un pin bajo la categoría (Negocio > Ubicaciones, 26 Nov 2026). */
              city: String? = null) {
    // Mismas medidas para todas las tarjetas de lugar: las de "Cerca de ti" (Keyla, 25 Nov 2026).
    val portrait = !large
    val width = widthOverride ?: if (large) 264.dp else if (portrait) 150.dp else 168.dp
    val ratio = if (portrait) 4f / 5f else 4f / 3f
    val shape = RoundedCornerShape(CardCorner)
    val sizeMod = if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(width)
    Column(
        sizeMod
            .shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.04f), spotColor = Color.Black.copy(alpha = 0.04f))
            .clip(shape).background(BuddyColor.Surface)
            .testTag("placeCard")
            .semantics(mergeDescendants = true) {},
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(BuddyColor.GroupedBg)) {
            AsyncImage(model = card.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                       modifier = Modifier.fillMaxSize())
            // Solo con la ubicación real; nunca medida desde el centro (Keyla, 29 Nov 2026).
            val fix = LocalRealFix.current
            val d = if (fix != null && card.lat != null && card.lng != null) {
                val r = FloatArray(1)
                android.location.Location.distanceBetween(fix.first, fix.second, card.lat, card.lng, r)
                InicioRowsLogic.distanceText(r[0].toInt())
            } else null
            if ((large || showsDistance) && d != null) {
                // Etiqueta del rediseño (iOS DistanceTag, Keyla, 1 Dic 2026).
                com.buddy.app.core.designsystem.components.DistanceTag(d, Modifier.padding(10.dp))
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(card.name, style = BuddyType.Headline, color = BuddyColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val cat = card.category
            if (showsCategory && !cat.isNullOrEmpty()) {
                // Ícono de Buddy en gris, como iOS (CategoryGlyph 16, inkMuted).
                com.buddy.app.core.designsystem.components.CategoryTag(cat)
            }
            if (!city.isNullOrEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // El pin de ubicación de siempre (Keyla, 26 Nov 2026): 12 de alto en 16 de ancho, como iOS.
                    Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) { com.buddy.app.core.designsystem.components.LocationPin(height = 12.dp) }
                    Text(city, style = BuddyType.Caption1, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CategoryListScreen(name: String, cards: List<ApiPlaceCard>, onBack: () -> Unit,
                               onOpenPlace: (ApiPlaceCard) -> Unit, modifier: Modifier) {
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Column(modifier.fillMaxSize().background(BuddyColor.Canvas).padding(top = topInset)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = BuddyColor.Brand) }
        }
        Text(name, style = BuddyType.DisplayXL, color = BuddyColor.Ink, modifier = Modifier.padding(horizontal = Edge))
        LazyColumn(contentPadding = PaddingValues(start = Edge, end = Edge, top = Edge, bottom = 96.dp),
                   verticalArrangement = Arrangement.spacedBy(18.dp)) {
            items(cards.chunked(2), key = { it.first().id }) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { c -> Box(Modifier.weight(1f).pressable { onOpenPlace(c) }) { PlaceCard(c, false, fillWidth = true) } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

// ── Piezas ──────────────────────────────────────────────────────────────────

@Composable
private fun CategoryBadge(category: String, diameter: Dp) {
    // Íconos propios de Buddy sobre salvia 50 (iOS CategoryIconBadge, 1 Dic 2026).
    Box(Modifier.size(diameter).background(BuddyColor.Salvia50, CircleShape), contentAlignment = Alignment.Center) {
        com.buddy.app.core.designsystem.components.CategoryGlyph(category, size = diameter * 0.55f)
    }
}

/** Ícono Material de respaldo de una categoría (la regla está en CategoryIcons). */
fun categoryIcon(category: String): ImageVector = com.buddy.app.core.designsystem.CategoryIcons.material(category)

/** Botón que se achica un poco al tocarlo (iOS .pressable). */
@Composable
internal fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    return this.scale(s).clickable(interactionSource = source, indication = null, onClick = onClick)
}

/** Esqueleto del Inicio (iOS HomeRowsSkeleton): la misma silueta que el
 *  estado cargado para que nada salte al llegar los lugares. */
@Composable
fun InicioRowsSkeleton(modifier: Modifier = Modifier) {
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Column(modifier.fillMaxSize().background(BuddyColor.Canvas)
            .semantics { contentDescription = "Cargando lugares" }) {
        Box(Modifier.fillMaxWidth().height(topInset + 190.dp).background(BuddyColor.GroupedBg))
        Spacer(Modifier.height(52.dp))
        Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(160.dp).height(28.dp).background(BuddyColor.GroupedBg, RoundedCornerShape(6.dp)))
            Box(Modifier.width(200.dp).height(14.dp).background(BuddyColor.GroupedBg, RoundedCornerShape(4.dp)))
        }
        listOf(true, false).forEach { large ->
            Spacer(Modifier.height(28.dp))
            Box(Modifier.padding(horizontal = Edge).width(120.dp).height(18.dp).background(BuddyColor.GroupedBg, RoundedCornerShape(4.dp)))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) {
                    Box(Modifier.width(if (large) 264.dp else 168.dp).height(if (large) 198.dp else 126.dp)
                        .background(BuddyColor.GroupedBg, RoundedCornerShape(CardCorner)))
                }
            }
        }
    }
}

/** Distancia en línea recta desde el usuario (como iOS), para tarjetas que llegan sin ella. */
private fun withDistance(cards: List<ApiPlaceCard>, lat: Double?, lng: Double?): List<ApiPlaceCard> {
    if (lat == null || lng == null) return cards
    return cards.map { c ->
        if (c.distanceMeters != null || c.lat == null || c.lng == null) c else {
            val out = FloatArray(1)
            android.location.Location.distanceBetween(lat, lng, c.lat, c.lng, out)
            c.copy(distanceMeters = out[0].toInt())
        }
    }
}
