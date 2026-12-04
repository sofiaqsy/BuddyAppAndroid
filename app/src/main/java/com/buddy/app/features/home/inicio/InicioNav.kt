package com.buddy.app.features.home.inicio

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.buddy.app.core.data.model.ApiPlaceCard

/**
 * Buscar y Listado del Inicio rediseñado (iOS BuscarView y ListadoView, Keyla 1 Dic 2026)
 * como capas encima de la app, sin barra de pestañas (regla: la barra solo en la pantalla
 * principal de cada pestaña). Las dibuja BuddyNavHost; Inicio solo las abre.
 */
object InicioNav {
    /** Lo que Inicio ya cargó: Buscar busca aquí, sin red (funciona sin señal). */
    data class BuscarRoute(
        val categories: List<InicioRowsLogic.Shortcut>,
        val touristPlaces: List<ApiPlaceCard>,
        val businesses: List<ApiPlaceCard>,
        val products: List<InicioRowsViewModel.LocalProductTile>,
        /** Turísticos y negocios sin repetir: una categoría elegida en Buscar los lista. */
        val all: List<ApiPlaceCard>,
    )

    /** Una sola pantalla para todo lo que lista lugares (iOS ListadoRoute). */
    data class ListadoRoute(
        val title: String,
        val subtitle: String?,
        /** Categoría elegida al abrir; null = «Todos». */
        val category: String?,
        val places: List<ApiPlaceCard>,
        val eyebrow: String = "Visita",
    )

    var buscar by mutableStateOf<BuscarRoute?>(null); private set
    var listado by mutableStateOf<ListadoRoute?>(null); private set

    /** El último Buscar abierto: Listado vuelve a él con su lupa. */
    private var lastBuscar: BuscarRoute? = null

    fun openBuscar(route: BuscarRoute) { lastBuscar = route; listado = null; buscar = route }
    fun closeBuscar() { buscar = null }

    /**
     * Abre el Listado (iOS openListado): sin categoría o «Cerca de ti» = «Negocios» con los
     * negocios de la zona; una categoría = sus lugares entre todos (turísticos y negocios).
     */
    fun openListado(category: String?, local: List<ApiPlaceCard>, all: List<ApiPlaceCard>) {
        buscar = null
        listado = route(category, local, all)
    }

    fun route(category: String?, local: List<ApiPlaceCard>, all: List<ApiPlaceCard>): ListadoRoute =
        if (category == null || category == InicioRowsLogic.NEARBY_ROUTE) {
            ListadoRoute("Negocios", "Fincas, tostadurías y tiendas que puedes visitar.", null, local)
        } else {
            ListadoRoute(category, "Lugares de Villa Rica", category, all)
        }

    fun closeListado() { listado = null }

    /** Inicio desplazado a Negocios (aviso de Conexiones, iOS openInicioNegocios, 3 Dic 2026).
     *  Lo consume InicioRows cuando se ve. */
    var pendingNegocios by mutableStateOf(false)

    /** Cierra lo que esté abierto encima de Inicio, cambia a Inicio y baja a Negocios. */
    fun openNegocios() {
        buscar = null; listado = null
        pendingNegocios = true
        com.buddy.app.navigation.PendingTabNavigation.request(com.buddy.app.navigation.AppTab.Inicio)
    }

    /** La lupa del Listado: cierra el listado y abre Buscar con lo último que cargó Inicio. */
    fun searchFromListado() { listado = null; lastBuscar?.let { buscar = it } }
}

/** Si el encabezado verde de Inicio está a la vista (íconos claros en la barra de estado). */
object InicioChrome {
    var headerVisible by mutableStateOf(true)
}

/** Búsquedas recientes de este teléfono (iOS RecentSearches): comodidad local, no se sube. */
object RecentSearches {
    private const val PREFS = "buddy_busquedas"
    private const val KEY = "recientes"

    fun load(ctx: Context): List<String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

    fun add(ctx: Context, text: String) {
        val list = BuscarLogic.withRecent(load(ctx), text)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, list.joinToString("\n")).apply()
    }

    /** Al cerrar sesión: lo buscado es de otra persona. */
    fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}

/** Lógica pura de Buscar (iOS BuscarView), con pruebas unitarias. */
object BuscarLogic {
    const val MAX_RECENTS = 6

    fun words(query: String): List<String> = InicioRowsLogic.words(query)

    /** Todas las palabras dentro del texto, sin tildes ni mayúsculas. */
    fun matches(text: String?, words: List<String>): Boolean {
        if (words.isEmpty() || text == null) return false
        val f = InicioRowsLogic.fold(text)
        return words.all { f.contains(it) }
    }

    /** La lista de recientes con [text] primero, sin repetir (sin tildes ni mayúsculas), máx. 6. */
    fun withRecent(list: List<String>, text: String): List<String> {
        val t = text.trim()
        if (t.length < 2) return list
        val ft = InicioRowsLogic.fold(t)
        return (listOf(t) + list.filter { InicioRowsLogic.fold(it) != ft }).take(MAX_RECENTS)
    }

    /** Las partes del texto que coinciden con alguna palabra (para la negrita). */
    fun highlightRanges(text: String, words: List<String>): List<IntRange> {
        val folded = InicioRowsLogic.fold(text)
        // Plegar puede cambiar el largo (letras raras): sin la misma medida no se marca nada.
        if (folded.length != text.length) return emptyList()
        val marks = BooleanArray(text.length)
        for (w in words) {
            val i = folded.indexOf(w)
            if (i >= 0) for (k in i until i + w.length) marks[k] = true
        }
        val out = mutableListOf<IntRange>()
        var start = -1
        for (k in marks.indices) {
            if (marks[k] && start < 0) start = k
            if (!marks[k] && start >= 0) { out += start until k; start = -1 }
        }
        if (start >= 0) out += start until marks.size
        return out
    }

    /** Resultados agrupados como iOS: Categorías 3, Lugares turísticos 5, Negocios 6, Productos 6. */
    data class Results(
        val categories: List<InicioRowsLogic.Shortcut>,
        val tourist: List<ApiPlaceCard>,
        val businesses: List<ApiPlaceCard>,
        val products: List<InicioRowsViewModel.LocalProductTile>,
    ) {
        val isEmpty get() = categories.isEmpty() && tourist.isEmpty() && businesses.isEmpty() && products.isEmpty()
    }

    fun results(route: InicioNav.BuscarRoute, query: String): Results {
        val w = words(query)
        val tour = route.touristPlaces.filter { matches(it.name, w) || matches(it.category, w) }
        val tourIds = tour.map { it.id }.toSet()
        return Results(
            categories = route.categories.filter { matches(it.name, w) }.take(3),
            tourist = tour.take(5),
            businesses = route.businesses.filter { it.id !in tourIds && (matches(it.name, w) || matches(it.category, w)) }.take(6),
            products = route.products.filter { matches(it.product.name, w) || matches(it.card.name, w) }.take(6),
        )
    }

    /** «S/ 20 · 250 g · de Mashin» (iOS productSubtitle). */
    fun productSubtitle(t: InicioRowsViewModel.LocalProductTile): String {
        val price = tilePrice(t)
        return listOfNotNull(price?.let { com.buddy.app.core.data.model.soles(it) }, t.pres?.label,
                             "de ${InicioRowsLogic.readableBusinessName(t.card.name)}")
            .filter { it.isNotEmpty() }.joinToString(" · ")
    }

    /** Precio de la presentación, o el menor de las visibles. */
    fun tilePrice(t: InicioRowsViewModel.LocalProductTile): Double? =
        t.pres?.price ?: t.product.presentations.orEmpty().filter { it.visible != false }.mapNotNull { it.price }.minOrNull()

    /** Foto de la presentación, o la del producto. */
    fun tileCover(t: InicioRowsViewModel.LocalProductTile): String? = t.product.coverFor(t.pres)
}

/** Lógica pura del Listado (iOS ListadoView). */
object ListadoLogic {
    /** Categorías presentes en orden de aparición; la de apertura va primero. */
    fun categories(places: List<ApiPlaceCard>, opened: String?): List<String> {
        val out = places.mapNotNull { it.category?.takeIf { c -> c.isNotEmpty() } }.distinct().toMutableList()
        if (opened != null && out.remove(opened)) out.add(0, opened)
        return out
    }

    fun shown(places: List<ApiPlaceCard>, filter: String?): List<ApiPlaceCard> =
        if (filter == null) places else places.filter { it.category == filter }

    fun countLabel(n: Int): String = if (n == 1) "1 lugar" else "$n lugares"

    /** El título sigue al filtro: «Todos» desde una categoría no deja el nombre viejo. */
    fun title(route: InicioNav.ListadoRoute, filter: String?): String =
        filter ?: if (route.category != null) "Lugares" else route.title
}
