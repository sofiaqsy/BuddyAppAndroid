package com.buddy.app.features.place

import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.data.model.FincasProduct.Presentation
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.business.EntryInfo
import com.buddy.app.features.business.SpotInfo
import com.buddy.app.features.businesschat.BusinessChatTarget
import com.buddy.app.features.trips.map.ApiGalleryPhotoPage
import com.buddy.app.features.trips.map.ApiGalleryVisit
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Ficha del negocio, detalle de producto y pedir reserva (iOS, 2 Dic 2026). */
class BusinessPageLogicTest {
    private val L = BusinessPageLogic
    private val card = ApiPlaceCard(id = "SPOT-1", name = "MASHIN", category = "Cafeterías", lat = -10.73, lng = -75.27,
                                    coverUrl = "cover", coverUrls = listOf("c2", "cover"))

    private fun pres(id: String, price: Double?, size: Double? = 250.0, unit: String? = "g", photo: String? = null, visible: Boolean? = null) =
        Presentation(id = id, packSize = size, unit = unit, price = price, photoUrl = photo, visible = visible)

    private val coffee = FincasProduct(id = "p1", name = "Café molido", imageUrl = "prod",
                                       presentations = listOf(pres("a", 12.0, photo = "pa"), pres("b", 10.0, photo = "pb"),
                                                              pres("x", 99.0, visible = false)))
    private val tour = FincasProduct(id = "t1", name = "Tour del café",
                                     presentations = listOf(pres("t", 60.0, size = 1.0, unit = "por persona")))

    private fun visit(id: String, photos: List<String>, cover: String? = null) =
        ApiGalleryVisit(journeyId = id, photos = photos, photoPages = cover?.let { listOf(ApiGalleryPhotoPage(it)) })

    @Test fun readableName_onlyAllCaps() {
        assertEquals("Mashin", L.readableName("MASHIN"))
        assertEquals("Casa Verde", L.readableName("CASA VERDE"))
        assertEquals("Moali Laboratorio & Tostaduria", L.readableName("Moali Laboratorio & Tostaduria"))
        assertEquals("BAR", L.readableName("BAR"))   // 3 letras o menos: sigla, queda igual
    }

    @Test fun money_twoDecimals() {
        assertEquals("S/ 50.00", L.money(50.0))
        assertEquals("S/ 25.90", L.money(25.9))
    }

    @Test fun titleTexts() {
        assertEquals("CAFETERÍAS · VILLA RICA", L.eyebrow(card))
        assertEquals("CAFETERÍAS · OXAPAMPA", L.eyebrow(card.copy(destinationName = "Oxapampa")))
        val week = (0..6).map { DayHours(it, true, 480, 1200) }
        assertEquals(true to "Abierto · cierra 8:00 p. m.",
                     L.openText(week, isOpenNow = { true }, nowText = { "Abierto ahora · cierra 8:00 p. m." }))
        assertEquals(false to "Cerrado · abre mañana 8:00 a. m.",
                     L.openText(week, isOpenNow = { false }, nowText = { "Cerrado ahora · abre mañana 8:00 a. m." }))
        assertNull(L.openText(week.take(3)))
        assertNull(L.openText(null))
        assertEquals("Abierto" to " · cierra 8:00 p. m.", L.statusParts("Abierto · cierra 8:00 p. m."))
        assertEquals("Cerrado" to "", L.statusParts("Cerrado"))
    }

    @Test fun photos_onlyOwner_elseCard_elseTravelers() {
        val visits = listOf(visit("v1", listOf("o1", "t1", "t1")), visit("v2", listOf("t2")))
        // Con fotos del negocio, arriba solo esas (iOS, Keyla 4 Dic 2026): ni la tarjeta ni viajeros.
        assertEquals(listOf("o1", "o2"), L.heroPhotos(card, listOf("o1", "", "o2", "o1"), visits))
        // Sin fotos del negocio: la portada de la tarjeta.
        assertEquals(listOf("cover", "c2"), L.heroPhotos(card, emptyList(), visits))
        // Sin fotos del negocio ni de la tarjeta: las de viajeros, sin repetir.
        val bare = card.copy(coverUrl = null, coverUrls = null)
        assertEquals(listOf("o1", "t1", "t2"), L.heroPhotos(bare, emptyList(), visits))
        assertEquals(listOf("t1", "t2"), L.travelerPhotos(visits, listOf("o1")))
        // Una publicación cuya portada es una foto del dueño no sale en Comunidad.
        val withCovers = listOf(visit("v1", listOf("o1"), cover = "o1"), visit("v2", listOf("t2"), cover = "t2"))
        assertEquals(listOf("v2"), L.communityVisits(withCovers, listOf("o1")).map { it.journeyId })
    }

    @Test fun share_payments_initials_hours() {
        assertEquals("Mashin en Villa Rica: https://maps.google.com/?q=-10.73,-75.27", L.shareText(card))
        assertEquals("Mashin en Villa Rica", L.shareText(card.copy(noPlace = true)))
        assertFalse(L.hasLocation(card.copy(lat = null)))
        assertEquals(listOf("Efectivo", "Yape", "Plin", "Tarjeta", "Transferencia", "Cripto"),
                     listOf("efectivo", "yape", "plin", "tarjeta", "transferencia", "cripto").map(L::paymentLabel))
        assertEquals("RP", L.initials("Rosa Pérez Soto"))
        assertEquals("M", L.initials("MASHIN"))
        assertEquals("Hoy · lunes", L.dayLabel(0, today = 0))
        assertEquals("Martes", L.dayLabel(1, today = 0))
        assertEquals("Cerrado", L.dayHoursText(DayHours(6, false, 0, 0)))
        assertEquals("8:00 a. m. – 8:00 p. m.", L.dayHoursText(DayHours(0, true, 480, 1200)))
    }

    @Test fun productRows_likeIos() {
        assertFalse(L.isService(coffee, "Cafeterías"))
        assertTrue(L.isService(tour, "Cafeterías"))                          // cobra «por persona»
        assertTrue(L.isService(coffee.copy(presentations = null), "Hospedaje")) // negocio de servicios
        assertEquals("2 presentaciones", L.rowDetail(coffee, false))           // la oculta no cuenta
        assertEquals("Desde S/ 10", L.rowPrice(coffee))
        assertEquals("S/ 60", L.rowPrice(tour))
        assertNull(L.rowDetail(tour, true))
        assertEquals("por persona", L.rowUnit(tour, true))
        assertNull(L.rowUnit(coffee, false))
        val oneKg = coffee.copy(presentations = listOf(pres("k", 30.0, size = 1.0, unit = "kg")))
        assertEquals("1 kg", L.rowDetail(oneKg, false))
        assertNull(L.rowPrice(coffee.copy(presentations = listOf(pres("n", null)))))
        // En un servicio, «1 unidad» se lee «por unidad».
        assertEquals("por unidad", L.priceUnit("1 unidad", true))
        assertEquals("1 unidad", L.priceUnit("1 unidad", false))
    }

    @Test fun productDetail_photosAndTexts() {
        val b = L.selected(coffee, "b")!!
        assertEquals("b", b.id)
        assertEquals("a", L.selected(coffee, null)!!.id)
        assertEquals("a", L.selected(coffee, "x")!!.id)   // la oculta no se puede elegir
        assertEquals(listOf("pb", "prod", "pa"), L.productPhotos(coffee, b))
        assertEquals("CAFETERÍAS · MASHIN", L.productEyebrow(card, false))
        assertEquals("SERVICIO · CAFETERÍAS · MASHIN", L.productEyebrow(card, true))
    }

    @Test fun order_messageCardAndNote() {
        val b = L.selected(coffee, "b")
        assertEquals("Hola, quiero 2 de Café molido (250 g). Total S/ 20.00.", L.orderMessage(coffee, b, 2))
        val c = L.orderCard(coffee, b, 2)
        assertEquals("product", c.kind); assertEquals("2 × 250 g", c.subtitle); assertEquals("S/ 20.00", c.price)
        assertEquals("pb", c.imageUrl); assertEquals("p1", c.productId)
        assertEquals("250 g", L.orderCard(coffee, b, 1).subtitle)
        assertEquals("Hola, quiero 1 de Café molido.", L.orderMessage(coffee.copy(presentations = null), null, 1))
        assertEquals("250 g · Coordinas la entrega por chat. Pagas directamente al negocio.", L.orderNote(b))
        assertEquals("Coordinas la entrega por chat. Pagas directamente al negocio.", L.orderNote(null))
        val saved = L.savedCopy(coffee, null, card)
        assertEquals(SavedProduct("p1", "spot-1", "Café molido", "S/ 10", "prod", "MASHIN"), saved)
    }

    @Test fun reserve_daysSummaryAndMessage() {
        val today = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 3, 15, 30) }   // jueves
        val days = L.reserveDays(today)
        assertEquals(14, days.size)
        assertEquals("Vie 4", L.dayText(days[0]))
        assertEquals("viernes 4 de diciembre", L.dayLong(days[0]))
        assertEquals("Jue 17", L.dayText(days[13]))
        val p = tour.presentations!!.first()
        assertTrue(L.perPerson(p))
        assertEquals("Vie 4 · 9:00 · 2 personas", L.reserveSummary(days[0], 9, 0, true, 2))
        assertEquals("Vie 4 · 14:30 · 1 unidad", L.reserveSummary(days[0], 14, 30, false, 1))
        assertEquals("Hola, quiero reservar Tour del café para el vie 4 a las 9:00, 2 personas. Total S/ 120.00.",
                     L.reserveMessage(tour, days[0], 9, 0, true, 2, 60.0))
        val c = L.reserveCard(tour, p)
        assertEquals("por persona", c.subtitle); assertEquals("S/ 60.00", c.price)
    }

    @Test fun chatCardLabel_likeIos() {
        val t = BusinessChatTarget("Mashin")
        assertEquals("Consulta sobre este lugar", t.cardLabel("place"))
        assertEquals("Pregunta sobre este producto", t.cardLabel("product"))
        assertEquals("Tu pedido", t.copy(draft = "Hola").cardLabel("product"))
        assertEquals("Tu solicitud", t.copy(draft = "Hola", autoSend = true).cardLabel("product"))
    }

    @Test fun spotInfo_decodesBusinessFields() {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val i = json.decodeFromString(SpotInfo.serializer(), """
            {"about":"Café","hours":null,"payment_methods":["yape","efectivo"],"tags":["Pet friendly"],
             "attendant":{"name":"Rosa","note":null,"reply_time":"Responde en 1 hora"},"saved_by_me":true,"reach_modes":[]}""")
        assertEquals(listOf("yape", "efectivo"), i.paymentMethods)
        assertEquals(listOf("Pet friendly"), i.tags)
        assertEquals("Responde en 1 hora", i.attendant?.replyTime)
        assertTrue(i.savedByMe)
        val old = json.decodeFromString(SpotInfo.serializer(), """{"about":null,"hours":null}""")
        assertTrue(old.paymentMethods.isEmpty()); assertNull(old.attendant)
    }

    @Test fun placeNav_stackOpensOnTopAndBack() {
        PlaceNav.closeAll()
        val mirador = card.copy(id = "m", category = "Miradores")
        PlaceNav.openPlace(mirador)
        PlaceNav.openPlace(card)
        PlaceNav.openPlace(card)   // doble toque: una sola
        PlaceNav.openProduct(card, coffee)
        assertEquals(3, PlaceNav.stack.size)
        assertTrue(PlaceNav.stack[0] is PlaceNav.Screen.Tourist)
        assertTrue(PlaceNav.stack[1] is PlaceNav.Screen.Business)
        assertTrue(PlaceNav.stack[2] is PlaceNav.Screen.Product)
        PlaceNav.back()
        assertTrue(PlaceNav.stack.last() is PlaceNav.Screen.Business)
        PlaceNav.closeAll()
        assertFalse(PlaceNav.isOpen)
        PlaceNav.back()   // vacía: no falla
    }

    // ── Negocio que también es lugar turístico, 3 Dic 2026 (iOS 3fd4ed3) ────

    private fun week(vararg d: DayHours) = d.toList()

    /** Horario resumido: los días seguidos con el mismo horario juntos. */
    @Test fun hoursGroups_joinsEqualDays() {
        val g = L.hoursGroups(week(
            DayHours(0, true, 480, 1080), DayHours(1, true, 480, 1080), DayHours(2, true, 480, 1080),
            DayHours(3, true, 480, 1080), DayHours(4, true, 480, 1080), DayHours(5, true, 540, 780), DayHours(6, false, 480, 1080)))
        assertEquals(listOf("Lunes a viernes", "Sábado", "Domingo"), g.map { it.label })
        assertEquals("8:00 a. m. – 6:00 p. m.", g[0].value)
        assertEquals("Cerrado", g[2].value)
        assertFalse(g[2].open)
        assertEquals(listOf("Todos los días"), L.hoursGroups((0..6).map { DayHours(it, true, 480, 1080) }).map { it.label })
        val weekend = L.hoursGroups((0..6).map { DayHours(it, it < 5, 480, 1080) })
        assertEquals(listOf("Lunes a viernes", "Sábado y domingo"), weekend.map { it.label })
    }

    /** La entrada del recuadro sale de la fila «Entrada» del negocio (una sola fuente). */
    @Test fun touristEntryText_fromTheBusinessEntry() {
        assertNull(L.touristEntryText(null))
        assertEquals("Gratis", L.touristEntryText(EntryInfo(charges = false)))
        // «No cobra» manda aunque queden tarifas viejas guardadas.
        assertEquals("Gratis", L.touristEntryText(EntryInfo(charges = false, rates = listOf(EntryInfo.Rate("Adultos", price = 10.0)))))
        assertEquals("Gratis", L.touristEntryText(EntryInfo(charges = true, rates = listOf(EntryInfo.Rate("Todos", price = 0.0)))))
        assertEquals("S/ 10.00", L.touristEntryText(EntryInfo(charges = true, rates = listOf(EntryInfo.Rate("Adultos", price = 10.0)))))
        val two = EntryInfo(charges = true, rates = listOf(EntryInfo.Rate("Adultos", price = 10.0), EntryInfo.Rate("Niños", price = 5.0)))
        assertEquals("Desde S/ 5.00", L.touristEntryText(two))
        assertEquals("Desde S/ 5.00", L.entryHeadline(two))
        assertEquals("Gratis", EntryInfo.money(0.0))
    }

    @Test fun touristTitle_eyebrowAndPrivateChip() {
        val card = ApiPlaceCard(id = "s", name = "Finca", category = "Fincas", destinationName = "Villa Rica")
        assertEquals("LUGAR TURÍSTICO · MIRADOR", L.eyebrow(card, touristKind = "Mirador"))
        assertEquals("FINCAS · VILLA RICA", L.eyebrow(card))
        assertEquals("Lugar privado · te atiende Rosa", L.privateChip("Rosa"))
        assertEquals("Lugar privado", L.privateChip(null))
        assertEquals("Lugar privado", L.privateChip(" "))
    }

    /** La lista de transporte: las categorías que dicen «transport», sin tildes ni mayúsculas. */
    @Test fun transportPlaces_byCategory() {
        val spots = listOf(
            ApiPlaceCard(id = "a", name = "A", category = "Transporte con conductor"),
            ApiPlaceCard(id = "b", name = "B", category = "TRANSPORTE"),
            ApiPlaceCard(id = "c", name = "C", category = "Cafeterías"),
            ApiPlaceCard(id = "d", name = "D"),
        )
        assertEquals(listOf("a", "b"), L.transportPlaces(spots).map { it.id })
    }

    /** Lo que manda buddy-core (publicSpotInfo): entrada, tipo turístico, referencia. */
    @Test fun spotInfo_decodesEntryAndTouristKind() {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val text = """{"reference":"A 200 m del puente","reach_modes":["auto","a pie"],"entry":{"charges":true,
            "rates":[{"name":"Adultos","note":null,"price":10},{"name":"Niños","price":5.5}],"includes":["Guía"]},
            "tourist_kind":"Mirador","about":null,"hours":null,"payment_methods":[],"tags":[],"attendant":null,"saved_by_me":false}"""
        val info = json.decodeFromString(SpotInfo.serializer(), text)
        assertEquals("Mirador", info.touristKind)
        assertEquals("A 200 m del puente", info.reference)
        assertEquals(listOf("auto", "a pie"), info.reachModes)
        assertEquals(5.5, info.entry!!.fromPrice!!, 0.001)
        assertEquals(listOf("Guía"), info.entry!!.includes)
        // Sin la migración: nada de esto y la ficha es la de siempre.
        val old = json.decodeFromString(SpotInfo.serializer(), """{"about":"Hola","saved_by_me":true}""")
        assertNull(old.touristKind)
        assertNull(old.entry)
        // Sin cobro el servidor guarda { charges: false }.
        assertFalse(json.decodeFromString(EntryInfo.serializer(), """{"charges":false}""").charges)
    }
}
