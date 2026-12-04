package com.buddy.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tocar otra vez la pestaña en la que estás (iOS a4cf6ba, Keyla 4 Dic 2026): Comunidad,
 * Conexiones y Yo recargan mostrando su esqueleto; Inicio vuelve cada fila a su primera
 * tarjeta. Datos reales, solo lectura. Yo y Conexiones necesitan la sesión iniciada.
 */
@RunWith(AndroidJUnit4::class)
class TabReselectJourneysTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun tapTab(label: String) {
        val tab = hasText(label) and hasClickAction()
        rule.waitUntil(25_000) { rule.onAllNodes(tab).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(tab).onFirst().performClick()
    }

    private fun has(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /** Esqueleto que aparece y luego se va, dejando la pantalla real. */
    private fun skeletonComesAndGoes(skeleton: String, screen: String) {
        rule.waitUntil(3_000) { has(skeleton) }
        rule.waitUntil(30_000) { !has(skeleton) && has(screen) }
    }

    @Test fun comunidad_secondTap_reloadsWithSkeleton() {
        tapTab("Comunidad")
        rule.waitUntil(25_000) { has("storyCard") }
        tapTab("Comunidad")
        skeletonComesAndGoes("communitySkeleton", "storyCard")
    }

    @Test fun yo_secondTap_reloadsWithSkeleton() {
        tapTab("Yo")
        rule.waitUntil(25_000) { has("yoScreen") && !has("profileSkeleton") }
        tapTab("Yo")
        skeletonComesAndGoes("profileSkeleton", "yoScreen")
    }

    @Test fun conexiones_secondTap_reloadsWithSkeleton() {
        tapTab("Conexiones")
        // Conexiones ya en pantalla (no solo compuesta al lado) y su primera carga terminada:
        // si no, el segundo toque cuenta como «ir a Conexiones», no como «otra vez».
        rule.waitUntil(25_000) {
            rule.onAllNodesWithText("Tus conexiones").fetchSemanticsNodes().isNotEmpty() &&
                rule.onAllNodesWithText("Tus conexiones").onFirst().isDisplayed() && !has("businessInboxSkeleton")
        }
        rule.waitForIdle()
        // La recarga de Conexiones es corta (una sola llamada y 0,6 s mínimo): con los cuadros
        // detenidos, la prueba mira el esqueleto antes de que la respuesta lo quite.
        rule.mainClock.autoAdvance = false
        try {
            tapTab("Conexiones")
            // Cuadro a cuadro hasta verlo (el toque, la recomposición y el efecto toman unos cuadros).
            var seen = false
            repeat(60) { if (!seen) { rule.mainClock.advanceTimeByFrame(); seen = has("businessInboxSkeleton") } }
            check(seen) { "el segundo toque no mostró el esqueleto" }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        rule.waitUntil(30_000) { !has("businessInboxSkeleton") }
    }

    @Test fun inicio_secondTap_bringsRowsBackToTheStart() {
        rule.waitUntil(30_000) { has("touristRow") }
        rule.onAllNodesWithTag("touristRow").onFirst().performScrollToIndex(2)
        rule.waitForIdle()
        val moved = rule.onAllNodesWithTag("touristRow").onFirst().fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange].value()
        check(moved > 0f) { "la fila no se movió" }
        tapTab("Inicio")
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTag("touristRow").fetchSemanticsNodes().firstOrNull()
                ?.config?.get(SemanticsProperties.HorizontalScrollAxisRange)?.value() == 0f
        }
        assertEquals(0f, rule.onAllNodesWithTag("touristRow").onFirst().fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange].value())
    }
}
