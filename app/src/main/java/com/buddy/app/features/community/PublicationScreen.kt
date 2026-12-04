package com.buddy.app.features.community

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.ThumbUp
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.LocationPin
import com.buddy.app.core.designsystem.components.photoSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Motivos para reportar un comentario (los mismos 6 de iOS y del chat del negocio). */
internal val CommentReportReasons = listOf(
    "spam" to "Spam o publicidad", "harassment" to "Acoso o insultos",
    "inappropriate_content" to "Contenido inapropiado", "fake_profile" to "Perfil falso",
    "safety_concern" to "Me preocupa la seguridad", "other" to "Otro motivo",
)

/**
 * «Comunidad · Publicación» (iOS TripCommentsView con post = true, tablero ComunidadPost,
 * Keyla 1 Dic 2026): barra con volver y Seguir, fotos del post, me gusta, comentarios,
 * guardar, compartir, texto y comentarios. Los comentarios se publican al instante;
 * reportar (6 motivos), bloquear y borrar (quien escribió o el autor del trip).
 * Respuestas de un nivel. Solo cuentas con sesión escriben.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun PublicationScreen(
    journey: ApiJourney,
    startAtComments: Boolean = false,
    onClose: () -> Unit,
    /** Lugar ya conocido (Yo): GET /journeys/:id trae spot_id pero no `spot` (iOS spotCard). */
    spotCard: com.buddy.app.core.data.model.ApiPlaceCard? = null,
    /** Recomendación: tocar el lugar abre su página (iOS PlaceDestination). */
    onOpenPlace: (com.buddy.app.core.data.model.ApiPlaceCard) -> Unit = {},
    /** Tocar la foto o el nombre del autor abre su perfil, también el tuyo (iOS, Keyla 3 Dic 2026). */
    onOpenProfile: (id: String, name: String?, avatarUrl: String?) -> Unit =
        { id, name, avatar -> com.buddy.app.features.place.PlaceNav.openTraveler(id, name, avatar) },
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val session by rememberMySession()
    val verified = session?.isVerified == true
    val me = session?.travelerId?.lowercase()

    val author = CommunityLogic.capitalized(journey.users?.fullName)
    val place = journey.destination?.name ?: journey.place?.name ?: ""
    val photos = remember(journey.id) {
        val thumbs = journey.pageThumbs.orEmpty()
        if (thumbs.size > 1) thumbs else listOfNotNull(CommunityLogic.cover(journey))
    }

    val items = remember(journey.id) { mutableStateListOf<TripComment>() }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<TripComment?>(null) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var reporting by remember { mutableStateOf<TripComment?>(null) }
    var blocking by remember { mutableStateOf<TripComment?>(null) }
    var showViewer by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    val commentsIndex = 3 // foto, acciones, texto, «Comentarios»

    suspend fun load() {
        loading = true
        runCatching { communityApi(ctx).comments(journey.id).items }
            .onSuccess { items.clear(); items.addAll(it); loadFailed = false }
            .onFailure { loadFailed = true }
        loading = false
        CommentCounts.set(journey.id, items.size)
    }
    LaunchedEffect(journey.id) {
        load()
    }
    LaunchedEffect(journey.id, startAtComments) {
        if (startAtComments) { delay(350); list.animateScrollToItem(commentsIndex) }
    }
    fun send() {
        val body = text.trim()
        if (body.isEmpty() || sending) return
        sending = true; error = null
        scope.launch {
            runCatching { communityApi(ctx).postComment(journey.id, NewTripComment(body, replyTo?.id)) }
                .onSuccess {
                    text = ""; replyTo = null
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    load()
                }
                .onFailure { e -> error = CommunityLogic.failureText("No se pudo enviar.", e) }
            sending = false
        }
    }
    fun remove(c: TripComment) {
        val before = items.toList()
        items.removeAll { it.id == c.id || it.parentId == c.id }
        CommentCounts.set(journey.id, items.size)
        scope.launch {
            val ok = runCatching { communityApi(ctx).deleteComment(c.id).isSuccessful }.getOrDefault(false)
            if (!ok) { items.clear(); items.addAll(before); CommentCounts.set(journey.id, items.size); notice = "No se pudo borrar." }
        }
    }
    fun report(c: TripComment, reason: String) {
        reporting = null
        scope.launch {
            val ok = runCatching { communityApi(ctx).report(c.id, CommentReport(reason)).isSuccessful }.getOrDefault(false)
            notice = if (ok) "Gracias. Lo revisaremos." else "No se pudo enviar el reporte."
        }
    }
    fun block(c: TripComment) {
        blocking = null
        scope.launch {
            val ok = runCatching { communityApi(ctx).block(c.author.id).isSuccessful }.getOrDefault(false)
            if (ok) {
                items.removeAll { it.author.id == c.author.id }
                CommentCounts.set(journey.id, items.size)
                notice = "Bloqueaste a ${CommunityLogic.capitalized(c.author.fullName ?: "esta persona")}."
            } else notice = "No se pudo bloquear."
        }
    }

    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).windowInsetsPadding(WindowInsets.statusBars).imePadding()
        .testTag("publicationScreen")) {
        // Barra: volver, autor, «destino · hace», Seguir.
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircleBackButton(onClose, label = "Volver a Comunidad")
            val uid = journey.users?.id ?: journey.userId
            // Sin id de autor no hay perfil que abrir: la fila no se toca.
            Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .then(if (uid != null) Modifier.clickable(onClickLabel = "Abre el perfil", role = Role.Button) {
                        onOpenProfile(uid, journey.users?.fullName, journey.users?.avatarUrl)
                    } else Modifier.semantics(mergeDescendants = true) {})
                    .testTag("publicationAuthor"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PersonAvatar(journey.users?.avatarUrl, author, 40.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(author, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = listOfNotNull(place, CommunityLogic.relativeAgo(journey.createdAt)).filter { it.isNotEmpty() }.joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (uid != null && uid.lowercase() != me) FollowButton(uid)
        }

        LazyColumn(state = list, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "photo") {
                val pager = rememberPagerState { photos.size.coerceAtLeast(1) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalPager(pager, Modifier.fillMaxWidth().height(470.dp)
                        .photoSource("post|" + journey.id)) { i ->
                        val url = photos.getOrNull(i)
                        // Sin franjas negras: la misma foto desenfocada rellena el fondo.
                        Box(Modifier.fillMaxSize().background(BuddyColor.Verde900)
                            .clickable(role = Role.Button) {
                                // La foto a pantalla completa nunca abre con el teclado encima.
                                focusManager.clearFocus(); keyboard?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showViewer = true
                            }
                            .semantics { contentDescription = "Ver foto en pantalla completa" }) {
                            if (url != null) {
                                AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(24.dp))
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.12f)))
                                AsyncImage(url, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                    // Puntos para pasar de foto (Keyla, 3 Dic 2026): solo con más de una.
                    if (photos.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Foto ${pager.currentPage + 1} de ${photos.size}" }) {
                        photos.indices.forEach { i ->
                            Box(Modifier.size(7.dp).background(
                                if (i == pager.currentPage) BuddyColor.Verde900 else BuddyColor.Verde900.copy(alpha = 0.25f), CircleShape))
                        }
                    }
                }
            }
            item(key = "actions") {
                val saved = TripReactionStore.state(journey).saved
                Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.padding(end = 6.dp)) { TripReactionButtons(journey, alwaysShowCount = true) }
                    Row(Modifier.height(48.dp).clickable(role = Role.Button) {
                            scope.launch { list.animateScrollToItem(commentsIndex) }
                            if (verified) runCatching { focus.requestFocus() }
                        }.semantics(mergeDescendants = true) { contentDescription = "Comentarios, ${items.size}" }
                        .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BuddyIcon(BuddyIconName.Consultar, size = 22.dp, color = BuddyColor.Verde900, duotone = false)
                        Text("${items.size}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clickable(enabled = verified, role = Role.Button) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            TripReactionStore.toggle(ctx, journey, "save")
                        }.semantics { contentDescription = if (saved) "Quitar de guardados" else "Guardar" },
                        contentAlignment = Alignment.Center) {
                        Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null,
                             tint = if (verified) BuddyColor.Verde900 else BuddyColor.Verde900.copy(alpha = 0.4f), modifier = Modifier.size(24.dp))
                    }
                    Box(Modifier.size(48.dp).clickable(role = Role.Button) {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "Publicación de $author en $place — en Buddy")
                            ctx.startActivity(Intent.createChooser(send, null))
                        }.semantics { contentDescription = "Compartir" }, contentAlignment = Alignment.Center) {
                        BuddyIcon(BuddyIconName.Compartir, size = 22.dp, color = BuddyColor.Verde900, duotone = false)
                    }
                }
            }
            item(key = "caption") {
                val spot = PublicationText.recommendedSpot(journey, spotCard)
                if (spot != null) {
                    val sub = listOfNotNull(spotCard?.category, place).filter { it.isNotBlank() }.joinToString(" · ")
                    RecommendationCaption(journey, spot.name.orEmpty(), spot.coverUrl ?: CommunityLogic.cover(journey), sub) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenPlace(PublicationText.placeCard(journey, spot, spotCard, place))
                    }
                } else PlainCaption(journey, author, place)
            }
            item(key = "commentsTitle") {
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp),
                       verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900)) { append("Comentarios ") }
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted)) { append("· ${items.size}") }
                    }, fontSize = 18.sp, modifier = Modifier.semantics { heading() })
                    if (loading && items.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = BuddyColor.Verde900, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        }
                    } else if (loadFailed && items.isEmpty()) {
                        // Sin señal: no decir «Aún no hay comentarios» cuando no se pudieron leer.
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("No pudimos cargar los comentarios.", fontSize = 14.sp, color = BuddyColor.InkMuted, modifier = Modifier.weight(1f))
                            Text("Reintentar", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                                 modifier = Modifier.clip(CircleShape).background(Color.White).border(1.dp, BuddyColor.Border, CircleShape)
                                     .clickable(role = Role.Button) { scope.launch { load() } }.padding(horizontal = 16.dp, vertical = 10.dp))
                        }
                    } else if (items.isEmpty()) EmptyComments(verified) { idea ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        text = idea; runCatching { focus.requestFocus() }
                    }
                }
            }
            items(orderedComments(items), key = { it.id }) { c ->
                CommentRow(c, verified, isMine = c.author.id.lowercase() == me,
                    onReply = { replyTo = c; runCatching { focus.requestFocus() } },
                    onDelete = { remove(c) }, onReport = { reporting = c }, onBlock = { blocking = c })
            }
            notice?.let { n -> item(key = "notice") {
                Text(n, fontSize = 13.sp, color = BuddyColor.InkMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            } }
        }

        // Caja para comentar, sobre la barra del sistema; con teclado, pegada a él.
        Column(Modifier.fillMaxWidth().background(Color.White)
                .drawTopBorder()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
               verticalArrangement = Arrangement.spacedBy(6.dp)) {
            replyTo?.let { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Respondiendo a ${CommunityLogic.capitalized(r.author.fullName)}", fontSize = 12.sp, color = BuddyColor.InkMuted,
                         modifier = Modifier.weight(1f))
                    Text("Cancelar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                         modifier = Modifier.clickable(role = Role.Button) { replyTo = null }.padding(8.dp))
                }
            }
            error?.let { Text(it, fontSize = 12.sp, color = BuddyColor.ErrorRed) }
            if (verified) {
                Row(Modifier.fillMaxWidth().background(BuddyColor.Hueso, RoundedCornerShape(22.dp))
                        .padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f)) {
                        if (text.isEmpty()) Text("Escribe un comentario", fontSize = 15.sp, color = BuddyColor.InkFaint)
                        BasicTextField(text, { text = it.take(500) }, maxLines = 4,
                            textStyle = TextStyle(fontSize = 15.sp, color = BuddyColor.Ink),
                            cursorBrush = SolidColor(BuddyColor.Verde900),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("commentField"))
                    }
                    val canSend = !sending && text.isNotBlank()
                    Box(Modifier.size(34.dp).clip(CircleShape)
                            .background(if (canSend || sending) BuddyColor.Verde900 else BuddyColor.Verde900.copy(alpha = 0.35f))
                            .clickable(enabled = canSend, role = Role.Button) { send() }
                            .semantics { contentDescription = "Enviar comentario" },
                        contentAlignment = Alignment.Center) {
                        if (sending) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        else Icon(Icons.Filled.ArrowUpward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                    Text("Inicia sesión para comentar", fontSize = 14.sp, color = BuddyColor.InkMuted)
                }
            }
        }
    }

    // Foto a pantalla completa: solo las fotos de esta publicación (Keyla, 2 Dic 2026).
    if (showViewer) {
        com.buddy.app.features.profile.StoryViewerDialog(
            journey = journey,
            thumbsProvider = { photos },
            onDismiss = { showViewer = false },
            journeys = listOf(journey),
            sourceKeyPrefix = "post|",
        )
    }

    reporting?.let { c ->
        AlertDialog(
            onDismissRequest = { reporting = null },
            containerColor = Color.White,
            title = { Text("Reportar comentario") },
            text = {
                Column {
                    Text("Lo revisamos en Buddy. La persona no sabrá quién reportó.", fontSize = 14.sp, color = BuddyColor.InkMuted)
                    Spacer(Modifier.height(8.dp))
                    CommentReportReasons.forEach { (code, label) ->
                        Text(label, fontSize = 16.sp, color = BuddyColor.Verde900,
                             modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { report(c, code) }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { reporting = null }) { Text("Cancelar", color = BuddyColor.Brand) } },
        )
    }
    blocking?.let { c ->
        AlertDialog(
            onDismissRequest = { blocking = null },
            containerColor = Color.White,
            title = { Text("¿Bloquear a ${c.author.fullName?.let { CommunityLogic.capitalized(it) } ?: "esta persona"}?") },
            text = { Text("No verás sus comentarios y no podrá comentar tus publicaciones.") },
            confirmButton = { TextButton(onClick = { block(c) }) { Text("Bloquear", color = BuddyColor.ErrorRed) } },
            dismissButton = { TextButton(onClick = { blocking = null }) { Text("Cancelar", color = BuddyColor.Brand) } },
        )
    }
}

private fun Modifier.drawTopBorder(): Modifier = this.then(Modifier.drawBehind {
    drawLine(BuddyColor.Border, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx())
})

private fun Modifier.drawBottomBorder(): Modifier = this.then(Modifier.drawBehind {
    drawLine(BuddyColor.Border, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx())
})

/** Texto del post y lugares etiquetados, sin repetir el destino de la cabecera. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlainCaption(journey: ApiJourney, author: String, place: String) {
    val text = PublicationText.caption(journey.title, journey.description, place)
    val chip = PublicationText.placeChip(journey.spot?.name ?: journey.place?.name, place)
    // Lugares etiquetados en «Etiqueta un lugar» (Keyla, 3 Dic 2026); si no hay, el lugar del post.
    val tags = journey.spotNames.orEmpty().ifEmpty { listOfNotNull(chip) }
    if (text.isEmpty() && tags.isEmpty()) return
    Column(Modifier.fillMaxWidth().drawBottomBorder().padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 18.dp),
           verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (text.isNotEmpty()) Text(buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$author ") }
            append(text)
        }, fontSize = 15.sp, color = BuddyColor.Verde900)
        if (tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tags.forEach { t ->
                Row(Modifier.height(36.dp).background(Color.White, CircleShape).padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LocationPin(height = 15.dp)
                    Text(t, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Recomendación (viene de «Recomendar»): lugar + «Lo que le gustó» + texto (diseño ComunidadRecomendacion). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecommendationCaption(journey: ApiJourney, spotName: String, cover: String?, place: String, onOpen: () -> Unit) {
    val (tags, text) = PublicationText.recommendation(journey.description)
    Column(Modifier.fillMaxWidth().drawBottomBorder().padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 20.dp),
           verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics(mergeDescendants = true) { contentDescription = "Recomienda $spotName. Abrir el lugar" }
                .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
                LocationPin(height = 18.dp)
                if (cover != null) AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.ThumbUp, null, tint = BuddyColor.Terracota600, modifier = Modifier.size(11.dp))
                    Text("RECOMIENDA", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, color = BuddyColor.Terracota600)
                }
                Text(spotName, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (place.isNotEmpty()) Text(place, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(20.dp))
        }
        if (tags.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Lo que le gustó", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BuddyColor.InkMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t ->
                    Row(Modifier.height(30.dp).background(BuddyColor.Salvia100, CircleShape).padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.Check, null, tint = BuddyColor.Verde900, modifier = Modifier.size(12.dp))
                        Text(t, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                    }
                }
            }
        }
        if (text.isNotEmpty()) Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = BuddyColor.Verde900)
    }
}

/** Sin comentarios: invita con ideas que llenan la caja de texto. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyComments(verified: Boolean, onIdea: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).padding(vertical = 18.dp, horizontal = 16.dp),
           horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(44.dp).background(BuddyColor.Salvia100, CircleShape), contentAlignment = Alignment.Center) {
            BuddyIcon(BuddyIconName.Consultar, size = 21.dp, color = BuddyColor.Verde900, duotone = false)
        }
        Text("Aún no hay comentarios", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
        Text(if (verified) "Sé la primera persona en comentar. Toca una idea o escribe la tuya." else "Inicia sesión para comentar.",
             fontSize = 13.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center)
        if (verified) FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                              verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("¡Qué buen lugar!", "¿Cómo llego?", "Quiero ir").forEach { idea ->
                Box(Modifier.height(34.dp).clip(CircleShape).background(BuddyColor.Lienzo)
                        .border(1.dp, BuddyColor.Border, CircleShape)
                        .clickable(role = Role.Button) { onIdea(idea) }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center) {
                    Text(idea, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                }
            }
        }
    }
}

/** Un comentario: avatar, nombre (y «Autor»), texto, «hace» · Responder y el menú ⋯. */
@Composable
internal fun CommentRow(
    c: TripComment,
    verified: Boolean,
    isMine: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
) {
    val name = CommunityLogic.capitalized(c.author.fullName)
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp + if (c.parentId == null) 0.dp else 42.dp, end = 12.dp, bottom = 14.dp)
            .testTag("commentRow"),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PersonAvatar(c.author.avatarUrl, name, 32.dp, BuddyColor.Terracotta, Color.White)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                if (c.isTripAuthor) Text("Autor", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900,
                    modifier = Modifier.background(BuddyColor.Salvia100, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
            }
            Text(c.body, fontSize = 14.sp, color = BuddyColor.Ink)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(CommunityLogic.relativeAgo(c.createdAt) ?: "", fontSize = 12.sp, color = BuddyColor.InkMuted)
                if (verified) {
                    Text("·", fontSize = 12.sp, color = BuddyColor.InkMuted)
                    Text("Responder", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted,
                         modifier = Modifier.clickable(role = Role.Button, onClick = onReply).padding(vertical = 6.dp, horizontal = 2.dp))
                }
            }
        }
        if (verified && (c.canDelete || !isMine)) Box {
            Box(Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button) { menu = true }
                .semantics { contentDescription = "Opciones del comentario" }, contentAlignment = Alignment.Center) {
                BuddyIcon(BuddyIconName.Mas, size = 18.dp, color = BuddyColor.InkMuted, duotone = false)
            }
            DropdownMenu(menu, { menu = false }, containerColor = Color.White) {
                if (c.canDelete) DropdownMenuItem(
                    text = { Text("Borrar", color = BuddyColor.ErrorRed) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = BuddyColor.ErrorRed) },
                    onClick = { menu = false; onDelete() })
                if (!isMine) {
                    DropdownMenuItem(text = { Text("Reportar") }, leadingIcon = { Icon(Icons.Outlined.Flag, null) },
                                     onClick = { menu = false; onReport() })
                    DropdownMenuItem(text = { Text("Bloquear", color = BuddyColor.ErrorRed) },
                                     leadingIcon = { Icon(Icons.Outlined.Block, null, tint = BuddyColor.ErrorRed) },
                                     onClick = { menu = false; onBlock() })
                }
            }
        }
    }
}
