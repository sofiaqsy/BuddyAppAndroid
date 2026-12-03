package com.buddy.app.features.trips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** «Recomendar un lugar» (iOS RecomendarLugarView.recommend() y Listo, 2-3 Dic 2026). */
class RecommendTextTest {
    @Test fun description_tagsFirstThenComment() =
        assertEquals("Limpio · Tranquilo\nVolvería", RecommendText.description(listOf("Limpio", "Tranquilo"), "  Volvería "))

    @Test fun description_onlyTagsOrOnlyComment() {
        assertEquals("Buen precio", RecommendText.description(listOf("Buen precio"), "   "))
        assertEquals("Muy rico", RecommendText.description(emptyList(), "Muy rico"))
    }

    @Test fun description_nothingIsNull() = assertNull(RecommendText.description(emptyList(), " \n "))

    @Test fun summary_countsPhotos() {
        assertEquals("Limpio · 1 foto", RecommendText.summary(listOf("Limpio"), 1))
        assertEquals("3 fotos", RecommendText.summary(emptyList(), 3))
    }

    @Test fun thanks_withAndWithoutName() {
        assertEquals("¡Gracias, Ana!", RecommendText.thanks("Ana"))
        assertEquals("¡Gracias!", RecommendText.thanks(null))
        assertEquals("¡Gracias!", RecommendText.thanks(" "))
    }

    @Test fun limits_matchIos() {
        assertEquals(5, RecommendText.MAX_PHOTOS)
        assertEquals(280, RecommendText.MAX_COMMENT)
        assertEquals(listOf("Buena atención", "Limpio", "Buen precio", "Bien ubicado", "Para familias", "Tranquilo"), RecommendText.tags)
    }
}
