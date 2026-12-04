package com.buddy.app.core.designsystem.components

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Segundo toque en Comunidad, Conexiones o Yo: la pestaña recarga y muestra su esqueleto,
 * como Inicio (iOS a4cf6ba, Keyla 4 Dic 2026). El esqueleto se ve al menos 0,6 s para que
 * una respuesta rápida no lo haga parpadear.
 */
object TabReload {
    const val MinimumMillis = 600L

    /** Corre [block] y no termina antes de [millis], aunque la respuesta llegue antes. */
    suspend fun <T> atLeast(millis: Long = MinimumMillis, block: suspend () -> T): T = coroutineScope {
        val floor = launch { delay(millis) }
        val result = block()
        floor.join()
        result
    }
}
