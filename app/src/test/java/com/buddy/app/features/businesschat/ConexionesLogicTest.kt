package com.buddy.app.features.businesschat

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Conexiones · Lista y Chat (iOS ConexionesStyle, BusinessInboxView, BusinessChatView; 1-2 Dic 2026). */
class ConexionesLogicTest {
    private val L = ConexionesLogic
    private val lima = ZoneId.of("America/Lima")
    // Jueves 3 de diciembre de 2026, 15:30 en Lima (20:30 UTC).
    private val now = ZonedDateTime.of(2026, 12, 3, 15, 30, 0, 0, lima)

    private fun msg(id: String, role: String, at: String, card: BizCard? = null) = BizMessage(id, role, "m$id", card, at)
    private fun conv(id: String, last: String = "business", unread: Int? = null, cat: String? = "Cafeterías", name: String = "Café Rosal",
                     msg: String = "Hola", about: String? = null) =
        BizConversation(id = id, businessName = name, lastMessage = msg, lastSender = last, unread = unread, category = cat, about = about)

    @Test fun whenText_todayYesterdayWeekOlder() {
        assertEquals("14:05", L.whenText("2026-12-03T19:05:00Z", now))
        assertEquals("Ayer", L.whenText("2026-12-02T23:00:00.123+00:00", now))   // 18:00 del 2 en Lima
        assertEquals("Lunes", L.whenText("2026-11-30T15:00:00Z", now))
        assertTrue(L.whenText("2026-11-20T15:00:00Z", now).startsWith("20 nov"))
        assertEquals("", L.whenText(null, now))
        assertEquals("", L.whenText("no es fecha", now))
    }

    @Test fun isRead_whenReadAtReachesLast() {
        assertTrue(L.isRead("2026-12-03T10:00:00Z", "2026-12-03T10:00:00Z"))
        assertTrue(L.isRead("2026-12-03T10:00:00Z", "2026-12-03T11:00:00Z"))
        assertFalse(L.isRead("2026-12-03T10:00:00Z", "2026-12-03T09:59:00Z"))
        assertFalse(L.isRead("2026-12-03T10:00:00Z", null))
    }

    @Test fun dayLabel_todayYesterdayDate() {
        val today = LocalDate.of(2026, 12, 3)
        assertEquals("Hoy", L.dayLabel(today, today))
        assertEquals("Ayer", L.dayLabel(today.minusDays(1), today))
        assertEquals("1 de diciembre", L.dayLabel(today.minusDays(2), today))
    }

    @Test fun rowShape_groupsBySideAndDay() {
        val m = listOf(
            msg("1", "traveler", "2026-12-02T15:00:00Z"),
            msg("2", "traveler", "2026-12-02T15:01:00Z"),
            msg("3", "business", "2026-12-02T15:05:00Z"),
            msg("4", "business", "2026-12-03T15:00:00Z"),   // otro día: grupo nuevo aunque sea el mismo lado
        )
        assertEquals(ConexionesLogic.RowShape(newDay = true, firstOfGroup = true, lastOfGroup = false), L.rowShape(m, 0, lima))
        assertEquals(ConexionesLogic.RowShape(newDay = false, firstOfGroup = false, lastOfGroup = true), L.rowShape(m, 1, lima))
        assertEquals(ConexionesLogic.RowShape(newDay = false, firstOfGroup = true, lastOfGroup = true), L.rowShape(m, 2, lima))
        assertEquals(ConexionesLogic.RowShape(newDay = true, firstOfGroup = true, lastOfGroup = true), L.rowShape(m, 3, lima))
        assertEquals("10:01", L.timeText(m[1], lima))
    }

    @Test fun pinnedCard_isTheLastCard() {
        val a = BizCard("place", "Café Rosal")
        val b = BizCard("product", "Café molido", price = "S/ 20.00")
        assertNull(L.pinnedCard(listOf(msg("1", "traveler", "x"))))
        assertEquals(b, L.pinnedCard(listOf(msg("1", "traveler", "x", a), msg("2", "traveler", "x", b), msg("3", "business", "x"))))
    }

    @Test fun subtitle_categoryAndReplyTime() {
        assertEquals("Cafeterías · Suele responder en 1 hora", L.subtitleLine("traveler", "Cafeterías", "1 hora"))
        assertEquals("Cafeterías · Suele responder rápido", L.subtitleLine("traveler", "Cafeterías", "Suele responder rápido"))
        assertEquals("Cafeterías", L.subtitleLine("traveler", "Cafeterías", "  "))
        assertEquals("", L.subtitleLine("traveler", null, null))
        assertEquals("Visitante", L.subtitleLine("business", "Cafeterías", "1 hora"))
    }

    @Test fun quickQuestions_byCategoryAndPayments() {
        assertEquals(listOf("¿Está abierto ahora?", "¿Dónde los encuentro?", "¿Cómo puedo pagar?"), L.quickQuestions("Cafeterías", emptyList()))
        assertEquals("¿Hay salida hoy?", L.quickQuestions("Transporte", emptyList()).first())
        assertEquals("¿Tienen disponibilidad?", L.quickQuestions("Hospedaje", emptyList()).first())
        assertEquals("¿Aceptan Yape?", L.quickQuestions("Cafeterías", listOf("efectivo", "Yape")).last())
    }

    @Test fun unread_serverNumberElseLastWord() {
        assertEquals(3, L.unreadCount(conv("a", unread = 3), asBusiness = false))
        assertEquals(0, L.unreadCount(conv("a", unread = 0), asBusiness = false))
        assertEquals(1, L.unreadCount(conv("a", last = "business"), asBusiness = false))   // servidor viejo
        assertEquals(0, L.unreadCount(conv("a", last = "traveler"), asBusiness = false))
        assertEquals(1, L.unreadCount(conv("a", last = "traveler"), asBusiness = true))
        assertEquals("Cafeterías · Sobre: Café molido", L.rowSubtitle(conv("a", about = "Café molido")))
    }

    @Test fun filtered_byChipAndWords() {
        val items = listOf(
            conv("a", unread = 2, name = "Café Rosal", msg = "Sí, tenemos molido"),
            conv("b", unread = 0, name = "Hospedaje Las Orquídeas", cat = "Hospedaje", msg = "Hay cuartos"),
            conv("c", unread = 0, name = "Tienda Mashin", msg = "Gracias", about = "Café en grano"),
        )
        assertEquals(listOf("a"), L.filtered(items, "sinleer", "", false).map { it.id })
        assertEquals(listOf("a", "c"), L.filtered(items, "negocios", "", false).map { it.id })
        assertEquals(listOf("b"), L.filtered(items, "servicios", "", false).map { it.id })
        assertEquals(listOf("b"), L.filtered(items, "todas", "orquideas", false).map { it.id })   // sin tildes
        assertEquals(listOf("c"), L.filtered(items, "todas", "cafe grano", false).map { it.id })   // todas las palabras
        assertEquals(4, L.filterOptions(false).size)
        assertEquals(listOf("todas", "sinleer"), L.filterOptions(true).map { it.first })
    }

    @Test fun bizPending_countsUnreadAndDropsWhenOpened() {
        BizPending.clear()
        BizPending.update(listOf(conv("a", unread = 2), conv("b", unread = 0), conv("c", last = "business")), asBusiness = false)
        assertEquals(2, BizPending.count.value)
        BizPending.markOpened("a")
        assertEquals(1, BizPending.count.value)
        // El servidor ya lo da por leído: la marca local se olvida; si vuelve a llegar algo, cuenta.
        BizPending.update(listOf(conv("a", unread = 0), conv("c", last = "business")), asBusiness = false)
        assertEquals(1, BizPending.count.value)
        BizPending.clear()
        assertEquals(0, BizPending.count.value)
    }

    @Test fun decodes_newConversationFields_andOldServers() {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val c = json.decodeFromString(BizConversation.serializer(), """
            {"id":"c1","businessName":"Café Rosal","lastMessage":"Hola","lastSender":"business","lastAt":"2026-12-03T10:00:00Z",
             "unread":2,"about":"Café molido","otherReadAt":"2026-12-03T09:00:00Z","photoUrl":"p","category":"Cafeterías"}""")
        assertEquals(2, c.unread); assertEquals("Café molido", c.about); assertEquals("p", c.photoUrl)
        val old = json.decodeFromString(BizConversation.serializer(), """{"id":"c2","businessName":"X"}""")
        assertNull(old.unread); assertNull(old.category)
        val t = json.decodeFromString(BizThread.serializer(), """
            {"side":"traveler","messages":[],"otherReadAt":"2026-12-03T09:00:00Z","conversation":{"traveler_id":"t1"}}""")
        assertEquals("2026-12-03T09:00:00Z", t.otherReadAt); assertEquals("t1", t.conversation?.travelerId)
    }
}
