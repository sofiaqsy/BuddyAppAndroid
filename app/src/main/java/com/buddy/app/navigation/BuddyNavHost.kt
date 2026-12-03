package com.buddy.app.navigation

import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.pointerInput
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.features.conexiones.ConexionesScreen
import com.buddy.app.features.home.InicioScreen
import com.buddy.app.features.messages.ChatScreen
import com.buddy.app.features.profile.YoScreen
import com.buddy.app.features.trips.TripsScreen

/**
 * Contenedor raíz — espejo de ContentView (iOS).
 * Los 4 tabs se mantienen vivos (igual que el TabView de iOS preserva
 * scroll/nav state); aquí usamos selección por estado en vez de NavHost
 * para el nivel tab, y cada tab tendrá su propio back stack interno.
 */
@Composable
fun BuddyRoot() {
    // Sesión verificada expirada (p. ej. tras reinstalar): pedir login con la
    // misma cuenta en vez de seguir como un guest nuevo. Espejo del sheet
    // IdentitySheet(purpose: .reauth) de iOS.
    ReauthPrompt()

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Inicio) }
    // Pestañas en fila como Facebook, igual que iOS (Keyla, 29 Nov 2026): tocar una
    // pestaña desliza toda la pantalla; también se pasa a la vecina con el dedo.
    // `selectedTab` cambia cuando la página se detuvo (no frena el primer cuadro).
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = selectedTab.ordinal) { AppTab.entries.size }
    val pagerScope = androidx.compose.runtime.rememberCoroutineScope()
    fun goTo(tab: AppTab) {
        pagerScope.launch {
            pagerState.animateScrollToPage(tab.ordinal,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 1f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
        }
    }
    LaunchedEffect(pagerState) {
        androidx.compose.runtime.snapshotFlow { pagerState.settledPage }.collect { selectedTab = AppTab.entries[it] }
    }
    LaunchedEffect(selectedTab) {
        if (pagerState.settledPage != selectedTab.ordinal && !pagerState.isScrollInProgress) goTo(selectedTab)
    }
    // Conserva el estado de cada tab mientras no está en pantalla.
    val tabStateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    // Tap en notificación push (ej. "buddy_approved") — ver PendingTabNavigation.
    val pendingTab by PendingTabNavigation.target.collectAsState()
    LaunchedEffect(pendingTab) {
        pendingTab?.let {
            android.util.Log.d("[BuddyRoot]", "consuming pendingTab=$it")
            selectedTab = it
            PendingTabNavigation.consume()
        }
    }
    var openChatId by rememberSaveable { mutableStateOf<String?>(null) }
    /** Conversación pendiente abierta desde "Consultar en X". */
    var conversacionAbierta by rememberSaveable { mutableStateOf(false) }
    var openChatCategory by rememberSaveable { mutableStateOf<String?>(null) }
    // Editor Memoir a pantalla completa — como iOS oculta tab bar y nav bar.
    // Triple (journey, initialPage, isStandaloneShare): -1 = nuevo momento,
    // índice = editar página. isStandaloneShare=true → "Compartir un lugar"
    // (Fase 2): publica solo al salir, sin botón "Publicar" aparte.
    var bookJourney by androidx.compose.runtime.remember {
        mutableStateOf<Triple<com.buddy.app.core.data.model.ApiJourney, Int, Boolean>?>(null)
    }
    // Mapa del trip a pantalla completa (espejo de TripDetailView en iOS)
    var mapJourney by androidx.compose.runtime.remember {
        mutableStateOf<com.buddy.app.core.data.model.ApiJourney?>(null)
    }
    /** El lugar que venía elegido al abrir el mapa, si se llegó tocando UNO
     *  concreto. Nulo cuando lo que se abrió es el destino entero. */
    var mapSpotId by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    /** La tarjeta del lugar tocado, por si no está en el mapa (sin local físico). */
    var mapSpotCard by androidx.compose.runtime.remember { mutableStateOf<com.buddy.app.features.trips.map.ApiGuideSpot?>(null) }
    var mapRecommend by androidx.compose.runtime.remember { mutableStateOf(false) }
    /** Perfil de otra persona, como capa encima de la app.
     *
     *  Encima y no en lugar de: montarlo con un `return` desmontaría el tab de
     *  debajo y volver reiniciaría su scroll y su estado. */
    var perfilAbierto by androidx.compose.runtime.remember {
        mutableStateOf<Triple<String, String?, String?>?>(null)
    }
    /** Sube con cada re-tap del tab Trips: la pantalla vuelve arriba y
     *  recarga las historias. */
    var tripsScrollToTop by androidx.compose.runtime.remember { mutableStateOf(0) }
    // Tocar Inicio estando en Inicio: otro orden y productos de nuevo (iOS).
    var inicioReselect by androidx.compose.runtime.remember { mutableStateOf(0) }
    /** "Mis trips" (Yo): los trips propios viven aquí desde que la pestaña
     *  pasó a ser Comunidad (Keyla, 19-20 Nov 2026, igual que iOS). */
    var misTripsOpen by androidx.compose.runtime.remember { mutableStateOf(false) }
    // Trip en curso abierto en su editor (Keyla, 28 Nov 2026): Agregar · Guardar · Publicar.
    var workspaceJourney by androidx.compose.runtime.remember { mutableStateOf<com.buddy.app.core.data.model.ApiJourney?>(null) }

    // Mismo ViewModel (scope de Activity) que usa el tab Conexiones —
    // el badge refleja chatStore.totalUnread como en iOS.
    val conexionesVm: com.buddy.app.features.conexiones.ConexionesViewModel =
        androidx.hilt.navigation.compose.hiltViewModel()
    val conexionesState by conexionesVm.state.collectAsState()
    // Preguntas a negocios sin responder: se suman al círculo rojo de Conexiones
    // y se recargan al volver a la app, como iOS (Keyla, 25 Nov 2026).
    val bizInboxVm: com.buddy.app.features.businesschat.VisitorInboxViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val bizPending by com.buddy.app.features.businesschat.BizPending.count.collectAsState()
    val activeFarmForBadge by com.buddy.app.features.business.BusinessStore.activeFarmId.collectAsState()
    androidx.lifecycle.compose.LifecycleResumeEffect(activeFarmForBadge) { bizInboxVm.load(activeFarmForBadge); onPauseOrDispose { } }
    // Misma instancia (scope de Activity) que usa InicioScreen — al cerrar el
    // chat hay que refrescar trip+match o la card del buddy queda huérfana.
    val homeVm: com.buddy.app.features.home.HomeViewModel =
        androidx.hilt.navigation.compose.hiltViewModel()

    // Mismo TripsViewModel (scope de Activity) que usa el tab — para refrescar
    // la bitácora al volver del book.
    val tripsVm: com.buddy.app.features.trips.TripsViewModel =
        androidx.hilt.navigation.compose.hiltViewModel()

    // El mapa del destino de un lugar con ese lugar elegido (el panel de siempre). Lo usan la
    // ciudad (comunidad viva) y el dueño que quiere editar su negocio.
    val abrirMapa: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = { card ->
        val destId = card.destinationId
        if (destId != null) {
            // Tocar un LUGAR abre el mapa con ese lugar ya elegido;
            // tocar una ciudad (comunidad viva) abre el destino
            // entero. Se distinguen por el id: la ciudad viaja como
            // tarjeta sintética cuyo id ES el del destino.
            mapSpotId = card.id.takeIf { it != destId }
            mapSpotCard = com.buddy.app.features.trips.map.ApiGuideSpot(
                id = card.id, name = card.name, lat = card.lat ?: 0.0, lng = card.lng ?: 0.0,
                coverUrl = card.coverUrl, destinationId = destId)
            mapJourney = com.buddy.app.core.data.model.ApiJourney(
                id = card.id,
                title = card.destinationName ?: card.name,
                status = "active",
                destination = com.buddy.app.core.data.model.ApiDestinationRef(
                    id = destId,
                    name = card.destinationName ?: card.name,
                    city = card.destinationName ?: card.name,
                    lat = card.lat,
                    lng = card.lng,
                ),
                destinationId = destId,
            )
        }
    }
    // Abre un lugar desde Inicio, Buscar, Listado y «Cerca de aquí» (iOS PlaceDestination):
    // miradores, naturaleza y plaza → su ficha turística; los negocios → su ficha propia
    // (2 Dic 2026). Las dos se abren encima y volver regresa a donde estabas.
    val abrirLugar: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = { card ->
        if (card.destinationId != null && card.id == card.destinationId) abrirMapa(card)
        else com.buddy.app.features.place.PlaceNav.openPlace(card)
    }

    // Íconos claros en la barra de estado sobre el encabezado verde de Inicio (iOS).
    val vistaRaiz = androidx.compose.ui.platform.LocalView.current
    val sistemaOscuro = androidx.compose.foundation.isSystemInDarkTheme()
    val inicioVerde = selectedTab == AppTab.Inicio && com.buddy.app.features.home.inicio.InicioChrome.headerVisible &&
        !conversacionAbierta && mapJourney == null && workspaceJourney == null && bookJourney == null &&
        openChatId == null && !misTripsOpen && perfilAbierto == null &&
        com.buddy.app.features.community.CommunityNav.post == null && com.buddy.app.features.community.CommunityNav.city == null &&
        com.buddy.app.features.home.inicio.InicioNav.buscar == null && com.buddy.app.features.home.inicio.InicioNav.listado == null &&
        !com.buddy.app.features.place.PlaceNav.isOpen
    androidx.compose.runtime.SideEffect {
        (vistaRaiz.context as? android.app.Activity)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, vistaRaiz).isAppearanceLightStatusBars = !inicioVerde && !sistemaOscuro
        }
    }

    // "Consultar en X" → la conversación a pantalla completa, ANTES del
    // Scaffold igual que el chat: una hoja modal dejaba la barra de tabs
    // asomando y se leía como algo encima del Home, no como la conversación en
    // la que estás. Es el mismo chat en un momento anterior, así que ocupa la
    // pantalla entera como el chat.
    if (conversacionAbierta) {
        com.buddy.app.features.home.ConversacionPendienteHost(
            homeVm = homeVm,
            matchingVm = androidx.hilt.navigation.compose.hiltViewModel(),
            onOpenTrips = { conversacionAbierta = false; selectedTab = AppTab.Trips },
            onOpenConexiones = { conversacionAbierta = false; selectedTab = AppTab.Conexiones },
            onClose = { conversacionAbierta = false },
        )
        return
    }

    // Mapa del trip → pantalla completa sin tab bar (como TripDetailView, iOS)
    mapJourney?.let { journey ->
        // Mapa: el arrastre del borde lo haría el mapa (se desplaza con el
        // dedo), así que aquí solo el volver del sistema — no lo tenía.
        androidx.activity.compose.BackHandler { mapJourney = null; mapSpotId = null; mapRecommend = false }
        com.buddy.app.features.trips.map.TripMapScreen(
            recommendMode = mapRecommend,
            journey = journey,
            initialSpotId = mapSpotId,
            initialSpot = mapSpotCard?.takeIf { it.id == mapSpotId },
            canRecommend = conexionesState.isApprovedBuddy || mapRecommend,
            onOpenBook = { j, page, isStandaloneShare ->
                mapJourney = null; mapSpotId = null
                bookJourney = Triple(j, page, isStandaloneShare)
            },
            onBack = { mapJourney = null; mapSpotId = null; mapRecommend = false },
        )
        return
    }

    // Editor abierto → pantalla completa SIN tab bar ni chrome (como iOS:
    // .toolbar(.hidden) + ignoresSafeArea). Flujo idéntico a TripEditorSheet:
    // del tap en "Tu historia empieza aquí" se entra DIRECTO al editor.
    workspaceJourney?.let { journey ->
        com.buddy.app.features.trips.memoir.TripEditorSheet(
            journey = journey,
            initialPage = -1,
            isTripWorkspace = true,
            onTripPublished = { tripsVm.load() },
            onDismiss = { workspaceJourney = null; tripsVm.load() },
        )
        return
    }
    bookJourney?.let { (journey, initialPage, isStandaloneShare) ->
        com.buddy.app.features.trips.memoir.TripEditorSheet(
            journey = journey,
            initialPage = initialPage,
            isStandaloneShare = isStandaloneShare,
            onDismiss = { bookJourney = null; tripsVm.load() },
        )
        return
    }

    // Si hay chat abierto, mostrar ChatScreen en overlay.
    // systemBarsPadding: el overlay vive fuera del Scaffold, sin él el header
    // queda bajo la barra de estado y el input bajo la barra de gestos.
    if (openChatId != null) {
        val cerrarChat = {
            openChatId = null; openChatCategory = null
            conexionesVm.load()
            homeVm.refreshTripState()
            // La fila "¿Una duda en X?" de Tu trip depende del match — si el
            // usuario cerró la ayuda dentro del chat, hay que recargarla.
            tripsVm.load()
        }
        // Jalar a la derecha (o el volver del sistema) cierra el chat.
        com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = cerrarChat) {
            ChatScreen(
                matchId = openChatId!!,
                title = "Chat",
                initialCategory = openChatCategory,
                onBack = cerrarChat,
                modifier = Modifier.systemBarsPadding(),
            )
        }
        return
    }

    // Lugar para recomendar (Yo y «Ver N»): su ficha en el mapa con «Añadir foto».
    val recommendPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = { card ->
        val destId = card.destinationId
        if (destId != null) {
            mapRecommend = true
            mapSpotId = card.id
            mapJourney = com.buddy.app.core.data.model.ApiJourney(
                id = card.id, title = card.destinationName ?: card.name, status = "active",
                destination = com.buddy.app.core.data.model.ApiDestinationRef(
                    id = destId, name = card.destinationName ?: card.name,
                    city = card.destinationName ?: card.name, lat = card.lat, lng = card.lng,
                ),
                destinationId = destId,
            )
        }
    }

    // Box y no dos hermanos sueltos: el perfil se dibuja ENCIMA del Scaffold,
    // tapando también la barra de tabs — es una pantalla, no un tab más.
    Box(Modifier.fillMaxSize()) {
    // Cuenta de negocio activa: el tab Yo pasa a ser "Negocio" (Android fase 2, 24 Nov 2026).
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val activeBizId by com.buddy.app.features.business.BusinessStore.activeFarmId.collectAsState()
    val bizList by com.buddy.app.features.business.BusinessStore.businesses.collectAsState()
    val activeBusiness = bizList.firstOrNull { it.farmId != null && it.farmId == activeBizId }
    Scaffold(
        containerColor = BuddyColor.Canvas,
        bottomBar = {
            // Con el teclado abierto la barra se esconde (iOS, Keyla 24 Nov 2026).
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            val imeOpen = androidx.compose.foundation.layout.WindowInsets.isImeVisible
            if (!imeOpen) BuddyTabBar(
                yoLabel = if (activeBusiness != null) "Negocio" else null,
                selected = selectedTab,
                position = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                unreadChats = conexionesState.totalUnread + bizPending,
                onSelect = { goTo(it) },
                onReselect = { tab ->
                    if (tab == AppTab.Trips) tripsScrollToTop++
                    if (tab == AppTab.Inicio) inicioReselect++
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        // Los tabs se quedan VIVOS una vez visitados, como el TabView de iOS.
        // Antes `when` descomponía el tab que dejabas y al volver se armaba de
        // cero: carrusel, fotos, escalas y efectos de entrada otra vez — se veía
        // como si Inicio recargara. SaveableStateProvider solo devolvía el
        // scroll; todo lo demás se rehacía. Ahora el tab oculto sigue compuesto
        // pero no se coloca: no se dibuja ni recibe toques, y al volver está tal
        // como lo dejaste. Se compone la primera vez que se visita, no al
        // arrancar, para no cargar cuatro pantallas de golpe.
        // Cada pestaña se arma al verse o al quedar al lado de la visible, y todas a los
        // 1,5 s; después siguen vivas (scroll y datos se conservan).
        var visitedTabs by androidx.compose.runtime.remember { mutableStateOf(setOf(selectedTab)) }
        val near = pagerState.targetPage
        val neighbours = AppTab.entries.filter { kotlin.math.abs(it.ordinal - near) <= 1 }.toSet()
        if (!visitedTabs.containsAll(neighbours)) visitedTabs = visitedTabs + neighbours
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); visitedTabs = AppTab.entries.toSet() }
        androidx.compose.foundation.pager.HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = AppTab.entries.size - 1,
            key = { it },
            modifier = Modifier.fillMaxSize(),
        ) { index ->
        val tab = AppTab.entries[index]
        if (tab !in visitedTabs) { Box(Modifier.fillMaxSize().background(BuddyColor.Canvas)); return@HorizontalPager }
        // Lo que sobra del deslizamiento de un carrusel no pasa al paginador: mover un
        // carrusel nunca cambia de pestaña.
        Box(Modifier.fillMaxSize().nestedScroll(SwallowHorizontal)) {
        when (tab) {
            // Inicio dibuja la portada detrás de la hora (igual que iOS): solo
            // recibe el margen de la barra de tabs, no el de arriba.
            AppTab.Inicio -> InicioScreen(
                Modifier.padding(bottom = padding.calculateBottomPadding()),
                reselectToken = inicioReselect,
                onOpenTrips = { selectedTab = AppTab.Trips },
                onOpenConexiones = { selectedTab = AppTab.Conexiones },
                onOpenChat = { matchId, category ->
                    openChatCategory = category
                    openChatId = matchId
                },
                onStartConversation = { conversacionAbierta = true },
                // El mapa del destino al que pertenece el lugar — el mismo que
                // abre un trip. Sin destination_id no hay guía que abrir y el
                // tap no hace nada, igual que en iOS.
                onOpenProfile = { id, nombre, avatar -> perfilAbierto = Triple(id, nombre, avatar) },
                onOpenPlace = abrirLugar,
            )
            AppTab.Trips -> com.buddy.app.features.community.CommunityScreen(
                modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
                onOpenProfile = { id, nombre, avatar -> perfilAbierto = Triple(id, nombre, avatar) },
                onOpenDestination = { destId, name ->
                    mapSpotId = null
                    mapJourney = com.buddy.app.core.data.model.ApiJourney(
                        id = destId, title = name, status = "active",
                        destination = com.buddy.app.core.data.model.ApiDestinationRef(id = destId, name = name, city = name),
                        destinationId = destId,
                    )
                },
                // «+»: el mismo flujo que Yo «Nuevo trip» (iOS, Keyla 1 Dic 2026).
                onNewTrip = {
                    workspaceJourney = tripsVm.state.value.selectedTrip
                        ?: com.buddy.app.features.trips.TripDraft.withPhotos(appCtx)
                        ?: com.buddy.app.features.trips.TripDraft.currentOrNew(appCtx)
                },
                scrollToTopToken = tripsScrollToTop,
            )
            // Sin trips en Conexiones (Keyla, 23 Nov 2026): el botón lleva a Inicio.
            AppTab.Conexiones -> ConexionesScreen(modifier, onOpenTrips = { selectedTab = AppTab.Inicio },
                businessFarmId = activeBusiness?.farmId, businessName = activeBusiness?.name,
                onOpenTraveler = { id, name -> perfilAbierto = Triple(id, name, null) })
            AppTab.Yo -> if (activeBusiness != null) com.buddy.app.features.business.BusinessHomeScreen(
                activeBusiness,
                modifier,
                onSwitchToPersonal = { com.buddy.app.features.business.BusinessStore.activate(appCtx, null) },
                onSignOut = {
                    com.buddy.app.features.business.FincasAuth.signOut(appCtx)
                    com.buddy.app.features.business.BusinessStore.clear(appCtx)
                },
                // Tocar una ubicación abre el lugar en el mapa, como desde Inicio (iOS).
                onOpenPlace = { card ->
                    val destId = card.destinationId
                    if (destId != null) {
                        mapSpotId = card.id
                        mapJourney = com.buddy.app.core.data.model.ApiJourney(
                            id = card.id, title = card.destinationName ?: card.name, status = "active",
                            destination = com.buddy.app.core.data.model.ApiDestinationRef(
                                id = destId, name = card.destinationName ?: card.name,
                                city = card.destinationName ?: card.name, lat = card.lat, lng = card.lng,
                            ),
                            destinationId = destId,
                        )
                    }
                },
            ) else YoScreen(
                modifier,
                onOpenTrips = { misTripsOpen = true },
                onOpenTripEditor = { workspaceJourney = it },
                onRecommendPlace = recommendPlace,
                onOpenPlace = { card ->
                    val destId = card.destinationId
                    if (destId != null) {
                        mapSpotId = card.id.takeIf { it != destId }
                        mapJourney = com.buddy.app.core.data.model.ApiJourney(
                            id = card.id,
                            title = card.destinationName ?: card.name,
                            status = "active",
                            destination = com.buddy.app.core.data.model.ApiDestinationRef(
                                id = destId,
                                name = card.destinationName ?: card.name,
                                city = card.destinationName ?: card.name,
                                lat = card.lat, lng = card.lng,
                            ),
                            destinationId = destId,
                        )
                    }
                },
                onOpenBook = { journey, page, isStandaloneShare ->
                    bookJourney = Triple(journey, page, isStandaloneShare)
                },
            )
        }
        }
        }
    }

    // El de debajo sigue compuesto, así que volver devuelve el Home tal como
    // estaba: mismo scroll, mismo carrusel. Con un `return` —el patrón de las
    // otras pantallas completas de aquí— se desmontaba y se reiniciaba.
    //
    // Se come los toques: si no, tocar una zona vacía del perfil llegaría a lo
    // que hay detrás.
    // Conversación con un negocio abierta desde su notificación.
    val bizChatId by com.buddy.app.features.businesschat.BizChatLinks.pending.collectAsState()
    bizChatId?.let { id ->
        val inbox by bizInboxVm.state.collectAsState()
        val conv = inbox.items.firstOrNull { it.id == id }
        val title = if (activeFarmForBadge != null) conv?.travelerName ?: "Visitante" else conv?.businessName ?: "Negocio"
        Box(Modifier.fillMaxSize().background(BuddyColor.Canvas).pointerInput(Unit) {}) {
            com.buddy.app.features.businesschat.BusinessChatScreen(
                target = com.buddy.app.features.businesschat.BusinessChatTarget(title = title, conversationId = id, spotId = conv?.spotId,
                    photoUrl = com.buddy.app.features.businesschat.BusinessPhotos.photo(conv?.spotId, conv?.photoUrl), category = conv?.category),
                onClose = { com.buddy.app.features.businesschat.BizChatLinks.pending.value = null; bizInboxVm.load(activeFarmForBadge) },
                onOpenTraveler = { tid, name -> perfilAbierto = Triple(tid, name, null) },
            )
        }
    }
    // "Mis trips" a pantalla completa, encima de la app (abre desde Yo).
    if (misTripsOpen) {
        Box(Modifier.fillMaxSize().background(BuddyColor.Canvas).pointerInput(Unit) {}) {
            com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { misTripsOpen = false }) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.statusBars)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                        androidx.compose.material3.IconButton(onClick = { misTripsOpen = false }) {
                            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = BuddyColor.Brand)
                        }
                    }
                TripsScreen(
                    Modifier,
                    embedded = true,
                onTripCancelled = { misTripsOpen = false },
                onOpenTripEditor = { misTripsOpen = false; workspaceJourney = it },
                onOpenPlace = { card ->
                    val destId = card.destinationId
                    if (destId != null) {
                        mapSpotId = card.id.takeIf { it != destId }
                        mapJourney = com.buddy.app.core.data.model.ApiJourney(
                            id = card.id,
                            title = card.destinationName ?: card.name,
                            status = "active",
                            destination = com.buddy.app.core.data.model.ApiDestinationRef(
                                id = destId,
                                name = card.destinationName ?: card.name,
                                city = card.destinationName ?: card.name,
                                lat = card.lat, lng = card.lng,
                            ),
                            destinationId = destId,
                        )
                    }
                },
                onOpenConexiones = { selectedTab = AppTab.Conexiones },
                onOpenBook = { journey, page, isStandaloneShare -> bookJourney = Triple(journey, page, isStandaloneShare) },
                onOpenMap = { mapJourney = it; mapSpotId = null },
                onPublished = { selectedTab = AppTab.Inicio },
                isApprovedBuddy = conexionesState.isApprovedBuddy,
                onOpenProfile = { id, nombre, avatar -> perfilAbierto = Triple(id, nombre, avatar) },
                scrollToTopToken = tripsScrollToTop,
                onOpenChat = { matchId -> openChatCategory = null; openChatId = matchId },
            )
                }
            }
        }
    }

    // «Comunidad · Ciudad»: pantalla completa, sin barra de pestañas (iOS).
    com.buddy.app.features.community.CommunityNav.city?.let { route ->
        Box(Modifier.fillMaxSize().background(BuddyColor.Hueso).pointerInput(Unit) {}) {
            com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { com.buddy.app.features.community.CommunityNav.closeCity() }) {
                com.buddy.app.features.community.CommunityCityScreen(
                    route = route,
                    onClose = { com.buddy.app.features.community.CommunityNav.closeCity() },
                    onOpenProfile = { id, nombre, avatar -> perfilAbierto = Triple(id, nombre, avatar) },
                )
            }
        }
    }

    // Inicio · Listado y Buscar (iOS, Keyla 1 Dic 2026): pantalla completa, sin barra de pestañas.
    // La ubicación real del teléfono: Listado y Buscar muestran la distancia como Inicio.
    val homeUbicacion by homeVm.state.collectAsState()
    val fixReal = homeUbicacion.realLat?.let { la -> homeUbicacion.realLng?.let { lo -> la to lo } }
    com.buddy.app.features.home.inicio.InicioNav.listado?.let { route ->
        val nav = com.buddy.app.features.home.inicio.InicioNav
        androidx.compose.runtime.CompositionLocalProvider(com.buddy.app.features.home.inicio.LocalRealFix provides fixReal) {
        Box(Modifier.fillMaxSize().background(BuddyColor.Hueso).pointerInput(Unit) {}) {
            com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { nav.closeListado() }) {
                androidx.compose.runtime.key(route) {
                    com.buddy.app.features.home.inicio.ListadoScreen(
                        route = route,
                        onClose = { nav.closeListado() },
                        // La ficha del lugar se abre encima y volver regresa al listado (iOS).
                        onOpenPlace = abrirLugar,
                        onOpenSearch = { nav.searchFromListado() },
                    )
                }
            }
        }
        }
    }
    com.buddy.app.features.home.inicio.InicioNav.buscar?.let { route ->
        val nav = com.buddy.app.features.home.inicio.InicioNav
        androidx.compose.runtime.CompositionLocalProvider(com.buddy.app.features.home.inicio.LocalRealFix provides fixReal) {
        Box(Modifier.fillMaxSize().background(BuddyColor.Hueso).pointerInput(Unit) {}) {
            com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { nav.closeBuscar() }) {
                com.buddy.app.features.home.inicio.BuscarScreen(
                    route = route,
                    onClose = { nav.closeBuscar() },
                    onOpenCategory = { cat -> nav.openListado(cat, route.businesses, route.all) },
                    // Lugares y productos se abren encima; volver regresa a la búsqueda (iOS).
                    onOpenPlace = abrirLugar,
                    onOpenProduct = { t -> com.buddy.app.features.place.PlaceNav.openProduct(t.card, t.product, t.pres?.id) },
                )
            }
        }
        }
    }

    // Perfil de otro viajero: debajo de las páginas de lugares, que se abren desde él.
    perfilAbierto?.let { (id, nombre, avatar) ->
        Box(
            Modifier
                .fillMaxSize()
                .background(BuddyColor.Canvas)
                .pointerInput(Unit) {},
        ) {
            // Mi propio perfil se muestra como la pantalla del tab Yo, que no
            // trae flecha de volver: sin esto, el botón del sistema saldría de
            // la app en vez de cerrar la capa.
            com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { perfilAbierto = null }) {
            com.buddy.app.features.profile.UserProfileScreen(
                travelerId = id,
                previewName = nombre,
                previewAvatarUrl = avatar,
                onBack = { perfilAbierto = null },
                onOpenTrips = { perfilAbierto = null; misTripsOpen = true },
                onOpenPlace = abrirLugar,
                vm = androidx.hilt.navigation.compose.hiltViewModel(key = id),
            )
            }
        }
    }

    // Yo: Ajustes, Editar perfil, Cambiar de cuenta y «Ver N» (sin barra de pestañas).
    com.buddy.app.features.profile.YoOverlays(onRecommendPlace = recommendPlace)

    // Páginas de lugares apiladas como la navegación de iOS (ficha turística o del negocio,
    // «Ver N», producto, pedir reserva, chat con el negocio): encima de Inicio, Buscar y
    // Listado; la Publicación que abre una foto va encima de ellas. Volver quita la de arriba.
    androidx.compose.runtime.CompositionLocalProvider(com.buddy.app.features.home.inicio.LocalRealFix provides fixReal) {
        val place = com.buddy.app.features.place.PlaceNav
        place.stack.forEachIndexed { i, screen ->
            androidx.compose.runtime.key(i, screen) {
                val fondo = when (screen) {
                    is com.buddy.app.features.place.PlaceNav.Screen.Tourist -> androidx.compose.ui.graphics.Color.White
                    is com.buddy.app.features.place.PlaceNav.Screen.Chat -> BuddyColor.Canvas
                    else -> BuddyColor.Lienzo
                }
                // Las de abajo siguen armadas (volver las deja como estaban), pero TalkBack solo lee la de arriba.
                val tapada = i < place.stack.lastIndex
                Box(Modifier.fillMaxSize().background(fondo).pointerInput(Unit) {}
                        .then(if (tapada) Modifier.clearAndSetSemantics {} else Modifier)) {
                    com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { place.back() }) {
                        when (screen) {
                            is com.buddy.app.features.place.PlaceNav.Screen.Tourist ->
                                com.buddy.app.features.place.TouristPlaceScreen(card = screen.card, onClose = { place.back() }, onOpenPlace = abrirLugar)
                            is com.buddy.app.features.place.PlaceNav.Screen.Business ->
                                // El dueño edita en el panel de siempre, en el mapa; al cerrarlo vuelve aquí.
                                com.buddy.app.features.place.BusinessPageScreen(card = screen.card, onClose = { place.back() }, onEdit = abrirMapa)
                            is com.buddy.app.features.place.PlaceNav.Screen.Products ->
                                com.buddy.app.features.place.BusinessProductsScreen(card = screen.card, onClose = { place.back() })
                            is com.buddy.app.features.place.PlaceNav.Screen.Product ->
                                com.buddy.app.features.place.ProductDetailScreen(route = screen.route, onClose = { place.back() })
                            is com.buddy.app.features.place.PlaceNav.Screen.Reserve ->
                                com.buddy.app.features.place.ServiceReserveScreen(route = screen.route, onClose = { place.back() })
                            is com.buddy.app.features.place.PlaceNav.Screen.Chat ->
                                com.buddy.app.features.businesschat.BusinessChatScreen(target = screen.target, onClose = { place.back() })
                            is com.buddy.app.features.place.PlaceNav.Screen.Community ->
                                com.buddy.app.features.place.PlaceCommunityScreen(route = screen.route, onClose = { place.back() })
                        }
                    }
                }
            }
        }
    }

    // «Comunidad · Publicación»: la misma página desde cualquier entrada (estándar
    // de publicaciones, Keyla 1 Dic 2026), encima de todo y sin barra de pestañas.
    com.buddy.app.features.community.CommunityNav.post?.let { route ->
        Box(Modifier.fillMaxSize().background(BuddyColor.Lienzo).pointerInput(Unit) {}) {
            com.buddy.app.core.designsystem.components.SwipeBackScreen(onBack = { com.buddy.app.features.community.CommunityNav.closePost() }) {
                androidx.compose.runtime.key(route.journey.id) {
                    com.buddy.app.features.community.PublicationScreen(
                        journey = route.journey,
                        startAtComments = route.comments,
                        onClose = { com.buddy.app.features.community.CommunityNav.closePost() },
                        // Recomendación: el lugar en el mapa de su destino.
                        onOpenPlace = { j ->
                            val spot = j.spot
                            val destId = j.destination?.id ?: j.destinationId
                            if (spot?.id != null && destId != null) {
                                val destName = j.destination?.name ?: j.place?.name ?: (spot.name ?: "")
                                mapSpotId = spot.id
                                mapSpotCard = com.buddy.app.features.trips.map.ApiGuideSpot(
                                    id = spot.id, name = spot.name ?: "", lat = spot.lat ?: 0.0, lng = spot.lng ?: 0.0,
                                    coverUrl = spot.coverUrl, destinationId = destId)
                                mapJourney = com.buddy.app.core.data.model.ApiJourney(
                                    id = spot.id, title = destName, status = "active",
                                    destination = com.buddy.app.core.data.model.ApiDestinationRef(id = destId, name = destName, city = destName),
                                    destinationId = destId,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
    }
}


/** "Tu sesión expiró" — la cuenta sigue existiendo; se recupera iniciando
 *  sesión con la misma cuenta de Google. No se puede cerrar sin elegir:
 *  descartarlo dejaría a la app sin sesión válida. */
@Composable
private fun ReauthPrompt(
    sessionVm: com.buddy.app.features.authentication.SessionViewModel =
        androidx.hilt.navigation.compose.hiltViewModel(),
) {
    val needsReauth by sessionVm.needsReauth.collectAsState()
    val isSigningIn by sessionVm.isSigningIn.collectAsState()
    val error by sessionVm.error.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    if (!needsReauth) return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = {},
        containerColor = BuddyColor.Surface,
        title = {
            androidx.compose.material3.Text(
                "Tu sesión expiró",
                style = com.buddy.app.core.designsystem.BuddyType.Headline,
                color = BuddyColor.Ink,
            )
        },
        text = {
            androidx.compose.material3.Text(
                error ?: "Inicia sesión de nuevo con tu cuenta para recuperar tus trips y tu perfil.",
                style = com.buddy.app.core.designsystem.BuddyType.Subhead,
                color = if (error != null) BuddyColor.ErrorRed else BuddyColor.InkMuted,
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = { sessionVm.signInWithGoogle(context) },
                enabled = !isSigningIn,
            ) {
                androidx.compose.material3.Text(
                    if (isSigningIn) "Conectando…" else "Continuar con Google",
                    style = com.buddy.app.core.designsystem.BuddyType.FootnoteBold,
                    color = BuddyColor.Brand,
                )
            }
        },
    )
}


/** Mide el contenido pero solo lo coloca si está visible. Un nodo sin colocar
 *  no se dibuja ni recibe toques, pero sigue compuesto: conserva su estado. */
/** Se queda con el sobrante horizontal de los hijos (carruseles) para que no mueva la página. */
private val SwallowHorizontal = object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
    override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset,
                              source: androidx.compose.ui.input.nestedscroll.NestedScrollSource) =
        androidx.compose.ui.geometry.Offset(available.x, 0f)
    override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity) =
        androidx.compose.ui.unit.Velocity(available.x, 0f)
}

/**
 * Entrada de la pestaña como iOS (Keyla, 29 Nov 2026): al llegar, el contenido aparece
 * con un fundido de 220 ms y sube 6 dp. Solo cambia la capa (graphicsLayer): nada se
 * recompone ni se recarga. Con las animaciones del sistema apagadas: solo el fundido, más corto.
 */
@Composable
private fun Modifier.tabEntrance(visible: Boolean): Modifier {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val reduceMotion = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val progress = remember { androidx.compose.animation.core.Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(visible) {
        if (first) { first = false; return@LaunchedEffect }
        if (!visible) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, androidx.compose.animation.core.tween(
            if (reduceMotion) 140 else 220,
            easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)))
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    return this.then(Modifier.graphicsLayer {
        val p = progress.value
        alpha = 0.15f + 0.85f * p
        translationY = if (reduceMotion) 0f else with(density) { 6.dp.toPx() } * (1f - p)
    })
}

private fun Modifier.soloSiVisible(visible: Boolean): Modifier =
    this.then(
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                if (visible) placeable.place(0, 0)
            }
        },
    )
