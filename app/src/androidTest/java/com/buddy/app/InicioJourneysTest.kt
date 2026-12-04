package com.buddy.app

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Recorridos del Inicio en pantalla (Keyla, 20 Nov 2026), como
 * BuddyAppUITests/MainJourneysUITests en iOS. Datos reales, solo lectura.
 * Independiente de la ubicación: usa el primer lugar que muestra Inicio.
 */
@RunWith(AndroidJUnit4::class)
class InicioJourneysTest {
    // Instalación limpia: sin esto el aviso de permiso de ubicación tapa la app.
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,   // MainActivity lo pide al abrir
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(tag: String, ms: Long = 25_000) =
        rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    /** Rediseño (iOS, 1 Dic 2026): encabezado verde con «Tu destino» y el buscador,
     *  accesos por categoría y Lugares turísticos. */
    @Test fun inicio_redesign_headerShortcutsAndSections() {
        waitFor("inicioSearch")
        rule.onAllNodesWithText("TU DESTINO").onFirst().assertExists()
        waitFor("categoryShortcut")
        waitFor("touristCard")
        rule.onAllNodesWithText("Lugares turísticos").onFirst().assertExists()
    }

    /** El buscador abre Buscar; un lugar de Inicio se encuentra por su nombre en mayúsculas; volver cierra. */
    @Test fun buscar_findsTouristPlaceByName_thenBack() {
        waitFor("touristCard")
        val name = rule.onAllNodesWithTag("touristCard").fetchSemanticsNodes().first()
            .config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }
            .map { it.text }.firstOrNull { !it.endsWith(" m") && !it.endsWith(" km") }   // la distancia va primero
            ?: error("La tarjeta no tiene nombre")
        rule.onNodeWithTag("inicioSearch").performClick()
        waitFor("buscarScreen", 5_000)
        rule.onNodeWithTag("buscarField").performTextInput(name.uppercase())
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasTestTag("buscarRow") and hasText(name, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("LUGARES TURÍSTICOS").onFirst().assertExists()
        rule.onAllNodesWithContentDescription("Volver").onFirst().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("buscarScreen").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun buscar_noResults_showsHelp() {
        waitFor("inicioSearch")
        rule.onNodeWithTag("inicioSearch").performClick()
        waitFor("buscarScreen", 5_000)
        rule.onNodeWithTag("buscarField").performTextInput("zzqxw")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Sin resultados", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithContentDescription("Volver").onFirst().performClick()
    }

    /** Un acceso por categoría abre el Listado filtrado; Lista y Mapa; volver cierra. */
    @Test fun listado_fromShortcut_listAndMap() {
        waitFor("categoryShortcut")
        rule.onAllNodesWithTag("categoryShortcut").onFirst().performClick()
        waitFor("listadoScreen", 5_000)
        rule.onAllNodesWithText("Todos").onFirst().assertExists()
        rule.onAllNodesWithText("lugar", substring = true).onFirst().assertExists()
        waitFor("listadoCard", 5_000)
        rule.onAllNodesWithText("Mapa").onFirst().performClick()
        waitFor("listadoMap", 5_000)
        rule.onAllNodesWithText("Lista").onFirst().performClick()
        waitFor("listadoList", 5_000)
        rule.onAllNodesWithContentDescription("Volver").onFirst().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("listadoScreen").fetchSemanticsNodes().isEmpty() }
    }

    /** Nunca el nombre del socio («Fincas» con mayúscula es una categoría y sí puede salir). */
    @Test fun inicio_neverNamesPartners() {
        waitFor("touristCard")
        listOf("Apartalo", "Apártalo").forEach { w ->
            assertTrue("Inicio muestra $w", rule.onAllNodesWithText(w, substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
        }
        assertTrue("Inicio muestra fincas", rule.onAllNodesWithText("fincas", substring = true).fetchSemanticsNodes()
            .none { n -> n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.any { "fincas" in it.text } })
    }

    /** El aviso de Conexiones («Para empezar una conversación…») abre Inicio en Negocios, con
     *  su título arriba (iOS openInicioNegocios, 3 Dic 2026). Solo lectura. */
    @Test fun conexionesTip_opensInicioAtNegocios() {
        waitFor("inicioSearch")
        rule.waitUntil(25_000) { rule.onAllNodes(hasText("Negocios") and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("inicioList")))
            .fetchSemanticsNodes().isNotEmpty() }
        val tab = hasText("Conexiones") and androidx.compose.ui.test.hasClickAction()
        rule.onAllNodes(tab).onFirst().performClick()
        rule.waitForIdle()
        rule.runOnUiThread { com.buddy.app.features.home.inicio.InicioNav.openNegocios() }
        val title = hasText("Negocios") and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("inicioList"))
        val density = rule.activity.resources.displayMetrics.density
        // Llega arriba, bajo la hora (antes del aviso estaba más abajo, tras los lugares turísticos).
        runCatching {
            rule.waitUntil(10_000) {
                val n = rule.onAllNodes(title).fetchSemanticsNodes().firstOrNull()
                n != null && n.positionInRoot.y / density in 0f..140f
            }
        }.onFailure {
            val n = rule.onAllNodes(title).fetchSemanticsNodes().firstOrNull()
            android.util.Log.e("NEGOCIOS", "y=${n?.positionInRoot?.y?.div(density)} pending=${com.buddy.app.features.home.inicio.InicioNav.pendingNegocios}")
            val img = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            java.io.File(rule.activity.getExternalFilesDir(null), "inicio-negocios-fail.png").outputStream()
                .use { img.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            throw it
        }
        rule.waitForIdle()
        val image = rule.onNodeWithTag("inicioList").captureToImage().asAndroidBitmap()
        java.io.File(rule.activity.getExternalFilesDir(null), "inicio-negocios.png").outputStream()
            .use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(!com.buddy.app.features.home.inicio.InicioNav.pendingNegocios)
    }
}
