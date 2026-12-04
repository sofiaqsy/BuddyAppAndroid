package com.buddy.app.features.business

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * «Negocio · Entrada» y «Negocio · Lugar turístico» (iOS BusinessEntryScreen y BusinessTouristScreen,
 * 3fd4ed3, Keyla 3 Dic 2026). Sin Compose: lo que se guarda, cuándo se puede guardar y los textos.
 *
 * «Cómo llegar» ya no se edita en Lugar turístico: desde el 3 Dic el servidor lo guarda en
 * Ubicación → Cómo llegar (buddy-core ac62fb9) y PUT …/tourist ignora los pasos.
 */
object OwnerEditorsLogic {
    // ── Entrada ───────────────────────────────────────────────────────────

    val includesSuggested = listOf("Recorrido", "Una taza de café", "Guía", "Estacionamiento", "Baños")

    /** Una tarifa mientras se edita: el precio como texto («12.50», «12,5» o vacío). */
    data class RateDraft(val key: Long, val name: String = "", val note: String = "", val price: String = "")

    fun priceOf(text: String): Double = text.trim().replace(',', '.').toDoubleOrNull() ?: 0.0

    fun priceText(v: Double): String = if (v == 0.0) "" else String.format(java.util.Locale.US, "%.2f", v)

    /** Lo que se guardaría. Sin cobro: sin tarifas ni «qué incluye». */
    fun entry(charges: Boolean, rates: List<RateDraft>, includes: List<String>): EntryInfo =
        if (!charges) EntryInfo(false, emptyList(), emptyList())
        else EntryInfo(true, rates.map { EntryInfo.Rate(it.name.trim(), it.note.trim().ifEmpty { null }, priceOf(it.price)) }, includes)

    /** Sin dato guardado cuenta como cambio solo si elige «Sí» (iOS). */
    fun entryChanged(saved: EntryInfo?, current: EntryInfo): Boolean = if (saved == null) current.charges else saved != current

    /** Con cobro: al menos una tarifa y todas con nombre. */
    fun entryCanSave(charges: Boolean, rates: List<RateDraft>): Boolean =
        !charges || (rates.isNotEmpty() && rates.all { it.name.isNotBlank() })

    /** «Así lo verán»: desde la tarifa más baja que cobra; 0 si hay tarifas y todas son 0; null sin tarifas. */
    fun previewFrom(current: EntryInfo): Double? = current.fromPrice ?: (if (current.rates.isEmpty()) null else 0.0)

    fun previewText(from: Double): String = if (from == 0.0) "Entrada gratis" else "Entrada desde ${EntryInfo.money(from)}"

    /** La fila del panel. */
    fun entryRowSummary(e: EntryInfo?): String = when {
        e == null -> "¿Cobras entrada? Indícalo aquí"
        !e.charges -> "Gratis"
        else -> e.fromPrice?.let { "Desde ${EntryInfo.money(it)}" } ?: "Gratis"
    }

    // ── Lugar turístico ───────────────────────────────────────────────────

    val kinds = listOf("Mirador", "Catarata", "Sendero", "Laguna", "Cueva")
    val bringSuggested = listOf("Zapatillas cómodas", "Repelente", "Agua", "Ropa de lluvia", "Bloqueador")
    val difficulties = listOf("facil" to "Fácil", "moderada" to "Media", "dificil" to "Difícil")
    val bestTimes = listOf("Mañana", "Tarde", "Todo el día")

    data class TouristDraft(
        val enabled: Boolean = false,
        val kind: String? = null,
        val walkMinutes: Int? = null,
        val difficulty: String? = null,
        val bestTime: String? = null,
        val hasSignal: Boolean? = null,
        val bring: List<String> = emptyList(),
        val safetyNote: String? = null,
    )

    /** Lo guardado: el tipo viene de la ficha y lo demás de los datos de la visita. */
    fun touristDraft(kind: String?, walkMinutes: Int?, difficulty: String?, bestTime: String?, hasSignal: Boolean?,
                     bring: List<String>, safetyNote: String?): TouristDraft =
        TouristDraft(kind != null, kind, walkMinutes, difficulty, bestTime, hasSignal, bring, safetyNote)

    /** Lo que se guardaría: minutos del texto y aviso sin espacios sobrantes (vacío = sin aviso). */
    fun touristCurrent(d: TouristDraft, walkText: String): TouristDraft =
        d.copy(walkMinutes = walkText.trim().toIntOrNull(), safetyNote = d.safetyNote?.trim()?.ifEmpty { null })

    /** Activado necesita el tipo de lugar. */
    fun touristCanSave(d: TouristDraft): Boolean = !d.enabled || d.kind != null

    fun touristRowSummary(kind: String?): String = kind?.let { "Activado · $it" } ?: "Desactivado"

    /** El recuadro Entrada de «Así lo verán»: «—» sin dato, «Gratis», «S/ 10.00» o «Desde S/ 5.00». */
    fun entryFactText(e: EntryInfo?): String {
        e ?: return "—"
        val from = e.fromPrice
        if (!e.charges || from == null) return "Gratis"
        return (if (e.rates.size > 1) "Desde " else "") + EntryInfo.money(from)
    }

    /** Agrega un texto escrito por el dueño: sin repetir y sin vacíos. */
    fun addCustom(list: List<String>, text: String): List<String> {
        val t = text.trim()
        return if (t.isEmpty() || t in list) list else list + t
    }

    fun toggle(list: List<String>, t: String): List<String> = if (t in list) list - t else list + t
}

/** PUT /integrations/fincas/spots/:id/entry. Sin valores por defecto: siempre se envían todos. */
@Serializable data class SpotEntryBody(val farmId: String, val charges: Boolean, val rates: List<RateBody>, val includes: List<String>) {
    @Serializable data class RateBody(val name: String, val note: String?, val price: Double)
    companion object {
        fun of(farmId: String, e: EntryInfo) =
            SpotEntryBody(farmId, e.charges, e.rates.map { RateBody(it.name, it.note, it.price) }, e.includes)
    }
}

/** PUT /integrations/fincas/spots/:id/tourist. Desactivado: el servidor ignora lo demás. */
@Serializable data class SpotTouristBody(
    val farmId: String,
    val enabled: Boolean,
    val kind: String?,
    @SerialName("walk_minutes") val walkMinutes: Int?,
    val difficulty: String?,
    @SerialName("best_time") val bestTime: String?,
    @SerialName("has_signal") val hasSignal: Boolean?,
    val bring: List<String>,
    @SerialName("safety_note") val safetyNote: String?,
) {
    companion object {
        fun of(farmId: String, d: OwnerEditorsLogic.TouristDraft) =
            if (!d.enabled) SpotTouristBody(farmId, false, null, null, null, null, null, emptyList(), null)
            else SpotTouristBody(farmId, true, d.kind, d.walkMinutes, d.difficulty, d.bestTime, d.hasSignal, d.bring, d.safetyNote)
    }
}
