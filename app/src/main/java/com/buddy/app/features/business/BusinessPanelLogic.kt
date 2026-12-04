package com.buddy.app.features.business

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Las secciones del panel «Mi negocio», cada una a pantalla completa (iOS BusinessPanelSection). */
enum class BusinessSection(val title: String) {
    Ubicacion("Ubicación"), Fotos("Fotos"), Descripcion("Descripción y categoría"), Horario("Horario"),
    Visitante("Para el visitante"), Etiquetas("Etiquetas"), Contacto("WhatsApp privado"),
}

/**
 * «Negocio · Panel de mi negocio» (iOS BusinessProfileEditor.businessBody, 2 Dic 2026). Sin Compose:
 * los resúmenes de cada fila, la «TU FICHA», el horario con atajos y las reglas de etiquetas.
 */
object BusinessPanelLogic {
    // ── Filas del panel ───────────────────────────────────────────────────

    fun locationSummary(count: Int, city: String?): String =
        if (count == 0) "Agrega dónde está tu negocio"
        else (if (count == 1) "1 ubicación" else "$count ubicaciones") + (city?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")

    /** [count] fotos del dueño en todas sus ubicaciones; [loaded] ya se leyeron; [onPhone] fotos guardadas sin ubicación. */
    fun photosSummary(hasLocations: Boolean, loaded: Boolean, count: Int, onPhone: Int): String = when {
        !hasLocations && onPhone > 0 ->
            if (onPhone == 1) "1 foto lista · se publican con tu ubicación" else "$onPhone fotos listas · se publican con tu ubicación"
        !hasLocations -> "Agrega al menos 3 fotos"
        !loaded -> "Cargando fotos…"
        count >= 3 -> "$count fotos"
        count == 0 -> "Agrega al menos 3 fotos"
        else -> "$count de 3 fotos · agrega ${3 - count} más"
    }

    fun photosDone(loaded: Boolean, count: Int) = loaded && count >= 3
    /** Sin ubicación es obligatorio; con ubicación, solo cuando ya se leyeron (sin parpadeo al cargar). */
    fun photosRequired(hasLocations: Boolean, loaded: Boolean) = !hasLocations || loaded

    fun descriptionSummary(categoryName: String?, about: String): String =
        listOfNotNull(categoryName?.takeIf { it.isNotBlank() }, about.trim().takeIf { it.isNotEmpty() })
            .joinToString(" · ").ifEmpty { "Cuenta qué ofreces" }

    /** Descripción con texto y, si las categorías ya se leyeron, una categoría elegida. */
    fun descriptionDone(about: String, categoriesLoaded: Boolean, main: String?) =
        about.isNotBlank() && (!categoriesLoaded || main != null)
    /** Solo falta de categoría la vuelve obligatoria (sin categoría no se ve en Inicio). */
    fun descriptionRequired(categoriesLoaded: Boolean, main: String?) = categoriesLoaded && main == null

    /** [hours] el horario de cada ubicación, en orden; null = sin horario. */
    fun hoursSummary(hours: List<List<DayHours>?>): String {
        if (hours.isEmpty()) return "Sin ubicaciones"
        val missing = hours.count { it == null }
        return when {
            missing == hours.size -> "Falta el horario"
            missing > 0 -> if (missing == 1) "Falta en 1 ubicación" else "Falta en $missing ubicaciones"
            hours.size == 1 -> HoursSummary.text(hours[0]!!)
            else -> "Listo en ${hours.size} ubicaciones"
        }
    }

    fun hoursDone(hours: List<List<DayHours>?>) = hours.isNotEmpty() && hours.all { it != null }

    /** «Efectivo, Yape · Atiende Rosa»; null sin nada guardado (o sin leer). */
    fun visitorSummary(d: VisitorDetails?): String? {
        d ?: return null
        val pays = paymentOrder.filter { it in d.payments }.map(::paymentLabel) + (d.payments - paymentOrder.toSet()).map(::paymentLabel)
        val parts = listOfNotNull(pays.joinToString(", ").ifEmpty { null }, d.attendantName.trim().ifEmpty { null }?.let { "Atiende $it" })
        return parts.joinToString(" · ").ifEmpty { null }
    }

    fun tagsSummary(tags: List<String>): String = tags.joinToString(" · ").ifEmpty { "Lo que te distingue" }

    /** «WhatsApp privado · ••• ••• 123»: solo los 3 últimos dígitos. */
    fun privateContactTitle(contact: String): String {
        val digits = contact.filter(Char::isDigit)
        return if (digits.isEmpty()) "WhatsApp privado · sin agregar" else "WhatsApp privado · ••• ••• ${digits.takeLast(3)}"
    }

    // ── TU FICHA (iOS ProfileChecklist) ───────────────────────────────────

    enum class Target { Locations, General, Products }
    data class Item(val label: String, val done: Boolean, val target: Target)

    /** Los pasos en el orden de iOS; «Añade tus productos» solo con el negocio vinculado. */
    fun checklist(hasLocations: Boolean, hasCategory: Boolean, about: String, contact: String, isLinked: Boolean,
                  hasProducts: Boolean, allHaveHours: Boolean, hasPhotos: Boolean): List<Item> = buildList {
        add(Item("Agrega tu ubicación", hasLocations, Target.Locations))
        add(Item("Elige tu categoría", hasCategory, Target.General))
        add(Item("Agrega una descripción", about.isNotBlank(), Target.General))
        add(Item("Agrega tu WhatsApp", contact.isNotBlank(), Target.General))
        if (isLinked) add(Item("Añade tus productos", hasProducts, Target.Products))
        add(Item("Agrega el horario de tus ubicaciones", hasLocations && allHaveHours, Target.Locations))
        add(Item("Sube fotos de tus ubicaciones", hasPhotos, Target.Locations))
    }

    /** «agrega tu WhatsApp»: solo la primera letra en minúscula. */
    fun sentenceCase(s: String) = s.replaceFirstChar { it.lowercaseChar() }

    fun fichaHeadline(items: List<Item>): String? {
        val next = items.firstOrNull { !it.done } ?: return null
        val left = items.count { !it.done }
        return (if (left == 1) "Falta un paso: " else "Siguiente: ") + sentenceCase(next.label)
    }

    fun fichaHint(label: String): String = when (label) {
        "Agrega tu ubicación" -> "Sin ubicación, tu negocio no aparece en Inicio."
        "Elige tu categoría" -> "Sin categoría, tu negocio no aparece en Inicio."
        "Sube fotos de tus ubicaciones" -> "Los lugares con al menos 3 fotos reciben más visitas y mensajes."
        "Añade tus productos" -> "Los viajeros pueden preguntarte por cada producto."
        else -> "Una ficha completa ayuda a que los viajeros te elijan."
    }

    fun fichaButton(label: String): String = when (label) {
        "Sube fotos de tus ubicaciones" -> "Agregar fotos"
        "Agrega tu ubicación" -> "Agregar ubicación"
        "Añade tus productos" -> "Agregar productos"
        else -> "Completar"
    }

    /** La sección que abre el botón (Productos y el horario los decide el panel antes). */
    fun fichaSection(label: String): BusinessSection = when (label) {
        "Agrega tu ubicación" -> BusinessSection.Ubicacion
        "Agrega tu WhatsApp" -> BusinessSection.Contacto
        "Sube fotos de tus ubicaciones" -> BusinessSection.Fotos
        else -> BusinessSection.Descripcion
    }

    // ── Horario con atajos (iOS locationBody) ─────────────────────────────

    enum class Preset(val label: String) { Todos("Todos los días"), LunesSabado("Lunes a sábado"), Personalizado("Personalizado") }

    fun detectPreset(days: List<DayHours>): Preset {
        val open = days.filter { it.open }
        if (open.isEmpty()) return Preset.Personalizado
        if (open.any { it.from != open[0].from || it.to != open[0].to }) return Preset.Personalizado
        if (open.size == 7) return Preset.Todos
        if (open.map { it.day }.sorted() == (0..5).toList()) return Preset.LunesSabado
        return Preset.Personalizado
    }

    /** Los 7 días con el mismo horario; «Lunes a sábado» cierra el domingo. */
    fun applyPreset(p: Preset, from: Int, to: Int): List<DayHours> =
        (0..6).map { DayHours(it, p == Preset.Todos || it < 6, from, to) }

    /** null si está bien; si no, el mensaje del primer día que cierra antes de abrir. */
    fun hoursError(days: List<DayHours>): String? =
        days.sortedBy { it.day }.firstOrNull { it.open && it.to <= it.from }
            ?.let { "${DayHours.names[it.day]}: la hora de cierre debe ser después de la de apertura." }

    /** Debajo del botón: tras guardar, sin horario guardado (una sugerencia) o lo de siempre. */
    fun hoursNote(saved: Boolean, hasSaved: Boolean): String = when {
        saved -> "Horario guardado."
        !hasSaved -> "Es una sugerencia: aún no tienes horario. Revísalo y toca «Guardar cambios»."
        else -> "Los viajeros verán «Abierto» o «Cerrado» según este horario."
    }

    // ── Para el visitante y Etiquetas ─────────────────────────────────────

    val paymentOrder = listOf("efectivo", "yape", "plin", "tarjeta", "transferencia")
    private val paymentNames = mapOf("efectivo" to "Efectivo", "yape" to "Yape", "plin" to "Plin",
                                     "tarjeta" to "Tarjeta", "transferencia" to "Transferencia")
    fun paymentLabel(key: String) = paymentNames[key] ?: key.replaceFirstChar { it.uppercaseChar() }

    const val MaxTags = 6
    const val MaxTagLength = 24
    const val MaxAttendantName = 40
    const val MaxAttendantNote = 80
    const val MaxAbout = 300

    /** Sin espacios dobles, sin vacíos, sin repetir (sin importar mayúsculas) y hasta 6. */
    fun addTag(tags: List<String>, text: String): List<String> {
        val t = text.trim().replace(Regex(" {2,}"), " ")
        if (t.isEmpty() || tags.size >= MaxTags || tags.any { it.equals(t, ignoreCase = true) }) return tags
        return tags + t
    }

    /** Hay algo que guardar: lo leído existe y cambió (nombre y nota sin espacios; pagos como conjunto). */
    fun detailsChanged(saved: VisitorDetails?, current: VisitorDetails): Boolean =
        saved != null && saved.normalized() != current.normalized()
}

/** «Para el visitante» y «Etiquetas»: lo que se guarda en el perfil del negocio. */
data class VisitorDetails(
    val payments: Set<String> = emptySet(),
    val tags: List<String> = emptyList(),
    val attendantName: String = "",
    val attendantNote: String = "",
) {
    fun normalized() = copy(attendantName = attendantName.trim(), attendantNote = attendantNote.trim())
}

/** PUT /integrations/fincas/farms/:id/profile solo con la ficha del visitante (el servidor cambia lo enviado). */
@Serializable data class FarmDetailsBody(
    @SerialName("payment_methods") val paymentMethods: List<String>,
    val tags: List<String>,
    @SerialName("attendant_name") val attendantName: String?,
    @SerialName("attendant_note") val attendantNote: String?,
) {
    companion object {
        fun of(d: VisitorDetails) = FarmDetailsBody(
            BusinessPanelLogic.paymentOrder.filter { it in d.payments } + (d.payments - BusinessPanelLogic.paymentOrder.toSet()).sorted(),
            d.tags, d.attendantName.trim().ifEmpty { null }, d.attendantNote.trim().ifEmpty { null })
    }
}
