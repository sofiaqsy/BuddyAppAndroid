package com.buddy.app.features.trips.memoir

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Textos del panel «Stickers» iguales a iOS (stickerTexts + todayText). */
class TextStickerTest {
    @Test fun texts_matchIos() {
        assertEquals(listOf("VILLA RICA", "CAFÉ DE ALTURA", "PASCO · PERÚ", "MI TRIP"), TextSticker.texts)
    }

    @Test fun today_isDayMonthYearInCapitals_withoutPeriod() {
        assertEquals("3 DIC 2026", TextSticker.today(LocalDate.of(2026, 12, 3)))
        assertEquals("15 SET 2026", TextSticker.today(LocalDate.of(2026, 9, 15)))
    }
}
