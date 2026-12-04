package com.buddy.app.features.home.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.BackHitArea
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Buscar (iOS BuscarView, Keyla 1 Dic 2026): pantalla completa que se abre al tocar el
 * buscador de Inicio. Busca sin tildes ni mayúsculas en lo que Inicio ya cargó (funciona
 * sin señal): categorías, lugares turísticos, negocios y productos locales.
 */
@Composable
fun BuscarScreen(
    route: InicioNav.BuscarRoute,
    onClose: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenPlace: (ApiPlaceCard) -> Unit,
    onOpenProduct: (InicioRowsViewModel.LocalProductTile) -> Unit,
) {
    val ctx = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var recents by remember { mutableStateOf(RecentSearches.load(ctx)) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = rememberScrollState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val words = remember(query) { BuscarLogic.words(query) }

    // El teclado se abre solo, cuando la pantalla ya está puesta.
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(250)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    // Deslizar la lista cierra el teclado (iOS scrollDismissesKeyboard).
    LaunchedEffect(scroll.isScrollInProgress) { if (scroll.isScrollInProgress) keyboard?.hide() }

    fun saveRecent(text: String) { RecentSearches.add(ctx, text); recents = RecentSearches.load(ctx) }
    // Guarda la búsqueda (si tiene sentido), cierra Buscar y abre lo elegido.
    fun open(go: () -> Unit) {
        if (query.trim().length >= 4) saveRecent(query)
        keyboard?.hide()
        go()
    }

    Column(Modifier.fillMaxSize().background(BuddyColor.Hueso).padding(top = top).testTag("buscarScreen")) {
        // Encabezado: volver, campo con borde verde, borrar y lupa.
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Zona de toque más grande y vibración suave, como el botón volver de iOS (4 Dic 2026).
            val haptic = LocalHapticFeedback.current
            BackHitArea {
                Box(Modifier.size(44.dp).clip(CircleShape)
                        .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); keyboard?.hide(); onClose() }
                        .semantics { role = Role.Button; contentDescription = "Volver" },
                    contentAlignment = Alignment.Center) {
                    BuddyIcon(BuddyIconName.Atras, size = 22.dp, duotone = false)
                }
            }
            Row(
                Modifier.weight(1f).height(46.dp).background(Color.White, CircleShape)
                    .border(1.5.dp, BuddyColor.Verde900, CircleShape).padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("¿Qué quieres descubrir?", fontSize = 16.sp, color = BuddyColor.InkFaint, maxLines = 1)
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, color = BuddyColor.Verde900),
                        cursorBrush = SolidColor(BuddyColor.Verde900),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onSearch = { saveRecent(query); keyboard?.hide() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("buscarField")
                            .semantics { contentDescription = "¿Qué quieres descubrir?" },
                    )
                }
                if (query.isNotEmpty()) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(BuddyColor.Salvia50).clickable { query = "" }
                            .semantics { role = Role.Button; contentDescription = "Borrar búsqueda" },
                        contentAlignment = Alignment.Center) {
                        BuddyIcon(BuddyIconName.Cerrar, size = 14.dp, color = BuddyColor.Verde900, duotone = false)
                    }
                }
                Box(Modifier.size(36.dp).background(BuddyColor.Verde900, CircleShape), contentAlignment = Alignment.Center) {
                    BuddyIcon(BuddyIconName.Buscar, size = 18.dp, color = Color.White, duotone = false)
                }
            }
        }
        // Hoja blanca con lo sugerido o los resultados.
        Column(
            Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color.White)
                .imePadding().verticalScroll(scroll)
                .padding(start = HomeEdge, end = HomeEdge, top = 20.dp, bottom = 40.dp + bottom),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            val placeRow: @Composable (ApiPlaceCard) -> Unit = { card ->
                val dist = if (card.delivers == true) "A domicilio" else plainDistance(card)
                val sub = listOfNotNull(card.category, dist).filter { it.isNotEmpty() }.joinToString(" · ")
                SuggestionRow(
                    icon = { BuddyIcon(BuddyIconName.Distancia, size = 22.dp, color = BuddyColor.Verde900, duotone = false) },
                    title = highlighted(InicioRowsLogic.readableBusinessName(card.name), words),
                    subtitle = sub.ifEmpty { null }, fill = card.name, onFill = { query = it },
                ) { open { onOpenPlace(card) } }
            }
            val productRow: @Composable (InicioRowsViewModel.LocalProductTile) -> Unit = { t ->
                SuggestionRow(
                    icon = { BuddyIcon(BuddyIconName.Productos, size = 22.dp) },
                    title = highlighted(t.product.name, words),
                    subtitle = BuscarLogic.productSubtitle(t), fill = t.product.name, onFill = { query = it },
                ) { open { onOpenProduct(t) } }
            }
            val tourIds = route.touristPlaces.map { it.id }.toSet()

            if (words.isEmpty()) {
                // Sin texto: recientes, tres categorías y sugerencias de cada grupo.
                if (recents.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle("Búsquedas recientes")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recents, key = { it }) { r ->
                                Row(Modifier.height(34.dp).clip(CircleShape).border(1.dp, BuddyColor.Border, CircleShape)
                                        .clickable { query = r }.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BuddyIcon(BuddyIconName.Horario, size = 13.dp, color = BuddyColor.InkMuted, duotone = false)
                                    Text(r, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BuddyColor.Verde900, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                if (route.categories.isNotEmpty()) Group("Explora por categoría") {
                    route.categories.take(3).forEach { c ->
                        SuggestionRow(icon = { BuddyIcon(c.icon, size = 22.dp) },
                                      title = AnnotatedString(c.name), titleWeight = FontWeight.SemiBold,
                                      subtitle = null, fill = null, onFill = {}) { open { onOpenCategory(c.name) } }
                    }
                }
                if (route.touristPlaces.isNotEmpty()) Group("Lugares turísticos") { route.touristPlaces.take(3).forEach { placeRow(it) } }
                val biz = route.businesses.filter { it.id !in tourIds }
                if (biz.isNotEmpty()) Group("Negocios") { biz.take(3).forEach { placeRow(it) } }
                if (route.products.isNotEmpty()) Group("Productos locales") { route.products.take(3).forEach { productRow(it) } }
            } else {
                val r = remember(route, query) { BuscarLogic.results(route, query) }
                if (r.isEmpty) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Sin resultados para «$query»", style = BuddyType.Headline, color = BuddyColor.Verde900)
                        Text("Busca lugares, negocios y productos. Prueba con otra palabra, como café o miel.",
                             style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                    }
                }
                if (r.categories.isNotEmpty()) Group("Categorías") {
                    r.categories.forEach { c ->
                        SuggestionRow(icon = { BuddyIcon(c.icon, size = 22.dp) }, title = highlighted(c.name, words),
                                      subtitle = "Categoría", fill = c.name, onFill = { query = it }) { open { onOpenCategory(c.name) } }
                    }
                }
                if (r.tourist.isNotEmpty()) Group("Lugares turísticos") { r.tourist.forEach { placeRow(it) } }
                if (r.businesses.isNotEmpty()) Group("Negocios") { r.businesses.forEach { placeRow(it) } }
                if (r.products.isNotEmpty()) Group("Productos locales") { r.products.forEach { productRow(it) } }
            }
        }
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = BuddyColor.InkMuted)
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(title)
        content()
    }
}

/** Fila: ícono en cuadro salvia, título, subtítulo y la flecha que copia el texto al buscador. */
@Composable
private fun SuggestionRow(
    icon: @Composable () -> Unit,
    title: AnnotatedString,
    subtitle: String?,
    fill: String?,
    onFill: (String) -> Unit,
    titleWeight: FontWeight = FontWeight.Normal,
    onClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.weight(1f).clickable(onClick = onClick).semantics(mergeDescendants = true) { role = Role.Button }
                .testTag("buscarRow"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(40.dp).background(BuddyColor.Salvia50, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { icon() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = titleWeight, color = BuddyColor.Verde900, maxLines = 1,
                     overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1,
                                           overflow = TextOverflow.Ellipsis)
            }
        }
        if (fill != null) {
            Box(Modifier.size(36.dp, 44.dp).clickable { onFill(fill) }
                    .semantics { role = Role.Button; contentDescription = "Usar «$fill» en la búsqueda" },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.NorthWest, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** El texto con las letras buscadas en negrita (sin importar tildes ni mayúsculas). */
private fun highlighted(text: String, words: List<String>): AnnotatedString = buildAnnotatedString {
    append(text)
    BuscarLogic.highlightRanges(text, words).forEach { r ->
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), r.first, r.last + 1)
    }
}
