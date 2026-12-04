package com.buddy.app.features.place

import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.data.model.soles
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.business.EntryInfo
import com.buddy.app.features.business.HoursSummary
import com.buddy.app.features.business.OfferUnits
import com.buddy.app.features.businesschat.BizCard
import com.buddy.app.features.home.inicio.InicioRowsLogic
import com.buddy.app.features.trips.map.ApiGalleryVisit
import java.util.Calendar
import java.util.Locale

/**
 * Ficha del negocio, detalle de producto y pedir reserva (iOS BusinessPageView,
 * ProductDetailView y ServiceReserveView, Keyla 2 Dic 2026). Solo cuentas y textos:
 * las pantallas no deciden nada por su cuenta.
 */
object BusinessPageLogic {
    private val esPE = Locale("es", "PE")

    /** «MASHIN» → «Mashin»: solo cambia nombres escritos todo en mayúsculas (iOS readableBusinessName). */
    fun readableName(name: String): String {
        val letters = name.filter { it.isLetter() }
        if (letters.length <= 3 || letters != letters.uppercase(esPE)) return name
        return name.lowercase(esPE).split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(esPE) } }
    }

    /** «S/ 25.90» y «S/ 20.00» (iOS BuddyFormat.price): totales y pedidos. */
    fun money(v: Double): String = String.format(Locale.US, "S/ %.2f", v)

    // ── Ficha del negocio ─────────────────────────────────────────────────

    /** «CAFETERÍAS · VILLA RICA»; con «Lugar turístico» activado, «LUGAR TURÍSTICO · MIRADOR». */
    fun eyebrow(card: ApiPlaceCard, touristKind: String? = null): String {
        if (touristKind != null) return "Lugar turístico · $touristKind".uppercase(esPE)
        return listOfNotNull(card.category, card.destinationName ?: "Villa Rica").filter { it.isNotBlank() }
            .joinToString(" · ").uppercase(esPE)
    }

    /** «Lugar privado · te atiende Rosa» bajo el nombre de un negocio que es lugar turístico. */
    fun privateChip(attendantName: String?): String =
        attendantName?.takeIf { it.isNotBlank() }?.let { "Lugar privado · te atiende $it" } ?: "Lugar privado"

    /**
     * La entrada del recuadro sale siempre de la fila «Entrada» del negocio (una sola fuente,
     * iOS touristEntryText): null sin entrada indicada; «Gratis» si no cobra; «Desde S/ 5.00».
     */
    fun touristEntryText(entry: EntryInfo?): String? {
        val e = entry ?: return null
        val from = e.fromPrice
        if (!e.charges || from == null) return "Gratis"
        return (if (e.rates.size > 1) "Desde " else "") + EntryInfo.money(from)
    }

    /** «Desde S/ 5.00» o «S/ 10.00» arriba de la tarjeta «Entrada». */
    fun entryHeadline(e: EntryInfo): String =
        e.fromPrice?.let { (if (e.rates.size > 1) "Desde " else "") + EntryInfo.money(it) } ?: "Gratis"

    /** Negocios de transporte de la zona: la fila «¿Necesitas transporte?» abre su lista. */
    fun transportPlaces(spots: List<ApiPlaceCard>): List<ApiPlaceCard> =
        spots.filter { InicioRowsLogic.fold(it.category.orEmpty()).contains("transport") }

    /** Una fila del horario resumido: «Lunes a viernes» · «8:00 a. m. – 6:00 p. m.». */
    data class HoursGroup(val label: String, val value: String, val open: Boolean)

    /**
     * Horario resumido (iOS hoursSection, Keyla 3 Dic 2026): los días seguidos con el mismo
     * horario juntos («Lunes a viernes», «Sábado y domingo», «Todos los días»).
     */
    fun hoursGroups(hours: List<DayHours>): List<HoursGroup> {
        val days = hours.sortedBy { it.day }
        val out = mutableListOf<HoursGroup>()
        var i = 0
        while (i < days.size) {
            var j = i
            while (j + 1 < days.size && dayHoursText(days[j + 1]) == dayHoursText(days[i])) j++
            val first = DayHours.names[days[i].day]; val last = DayHours.names[days[j].day]
            val label = when {
                i == 0 && j == 6 -> "Todos los días"
                i == j -> first
                j == i + 1 -> "$first y ${last.lowercase(esPE)}"
                else -> "$first a ${last.lowercase(esPE)}"
            }
            out.add(HoursGroup(label, dayHoursText(days[i]), days[i].open))
            i = j + 1
        }
        return out
    }

    /** «Abierto · cierra 8:00 p. m.» o «Cerrado · abre mañana 9:00 a. m.»; null sin horario de 7 días. */
    fun openText(
        hours: List<DayHours>?,
        isOpenNow: (List<DayHours>) -> Boolean = HoursSummary::isOpenNow,
        nowText: (List<DayHours>) -> String = HoursSummary::nowText,
    ): Pair<Boolean, String>? {
        if (hours == null || hours.size != 7) return null
        return isOpenNow(hours) to nowText(hours).replace(" ahora", "")
    }

    /** «Abierto» y « · cierra 8:00 p. m.»: la primera parte va en color. */
    fun statusParts(text: String): Pair<String, String> {
        val parts = text.split(" · ")
        return parts.first() to (if (parts.size > 1) " · " + parts.drop(1).joinToString(" · ") else "")
    }

    /** Fotos de viajeros que no son del dueño, sin repetir. */
    fun travelerPhotos(visits: List<ApiGalleryVisit>, ownerUrls: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (u in visits.flatMap { it.photos }) if (u.isNotEmpty() && u !in ownerUrls && u !in out) out.add(u)
        return out
    }

    /**
     * Arriba solo las fotos del negocio (iOS, Keyla 4 Dic 2026): las de viajeros van en su
     * sección, y así el panel («1 de 3 fotos») coincide con lo que ve el visitante. Sin fotos
     * del negocio, la portada de la tarjeta; sin ninguna, las de viajeros para no dejarla vacía.
     */
    fun heroPhotos(card: ApiPlaceCard, ownerUrls: List<String>, visits: List<ApiGalleryVisit>): List<String> {
        val own = ownerUrls.filter { it.isNotEmpty() }.distinct()
        if (own.isNotEmpty()) return own
        val out = mutableListOf<String>()
        for (u in listOfNotNull(card.coverUrl) + card.coverUrls.orEmpty()) if (u.isNotEmpty() && u !in out) out.add(u)
        return out.ifEmpty { travelerPhotos(visits, ownerUrls) }
    }

    /** Publicaciones de viajeros sin las que muestran una foto del dueño como portada. */
    fun communityVisits(visits: List<ApiGalleryVisit>, ownerUrls: List<String>): List<ApiGalleryVisit> =
        visits.filter { (it.coverPhoto ?: "") !in ownerUrls }

    fun shareText(card: ApiPlaceCard): String {
        val la = card.lat; val lo = card.lng
        return readableName(card.name) + " en Villa Rica" +
            (if (la != null && lo != null && card.noPlace != true) ": https://maps.google.com/?q=$la,$lo" else "")
    }

    fun hasLocation(card: ApiPlaceCard): Boolean = card.noPlace != true && card.lat != null && card.lng != null

    fun paymentLabel(key: String): String = when (key) {
        "efectivo" -> "Efectivo"; "yape" -> "Yape"; "plin" -> "Plin"
        "tarjeta" -> "Tarjeta"; "transferencia" -> "Transferencia"
        else -> key.replaceFirstChar { it.titlecase(esPE) }
    }

    /** Dos iniciales en mayúsculas: «Rosa Pérez» → «RP». */
    fun initials(name: String): String =
        name.split(" ").filter { it.isNotEmpty() }.take(2).map { it.first() }.joinToString("").uppercase(esPE)

    /** «Hoy · lunes» en la fila de hoy del horario. */
    fun dayLabel(day: Int, today: Int): String =
        if (day == today) "Hoy · ${DayHours.names[day].lowercase(esPE)}" else DayHours.names[day]

    fun dayHoursText(d: DayHours): String =
        if (d.open) "${HoursSummary.time(d.from)} – ${HoursSummary.time(d.to)}" else "Cerrado"

    // ── Productos y servicios ─────────────────────────────────────────────

    fun shown(p: FincasProduct): List<FincasProduct.Presentation> = p.presentations.orEmpty().filter { it.shown }

    /** Servicio: todas sus presentaciones cobran «por …», o el negocio es de servicios. */
    fun isService(p: FincasProduct, category: String?): Boolean {
        val s = shown(p)
        return (s.isNotEmpty() && s.all { OfferUnits.isService(it.unit.orEmpty()) }) || InicioRowsLogic.isServiceCategory(category)
    }

    /** Segunda línea de la fila: «3 presentaciones» o el tamaño; nada en un servicio de una sola. */
    fun rowDetail(p: FincasProduct, service: Boolean): String? {
        val s = shown(p)
        if (s.size > 1) return "${s.size} presentaciones"
        val l = s.firstOrNull()?.label.orEmpty()
        return if (l.isNotEmpty() && !service) l else null
    }

    /** «Desde S/ 20» si hay precios distintos; «S/ 20» si no; null sin precio. */
    fun rowPrice(p: FincasProduct): String? {
        val prices = shown(p).mapNotNull { it.price }
        val low = prices.minOrNull() ?: return null
        return (if (prices.toSet().size > 1) "Desde " else "") + soles(low)
    }

    /** Debajo del precio de un servicio de una sola presentación: «por persona». */
    fun rowUnit(p: FincasProduct, service: Boolean): String? {
        val s = shown(p)
        if (!service || s.size != 1) return null
        return s.first().label.takeIf { it.isNotEmpty() }?.let { priceUnit(it, true) }
    }

    /** En un servicio, «1 unidad» se lee «por unidad», como «por persona». */
    fun priceUnit(label: String, service: Boolean): String =
        if (service && label.startsWith("1 ")) "por " + label.drop(2) else label

    // ── Detalle de producto ───────────────────────────────────────────────

    fun selected(p: FincasProduct, presId: String?): FincasProduct.Presentation? =
        shown(p).firstOrNull { it.id == presId } ?: shown(p).firstOrNull()

    /** La elegida primero, luego la del producto y las de cada presentación, sin repetir. */
    fun productPhotos(p: FincasProduct, selected: FincasProduct.Presentation?): List<String> {
        val all = mutableListOf<String?>()
        selected?.let { all.add(it.photos?.firstOrNull()?.url ?: it.photoUrl) }
        all.add(p.coverUrl)
        for (pr in shown(p)) { all.addAll(pr.photos.orEmpty().map { it.url }); all.add(pr.photoUrl) }
        val out = mutableListOf<String>()
        for (u in all) if (!u.isNullOrEmpty() && u !in out) out.add(u)
        return out
    }

    /** «Servicio · Hospedaje · Casa Verde» o «Cafeterías · Mashin». */
    fun productEyebrow(card: ApiPlaceCard, service: Boolean): String =
        ((if (service) listOf("Servicio") else emptyList()) + listOfNotNull(card.category, card.name))
            .filter { it.isNotEmpty() }.joinToString(" · ").uppercase(esPE)

    /** «Hola, quiero 2 de Café molido (250 g). Total S/ 50.00.» */
    fun orderMessage(product: FincasProduct, pres: FincasProduct.Presentation?, qty: Int): String {
        val label = pres?.label.orEmpty()
        var msg = "Hola, quiero $qty de ${product.name}"
        if (label.isNotEmpty()) msg += " ($label)"
        pres?.price?.let { msg += ". Total " + money(it * qty) }
        return "$msg."
    }

    /** La tarjeta del pedido: «2 × 250 g» y el total. */
    fun orderCard(product: FincasProduct, pres: FincasProduct.Presentation?, qty: Int): BizCard {
        val label = pres?.label.orEmpty()
        val total = pres?.price?.let { it * qty }
        return BizCard(
            kind = "product", title = product.name,
            subtitle = if (qty > 1) "$qty × ${label.ifEmpty { "unidad" }}" else label.ifEmpty { null },
            price = total?.let(::money), imageUrl = presCover(product, pres), productId = product.id,
        )
    }

    fun presCover(product: FincasProduct, pres: FincasProduct.Presentation?): String? =
        pres?.let { it.photos?.firstOrNull()?.url ?: it.photoUrl }?.takeIf { it.isNotEmpty() } ?: product.coverUrl

    /** «250 g · Coordinas la entrega por chat. Pagas directamente al negocio.» */
    fun orderNote(pres: FincasProduct.Presentation?): String =
        listOfNotNull(pres?.label?.takeIf { it.isNotEmpty() }, "Coordinas la entrega por chat. Pagas directamente al negocio.")
            .joinToString(" · ")

    fun savedCopy(product: FincasProduct, pres: FincasProduct.Presentation?, card: ApiPlaceCard): SavedProduct {
        val price = pres?.price ?: shown(product).mapNotNull { it.price }.minOrNull()
        return SavedProduct(productId = product.id, spotId = card.id.lowercase(), name = product.name,
                            price = price?.let(::soles), imageUrl = presCover(product, pres), businessName = card.name)
    }

    // ── Pedir reserva ─────────────────────────────────────────────────────

    /** Desde mañana, 14 días: el mismo día suele ser tarde para confirmar. */
    fun reserveDays(today: Calendar = Calendar.getInstance()): List<Calendar> = (1..14).map { i ->
        (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, i)
        }
    }

    private val shortDays = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
    private val longDays = listOf("domingo", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado")
    private val months = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
                                "septiembre", "octubre", "noviembre", "diciembre")

    /** «Lun». */
    fun dayName(d: Calendar): String = shortDays[d.get(Calendar.DAY_OF_WEEK) - 1]
    /** «Lun 4». */
    fun dayText(d: Calendar): String = "${dayName(d)} ${d.get(Calendar.DAY_OF_MONTH)}"
    /** «lunes 4 de enero» para TalkBack. */
    fun dayLong(d: Calendar): String =
        "${longDays[d.get(Calendar.DAY_OF_WEEK) - 1]} ${d.get(Calendar.DAY_OF_MONTH)} de ${months[d.get(Calendar.MONTH)]}"
    /** «9:00» (24 horas, como iOS H:mm). */
    fun timeText(hour: Int, minute: Int): String = "%d:%02d".format(hour, minute)

    fun perPerson(pres: FincasProduct.Presentation): Boolean = pres.unit == "por persona"

    fun qtyText(perPerson: Boolean, n: Int): String =
        if (perPerson) (if (n == 1) "1 persona" else "$n personas") else (if (n == 1) "1 unidad" else "$n unidades")

    /** «Lun 4 · 9:00 · 2 personas». */
    fun reserveSummary(day: Calendar, hour: Int, minute: Int, perPerson: Boolean, n: Int): String =
        listOf(dayText(day), timeText(hour, minute), qtyText(perPerson, n)).joinToString(" · ")

    /** «Hola, quiero reservar Tour del café para el lun 4 a las 9:00, 2 personas. Total S/ 120.00.» */
    fun reserveMessage(product: FincasProduct, day: Calendar, hour: Int, minute: Int, perPerson: Boolean, n: Int, unitPrice: Double): String =
        "Hola, quiero reservar ${product.name} para el ${dayText(day).lowercase(esPE)} a las ${timeText(hour, minute)}" +
            ", ${qtyText(perPerson, n)}. Total ${money(unitPrice * n)}."

    fun reserveCard(product: FincasProduct, pres: FincasProduct.Presentation): BizCard =
        BizCard(kind = "product", title = product.name, subtitle = pres.label, price = pres.price?.let(::money),
                imageUrl = presCover(product, pres), productId = product.id)
}
