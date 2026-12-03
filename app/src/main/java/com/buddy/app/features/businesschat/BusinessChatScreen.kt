package com.buddy.app.features.businesschat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.features.business.OwnerSpots
import com.buddy.app.features.business.SpotInfo
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.place.BusinessPageLogic
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.PlaceServices
import com.buddy.app.features.place.SpotSaves
import com.buddy.app.features.place.rememberPlaceServices
import kotlinx.coroutines.launch

/** Línea bajo la cabecera del chat (iOS #E4E2DA). */
private val HeaderLine = Color(0xFFE4E2DA)

/**
 * Foto del negocio para Conexiones y el chat: la que trae la conversación o el destino;
 * si no, la portada que subió el dueño (iOS OwnerPhotoStore.businessPhoto, 2 Dic 2026).
 * Una sola lectura por lugar mientras dura la app.
 */
object BusinessPhotos {
    private val covers = mutableStateMapOf<String, String>()
    private val requested = mutableSetOf<String>()

    fun photo(spotId: String?, given: String?): String? =
        given?.takeIf { it.isNotEmpty() } ?: spotId?.let { covers[it.lowercase()] }

    suspend fun loadIfNeeded(services: PlaceServices, spotId: String) {
        val id = spotId.lowercase()
        if (!synchronized(requested) { requested.add(id) }) return
        runCatching { services.business.ownerPhotos(id).photos }
            .onSuccess { list -> list.minByOrNull { it.position }?.url?.takeIf { it.isNotEmpty() }?.let { covers[id] = it } }
            .onFailure { synchronized(requested) { requested.remove(id) } }   // sin señal: se intenta otra vez
    }
}

/**
 * «Ver» de la tarjeta fija: el detalle del producto o, si no se encuentra, la página del
 * negocio (iOS openCardDetail). Se abren encima del chat; volver regresa a él.
 */
private suspend fun openCardDetail(services: PlaceServices, c: BizCard, target: BusinessChatTarget, side: String, photo: String?) {
    val spot = (c.spotId ?: target.spotId)?.lowercase() ?: return
    // En el lado del negocio el título del chat es el visitante: el nombre sale de sus lugares.
    val name = if (side == "business") OwnerSpots.map.value[spot] ?: OwnerSpots.map.value[spot.uppercase()] ?: "Tu negocio" else target.title
    val card = ApiPlaceCard(id = spot, name = name, category = target.category, coverUrl = photo)
    c.productId?.let { pid ->
        val p = runCatching { services.home.spotProducts(spot) }.getOrNull()?.items?.firstOrNull { it.id == pid }
        if (p != null) { PlaceNav.openProduct(card, p); return }
    }
    PlaceNav.openBusiness(card)
}

// ── Pantalla del chat (iOS BusinessChatView, tablero «Conexiones · Chat»): a pantalla completa ──

@Composable
fun BusinessChatScreen(target: BusinessChatTarget, onClose: () -> Unit, vm: BusinessChatViewModel = hiltViewModel(),
                       /** Lado negocio: tocar el nombre abre el perfil del visitante (iOS, 25 Nov 2026). */
                       onOpenTraveler: ((id: String, name: String) -> Unit)? = null) {
    LaunchedEffect(target) { vm.open(target) }
    val s by vm.state.collectAsStateWithLifecycle()
    BusinessChatContent(target, s, onClose, ChatActions(send = vm::send, removeCard = vm::removeCard, draftUsed = vm::draftUsed,
                                                          report = vm::report, block = vm::block), onOpenTraveler)
}

/** Lo que la pantalla del chat le pide al modelo. */
class ChatActions(
    val send: (text: String, onSent: () -> Unit) -> Unit,
    val removeCard: () -> Unit,
    val draftUsed: () -> Unit,
    val report: (reason: String) -> Unit,
    val block: () -> Unit,
)

/** El chat dibujado a partir de su estado (sin servidor: las pruebas lo usan con datos inventados). */
@Composable
fun BusinessChatContent(target: BusinessChatTarget, s: BusinessChatViewModel.UiState, onClose: () -> Unit, actions: ChatActions,
                        onOpenTraveler: ((id: String, name: String) -> Unit)? = null) {
    BackHandler(onBack = onClose)
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<SpotInfo?>(null) }
    val list = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val traveler = s.side == "traveler"
    val photo = if (traveler) BusinessPhotos.photo(target.spotId, target.photoUrl) else null
    val pinned = ConexionesLogic.pinnedCard(s.messages)

    LaunchedEffect(target.spotId) {
        val id = target.spotId ?: return@LaunchedEffect
        launch { if (target.photoUrl == null) BusinessPhotos.loadIfNeeded(services, id) }
        info = SpotSaves.load(services, id)
    }
    LaunchedEffect(s.messages.size) { if (s.messages.isNotEmpty()) list.animateScrollToItem(s.messages.lastIndex) }
    LaunchedEffect(s.draft) { s.draft?.let { text = it; actions.draftUsed() } }
    // Abierto y listo: el cursor en el cuadro de escribir, como iOS.
    LaunchedEffect(s.loading, s.blocked) { if (!s.loading && !s.blocked && s.conversationId != null) runCatching { focus.requestFocus() } }

    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).statusBarsPadding().navigationBarsPadding().imePadding()
               .testTag("businessChatScreen")) {
        ChatHeader(target, s, photo, ConexionesLogic.subtitleLine(s.side, target.category, info?.attendant?.replyTime), onClose, actions, onOpenTraveler)
        pinned?.let { c ->
            PinnedCard(c, canSeeDetail = c.kind == "product" && (c.spotId ?: target.spotId) != null,
                       onDetail = { scope.launch { openCardDetail(services, c, target, s.side, photo) } })
        }
        val maxBubble = (LocalConfiguration.current.screenWidthDp * 0.75f).dp
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list,
                   contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                   verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (s.loading) item {
                Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                    CircularProgressIndicator(color = BuddyColor.Verde900, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            } else if (s.messages.isEmpty()) item {
                Text(if (traveler) "Escribe tu mensaje. El negocio te responderá aquí." else "Aún no hay mensajes.",
                     fontSize = 13.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center,
                     modifier = Modifier.fillMaxWidth().padding(top = 40.dp, start = 24.dp, end = 24.dp))
            }
            itemsIndexed(s.messages, key = { _, m -> m.id }) { i, m ->
                MessageRow(s.messages, i, mine = m.senderRole == s.side, pinned = pinned, target = target, photo = photo,
                           otherReadAt = s.otherReadAt, maxBubble = maxBubble)
            }
        }
        if (traveler) PaymentNote()
        val quick = if (traveler && !s.blocked && text.isEmpty()) ConexionesLogic.quickQuestions(target.category, info?.paymentMethods.orEmpty()) else emptyList()
        if (quick.isNotEmpty()) QuickRow(quick) { q -> text = q; runCatching { focus.requestFocus() } }
        Composer(s, traveler, text, { text = it }, focus, target, onRemoveCard = actions.removeCard, onSend = { actions.send(text) { text = "" } })
    }
}

@Composable
private fun ChatHeader(
    target: BusinessChatTarget, s: BusinessChatViewModel.UiState, photo: String?, subtitle: String,
    onClose: () -> Unit, actions: ChatActions, onOpenTraveler: ((String, String) -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    var reportMenu by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val traveler = s.side == "traveler"
    val travelerId = s.travelerId.takeIf { !traveler }
    Column(Modifier.fillMaxWidth().background(BuddyColor.Lienzo)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircleBackButton(onClick = onClose, label = "Volver")
            Row(Modifier.weight(1f)
                    .then(if (travelerId != null && onOpenTraveler != null)
                        Modifier.pressable { onOpenTraveler(travelerId, target.title) }.semantics { contentDescription = "Ver perfil de ${target.title}" }
                    else Modifier),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(photo, target.title, 40)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(if (traveler) BusinessPageLogic.readableName(target.title) else target.title,
                         fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis,
                         modifier = Modifier.semantics { heading() })
                    if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Reportar y bloquear (contenido de usuarios).
            Box {
                Box(Modifier.size(48.dp).then(if (s.conversationId != null) Modifier.pressable { menu = true } else Modifier)
                        .semantics { contentDescription = "Más opciones" }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(44.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.MoreHoriz, null, tint = BuddyColor.Verde900)
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Reportar") }, onClick = { menu = false; reportMenu = true })
                    if (!s.blocked) DropdownMenuItem(text = { Text("Bloquear", color = BuddyColor.ErrorRed) }, onClick = { menu = false; confirmBlock = true })
                }
                DropdownMenu(expanded = reportMenu, onDismissRequest = { reportMenu = false }) {
                    BizReportReasons.forEach { (code, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { reportMenu = false; actions.report(code) })
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(HeaderLine))
    }
    if (confirmBlock) AlertDialog(
        onDismissRequest = { confirmBlock = false },
        title = { Text(if (traveler) "¿Bloquear a este negocio?" else "¿Bloquear a esta persona?") },
        text = { Text("Ya no podrán escribirse en esta conversación y desaparecerá de tu lista.") },
        confirmButton = { TextButton(onClick = { confirmBlock = false; actions.block() }) { Text("Bloquear", color = BuddyColor.ErrorRed) } },
        dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text("Cancelar") } },
    )
}

/** Círculo con la foto del negocio o la inicial. */
@Composable
internal fun Avatar(url: String?, name: String, size: Int, background: Color = BuddyColor.PaleSage) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        if (url != null) AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size.dp))
        else Text(name.take(1).uppercase(), fontSize = (size * 0.4f).sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
    }
}

/** La última tarjeta de la conversación, fija arriba: de qué se habla. */
@Composable
private fun PinnedCard(c: BizCard, canSeeDetail: Boolean, onDetail: () -> Unit) {
    var viewer by remember { mutableStateOf(false) }
    val key = "bizpinned|${c.imageUrl}"
    if (viewer && c.imageUrl != null) CardPhotoViewer(c, key) { viewer = false }
    Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp).fillMaxWidth()
            .shadow(5.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
            .background(Color.White, RoundedCornerShape(18.dp))
            .then(if (c.imageUrl != null) Modifier.pressable { viewer = true } else Modifier)
            .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            .testTag("chatPinnedCard"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
            if (c.imageUrl != null) AsyncImage(c.imageUrl, null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).then(com.buddy.app.core.designsystem.components.photoSourceModifier(key)))
            else Icon(if (c.kind == "product") Icons.Outlined.ShoppingBag else Icons.Outlined.Storefront, null, tint = BuddyColor.Verde900)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (c.kind == "product") "PREGUNTAS SOBRE" else "CONSULTA SOBRE", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                 letterSpacing = 1.sp, color = BuddyColor.Terracota600)
            Text(c.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!c.price.isNullOrEmpty() || !c.subtitle.isNullOrEmpty()) {
                Text(buildAnnotatedString {
                    c.price?.let { withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)) { append(it) } }
                    if (c.price != null && c.subtitle != null) append(" · ")
                    c.subtitle?.let { append(it) }
                }, fontSize = 13.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (canSeeDetail || c.imageUrl != null) {
            Box(Modifier.height(32.dp).clip(CircleShape).background(BuddyColor.Lienzo)
                    .then(if (canSeeDetail) Modifier.pressable(onDetail).semantics { contentDescription = "Ver ${c.title}" } else Modifier)
                    .padding(horizontal = 12.dp)
                    .testTag("chatPinnedSee"),
                contentAlignment = Alignment.Center) {
                Text("Ver", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
            }
        }
    }
}

/** La foto de la tarjeta a pantalla completa con nombre y precio, el mismo visor de los productos. */
@Composable
internal fun CardPhotoViewer(c: BizCard, key: String, onDismiss: () -> Unit) {
    val url = c.imageUrl ?: return
    val pages = com.buddy.app.core.designsystem.components.ViewerPages.make(listOf(listOf(url)))
    com.buddy.app.core.designsystem.components.PhotoViewerDialog(
        pages = pages, startPage = 0, onDismiss = onDismiss,
        headerFor = {
            com.buddy.app.core.designsystem.components.ViewerHeader(
                title = c.title,
                subtitle = listOfNotNull(c.price, c.subtitle).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { null },
                plain = true,
            )
        },
        sourceKey = { key },
    )
}

/** Un mensaje: el día si cambia, la tarjeta si no es la fija, la burbuja y, al final del grupo, la hora. */
@Composable
private fun MessageRow(messages: List<BizMessage>, i: Int, mine: Boolean, pinned: BizCard?, target: BusinessChatTarget,
                       photo: String?, otherReadAt: String?, maxBubble: androidx.compose.ui.unit.Dp) {
    val m = messages[i]
    val shape = ConexionesLogic.rowShape(messages, i)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (shape.newDay) ConexionesLogic.day(m)?.let { d ->
            Box(Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 8.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                Text(ConexionesLogic.dayLabel(d), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted,
                     modifier = Modifier.background(BuddyColor.Pista, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
        m.card?.takeIf { it != pinned }?.let { Box(Modifier.padding(bottom = 4.dp)) { CardView(it, target.cardLabel(it.kind)) } }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!mine) Box(Modifier.size(26.dp)) { if (shape.lastOfGroup) Avatar(photo, target.title, 26) }
            val r = RoundedCornerShape(
                topStart = if (!mine && !shape.firstOfGroup) 6.dp else 20.dp,
                topEnd = if (mine && !shape.firstOfGroup) 6.dp else 20.dp,
                bottomEnd = if (mine) 6.dp else 20.dp,
                bottomStart = if (!mine) 6.dp else 20.dp,
            )
            Text(m.body, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp), color = if (mine) Color.White else BuddyColor.Verde900,
                 modifier = Modifier.widthIn(max = maxBubble).background(if (mine) BuddyColor.Verde900 else Color.White, r)
                     .padding(horizontal = 14.dp, vertical = 10.dp))
        }
        if (shape.lastOfGroup) {
            Row(Modifier.padding(start = if (mine) 0.dp else 34.dp, end = if (mine) 4.dp else 0.dp, top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ConexionesLogic.timeText(m), fontSize = 11.sp, color = BuddyColor.InkMuted)
                if (mine && ConexionesLogic.isRead(m.createdAt, otherReadAt)) ReadCheck(15)
            }
        }
    }
}

/** Doble check verde: el otro lado ya lo leyó. */
@Composable
internal fun ReadCheck(size: Int) {
    Icon(Icons.Filled.DoneAll, contentDescription = "Leído", tint = BuddyColor.Success, modifier = Modifier.size(size.dp))
}

/** Nota de pago, centrada encima de las preguntas rápidas (solo el visitante). */
@Composable
private fun PaymentNote() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lock, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(14.dp))
        Text("Pagas directamente al negocio. Buddy no cobra ni guarda pagos.", style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
             color = BuddyColor.InkMuted, textAlign = TextAlign.Center)
    }
}

/** Preguntas rápidas: tocar una la pone en el cuadro de escribir. */
@Composable
private fun QuickRow(questions: List<String>, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        questions.forEach { q ->
            Box(Modifier.height(36.dp).clip(CircleShape).background(Color.White).border(1.dp, BuddyColor.BordeChip, CircleShape)
                    .pressable { onPick(q) }.padding(horizontal = 14.dp).testTag("chatQuickQuestion"),
                contentAlignment = Alignment.Center) {
                Text(q, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Composer(
    s: BusinessChatViewModel.UiState, traveler: Boolean, text: String, onText: (String) -> Unit, focus: FocusRequester,
    target: BusinessChatTarget, onRemoveCard: () -> Unit, onSend: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(BuddyColor.Lienzo).padding(horizontal = 14.dp).padding(top = 6.dp, bottom = 10.dp),
           verticalArrangement = Arrangement.spacedBy(8.dp)) {
        s.notice?.let { Text(it, fontSize = 12.sp, color = BuddyColor.Brand) }
        if (s.blocked) {
            Text(if (s.blockedByMe) "Bloqueaste esta conversación." else "Esta conversación ya no recibe mensajes.",
                 fontSize = 13.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center,
                 modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
            return@Column
        }
        s.pendingCard?.let { c ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardView(c, target.cardLabel(c.kind))
                Box(Modifier.size(48.dp).pressable(onRemoveCard).semantics { contentDescription = "Quitar tarjeta" }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(32.dp).background(BuddyColor.SageTint, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        s.error?.let { Text(it, fontSize = 12.sp, color = BuddyColor.ErrorRed) }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 13.dp)) {
                val style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, color = BuddyColor.Verde900)
                if (text.isEmpty()) Text(if (traveler) "Escribe tu mensaje…" else "Escribe tu respuesta…", style = style.copy(color = BuddyColor.InkMuted))
                BasicTextField(text, onText, textStyle = style, cursorBrush = SolidColor(BuddyColor.Verde900), maxLines = 4,
                               modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("chatInput"))
            }
            val canSend = text.isNotBlank() && !s.sending && s.conversationId != null
            Box(Modifier.size(48.dp).clip(CircleShape)
                    .background(if (canSend) BuddyColor.Verde900 else BuddyColor.InkMuted.copy(alpha = 0.4f))
                    .then(if (canSend) Modifier.pressable(onSend) else Modifier)
                    .semantics { contentDescription = "Enviar" }, contentAlignment = Alignment.Center) {
                if (s.sending) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else Icon(Icons.Filled.ArrowUpward, null, tint = Color.White)
            }
        }
    }
}

