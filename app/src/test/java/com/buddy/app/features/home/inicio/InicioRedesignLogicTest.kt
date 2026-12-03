package com.buddy.app.features.home.inicio

import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.designsystem.BuddyIconName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Inicio rediseñado, Buscar y Listado (iOS InicioRedesign, BuscarView, ListadoView; 1-2 Dic 2026). */
class InicioRedesignLogicTest {
    private fun card(id: String, cat: String? = null, d: Int? = null, delivers: Boolean? = null, name: String = id) =
        ApiPlaceCard(id = id, name = name, category = cat, distanceMeters = d, delivers = delivers)

    private fun tile(product: String, store: ApiPlaceCard, price: Double? = 10.0, unit: String? = "g", size: Double? = 250.0) =
        InicioRowsViewModel.LocalProductTile(
            id = "$product-${store.id}", card = store,
            product = FincasProduct(id = product, name = product,
                                    presentations = listOf(FincasProduct.Presentation(id = "p1", packSize = size, unit = unit, price = price))),
            pres = FincasProduct.Presentation(id = "p1", packSize = size, unit = unit, price = price),
        )

    // ── Nombres ─────────────────────────────────────────────────────────────
    @Test fun readableName_onlyChangesAllCaps() {
        assertEquals("Mashin", InicioRowsLogic.readableBusinessName("MASHIN"))
        assertEquals("Café El Mirador", InicioRowsLogic.readableBusinessName("CAFÉ EL MIRADOR"))
        assertEquals("Tienda Rosal", InicioRowsLogic.readableBusinessName("Tienda Rosal"))
        // Siglas cortas se quedan: «BBQ» no es «Bbq».
        assertEquals("BBQ", InicioRowsLogic.readableBusinessName("BBQ"))
        assertEquals("Moali Laboratorio & Tostaduria", InicioRowsLogic.readableBusinessName("Moali Laboratorio & Tostaduria"))
    }

    // ── Accesos por categoría ───────────────────────────────────────────────
    @Test fun shortcuts_onlyCategoriesWithPlaces_inDesignOrder() {
        val tourist = listOf(card("m", "Miradores"), card("n", "Naturaleza"))
        val local = listOf(card("c", "Cafeterías"), card("f", "Fincas"), card("x", "Recreación"))
        val s = InicioRowsLogic.shortcutItems(tourist, local)
        assertEquals(listOf("Miradores", "Fincas", "Cafeterías", "Naturaleza"), s.map { it.name })
        assertEquals(BuddyIconName.Miradores, s.first().icon)
    }
    @Test fun shortcuts_keepFirstRealNamePerIcon() {
        val s = InicioRowsLogic.shortcutItems(emptyList(), listOf(card("a", "Tiendas de productos"), card("b", "Productos locales")))
        assertEquals(listOf("Tiendas de productos"), s.map { it.name })
    }
    @Test fun serviceTypes_distinctInOrder() =
        assertEquals(listOf("Transporte", "Guías"), InicioRowsLogic.serviceTypes(listOf("Transporte", null, "", "Guías", "Transporte")))

    @Test fun allPlaces_touristFirst_noDuplicates() {
        val all = InicioRowsLogic.allPlaces(listOf(card("A"), card("b")), listOf(card("a"), card("c")))
        assertEquals(listOf("A", "b", "c"), all.map { it.id })
    }

    @Test fun locationLabel() {
        assertEquals("Activa tu ubicación", InicioRowsLogic.locationLabel(false, true, null))
        assertEquals("Estás en Villa Rica", InicioRowsLogic.locationLabel(true, true, "Lima"))
        assertEquals("Estás en Lima", InicioRowsLogic.locationLabel(true, false, "Lima"))
        assertEquals("Tu ubicación", InicioRowsLogic.locationLabel(true, false, null))
    }

    // ── A domicilio ─────────────────────────────────────────────────────────
    @Test fun delivers_countsAsLocal_butNeverNearby() {
        val near = card("near", d = 400); val delivering = card("del", d = 90_000, delivers = true); val far = card("far", d = 90_000)
        val local = InicioRowsLogic.local(listOf(near, delivering, far))
        assertEquals(listOf(near, delivering), local)
        assertEquals(listOf(near), InicioRowsLogic.nearby(listOf(near, card("del2", d = 100, delivers = true))))
    }

    // ── Buscar ──────────────────────────────────────────────────────────────
    @Test fun matches_allWordsWithoutAccents() {
        val w = BuscarLogic.words("CAFE rosal")
        assertTrue(BuscarLogic.matches("Café de Tienda Rosal", w))
        assertFalse(BuscarLogic.matches("Café Mirador", w))
        assertFalse(BuscarLogic.matches(null, w))
        assertFalse(BuscarLogic.matches("Café", emptyList()))
    }
    @Test fun recents_newestFirst_noDuplicates_max6() {
        var list = emptyList<String>()
        listOf("miel", "café", "a", "CAFE", "uno", "dos", "tres", "cuatro").forEach { list = BuscarLogic.withRecent(list, it) }
        assertEquals(listOf("cuatro", "tres", "dos", "uno", "CAFE", "miel"), list)
        assertEquals(list, BuscarLogic.withRecent(list, " x "))   // muy corta: no se guarda
    }
    @Test fun highlight_marksFoldedMatches() {
        assertEquals(listOf(0..3), BuscarLogic.highlightRanges("Cafeterías", listOf("cafe")))
        assertEquals(listOf(0..3, 8..12), BuscarLogic.highlightRanges("Café de Rosal", listOf("cafe", "rosal")))
        assertEquals(emptyList<IntRange>(), BuscarLogic.highlightRanges("Miel", listOf("cafe")))
    }
    @Test fun results_groupedWithLimits_touristNotRepeatedAsBusiness() {
        val tourist = listOf(card("t1", "Miradores", name = "Mirador del Café"))
        val biz = (1..8).map { card("b$it", "Cafeterías", name = "Café $it") } + card("t1", "Miradores", name = "Mirador del Café")
        val route = InicioNav.BuscarRoute(
            categories = listOf(InicioRowsLogic.Shortcut("Cafeterías", BuddyIconName.Cafeterias)),
            touristPlaces = tourist, businesses = biz,
            products = (1..8).map { tile("Café molido $it", biz[0]) }, all = tourist + biz,
        )
        val r = BuscarLogic.results(route, "cafe")
        assertEquals(1, r.categories.size)
        assertEquals(listOf("t1"), r.tourist.map { it.id })
        assertEquals(6, r.businesses.size)
        assertTrue(r.businesses.none { it.id == "t1" })
        assertEquals(6, r.products.size)
        assertTrue(BuscarLogic.results(route, "zzqx").isEmpty)
    }
    @Test fun productSubtitle_priceSizeAndStore() {
        assertEquals("S/ 10 · 250 g · de Mashin", BuscarLogic.productSubtitle(tile("Café", card("s", name = "MASHIN"))))
        assertEquals("de Tienda", BuscarLogic.productSubtitle(tile("Café", card("s", name = "Tienda"), price = null, unit = null, size = null)))
    }

    // ── Listado ─────────────────────────────────────────────────────────────
    @Test fun listado_openedCategoryFirst_andTitleFollowsFilter() {
        val places = listOf(card("a", "Fincas"), card("b", "Cafeterías"), card("c", "Fincas"), card("d", null))
        assertEquals(listOf("Cafeterías", "Fincas"), ListadoLogic.categories(places, "Cafeterías"))
        assertEquals(listOf("Fincas", "Cafeterías"), ListadoLogic.categories(places, null))
        assertEquals(listOf("a", "c"), ListadoLogic.shown(places, "Fincas").map { it.id })
        assertEquals(4, ListadoLogic.shown(places, null).size)
        assertEquals("1 lugar", ListadoLogic.countLabel(1)); assertEquals("3 lugares", ListadoLogic.countLabel(3))

        val byCategory = InicioNav.route("Fincas", listOf(card("l")), places)
        assertEquals("Fincas", ListadoLogic.title(byCategory, "Fincas"))
        assertEquals("Lugares", ListadoLogic.title(byCategory, null))   // «Todos» desde una categoría
        val negocios = InicioNav.route(null, listOf(card("l")), places)
        assertEquals("Negocios", ListadoLogic.title(negocios, null))
        assertEquals("Cafeterías", ListadoLogic.title(negocios, "Cafeterías"))
    }
    @Test fun listado_route_negociosUsesLocal_categoryUsesAll() {
        val local = listOf(card("l")); val all = listOf(card("t"), card("l"))
        val n = InicioNav.route(InicioRowsLogic.NEARBY_ROUTE, local, all)
        assertEquals("Negocios", n.title); assertEquals(local, n.places); assertEquals(null, n.category)
        assertEquals("Fincas, tostadurías y tiendas que puedes visitar.", n.subtitle)
        val c = InicioNav.route("Miradores", local, all)
        assertEquals("Miradores", c.title); assertEquals(all, c.places); assertEquals("Lugares de Villa Rica", c.subtitle)
    }
}
