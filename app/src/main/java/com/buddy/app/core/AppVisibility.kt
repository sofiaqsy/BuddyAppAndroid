package com.buddy.app.core

/**
 * La app está al frente (Keyla, 29 Nov 2026, igual que iOS): las consultas
 * periódicas (chat de negocio cada 5 s, Conexiones cada 20 s) se pausan en
 * segundo plano para no gastar batería ni datos. MainActivity lo actualiza.
 */
object AppVisibility {
    @Volatile var isForeground: Boolean = true
}
