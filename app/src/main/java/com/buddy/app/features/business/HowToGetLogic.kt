package com.buddy.app.features.business

import com.buddy.app.features.place.VisitInfo
import com.buddy.app.features.place.VisitStep
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * Negocio · Ubicación → Cómo llegar (iOS BusinessHowToGetScreen y BusinessHowToGetStepScreen,
 * 5f2a600, Keyla 3-4 Dic 2026): punto de partida, hasta 5 pasos (qué hace el viajero, cómo,
 * minutos y costo opcional). El último paso lo arma la app con la ubicación y la referencia.
 * Mismas reglas que buddy-core (businessProfile.saveHowToGet).
 */
object HowToGetLogic {
    val Starts = listOf("Plaza de Villa Rica", "Terminal de buses")
    const val MaxSteps = 5
    const val MaxStart = 60
    const val MaxTitle = 80
    const val MissingStart = "Elige el punto de partida."
    const val SaveError = "No se pudo guardar. Revisa tu conexión e inténtalo de nuevo."

    /** Con pasos hace falta el punto de partida. */
    fun missing(start: String?, steps: List<VisitStep>): String? =
        if (steps.isNotEmpty() && start == null) MissingStart else null

    /** Lo guardado: sin pasos no hay punto de partida (iOS load). */
    fun savedStart(v: VisitInfo?): String? = if (v?.steps.isNullOrEmpty()) null else v?.startPoint

    /** Un punto guardado que no es de la lista fija sale como chip propio. */
    fun customStart(start: String?): String? = start?.takeIf { it !in Starts }

    /** «+ Otro»: sin espacios a los lados y hasta 60 letras; vacío = nada. */
    fun otherStart(text: String): String? = text.trim().take(MaxStart).ifEmpty { null }

    fun minutesValue(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 1..600 }

    /** «5,5» vale como 5.5 (teclado en español). */
    fun costValue(text: String): Double? = text.replace(",", ".").trim().toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Lo que falta para guardar el paso; null = listo. */
    fun stepMissing(what: String, minutes: String, cost: String): String? = when {
        what.isBlank() -> "Escribe qué hace el viajero."
        minutes.isNotEmpty() && minutesValue(minutes) == null -> "Escribe los minutos (1 a 600)."
        cost.isNotEmpty() && costValue(cost).let { it == null || it < 0 || it > 1000 } -> "Escribe un costo válido."
        else -> null
    }

    /** El paso listo para guardar: costo redondeado a 2 decimales. */
    fun step(what: String, mode: String?, minutes: String, cost: String): VisitStep = VisitStep(
        title = what.trim().take(MaxTitle), mode = mode, minutes = minutesValue(minutes),
        cost = costValue(cost)?.let { Math.round(it * 100) / 100.0 },
    )

    /** El costo en el campo al editar: «5» o «5.50». */
    fun costText(c: Double?): String =
        c?.let { if (it == Math.rint(it)) it.toLong().toString() else String.format(Locale.US, "%.2f", it) }.orEmpty()

    /** «Subir» / «Bajar»: cambia el paso de lugar con su vecino. */
    fun swap(steps: List<VisitStep>, i: Int, j: Int): List<VisitStep> {
        if (i !in steps.indices || j !in steps.indices) return steps
        return steps.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
    }

    /** El cuerpo del PUT: sin pasos se guarda vacío y sin punto de partida. */
    fun body(farmId: String, start: String?, steps: List<VisitStep>) = HowToGetBody(
        farmId = farmId,
        startPoint = if (steps.isEmpty()) null else start,
        steps = steps.map { HowToGetBody.Step(it.title, it.mode, it.minutes, it.cost) },
    )
}

@Serializable
data class HowToGetBody(
    val farmId: String,
    @SerialName("start_point") val startPoint: String?,
    val steps: List<Step>,
) {
    @Serializable data class Step(val title: String, val mode: String?, val minutes: Int?, val cost: Double?)
}
