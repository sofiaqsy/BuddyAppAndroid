package com.buddy.app.features.place

import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.features.business.OfferUnits
import com.buddy.app.features.home.inicio.InicioRowsLogic
import java.util.Calendar
import java.util.Locale

/**
 * Transporte (iOS 041729a, tablero «Ficha · ¿Necesitas transporte? → Transporte», Keyla 3 Dic 2026):
 * los servicios de los negocios de transporte de la zona y «Pedir reserva» con la ruta. Sin Compose.
 */
object TransportLogic {
    private val esPE = Locale("es", "PE")

    /** Un servicio de un negocio de transporte, por presentación con precio. */
    data class Offer(val card: ApiPlaceCard, val product: FincasProduct, val pres: FincasProduct.Presentation) {
        val id: String get() = card.id + "|" + product.id + "|" + pres.id
    }

    /** Lo que se pide desde «¿Necesitas transporte?»: ruta, y si el lugar no tiene señal. */
    data class Trip(
        val destination: String,
        val pickup: String = "Plaza de Villa Rica",
        /** El lugar marcó «Sin señal de celular»: aviso para dejar el regreso acordado. */
        val noSignal: Boolean = false,
    )

    /**
     * Las presentaciones visibles con precio de un negocio de transporte. Como en la ficha, todo lo
     * de un negocio de servicios cuenta como servicio; si no, solo lo que cobra «por …».
     */
    fun offers(business: ApiPlaceCard, products: List<FincasProduct>): List<Offer> {
        val serviceBusiness = InicioRowsLogic.isServiceCategory(business.category)
        return products.flatMap { p ->
            p.presentations.orEmpty()
                .filter { it.visible != false && it.price != null && (serviceBusiness || OfferUnits.isService(it.unit.orEmpty())) }
                .map { Offer(business, p, it) }
        }
    }

    /** Todos los negocios juntos, ordenados por negocio y luego por servicio (iOS). */
    fun sorted(offers: List<Offer>): List<Offer> = offers.sortedWith(compareBy({ it.card.name }, { it.product.name }))

    /** Las empresas, sin repetir, en el orden de la lista: los chips (solo si hay más de una). */
    fun companies(offers: List<Offer>): List<String> = offers.map { BusinessPageLogic.readableName(it.card.name) }.distinct()

    fun filtered(offers: List<Offer>, company: String?): List<Offer> =
        if (company == null) offers else offers.filter { BusinessPageLogic.readableName(it.card.name) == company }

    /** «por viaje» → «el viaje», «por grupo» → «el grupo»; lo demás igual («por persona»). */
    fun unitText(unit: String?): String = when (unit.orEmpty()) {
        "por viaje" -> "el viaje"
        "por grupo" -> "el grupo"
        else -> unit.orEmpty()
    }

    /** El nombre del negocio bajo el servicio, salvo que sea el mismo nombre. */
    fun companyLine(o: Offer): String? =
        BusinessPageLogic.readableName(o.card.name).takeIf { it.lowercase(esPE) != o.product.name.lowercase(esPE) }

    // ── Pedir reserva con ruta ────────────────────────────────────────────

    /** Ida y vuelta cobra dos viajes. */
    fun total(unitPrice: Double, n: Int, roundTrip: Boolean): Double = unitPrice * n * (if (roundTrip) 2 else 1)

    /** «Lun 4 · 9:00 · vuelta 16:00 · 1 unidad». */
    fun summary(day: Calendar, hour: Int, minute: Int, ret: Pair<Int, Int>?, perPerson: Boolean, n: Int): String =
        listOfNotNull(BusinessPageLogic.dayText(day), BusinessPageLogic.timeText(hour, minute),
                      ret?.let { "vuelta ${BusinessPageLogic.timeText(it.first, it.second)}" },
                      BusinessPageLogic.qtyText(perPerson, n)).joinToString(" · ")

    /**
     * «Hola, quiero reservar Taxi a la catarata para el lun 4 a las 9:00. Recojo en Plaza de Villa
     * Rica hacia Catarata, ida y vuelta (regreso a las 16:00), 1 unidad. Total S/ 30.00.»
     */
    fun message(product: FincasProduct, day: Calendar, hour: Int, minute: Int, trip: Trip, pickup: String,
                ret: Pair<Int, Int>?, perPerson: Boolean, n: Int, unitPrice: Double): String =
        "Hola, quiero reservar ${product.name} para el ${BusinessPageLogic.dayText(day).lowercase(esPE)} a las " +
            BusinessPageLogic.timeText(hour, minute) +
            ". Recojo en ${pickup.trim()} hacia ${trip.destination}" +
            (ret?.let { ", ida y vuelta (regreso a las ${BusinessPageLogic.timeText(it.first, it.second)})" } ?: ", solo ida") +
            ", ${BusinessPageLogic.qtyText(perPerson, n)}. Total ${BusinessPageLogic.money(total(unitPrice, n, ret != null))}."

    /** Sin punto de recojo no se puede enviar. */
    fun canSend(pickup: String): Boolean = pickup.isNotBlank()
}
