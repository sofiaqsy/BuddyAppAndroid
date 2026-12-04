package com.buddy.app.features.place

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** «Cómo llegar» paso a paso (iOS 5f2a600, Keyla 3-4 Dic 2026). */
class VisitStepTest {
    @Test fun summary_joinsModeMinutesAndCost() {
        assertEquals("Mototaxi · 10 min · S/ 5 aprox.", VisitStep("x", mode = "mototaxi", minutes = 10, cost = 5.0).summary)
        assertEquals("A pie · 5 min", VisitStep("x", mode = "a_pie", minutes = 5).summary)
        assertEquals("S/ 5.50 aprox.", VisitStep("x", cost = 5.5).summary)
        assertEquals("Auto", VisitStep("x", mode = "auto").summary)
        assertEquals("Bus · 40 min", VisitStep("x", mode = "bus", minutes = 40).summary)
    }

    @Test fun summary_unknownMode_isCapitalized() {
        assertEquals("Lancha", VisitStep("x", mode = "lancha").summary)
    }

    @Test fun summary_oldSteps_fallBackToDetail() {
        assertEquals("Mototaxi · 10 min", VisitStep("x", detail = "Mototaxi · 10 min").summary)
        assertNull(VisitStep("x").summary)
        // Con datos nuevos manda el resumen, no el detalle viejo.
        assertEquals("10 min", VisitStep("x", detail = "viejo", minutes = 10).summary)
    }

    @Test fun visitInfo_decodesStartPointAndNewStepFields() {
        val json = Json { ignoreUnknownKeys = true }
        val v = json.decodeFromString(VisitInfo.serializer(), """
            {"start_point":"Plaza de Villa Rica","has_signal":true,
             "steps":[{"title":"Toma un mototaxi","mode":"mototaxi","minutes":10,"cost":5},{"title":"Camina","detail":"5 min"}]}
        """.trimIndent())
        assertEquals("Plaza de Villa Rica", v.startPoint)
        assertEquals("Mototaxi · 10 min · S/ 5 aprox.", v.steps[0].summary)
        assertEquals("5 min", v.steps[1].summary)
        assertNull(v.withoutSignal.hasSignal)
        assertEquals("Plaza de Villa Rica", v.withoutSignal.startPoint)
    }
}
