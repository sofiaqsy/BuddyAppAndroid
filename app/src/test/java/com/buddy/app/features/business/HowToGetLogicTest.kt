package com.buddy.app.features.business

import com.buddy.app.features.place.VisitInfo
import com.buddy.app.features.place.VisitStep
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.buddy.app.features.business.HowToGetLogic as H

/** Negocio · Ubicación → Cómo llegar (iOS 5f2a600); mismas reglas que buddy-core saveHowToGet. */
class HowToGetLogicTest {
    private val a = VisitStep("Toma un mototaxi", mode = "mototaxi", minutes = 10, cost = 5.0)
    private val b = VisitStep("Camina", mode = "a_pie", minutes = 5)

    @Test fun startIsNeededOnlyWithSteps() {
        assertNull(H.missing(null, emptyList()))
        assertEquals("Elige el punto de partida.", H.missing(null, listOf(a)))
        assertNull(H.missing("Plaza de Villa Rica", listOf(a)))
    }

    @Test fun savedStart_withoutSteps_isNothing() {
        assertNull(H.savedStart(null))
        assertNull(H.savedStart(VisitInfo(startPoint = "Plaza de Villa Rica")))
        assertEquals("Mercado", H.savedStart(VisitInfo(startPoint = "Mercado", steps = listOf(a))))
        assertEquals("Mercado", H.customStart("Mercado"))
        assertNull(H.customStart("Terminal de buses"))
    }

    @Test fun otherStart_trimsAndCutsAt60() {
        assertEquals("Mercado municipal", H.otherStart("  Mercado municipal "))
        assertNull(H.otherStart("   "))
        assertEquals(60, H.otherStart("x".repeat(80))!!.length)
    }

    @Test fun stepValidation() {
        assertEquals("Escribe qué hace el viajero.", H.stepMissing(" ", "", ""))
        assertEquals("Escribe los minutos (1 a 600).", H.stepMissing("Camina", "0", ""))
        assertEquals("Escribe los minutos (1 a 600).", H.stepMissing("Camina", "601", ""))
        assertEquals("Escribe los minutos (1 a 600).", H.stepMissing("Camina", "abc", ""))
        assertNull(H.stepMissing("Camina", "600", ""))
        assertNull(H.stepMissing("Camina", "", "5,5"))
        assertEquals("Escribe un costo válido.", H.stepMissing("Camina", "", "-1"))
        assertEquals("Escribe un costo válido.", H.stepMissing("Camina", "", "1001"))
        assertEquals("Escribe un costo válido.", H.stepMissing("Camina", "", "x"))
        assertEquals("Escribe un costo válido.", H.stepMissing("Camina", "", "NaN"))
        assertNull(H.stepMissing("Camina", "", ""))
    }

    @Test fun step_roundsCostAndTrims() {
        val s = H.step("  Cruza el puente ", "auto", "15", "5,555")
        assertEquals("Cruza el puente", s.title)
        assertEquals(15, s.minutes)
        assertEquals(5.56, s.cost!!, 0.0001)
        assertNull(H.step("Camina", null, "", "").cost)
        assertEquals("5", H.costText(5.0))
        assertEquals("5.50", H.costText(5.5))
        assertEquals("", H.costText(null))
    }

    @Test fun swap_movesNeighbours() {
        assertEquals(listOf(b, a), H.swap(listOf(a, b), 0, 1))
        assertEquals(listOf(a, b), H.swap(listOf(a, b), 1, 2))
    }

    @Test fun body_withoutSteps_sendsNoStart_andNullsAreExplicit() {
        assertNull(H.body("f", "Plaza de Villa Rica", emptyList()).startPoint)
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }  // = NetworkModule
        val o = json.encodeToJsonElement(HowToGetBody.serializer(), H.body("f", "Plaza", listOf(b))).jsonObject
        assertEquals("Plaza", o["start_point"].toString().trim('"'))
        val step = (o["steps"] as kotlinx.serialization.json.JsonArray)[0].jsonObject
        assertEquals("a_pie", step["mode"].toString().trim('"'))
        assertEquals(JsonNull, step["cost"])
        val empty = json.encodeToJsonElement(HowToGetBody.serializer(), H.body("f", "Plaza", emptyList())).jsonObject
        assertEquals(JsonNull, empty["start_point"])
    }
}
