package com.buddy.app.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Color tokens — traducción 1:1 de DesignSystem.swift (iOS).
 * Single source of truth: las vistas consumen SOLO estos tokens, nunca hex directos.
 *
 * Paleta del rediseño «Buddy — Rediseño de interfaz» (Keyla, 1 Dic 2026), igual que
 * DesignSystem.swift: 60 % hueso y blanco, 30 % verde Buddy, 10 % terracota.
 * Verde Buddy para texto, botones e íconos; terracota solo para formas y acentos.
 */
object BuddyColor {
    // ── Paleta del rediseño (1 Dic 2026) ──────────────────────────
    val Verde950     = Color(0xFF12241B)   // texto sobre salvia, sombras
    val Verde900     = Color(0xFF1F3A2E)   // base: encabezado, botones, texto
    val Verde700     = Color(0xFF2F5443)   // presionado, superficies oscuras
    val Verde500     = Color(0xFF4E7A63)   // enlaces, íconos secundarios
    val Verde300     = Color(0xFFA9C1B2)   // texto sobre verde oscuro
    val Salvia100    = Color(0xFFE1E8DC)   // píldora activa, «Ver todos»
    val Salvia50     = Color(0xFFEEF2EA)   // fondo de íconos, chips
    val Hueso        = Color(0xFFF4F3EE)   // fondo de la app
    val Arena        = Color(0xFFEDE9DD)   // mapa, fondos secundarios
    val Lienzo       = Color(0xFFF2F1EC)   // fondo de las pantallas rediseñadas
    val LineaSuave   = Color(0xFFEFEEE8)   // separador dentro de tarjetas blancas
    val Pista        = Color(0xFFE6E4DC)   // fondo de pestañas y etiqueta de día
    val Pildora      = Color(0xFFE9E8E1)   // «Ver todos», contadores en píldora
    val BordeChip    = Color(0xFFD8D6CD)   // borde de chips de preguntas
    val Terracota600 = Color(0xFFA9532E)   // texto de acento, presionado
    val Terracota300 = Color(0xFFE08A62)   // acento sobre verde
    val Terracota50  = Color(0xFFF8EBE3)   // fondo de ofertas, avisos
    val Success      = Color(0xFF2F7A4F)   // abierto ahora, confirmado

    // ── Backgrounds ────────────────────────────────────────────────
    val Canvas        = Color(0xFFF4F3EE)   // App background (hueso)
    val Surface       = Color(0xFFFFFFFF)   // Cards — pure white
    val SurfaceRaised = Color(0xFFEEF2EA)   // Secondary bg / grouped rows
    val GroupedBg     = Color(0xFFEDE9DD)   // Sections, pickers, photo placeholders

    // ── Text ────────────────────────────────────────────────────────
    val Ink        = Color(0xFF1F3A2E)   // Primary text — verde Buddy, never black
    val InkMuted   = Color(0xFF55655C)   // Secondary text (4.5:1+ on canvas)
    val InkFaint   = Color(0xFF6B7A71)   // Placeholders / hints
    val InkInverse = Color(0xFFFFFFFF)   // Text on dark (CTAs)

    // ── Brand ───────────────────────────────────────────────────────
    val Brand         = Color(0xFF1F3A2E)   // CTAs, icons, active states, links
    val BrandHover    = Color(0xFF2F5443)   // Pressed / hover
    val BrandDeep     = Color(0xFF12241B)   // Dark backgrounds, deepest text
    val BrandDisabled = Color(0xFFC9CEC5)
    val BrandGradientDark = Color(0xFF12241B) // dark end of brand gradient

    // ── Accent ──────────────────────────────────────────────────────
    // Solo para: available, success, location, buddy online. Nunca CTAs.
    val Accent = Color(0xFF4E7A63)

    // ── Semantic ────────────────────────────────────────────────────
    val WarningAmber = Color(0xFFB8862F)
    val ErrorRed     = Color(0xFFC23B32)

    // ── Borders / Lines ─────────────────────────────────────────────
    val Border   = Color(0xFFDCE3D8)
    val Hairline = Color(0xFFE6E9E2)

    // ── Tab Bar ─────────────────────────────────────────────────────
    val TabBarBg       = Color(0xFFFFFFFF)
    val TabBarInactive = Color(0xFF55655C)

    // ── Villa Rica ──────────────────────────────────────────────────
    val Terracotta = Color(0xFFC4683F)   // solo formas, nunca texto chico
    val Sage       = Color(0xFFA8B69B)
    val PaleSage   = Color(0xFFE1E8DC)   // fondo de íconos de categoría
    val SageTint   = Color(0xFFE1E8DC)   // botones secundarios ("Ver todos")
}
