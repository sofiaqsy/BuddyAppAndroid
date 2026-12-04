package com.buddy.app.core.designsystem.components

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Segundo toque en una pestaña: el esqueleto se ve al menos 0,6 s, sin sumar tiempo de más. */
class TabReloadTest {
    private fun timed(block: suspend () -> Unit): Long = runBlocking {
        val start = System.nanoTime(); block(); (System.nanoTime() - start) / 1_000_000
    }

    @Test fun fastAnswer_waitsTheMinimum_andReturnsItsValue() {
        var got = ""
        val ms = timed { got = TabReload.atLeast(300) { "listo" } }
        assertEquals("listo", got)
        assertTrue("terminó en $ms ms", ms >= 290)
    }

    @Test fun slowAnswer_addsNothing() {
        val ms = timed { TabReload.atLeast(200) { delay(400) } }
        assertTrue("terminó en $ms ms", ms in 390..580)
    }

    @Test fun failure_stillReachesTheCaller() {
        val failed = runCatching { runBlocking { TabReload.atLeast(50) { error("sin señal") } } }
        assertEquals("sin señal", failed.exceptionOrNull()?.message)
    }

    @Test fun minimumIsSixTenthsOfASecond() = assertEquals(600L, TabReload.MinimumMillis)
}
