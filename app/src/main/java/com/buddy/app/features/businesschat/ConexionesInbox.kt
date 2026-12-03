package com.buddy.app.features.businesschat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.place.BusinessPageLogic
import com.buddy.app.features.place.rememberPlaceServices

/** Borde punteado de la nota «Para empezar una conversación» (iOS #CFCDC4). */
private val TipBorder = Color(0xFFCFCDC4)

/**
 * Conversaciones con negocios (visitante) o preguntas de los visitantes (negocio activo):
 * buscar, filtros, filas con foto, sin leer y leído (tablero «Conexiones · Lista», iOS
 * BusinessInboxView, 1-2 Dic 2026). Vacía, muestra [empty].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitorInbox(onOpen: (BusinessChatTarget) -> Unit, empty: @Composable () -> Unit, reloadKey: Any? = null,
                 /** Negocio activo: las preguntas de los visitantes a ese negocio. */
                 farmId: String? = null,
                 vm: VisitorInboxViewModel = hiltViewModel()) {
    LaunchedEffect(reloadKey, farmId) { vm.load(farmId) }
    val s by vm.state.collectAsStateWithLifecycle()
    VisitorInboxContent(s, asBusiness = farmId != null, onRefresh = { vm.load(farmId) }, onOpen = onOpen, empty = empty)
}

/** La lista dibujada a partir de su estado (sin servidor: las pruebas la usan con datos inventados). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitorInboxContent(s: VisitorInboxViewModel.UiState, asBusiness: Boolean, onRefresh: () -> Unit,
                        onOpen: (BusinessChatTarget) -> Unit, empty: @Composable () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("todas") }
    when {
        s.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = BuddyColor.Verde900, strokeWidth = 2.5.dp) }
        s.items.isEmpty() -> PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            // Se puede jalar para recargar también cuando está vacía (p. ej. sin señal).
            LazyColumn(Modifier.fillMaxSize()) { item { Box(Modifier.fillParentMaxSize()) { empty() } } }
        }
        else -> PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            val list = remember(s.items, filter, query) { ConexionesLogic.filtered(s.items, filter, query, asBusiness) }
            LazyColumn(Modifier.fillMaxSize().testTag("conexionesList"),
                       contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
                       verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item(key = "search") { SearchField(query, asBusiness) { query = it } }
                item(key = "filters") {
                    val unreadTotal = s.items.count { ConexionesLogic.unreadCount(it, asBusiness) > 0 }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ConexionesLogic.filterOptions(asBusiness), key = { it.first }) { (key, label) ->
                            FilterPill(title = label, selected = filter == key, onClick = { filter = key },
                                       badge = if (key == "sinleer") unreadTotal else null)
                        }
                    }
                }
                if (list.isEmpty()) item(key = "none") {
                    Text(if (query.isBlank()) "No hay conversaciones con este filtro." else "No encontramos «${query.trim()}».",
                         fontSize = 15.sp, color = BuddyColor.InkMuted, modifier = Modifier.padding(top = 8.dp))
                } else item(key = "rows") {
                    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp))) {
                        list.forEachIndexed { i, c ->
                            ConversationRow(c, asBusiness) {
                                onOpen(BusinessChatTarget(title = ConexionesLogic.name(c, asBusiness), spotId = c.spotId, conversationId = c.id,
                                                          photoUrl = BusinessPhotos.photo(c.spotId, c.photoUrl), category = c.category))
                            }
                            if (i < list.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(BuddyColor.LineaSuave))
                        }
                    }
                }
                s.error?.let { e -> item(key = "error") { Text(e, fontSize = 13.sp, color = BuddyColor.InkMuted) } }
                if (!asBusiness) item(key = "tip") { StartTip() }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, asBusiness: Boolean, onQuery: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).background(Color.White, CircleShape).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BuddyIcon(BuddyIconName.Buscar, size = 18.dp, color = BuddyColor.InkMuted, duotone = false)
        Box(Modifier.weight(1f)) {
            val style = TextStyle(fontSize = 15.sp, color = BuddyColor.Verde900)
            if (query.isEmpty()) Text(if (asBusiness) "Buscar un visitante o mensaje" else "Buscar un negocio o mensaje",
                                      style = style.copy(color = BuddyColor.InkMuted), maxLines = 1)
            BasicTextField(query, onQuery, singleLine = true, textStyle = style, cursorBrush = SolidColor(BuddyColor.Verde900),
                           keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                           modifier = Modifier.fillMaxWidth().testTag("conexionesSearch"))
        }
        if (query.isNotEmpty()) {
            Box(Modifier.size(44.dp).pressable { onQuery("") }.semantics { contentDescription = "Borrar búsqueda" }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Cancel, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ConversationRow(c: BizConversation, asBusiness: Boolean, onClick: () -> Unit) {
    val services = rememberPlaceServices()
    LaunchedEffect(c.spotId) { if (!asBusiness && c.photoUrl == null) c.spotId?.let { BusinessPhotos.loadIfNeeded(services, it) } }
    val name = ConexionesLogic.name(c, asBusiness)
    val unread = ConexionesLogic.unreadCount(c, asBusiness)
    val mine = c.lastSender == (if (asBusiness) "business" else "traveler")
    val read = mine && ConexionesLogic.isRead(c.lastAt, c.otherReadAt)
    val sub = ConexionesLogic.rowSubtitle(c)
    Row(Modifier.fillMaxWidth().pressable(onClick)
            .semantics(mergeDescendants = true) { if (unread > 0) stateDescription = "$unread sin leer" }
            .padding(horizontal = 16.dp, vertical = 14.dp).testTag("conversationRow"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(if (asBusiness) null else BusinessPhotos.photo(c.spotId, c.photoUrl), name, 52)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (asBusiness) name else BusinessPageLogic.readableName(name), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                     color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(ConexionesLogic.whenText(c.lastAt), fontSize = 12.sp, fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal,
                     color = if (unread > 0) BuddyColor.Terracota600 else BuddyColor.InkMuted)
            }
            if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (read) ReadCheck(15)
                Text((if (mine) "Tú: " else "") + c.lastMessage.orEmpty(), fontSize = 14.sp,
                     fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                     color = if (unread > 0) BuddyColor.Verde900 else BuddyColor.InkMuted,
                     maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (unread > 0) {
                    Box(Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).background(BuddyColor.Terracotta, CircleShape)
                            .padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                        Text("$unread", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

/** Cómo empezar una conversación nueva (borde punteado, como el diseño). */
@Composable
private fun StartTip() {
    Row(Modifier.fillMaxWidth()
            .drawBehind {
                val w = 1.5.dp.toPx()
                drawRoundRect(TipBorder, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
                              cornerRadius = CornerRadius(18.dp.toPx()),
                              style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BuddyIcon(BuddyIconName.Consultar, size = 20.dp, color = BuddyColor.Verde900, duotone = false)
        Text(buildAnnotatedString {
            append("Para empezar una conversación, toca ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)) { append("Escribir") }
            append(" o ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)) { append("Preguntar") }
            append(" en la ficha de cualquier negocio.")
        }, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp), color = BuddyColor.InkMuted)
    }
}
