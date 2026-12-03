package com.buddy.app.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import coil.compose.AsyncImage
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.business.HoursSummary
import com.buddy.app.features.businesschat.BizCard
import com.buddy.app.features.businesschat.BusinessChatTarget
import com.buddy.app.features.community.Eyebrow
import com.buddy.app.features.community.Heavy
import com.buddy.app.features.community.TripReactionStore
import com.buddy.app.features.home.inicio.pressable
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.PlaceServices
import com.buddy.app.features.place.SavedProduct
import com.buddy.app.features.place.SavedProducts
import com.buddy.app.features.place.SpotSaves
import com.buddy.app.features.place.rememberPlaceServices
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Yo · Guardados (iOS SavedStore): lugares y publicaciones guardados; los productos
 * vienen de [SavedProducts]. Se borra al cerrar sesión.
 */
object SavedStore {
    val places = mutableStateListOf<ApiPlaceCard>()
    val trips = mutableStateListOf<ApiJourney>()
    var loaded by mutableStateOf(false); private set
    var failed by mutableStateOf(false); private set

    val total: Int get() = places.size + trips.size + SavedProducts.all.size

    suspend fun load(services: PlaceServices) = coroutineScope {
        val t = async { runCatching { services.place.savedTrips().items }.getOrNull() }
        val p = async { runCatching { services.place.savedPlaces().items }.getOrNull() }
        val r = async { SavedProducts.load(services) }
        val (trips, places) = t.await() to p.await()
        r.await()
        failed = trips == null && places == null
        // Sin señal se queda lo que ya se veía.
        if (trips != null) { this@SavedStore.trips.clear(); this@SavedStore.trips += trips }
        if (places != null) { this@SavedStore.places.clear(); this@SavedStore.places += places }
        loaded = true
    }

    /** Quita el lugar al instante; si el servidor falla, vuelve. */
    suspend fun removePlace(services: PlaceServices, card: ApiPlaceCard): Boolean {
        val i = places.indexOfFirst { it.id == card.id }
        if (i >= 0) places.removeAt(i)
        // La ficha lee SpotSaves: si estaba marcado, pasa a «no guardado» (o vuelve si falla).
        val ok = if (SpotSaves.isSaved(card.id)) SpotSaves.toggle(services, card.id)
                 else runCatching { services.place.unsaveSpot(card.id.lowercase()) }.isSuccess
        if (!ok && i >= 0) places.add(i.coerceAtMost(places.size), card)
        return ok
    }

    fun clear() { places.clear(); trips.clear(); loaded = false; failed = false }
}

/**
 * Abre un producto guardado en su detalle (el mismo de Inicio): busca el producto en su
 * negocio; si ya no está, avisa (iOS SavedProductDetailLoader).
 */
suspend fun openSavedProduct(services: PlaceServices, p: SavedProduct): Boolean {
    val spot = p.spotId?.lowercase() ?: return false
    val product = runCatching { services.home.spotProducts(spot) }.getOrNull()?.items?.firstOrNull { it.id == p.productId } ?: return false
    PlaceNav.openProduct(ApiPlaceCard(id = spot, name = p.businessName ?: "Negocio"), product)
    return true
}

/** Mis guardados: filtros, lugares para visitar, productos y servicios, fotos de la comunidad. */
@Composable
fun GuardadosSection(onOpenTrip: (ApiJourney) -> Unit) {
    val services = rememberPlaceServices()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf("todo") }
    LaunchedEffect(Unit) { if (!SavedStore.loaded) SavedStore.load(services) }
    // Guardar o quitar desde la Publicación actualiza la lista.
    LaunchedEffect(TripReactionStore.savedVersion) { if (SavedStore.loaded) SavedStore.load(services) }
    val products = SavedProducts.all
    when {
        !SavedStore.loaded -> Box(Modifier.fillMaxWidth().padding(top = 24.dp), Alignment.Center) {
            CircularProgressIndicator(color = BuddyColor.Verde900, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
        SavedStore.places.isEmpty() && SavedStore.trips.isEmpty() && products.isEmpty() -> SavedEmpty(SavedStore.failed)
        else -> Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterPill("Todo", filter == "todo", { filter = "todo" }) }
                item { FilterPill("Lugares · ${SavedStore.places.size}", filter == "lugares", { filter = "lugares" }) }
                item { FilterPill("Productos · ${products.size}", filter == "productos", { filter = "productos" }) }
                if (SavedStore.trips.isNotEmpty()) item {
                    FilterPill("Publicaciones · ${SavedStore.trips.size}", filter == "publicaciones", { filter = "publicaciones" })
                }
            }
            if (filter in setOf("todo", "lugares") && SavedStore.places.isNotEmpty()) SavedGroup("PARA VISITAR", "Lugares") {
                SavedStore.places.forEach { p ->
                    SavedPlaceRow(p, onOpen = { PlaceNav.openPlace(p) }) {
                        scope.launch { if (!SavedStore.removePlace(services, p)) Toast.makeText(ctx, "No se pudo quitar. Revisa tu conexión.", Toast.LENGTH_SHORT).show() }
                    }
                }
            }
            if (filter in setOf("todo", "productos") && products.isNotEmpty()) SavedGroup("PARA COMPRAR O RESERVAR", "Productos y servicios") {
                products.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { p ->
                            SavedProductTile(p, Modifier.weight(1f),
                                onOpen = { scope.launch {
                                    if (!openSavedProduct(services, p)) Toast.makeText(ctx, "Este producto ya no está disponible.", Toast.LENGTH_SHORT).show()
                                } },
                                onAsk = {
                                    PlaceNav.openChat(BusinessChatTarget(title = p.businessName ?: "Negocio", spotId = p.spotId,
                                        card = BizCard(kind = "product", title = p.name, price = p.price, imageUrl = p.imageUrl, productId = p.productId, spotId = p.spotId)))
                                },
                                onRemove = { scope.launch { if (!SavedProducts.toggle(services, p)) Toast.makeText(ctx, "No se pudo quitar. Revisa tu conexión.", Toast.LENGTH_SHORT).show() } })
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (filter in setOf("todo", "publicaciones") && SavedStore.trips.isNotEmpty()) SavedGroup("INSPIRACIÓN", "Fotos de la comunidad") {
                PhotoGrid3(SavedStore.trips, onOpenTrip)
            }
        }
    }
}

@Composable
private fun SavedGroup(eyebrow: String, title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Eyebrow(eyebrow)
            Text(title, fontSize = 19.sp, fontWeight = Heavy, color = BuddyColor.Verde900, modifier = Modifier.semantics { heading() })
        }
        content()
    }
}

@Composable
private fun SavedEmpty(failed: Boolean) {
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp))
               .padding(horizontal = 16.dp, vertical = 20.dp),
           horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(44.dp).background(BuddyColor.Salvia100, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.BookmarkBorder, null, tint = BuddyColor.Verde900, modifier = Modifier.size(20.dp))
        }
        Text(if (failed) "No pudimos cargar tus guardados" else "Aún no guardas nada", fontSize = 15.sp, fontWeight = FontWeight.Bold,
             color = BuddyColor.Verde900)
        Text(if (failed) "Desliza hacia abajo para intentar de nuevo."
             else "Toca Guardar en un lugar, un producto o una publicación de Comunidad y aparecerá aquí.",
             style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp), color = BuddyColor.InkMuted, textAlign = TextAlign.Center)
    }
}

/** Abierto hasta las…, Cerrado · abre…, o Abierto todo el día (iOS OpenStatusText). */
@Composable
internal fun OpenStatusText(hours: List<DayHours>?, alwaysOpen: Boolean) {
    when {
        alwaysOpen -> Text("Abierto todo el día", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Success)
        !hours.isNullOrEmpty() -> {
            val open = HoursSummary.isOpenNow(hours)
            val text = if (open) hours.firstOrNull { it.day == HoursSummary.today() }?.let { "Abierto hasta las ${HoursSummary.time(it.to)}" }
                       else null
            Text(text ?: HoursSummary.nowText(hours).replace("Cerrado ahora", "Cerrado"), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                 color = if (open) BuddyColor.Success else BuddyColor.Terracota600, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Fila de un lugar guardado: toda la fila abre el lugar; el marcador lo quita. */
@Composable
private fun SavedPlaceRow(card: ApiPlaceCard, onOpen: () -> Unit, onRemove: () -> Unit) {
    val services = rememberPlaceServices()
    var hours by remember(card.id) { mutableStateOf<List<DayHours>?>(null) }
    var alwaysOpen by remember(card.id) { mutableStateOf(false) }
    LaunchedEffect(card.id) {
        // Horario del negocio; si no tiene, el de la ficha turística.
        val h = SpotSaves.load(services, card.id)?.hours
        if (!h.isNullOrEmpty()) hours = h
        else runCatching { services.place.visitInfo(card.id.lowercase()).info }.getOrNull()?.let { v ->
            hours = v.hours; alwaysOpen = v.alwaysOpen == true && v.hours.isNullOrEmpty()
        }
    }
    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("savedPlaceRow"),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).pressable(onOpen), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
                if (card.coverUrl != null) AsyncImage(card.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp))
                else Icon(Icons.Outlined.Place, null, tint = BuddyColor.Verde900)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(card.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                YoLogic.placeSubtitle(card).takeIf { it.isNotEmpty() }?.let {
                    Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OpenStatusText(hours, alwaysOpen)
            }
        }
        Box(Modifier.size(48.dp).pressable(onRemove).semantics { contentDescription = "Quitar ${card.name} de guardados" },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Bookmark, null, tint = BuddyColor.Verde900, modifier = Modifier.size(22.dp))
        }
    }
}

/** Producto o servicio guardado: foto, nombre, negocio, precio y «Preguntar». */
@Composable
private fun SavedProductTile(p: SavedProduct, modifier: Modifier, onOpen: () -> Unit, onAsk: () -> Unit, onRemove: () -> Unit) {
    Column(modifier.background(Color.White, RoundedCornerShape(18.dp)).pressable(onOpen).padding(8.dp).testTag("savedProductTile"),
           verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)).background(BuddyColor.PaleSage), contentAlignment = Alignment.Center) {
            if (p.imageUrl != null) AsyncImage(p.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(120.dp))
            else Icon(Icons.Outlined.ShoppingBag, null, tint = BuddyColor.Verde900)
            Box(Modifier.align(Alignment.TopEnd).size(44.dp).pressable(onRemove).semantics { contentDescription = "Quitar ${p.name} de guardados" },
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(30.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Bookmark, null, tint = BuddyColor.Brand, modifier = Modifier.size(15.dp))
                }
            }
        }
        Text(p.name, style = TextStyle(fontSize = 14.sp, lineHeight = 18.sp), fontWeight = FontWeight.Bold, color = BuddyColor.Verde900,
             maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
        p.businessName?.let { Text(it, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp)) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(p.price.orEmpty(), fontSize = 15.sp, fontWeight = Heavy, color = BuddyColor.Verde900, maxLines = 1, modifier = Modifier.weight(1f))
            if (p.spotId != null) {
                Box(Modifier.height(28.dp).clip(CircleShape).background(BuddyColor.Verde900).pressable(onAsk).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center) {
                    Text("Preguntar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                }
            }
        }
    }
}

/** Cuadrícula de 3 columnas con fotos 3:4 (Guardados). */
@Composable
internal fun PhotoGrid3(items: List<ApiJourney>, onTap: (ApiJourney) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { j ->
                    val url = j.pageThumbs?.firstOrNull() ?: j.coverUrl ?: j.destination?.coverUrl
                    Box(Modifier.weight(1f).aspectRatio(3f / 4f).clip(RoundedCornerShape(14.dp)).background(BuddyColor.PaleSage)
                            .pressable { onTap(j) }
                            .semantics { contentDescription = "Foto de ${j.destination?.name ?: j.place?.name ?: "la comunidad"}" }) {
                        if (url != null) AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
