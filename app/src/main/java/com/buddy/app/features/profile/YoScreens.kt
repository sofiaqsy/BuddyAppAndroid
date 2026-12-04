package com.buddy.app.features.profile

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.BuildConfig
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.ApiUserRef
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.features.business.BusinessStore
import com.buddy.app.features.community.CommunityNav
import com.buddy.app.features.community.Eyebrow
import com.buddy.app.features.community.Heavy
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.place.PlaceServices
import com.buddy.app.features.place.rememberPlaceServices
import kotlinx.coroutines.launch

/**
 * Las pantallas de adentro de Yo (Ajustes, Editar perfil, Cambiar de cuenta, «Ver N»):
 * encima de la app y sin barra de pestañas, que solo va en la pantalla principal de
 * cada pestaña. Volver quita la de arriba.
 */
object YoNav {
    enum class Route { Settings, EditProfile, Accounts, Shares }
    val stack = mutableStateListOf<Route>()
    fun open(r: Route) { if (stack.lastOrNull() != r) stack += r }
    fun back() { stack.removeLastOrNull() }
    fun closeAll() { stack.clear() }
}

/** Fondo de las pantallas de Yo con el margen de la barra de estado. */
@Composable
private fun YoPage(testTag: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).windowInsetsPadding(WindowInsets.statusBars)
               .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 140.dp)
               .testTag(testTag),
           verticalArrangement = Arrangement.spacedBy(22.dp)) { content() }
}

@Composable
private fun YoTitle(title: String, eyebrow: String? = null, onBack: () -> Unit, backLabel: String = "Volver") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircleBackButton(onClick = onBack, label = backLabel)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            eyebrow?.let { Eyebrow(it) }
            Text(title, fontSize = if (eyebrow != null) 24.sp else 26.sp, fontWeight = Heavy, letterSpacing = (-0.5).sp,
                 color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
        }
    }
}

// ── Ajustes (tablero «Yo · Ajustes», 1 Dic 2026) ─────────────────────────────

@Composable
fun YoSettingsScreen(
    hasBusinesses: Boolean,
    onBack: () -> Unit,
    onPersonalData: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLogout: () -> Unit,
    onDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    YoPage("yoSettingsScreen") {
        YoTitle("Ajustes", onBack = onBack, backLabel = "Volver al perfil")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("TU CUENTA", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = BuddyColor.Terracota600,
                 modifier = Modifier.padding(start = 4.dp))
            Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))) {
                SettingsRow(Icons.Outlined.Person, "Datos personales", onClick = onPersonalData)
                SettingsDivider()
                // Android todavía no crea ni vincula negocios: cambiar de cuenta solo si ya hay uno.
                if (hasBusinesses) { SettingsRow(Icons.Outlined.SwapHoriz, "Cambiar de cuenta", onClick = onSwitchAccount); SettingsDivider() }
                SettingsRow(Icons.Outlined.Notifications, "Notificaciones") {
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                SettingsDivider()
                SettingsRow(Icons.Outlined.Language, "Idioma", value = "Español", onClick = null)
            }
        }
        Row(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).pressable(onLogout)
                .semantics(mergeDescendants = true) { role = Role.Button }.testTag("settingsLogout"),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp))
            Text("Cerrar sesión", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.heightIn(min = 48.dp).clip(CircleShape).pressable(onDelete).semantics(mergeDescendants = true) { role = Role.Button }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Delete, null, tint = DeleteRed, modifier = Modifier.size(18.dp))
                Text("Eliminar mi cuenta", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DeleteRed)
            }
            Text("Borra tu perfil, tus fotos y tus recomendaciones. Te pediremos confirmar antes.",
                 fontSize = 12.sp, color = BuddyColor.InkMuted, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 280.dp))
        }
        Text("Buddy · versión ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontSize = 12.sp, color = VersionGray,
             textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

private val DeleteRed = Color(0xFFB3261E)
private val VersionGray = Color(0xFF6B746F)

@Composable
private fun SettingsDivider() = Box(Modifier.fillMaxWidth().height(1.dp).background(BuddyColor.LineaSuave))

@Composable
private fun SettingsRow(icon: ImageVector, title: String, value: String? = null, onClick: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).then(if (onClick != null) Modifier.pressable(onClick) else Modifier)
            .semantics(mergeDescendants = true) { if (onClick != null) role = Role.Button }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = BuddyColor.Verde900, modifier = Modifier.weight(1f))
        value?.let { Text(it, fontSize = 14.sp, color = BuddyColor.InkMuted) }
        if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(20.dp))
    }
}

// ── Editar perfil / Datos personales ─────────────────────────────────────────

/** Nombre y estado. [onSave] avisa con true si el servidor guardó. */
@Composable
fun EditProfileScreen(name: String, bio: String, onBack: () -> Unit, onSave: (String, String, (Boolean) -> Unit) -> Unit) {
    var n by rememberSaveable { mutableStateOf(name) }
    var b by rememberSaveable { mutableStateOf(bio) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val canSave = n.isNotBlank() && !saving
    YoPage("editProfileScreen") {
        YoTitle("Editar perfil", onBack = onBack)
        ProfileField("Nombre", n, "Tu nombre", singleLine = true, tag = "editName") { n = it }
        ProfileField("Estado", b, "Ej. Curioseando, De paso por Villa Rica…", singleLine = false, tag = "editStatus") { b = it }
        error?.let { Text(it, fontSize = 13.sp, color = BuddyColor.ErrorRed) }
        Box(Modifier.fillMaxWidth().height(50.dp).clip(CircleShape)
                .background(if (canSave) BuddyColor.Verde900 else BuddyColor.InkMuted.copy(alpha = 0.4f))
                .then(if (canSave) Modifier.pressable {
                    saving = true; error = null
                    onSave(n.trim(), b.trim()) { ok ->
                        saving = false
                        if (ok) onBack() else error = "No se pudo guardar. Revisa tu conexión e intenta de nuevo."
                    }
                } else Modifier)
                .semantics { role = Role.Button }.testTag("editSave"),
            contentAlignment = Alignment.Center) {
            if (saving) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            else Text("Guardar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String, placeholder: String, singleLine: Boolean, tag: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.InkMuted)
        BasicTextField(value, onChange, singleLine = singleLine, maxLines = if (singleLine) 1 else 4,
            textStyle = TextStyle(fontSize = 16.sp, color = BuddyColor.Verde900), cursorBrush = SolidColor(BuddyColor.Verde900),
            modifier = Modifier.fillMaxWidth().testTag(tag),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 13.dp)) {
                    if (value.isEmpty()) Text(placeholder, fontSize = 16.sp, color = BuddyColor.InkMuted)
                    inner()
                }
            })
    }
}

// ── Cambiar de cuenta (tablero, 1 Dic 2026) ──────────────────────────────────

/** Mi perfil personal y mis negocios; la cuenta actual con check. */
@Composable
fun AccountSwitcherScreen(personName: String, personAvatar: String?, onBack: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val businesses by BusinessStore.businesses.collectAsState()
    val active by BusinessStore.activeFarmId.collectAsState()
    LaunchedEffect(Unit) { BusinessStore.load(ctx); runCatching { BusinessStore.sync(ctx) } }
    YoPage("accountSwitcherScreen") {
        YoTitle("Cambiar de cuenta", eyebrow = "TUS CUENTAS", onBack = onBack)
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))) {
            AccountRow(personName, "Perfil personal", selected = active == null, icon = {
                Box(Modifier.size(48.dp).clip(CircleShape).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
                    if (personAvatar != null) AsyncImage(personAvatar, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Filled.Person, null, tint = BuddyColor.Brand, modifier = Modifier.size(20.dp))
                }
            }) { BusinessStore.activate(ctx, null); onDone() }
            businesses.filter { it.farmId != null }.forEach { b ->
                SettingsDivider()
                AccountRow(b.name, "Negocio", selected = active == b.farmId, icon = {
                    Box(Modifier.size(48.dp).background(BuddyColor.Lienzo, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Storefront, null, tint = BuddyColor.Verde900, modifier = Modifier.size(20.dp))
                    }
                }) { BusinessStore.activate(ctx, b.farmId); onDone() }
            }
        }
    }
}

@Composable
private fun AccountRow(title: String, subtitle: String, selected: Boolean, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().pressable(onClick).semantics(mergeDescendants = true) { role = Role.Button; this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 14.dp).testTag("accountRow"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        icon()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 13.sp, color = BuddyColor.InkMuted, maxLines = 1)
        }
        if (selected) Box(Modifier.size(26.dp).background(BuddyColor.Verde900, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

// ── «Ver N»: Lugares que recomiendas ─────────────────────────────────────────

/**
 * Todas mis recomendaciones: filtros por categoría, «Recomendar» y los lugares
 * agrupados por ciudad. [load] trae la lista (30); null si no hubo señal.
 */
@Composable
fun MySharesScreen(
    load: suspend () -> List<ApiPlaceCard>?,
    openingId: String?,
    canDelete: Boolean,
    onBack: () -> Unit,
    onOpen: (ApiPlaceCard) -> Unit,
    onRecommend: () -> Unit,
    onDelete: (ApiPlaceCard, (Boolean) -> Unit) -> Unit,
    /** false: lugares de otra persona, sin Recomendar ni borrar (iOS, 3 Dic 2026). */
    isMine: Boolean = true,
) {
    var items by remember { mutableStateOf<List<ApiPlaceCard>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<ApiPlaceCard?>(null) }
    LaunchedEffect(Unit) { val r = load(); failed = r == null; items = r.orEmpty() }
    val list = items
    val categories = remember(list) { YoLogic.categoriesByCount(list.orEmpty()) }
    YoPage("mySharesScreen") {
        YoTitle(if (isMine) "Lugares que recomiendas" else "Lugares que recomienda",
                eyebrow = if (isMine) "TUS RECOMENDACIONES" else "RECOMENDACIONES", onBack = onBack)
        if (categories.size > 1) Row(Modifier.padding(horizontal = 0.dp).horizontalScroll(rememberScrollState()),
                                      horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Todos", filter == null, { filter = null }, height = 36.dp)
            categories.forEach { c -> FilterPill(c, filter == c, { filter = c }, height = 36.dp) }
        }
        if (isMine) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).dashed(20.dp).pressable(onRecommend)
                .semantics(mergeDescendants = true) { role = Role.Button }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).background(BuddyColor.PaleSage, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, null, tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Recomendar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                Text("Un lugar que te gustó", fontSize = 13.sp, color = BuddyColor.InkMuted)
            }
        }
        when {
            list == null -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = BuddyColor.InkMuted, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
            failed -> Text(if (isMine) "No pudimos cargar tus recomendaciones. Revisa tu conexión."
                           else "No pudimos cargar sus recomendaciones. Revisa tu conexión.", fontSize = 14.sp, color = BuddyColor.InkMuted)
            else -> YoLogic.cityGroups(list, filter).forEach { (city, places) ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(city, fontSize = 18.sp, fontWeight = Heavy, color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
                    places.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { p ->
                                RecommendedPlaceTile(p, Modifier.weight(1f), loading = openingId == p.id, onOpen = { onOpen(p) },
                                                     onLongPress = if (canDelete && isMine) ({ deleting = p }) else null)
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    deleting?.let { card ->
        RecommendationDeleteDialog(card, onDismiss = { deleting = null }) { done ->
            onDelete(card) { ok -> if (ok) items = items?.filter { it.id != card.id }; done(ok) }
        }
    }
}

// ── Eliminar una recomendación (Keyla, 2 Dic 2026) ───────────────────────────

/**
 * Quita mi recomendación de un lugar: cancela todas MIS publicaciones de ese lugar
 * (DELETE /journeys/:id, que las deja canceladas y privadas). /users/:id/shares solo
 * cuenta las completadas y públicas, así que el lugar sale del perfil sin tocar el lugar.
 */
suspend fun deleteMyRecommendation(services: PlaceServices, spotId: String, travelerId: String): Boolean = runCatching {
    val g = services.map.spotGallery(spotId, limit = 50)
    val ids = g.visits.filter { it.travelerId.equals(travelerId, ignoreCase = true) }.map { it.journeyId }.toSet()
    ids.forEach { services.home.cancelJourney(it) }
}.isSuccess

/** «¿Eliminar tu recomendación de X?»; si falla, «No se pudo eliminar». Mismo en Yo y en «Ver N». */
@Composable
internal fun RecommendationDeleteDialog(card: ApiPlaceCard, onDismiss: () -> Unit, onConfirm: ((Boolean) -> Unit) -> Unit) {
    var working by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    if (failed) {
        AlertDialog(onDismissRequest = onDismiss, containerColor = Color.White,
            title = { Text("No se pudo eliminar") }, text = { Text("Revisa tu conexión e inténtalo de nuevo.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK", color = BuddyColor.Verde900) } })
        return
    }
    AlertDialog(onDismissRequest = { if (!working) onDismiss() }, containerColor = Color.White,
        title = { Text("¿Eliminar tu recomendación de ${card.name}?") },
        text = { Text("Se quitarán tus fotos y tu comentario de este lugar.") },
        confirmButton = {
            TextButton(enabled = !working, onClick = {
                working = true
                onConfirm { ok -> working = false; if (ok) onDismiss() else failed = true }
            }) {
                if (working) CircularProgressIndicator(color = BuddyColor.ErrorRed, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                else Text("Eliminar", color = BuddyColor.ErrorRed)
            }
        },
        dismissButton = { TextButton(enabled = !working, onClick = onDismiss) { Text("Cancelar", color = BuddyColor.Verde900) } })
}

// ── Abrir mi Publicación de un lugar que recomiendo ──────────────────────────

/** Mis trips no siempre traen al autor; la Publicación lo necesita. */
internal fun withAuthor(j: ApiJourney, me: com.buddy.app.features.profile.data.ApiUser?): ApiJourney =
    if (j.users?.fullName != null || me == null) j else j.copy(users = ApiUserRef(me.id, me.fullName, me.avatarUrl))

/**
 * Abre la Publicación del lugar recomendado (la mía más reciente); si no hay, [onNoPost].
 * El trip de una recomendación no siempre está en «Mis fotos» (nace sin trip_id), así que
 * se busca también en la galería del lugar y se pide completo antes de abrir.
 */
class ShareOpener(private val services: PlaceServices, private val scope: kotlinx.coroutines.CoroutineScope) {
    var openingId by mutableStateOf<String?>(null); private set

    fun open(place: ApiPlaceCard, me: com.buddy.app.features.profile.data.ApiUser?, journeys: List<ApiJourney>, onNoPost: (ApiPlaceCard) -> Unit) {
        YoLogic.myPostFor(journeys, place.id)?.let { CommunityNav.openPost(withAuthor(it, me), spotCard = place); return }
        if (openingId != null) return
        openingId = place.id
        scope.launch {
            val g = runCatching { services.map.spotGallery(place.id) }.getOrNull()
            val mine = g?.visits?.filter { me != null && it.travelerId.equals(me.id, ignoreCase = true) }?.maxByOrNull { it.createdAt.orEmpty() }
            val j = mine?.let { runCatching { services.place.journey(it.journeyId) }.getOrNull() }
            openingId = null
            if (j != null) CommunityNav.openPost(withAuthor(j, me), spotCard = place) else onNoPost(place)
        }
    }
}

@Composable
internal fun rememberShareOpener(): ShareOpener {
    val services = rememberPlaceServices()
    val scope = rememberCoroutineScope()
    return remember(services, scope) { ShareOpener(services, scope) }
}
