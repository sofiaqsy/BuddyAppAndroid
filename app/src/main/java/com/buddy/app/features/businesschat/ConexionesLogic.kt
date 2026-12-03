package com.buddy.app.features.businesschat

import com.buddy.app.features.home.inicio.InicioRowsLogic
import java.text.Normalizer
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Conexiones · Lista y Chat (tableros del 1 Dic 2026, iOS ConexionesStyle,
 * BusinessInboxView y BusinessChatView). Sin Compose: se prueba con JUnit.
 */
object ConexionesLogic {
    private val es = Locale.forLanguageTag("es-PE")
    private val hourMinute = DateTimeFormatter.ofPattern("HH:mm", es)
    private val weekday = DateTimeFormatter.ofPattern("EEEE", es)
    private val dayShortMonth = DateTimeFormatter.ofPattern("d MMM", es)
    private val dayDeMonth = DateTimeFormatter.ofPattern("d 'de' MMMM", es)

    /** Fecha del servidor (ISO 8601 con zona) en la hora del teléfono. */
    fun parse(iso: String?, zone: ZoneId = ZoneId.systemDefault()): ZonedDateTime? =
        iso?.let { runCatching { OffsetDateTime.parse(it).atZoneSameInstant(zone) }.getOrNull() }

    /** El otro lado ya leyó hasta [lastAt]: doble check verde. */
    fun isRead(lastAt: String?, readAt: String?): Boolean {
        val r = parse(readAt) ?: return false
        val l = parse(lastAt) ?: return false
        return !r.isBefore(l)
    }

    /** Hoy: la hora; ayer: «Ayer»; esta semana: el día; antes: la fecha. */
    fun whenText(iso: String?, now: ZonedDateTime = ZonedDateTime.now()): String {
        val d = parse(iso, now.zone) ?: return ""
        val day = d.toLocalDate()
        val today = now.toLocalDate()
        return when {
            day == today -> d.format(hourMinute)
            day == today.minusDays(1) -> "Ayer"
            ChronoUnit.DAYS.between(d, now) < 7 -> d.format(weekday).replaceFirstChar { it.titlecase(es) }
            else -> d.format(dayShortMonth)
        }
    }

    /** Etiqueta del día encima de los mensajes: «Hoy», «Ayer» o «2 de diciembre». */
    fun dayLabel(day: LocalDate, today: LocalDate = LocalDate.now()): String = when (day) {
        today -> "Hoy"
        today.minusDays(1) -> "Ayer"
        else -> day.format(dayDeMonth)
    }

    fun day(m: BizMessage, zone: ZoneId = ZoneId.systemDefault()): LocalDate? = parse(m.createdAt, zone)?.toLocalDate()

    fun timeText(m: BizMessage, zone: ZoneId = ZoneId.systemDefault()): String = parse(m.createdAt, zone)?.format(hourMinute).orEmpty()

    /** Dónde empieza un día y dónde empieza y termina cada grupo de mensajes del mismo lado. */
    data class RowShape(val newDay: Boolean, val firstOfGroup: Boolean, val lastOfGroup: Boolean)

    fun rowShape(messages: List<BizMessage>, i: Int, zone: ZoneId = ZoneId.systemDefault()): RowShape {
        val m = messages[i]
        val prev = messages.getOrNull(i - 1)
        val next = messages.getOrNull(i + 1)
        val newDay = prev == null || day(prev, zone) != day(m, zone)
        val first = newDay || prev?.senderRole != m.senderRole
        val last = next == null || next.senderRole != m.senderRole || day(next, zone) != day(m, zone)
        return RowShape(newDay, first, last)
    }

    /** La última tarjeta de la conversación queda fija arriba: de qué se habla. */
    fun pinnedCard(messages: List<BizMessage>): BizCard? = messages.lastOrNull { it.card != null }?.card

    /** Debajo del nombre del negocio: categoría y cuánto suele tardar en responder. */
    fun subtitleLine(side: String, category: String?, replyTime: String?): String {
        if (side == "business") return "Visitante"
        val reply = replyTime?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { if (it.lowercase().startsWith("suele")) it else "Suele responder en $it" }
        return listOfNotNull(category, reply).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    /** Preguntas rápidas según la categoría del negocio (Keyla, 1 Dic 2026). */
    fun quickQuestions(category: String?, payments: List<String>): List<String> {
        val cat = fold(category.orEmpty())
        val first = when {
            "transporte" in cat -> "¿Hay salida hoy?"
            InicioRowsLogic.isServiceCategory(category) -> "¿Tienen disponibilidad?"
            else -> "¿Está abierto ahora?"
        }
        val pay = if (payments.any { "yape" in it.lowercase() }) "¿Aceptan Yape?" else "¿Cómo puedo pagar?"
        return listOf(first, "¿Dónde los encuentro?", pay)
    }

    // ── Lista ──

    fun name(c: BizConversation, asBusiness: Boolean): String =
        if (asBusiness) c.travelerName ?: "Visitante" else c.businessName ?: "Negocio"

    /** Mensajes sin leer: el número del servidor; si no viene, 1 cuando la última palabra es del otro lado. */
    fun unreadCount(c: BizConversation, asBusiness: Boolean): Int =
        c.unread ?: if (BizPending.isPending(c, asBusiness)) 1 else 0

    /** «Categoría · Sobre: Café molido» debajo del nombre. */
    fun rowSubtitle(c: BizConversation): String =
        listOfNotNull(c.category, c.about?.let { "Sobre: $it" }).joinToString(" · ")

    fun filterOptions(asBusiness: Boolean): List<Pair<String, String>> =
        if (asBusiness) listOf("todas" to "Todas", "sinleer" to "Sin leer")
        else listOf("todas" to "Todas", "sinleer" to "Sin leer", "negocios" to "Negocios", "servicios" to "Servicios")

    /** Filtro y búsqueda (sin tildes, todas las palabras), como iOS. */
    fun filtered(items: List<BizConversation>, filter: String, query: String, asBusiness: Boolean): List<BizConversation> {
        val q = fold(query).trim()
        return items.filter { c ->
            val service = InicioRowsLogic.isServiceCategory(c.category)
            val keep = when (filter) {
                "sinleer" -> unreadCount(c, asBusiness) > 0
                "negocios" -> !service
                "servicios" -> service
                else -> true
            }
            if (!keep) return@filter false
            if (q.isEmpty()) return@filter true
            val hay = fold(listOf(name(c, asBusiness), c.lastMessage.orEmpty(), c.about.orEmpty(), c.category.orEmpty()).joinToString(" "))
            q.split(" ").filter { it.isNotEmpty() }.all { it in hay }
        }
    }

    fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(es)
}
