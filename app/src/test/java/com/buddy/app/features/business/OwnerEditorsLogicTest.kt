package com.buddy.app.features.business

import com.buddy.app.features.business.OwnerEditorsLogic.RateDraft
import com.buddy.app.features.business.OwnerEditorsLogic.TouristDraft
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

/** «Negocio · Entrada» y «Negocio · Lugar turístico» (iOS 3fd4ed3, Keyla 3 Dic 2026). */
class OwnerEditorsLogicTest {
    private val L = OwnerEditorsLogic
    /** La misma configuración que la red (NetworkModule). */
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test fun entry_currentChangedAndCanSave() {
        val rates = listOf(RateDraft(1, " Adultos ", "", "10"), RateDraft(2, "Niños", "Hasta 12 años", "5,5"))
        val e = L.entry(true, rates, listOf("Guía"))
        assertEquals(listOf(EntryInfo.Rate("Adultos", null, 10.0), EntryInfo.Rate("Niños", "Hasta 12 años", 5.5)), e.rates)
        // Sin cobro: sin tarifas ni «qué incluye», aunque estén escritas.
        assertEquals(EntryInfo(false, emptyList(), emptyList()), L.entry(false, rates, listOf("Guía")))

        // Sin dato guardado: solo «Sí» cuenta como cambio (iOS).
        assertFalse(L.entryChanged(null, L.entry(false, emptyList(), emptyList())))
        assertTrue(L.entryChanged(null, e))
        assertFalse(L.entryChanged(e, L.entry(true, rates, listOf("Guía"))))
        assertTrue(L.entryChanged(e, L.entry(true, rates, emptyList())))
        // Lo cargado vuelve igual: «10.00» → 10.0 y nota vacía → null.
        val loaded = e.rates.mapIndexed { i, r -> RateDraft(i.toLong(), r.name, r.note.orEmpty(), L.priceText(r.price)) }
        assertFalse(L.entryChanged(e, L.entry(true, loaded, listOf("Guía"))))

        assertTrue(L.entryCanSave(false, emptyList()))
        assertFalse(L.entryCanSave(true, emptyList()))                           // «Agrega al menos una tarifa.»
        assertFalse(L.entryCanSave(true, listOf(RateDraft(1, "  ", price = "5"))))  // cada tarifa con nombre
        assertTrue(L.entryCanSave(true, rates))
    }

    @Test fun entry_priceTextAndPreview() {
        assertEquals(12.5, L.priceOf("12,50"), 0.0)
        assertEquals(0.0, L.priceOf(""), 0.0)
        assertEquals(0.0, L.priceOf("abc"), 0.0)
        assertEquals("", L.priceText(0.0))
        assertEquals("7.50", L.priceText(7.5))
        assertEquals(5.0, L.previewFrom(L.entry(true, listOf(RateDraft(1, "A", price = "10"), RateDraft(2, "B", price = "5")), emptyList())))
        assertEquals(0.0, L.previewFrom(L.entry(true, listOf(RateDraft(1, "Niños", price = "0")), emptyList())))
        assertNull(L.previewFrom(L.entry(true, emptyList(), emptyList())))
        assertEquals("Entrada gratis", L.previewText(0.0))
        assertEquals("Entrada desde S/ 5.00", L.previewText(5.0))
    }

    @Test fun rowSummaries() {
        assertEquals("¿Cobras entrada? Indícalo aquí", L.entryRowSummary(null))
        assertEquals("Gratis", L.entryRowSummary(EntryInfo(false)))
        assertEquals("Gratis", L.entryRowSummary(EntryInfo(true, listOf(EntryInfo.Rate("Niños", null, 0.0)))))
        assertEquals("Desde S/ 5.00", L.entryRowSummary(EntryInfo(true, listOf(EntryInfo.Rate("A", null, 10.0), EntryInfo.Rate("B", null, 5.0)))))
        assertEquals("Desactivado", L.touristRowSummary(null))
        assertEquals("Activado · Mirador", L.touristRowSummary("Mirador"))
    }

    @Test fun tourist_currentCanSaveAndEntryFact() {
        val loaded = L.touristDraft("Mirador", 15, "moderada", "Mañana", false, listOf("Agua"), "Resbala con lluvia")
        assertTrue(loaded.enabled)
        assertFalse(L.touristDraft(null, null, null, null, null, emptyList(), null).enabled)
        // Minutos del texto; aviso vacío = sin aviso.
        val c = L.touristCurrent(loaded.copy(safetyNote = "   "), " 20 ")
        assertEquals(20, c.walkMinutes); assertNull(c.safetyNote)
        assertNull(L.touristCurrent(loaded, "").walkMinutes)
        assertEquals(loaded, L.touristCurrent(loaded, "15"))     // sin cambios: nada que guardar

        assertTrue(L.touristCanSave(TouristDraft(enabled = false)))
        assertFalse(L.touristCanSave(TouristDraft(enabled = true)))   // «Elige el tipo de lugar.»
        assertTrue(L.touristCanSave(TouristDraft(enabled = true, kind = "Cueva")))

        assertEquals("—", L.entryFactText(null))
        assertEquals("Gratis", L.entryFactText(EntryInfo(false)))
        assertEquals("S/ 10.00", L.entryFactText(EntryInfo(true, listOf(EntryInfo.Rate("A", null, 10.0)))))
        assertEquals("Desde S/ 5.00", L.entryFactText(EntryInfo(true, listOf(EntryInfo.Rate("A", null, 10.0), EntryInfo.Rate("B", null, 5.0)))))
        assertEquals("Media", com.buddy.app.features.place.TouristPlaceLogic.difficultyLabel(L.difficulties[1].first))
    }

    @Test fun customTexts_noDuplicatesOrBlanks() {
        assertEquals(listOf("Agua", "Linterna"), L.addCustom(listOf("Agua"), " Linterna "))
        assertEquals(listOf("Agua"), L.addCustom(listOf("Agua"), "Agua"))
        assertEquals(listOf("Agua"), L.addCustom(listOf("Agua"), "  "))
        assertEquals(listOf("Agua", "Gorra"), L.toggle(listOf("Agua"), "Gorra"))
        assertEquals(emptyList<String>(), L.toggle(listOf("Agua"), "Agua"))
    }

    /** El servidor rechaza una tarifa sin precio: un precio 0 («Niños gratis») también se envía. */
    @Test fun entryBody_sendsEveryField() {
        val body = SpotEntryBody.of("farm-1", EntryInfo(true, listOf(EntryInfo.Rate("Niños", null, 0.0)), emptyList()))
        val o = json.parseToJsonElement(json.encodeToString(body)).jsonObject
        assertEquals("farm-1", o["farmId"]!!.jsonPrimitive.content)
        assertEquals("true", o["charges"]!!.jsonPrimitive.content)
        val rate = o["rates"]!!.jsonArray[0].jsonObject
        assertEquals("0.0", rate["price"]!!.jsonPrimitive.content)
        assertEquals("Niños", rate["name"]!!.jsonPrimitive.content)
        assertTrue(o.containsKey("includes"))
        val free = json.parseToJsonElement(json.encodeToString(SpotEntryBody.of("f", EntryInfo(false)))).jsonObject
        assertEquals("false", free["charges"]!!.jsonPrimitive.content)
    }

    /** Desactivado: solo farmId y enabled cuentan; activado: los nombres que espera el servidor, sin pasos. */
    @Test fun touristBody_serverNames_noSteps() {
        val on = SpotTouristBody.of("f", TouristDraft(true, "Mirador", 15, "moderada", "Mañana", false, listOf("Agua"), null))
        val o = json.parseToJsonElement(json.encodeToString(on)).jsonObject
        assertEquals("Mirador", o["kind"]!!.jsonPrimitive.content)
        assertEquals("15", o["walk_minutes"]!!.jsonPrimitive.content)
        assertEquals("moderada", o["difficulty"]!!.jsonPrimitive.content)
        assertEquals("Mañana", o["best_time"]!!.jsonPrimitive.content)
        assertEquals("false", o["has_signal"]!!.jsonPrimitive.content)
        assertEquals("Agua", o["bring"]!!.jsonArray[0].jsonPrimitive.content)
        assertFalse(o.containsKey("steps"))
        val off = json.parseToJsonElement(json.encodeToString(SpotTouristBody.of("f", TouristDraft(false, "Mirador")))).jsonObject
        assertEquals("false", off["enabled"]!!.jsonPrimitive.content)
        assertEquals("null", off["kind"].toString())
    }
}
