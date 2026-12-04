package com.buddy.app.features.business

import com.buddy.app.features.business.BusinessPanelLogic.Preset
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Negocio · Panel de mi negocio» (iOS BusinessProfileEditor, Keyla 2 Dic 2026). */
class BusinessPanelLogicTest {
    private val P = BusinessPanelLogic
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test fun locationAndPhotoRows() {
        assertEquals("Agrega dónde está tu negocio", P.locationSummary(0, "Villa Rica"))
        assertEquals("1 ubicación · Villa Rica", P.locationSummary(1, "Villa Rica"))
        assertEquals("2 ubicaciones", P.locationSummary(2, null))

        assertEquals("Agrega al menos 3 fotos", P.photosSummary(false, true, 0, 0))
        assertEquals("1 foto lista · se publican con tu ubicación", P.photosSummary(false, true, 0, 1))
        assertEquals("4 fotos listas · se publican con tu ubicación", P.photosSummary(false, true, 0, 4))
        assertEquals("Cargando fotos…", P.photosSummary(true, false, 0, 0))
        assertEquals("Agrega al menos 3 fotos", P.photosSummary(true, true, 0, 0))
        assertEquals("2 de 3 fotos · agrega 1 más", P.photosSummary(true, true, 2, 0))
        assertEquals("5 fotos", P.photosSummary(true, true, 5, 0))
        // La fila pide 3; mientras carga no es obligatoria (sin parpadeo).
        assertFalse(P.photosDone(true, 2)); assertTrue(P.photosDone(true, 3)); assertFalse(P.photosDone(false, 9))
        assertTrue(P.photosRequired(false, false)); assertFalse(P.photosRequired(true, false)); assertTrue(P.photosRequired(true, true))
    }

    @Test fun descriptionHoursVisitorAndTagRows() {
        assertEquals("Cuenta qué ofreces", P.descriptionSummary(null, "  "))
        assertEquals("Cafetería · Café de altura", P.descriptionSummary("Cafetería", "Café de altura"))
        assertEquals("Café de altura", P.descriptionSummary(null, "Café de altura"))
        // Solo la falta de categoría la vuelve obligatoria.
        assertTrue(P.descriptionRequired(true, null)); assertFalse(P.descriptionRequired(false, null)); assertFalse(P.descriptionRequired(true, "c"))
        assertFalse(P.descriptionDone("", true, "c")); assertTrue(P.descriptionDone("x", false, null)); assertFalse(P.descriptionDone("x", true, null))

        val week = DayHours.defaults()
        assertEquals("Sin ubicaciones", P.hoursSummary(emptyList()))
        assertEquals("Falta el horario", P.hoursSummary(listOf(null, null)))
        assertEquals("Falta en 1 ubicación", P.hoursSummary(listOf(week, null)))
        assertEquals("Falta en 2 ubicaciones", P.hoursSummary(listOf(week, null, null)))
        assertEquals(HoursSummary.text(week), P.hoursSummary(listOf(week)))
        assertEquals("Listo en 2 ubicaciones", P.hoursSummary(listOf(week, week)))
        assertFalse(P.hoursDone(emptyList())); assertTrue(P.hoursDone(listOf(week)))

        assertNull(P.visitorSummary(null)); assertNull(P.visitorSummary(VisitorDetails()))
        // Pagos en el orden de siempre, sin importar cómo se eligieron.
        assertEquals("Efectivo, Yape · Atiende Rosa", P.visitorSummary(VisitorDetails(setOf("yape", "efectivo"), attendantName = " Rosa ")))
        assertEquals("Atiende Rosa", P.visitorSummary(VisitorDetails(attendantName = "Rosa")))
        assertEquals("Lo que te distingue", P.tagsSummary(emptyList()))
        assertEquals("Miel · Café", P.tagsSummary(listOf("Miel", "Café")))

        assertEquals("WhatsApp privado · sin agregar", P.privateContactTitle(" "))
        assertEquals("WhatsApp privado · ••• ••• 321", P.privateContactTitle("+51 987 654 321"))
    }

    @Test fun ficha_itemsHeadlineHintAndButton() {
        val items = P.checklist(hasLocations = false, hasCategory = true, about = "", contact = "", isLinked = true,
                                hasProducts = false, allHaveHours = true, hasPhotos = false)
        assertEquals(7, items.size)
        assertEquals("Añade tus productos", items[4].label)
        assertFalse(items[5].done)   // horario sin ubicaciones no cuenta
        assertEquals(6, P.checklist(true, true, "a", "1", isLinked = false, hasProducts = false, allHaveHours = true, hasPhotos = true).size)

        assertEquals("Siguiente: agrega tu ubicación", P.fichaHeadline(items))
        val oneLeft = P.checklist(true, true, "a", "", true, true, true, true)
        assertEquals("Falta un paso: agrega tu WhatsApp", P.fichaHeadline(oneLeft))
        assertNull(P.fichaHeadline(P.checklist(true, true, "a", "1", true, true, true, true)))

        assertEquals("Sin ubicación, tu negocio no aparece en Inicio.", P.fichaHint("Agrega tu ubicación"))
        assertEquals("Los lugares con al menos 3 fotos reciben más visitas y mensajes.", P.fichaHint("Sube fotos de tus ubicaciones"))
        assertEquals("Una ficha completa ayuda a que los viajeros te elijan.", P.fichaHint("Agrega tu WhatsApp"))
        assertEquals("Agregar fotos", P.fichaButton("Sube fotos de tus ubicaciones"))
        assertEquals("Completar", P.fichaButton("Agrega una descripción"))
        assertEquals(BusinessSection.Contacto, P.fichaSection("Agrega tu WhatsApp"))
        assertEquals(BusinessSection.Ubicacion, P.fichaSection("Agrega tu ubicación"))
        assertEquals(BusinessSection.Descripcion, P.fichaSection("Elige tu categoría"))
    }

    @Test fun hours_presetsAndValidation() {
        assertEquals(Preset.LunesSabado, P.detectPreset(DayHours.defaults()))
        assertEquals(Preset.Todos, P.detectPreset(P.applyPreset(Preset.Todos, 480, 1080)))
        assertEquals(Preset.Personalizado, P.detectPreset(DayHours.defaults().map { it.copy(open = false) }))
        assertEquals(Preset.Personalizado, P.detectPreset(DayHours.defaults().map { if (it.day == 2) it.copy(to = 900) else it }))
        assertEquals(Preset.Personalizado, P.detectPreset(DayHours.defaults().map { it.copy(open = it.day < 5) }))

        val ls = P.applyPreset(Preset.LunesSabado, 540, 1020)
        assertEquals(7, ls.size); assertFalse(ls[6].open); assertTrue(ls.take(6).all { it.open && it.from == 540 && it.to == 1020 })

        assertNull(P.hoursError(DayHours.defaults()))
        assertEquals("Martes: la hora de cierre debe ser después de la de apertura.",
                     P.hoursError(DayHours.defaults().map { if (it.day == 1) it.copy(to = it.from) else it }))
        // Un día cerrado no se valida.
        assertNull(P.hoursError(DayHours.defaults().map { if (it.day == 6) it.copy(to = 0) else it }))

        assertEquals("Horario guardado.", P.hoursNote(saved = true, hasSaved = false))
        assertTrue(P.hoursNote(saved = false, hasSaved = false).startsWith("Es una sugerencia"))
        assertEquals("Los viajeros verán «Abierto» o «Cerrado» según este horario.", P.hoursNote(false, true))
    }

    @Test fun tags_andDetailsChanged() {
        assertEquals(listOf("Miel", "Café de la zona"), P.addTag(listOf("Miel"), "  Café  de la   zona "))
        assertEquals(listOf("Miel"), P.addTag(listOf("Miel"), "miel"))
        assertEquals(listOf("Miel"), P.addTag(listOf("Miel"), "   "))
        val six = (1..6).map { "t$it" }
        assertEquals(six, P.addTag(six, "otra"))

        val saved = VisitorDetails(setOf("yape"), listOf("Miel"), "Rosa", "")
        assertFalse(P.detailsChanged(null, VisitorDetails(setOf("yape"))))           // sin leer: nada que comparar
        assertFalse(P.detailsChanged(saved, saved.copy(attendantName = " Rosa ")))
        assertTrue(P.detailsChanged(saved, saved.copy(payments = setOf("yape", "plin"))))
        assertTrue(P.detailsChanged(saved, saved.copy(tags = listOf("Miel", "Café"))))
        assertEquals("Desconocido", P.paymentLabel("desconocido"))
    }

    /** PUT …/profile con la ficha del visitante: claves del servidor, orden de pagos fijo, vacíos como null. */
    @Test fun detailsBody_serverNames() {
        val body = FarmDetailsBody.of(VisitorDetails(setOf("transferencia", "efectivo"), listOf("Miel"), "  ", "Dueña"))
        val o = json.parseToJsonElement(json.encodeToString(body)).jsonObject
        assertEquals(listOf("efectivo", "transferencia"), o["payment_methods"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals("Miel", o["tags"]!!.jsonArray[0].jsonPrimitive.content)
        assertEquals("null", o["attendant_name"].toString())
        assertEquals("Dueña", o["attendant_note"]!!.jsonPrimitive.content)
        assertFalse(o.containsKey("about")); assertFalse(o.containsKey("contact"))
    }

    @Test fun profile_readsVisitorDetails() {
        val p = json.decodeFromString<FarmProfile>(
            """{"about":"a","payment_methods":["yape"],"tags":["Miel"],"attendant_name":"Rosa","attendant_note":null}""")
        assertEquals(listOf("yape"), p.paymentMethods); assertEquals("Rosa", p.attendantName); assertNull(p.attendantNote)
        assertNull(json.decodeFromString<FarmProfile>("""{"about":"a"}""").tags)
    }
}
