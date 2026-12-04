package com.buddy.app

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pestaña Comunidad (como iOS): título, trips de viajeros, Mis trips en Yo. Solo lectura. */
@RunWith(AndroidJUnit4::class)
class CommunityJourneysTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    /** La pestaña (con acción de tocar): el pager ya puede tener dibujado el título «Comunidad». */
    private fun tapTab(label: String) {
        val tab = hasText(label) and hasClickAction()
        rule.waitUntil(25_000) { rule.onAllNodes(tab).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(tab).onFirst().performClick()
    }

    /** Rediseño (iOS, 1 Dic 2026) y estándar de publicaciones: tocar una foto abre la
     *  Publicación con volver y «Comentarios»; volver regresa a Comunidad. Solo lectura. */
    @Test fun comunidad_redesign_opensPublication() {
        tapTab("Comunidad")
        rule.waitUntil(10_000) { rule.onAllNodesWithText("COMPARTE Y DESCUBRE").fetchSemanticsNodes().isNotEmpty() }
        rule.waitUntil(25_000) { rule.onAllNodesWithTag("storyCard").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("LO ÚLTIMO").onFirst().assertExists()
        rule.onAllNodesWithText("Recientes").onFirst().assertExists()
        rule.onAllNodesWithText("Todo").onFirst().assertExists()
        assertTrue(rule.onAllNodesWithText("Trips", substring = false).fetchSemanticsNodes().isEmpty())

        // La tarjeta de Recientes (Inicio también tiene «Publicación de…» en otra página del pager).
        rule.onAllNodesWithTag("storyCard").onFirst().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("publicationScreen").fetchSemanticsNodes().isNotEmpty() }
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Comentarios", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithContentDescription("Ver foto en pantalla completa").onFirst().assertExists()
        rule.onAllNodesWithContentDescription("Compartir").onFirst().assertExists()
        rule.onAllNodesWithContentDescription("Volver a Comunidad").onFirst().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("publicationScreen").fetchSemanticsNodes().isEmpty() }
    }

    /** iOS a6f6907 (4 Dic 2026): al terminar una subida o publicar, «Recientes» se recarga en
     *  silencio: arriba aparece «Actualizando…» y las tarjetas siguen en pantalla. Solo lectura:
     *  se envía la señal de «publicado», no se publica nada. */
    @Test fun comunidad_reloadsQuietlyAfterPublishing() {
        tapTab("Comunidad")
        rule.waitUntil(25_000) { rule.onAllNodesWithTag("storyCard").fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithTag("communityRefreshing").fetchSemanticsNodes().isEmpty())

        rule.runOnUiThread { com.buddy.app.core.designsystem.components.UploadStatus.published() }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("communityRefreshing").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Actualizando…").onFirst().assertExists()
        assertTrue("las tarjetas siguen mientras se recarga",
            rule.onAllNodesWithTag("storyCard").fetchSemanticsNodes().isNotEmpty())

        rule.waitUntil(30_000) { rule.onAllNodesWithTag("communityRefreshing").fetchSemanticsNodes().isEmpty() }
        rule.onAllNodesWithText("Recientes").onFirst().assertExists()
        assertTrue(rule.onAllNodesWithTag("storyCard").fetchSemanticsNodes().isNotEmpty())
    }

    /** «Ver todos» de una ciudad abre su página; cada foto abre la misma Publicación. */
    @Test fun comunidad_cityPage_opensPublication() {
        tapTab("Comunidad")
        val seeAll = hasContentDescription("Ver todos en", substring = true) and hasAnyAncestor(hasTestTag("communityList"))
        rule.waitUntil(25_000) { rule.onAllNodes(seeAll).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(seeAll).onFirst().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("communityCity").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Fotos compartidas").onFirst().assertExists()
        rule.onAllNodesWithTag("compactTripCard").onFirst().assertExists()
        rule.onAllNodesWithContentDescription("Volver a Comunidad").onFirst().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("communityCity").fetchSemanticsNodes().isEmpty() }
    }

    /** Sin sesión, Yo pide iniciar sesión ("Mis trips" aparece ya con sesión:
     *  eso no se prueba aquí porque las pruebas no inician sesión). */
    @Test fun yo_signedOut_asksToSignIn() {
        tapTab("Yo")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Continuar con Google").fetchSemanticsNodes().isNotEmpty() }
    }
}

/** Conexiones (como iOS): encabezado "Tus conexiones"; sin sesión, invitación a iniciar sesión. */
@RunWith(AndroidJUnit4::class)
class ConexionesJourneysTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    @Test fun conexiones_headerAndSignedOutInvite() {
        rule.waitUntil(25_000) { rule.onAllNodesWithText("Conexiones").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Conexiones").onFirst().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Tus conexiones").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Las personas que te acompañaron en tus trips").onFirst().assertExists()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Las personas son parte del viaje").fetchSemanticsNodes().isNotEmpty() }
    }
}
