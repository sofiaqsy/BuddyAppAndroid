package com.buddy.app

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buddy.app.features.trips.map.anclaVerticalDelPin
import com.buddy.app.features.trips.map.pinDeLugar
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El mapa de «Recomendar un lugar» como iOS (3 Dic 2026) y la gota de Buddy en todos
 * los mapas. Datos reales, solo lectura: elegir un lugar solo llena el formulario,
 * nada se propone ni se publica.
 */
@RunWith(AndroidJUnit4::class)
class MapPickerJourneysTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun has(text: String) = rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    private fun waitText(text: String, ms: Long = 15_000) = rule.waitUntil(ms) { has(text) }

    /** La punta de la gota es el punto del lugar, con y sin nombre, elegida o no. */
    @Test fun dropPin_tipIsTheAnchor() {
        val ctx = rule.activity
        val d = ctx.resources.displayMetrics.density
        for (selected in listOf(false, true)) for (label in listOf(false, true)) {
            val bmp: Bitmap = (pinDeLugar(ctx, "Moali", selected, conNombre = label, categoria = "Cafeterías") as BitmapDrawable).bitmap
            val tipY = anclaVerticalDelPin(ctx, selected, conNombre = label) * bmp.height
            val cx = bmp.width / 2
            val above = android.graphics.Color.alpha(bmp.getPixel(cx, (tipY - 3 * d).toInt()))
            val below = android.graphics.Color.alpha(bmp.getPixel(cx, minOf(bmp.height - 1, (tipY + 3 * d).toInt())))
            assertTrue("selected=$selected label=$label: la gota llega a la punta (alpha $above)", above > 200)
            assertTrue("selected=$selected label=$label: nada debajo de la punta (alpha $below)", below < 128)
        }
        // El lienzo mide lo que mide el nombre: un lienzo de 170 dp taparía los toques a los vecinos.
        val short = (pinDeLugar(ctx, "Ab", true, categoria = null) as BitmapDrawable).bitmap
        assertTrue("ancho ${short.width / d} dp", short.width < 120 * d)
    }

    /** Yo → Recomendar → Ver en el mapa: textos de iOS, encima del formulario, y atrás vuelve a él. */
    @Test fun recomendar_mapPicker_iosTextsAndBackToForm() {
        rule.waitUntil(25_000) { rule.onAllNodesWithTag("inicioSearch").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(hasText("Yo")).onFirst().performClick()
        runCatching { rule.waitUntil(15_000) { has("Recomendar") } }
        assumeTrue("Sin sesión en el emulador", has("Recomendar"))
        rule.onAllNodes(hasText("Recomendar")).onFirst().performClick()
        waitText("PASO 1 DE 3")
        rule.onAllNodes(hasText("Ver en el mapa")).onFirst().performClick()

        waitText("Sugerir este lugar")
        assertTrue(has("Recomendar un lugar"))
        assertTrue(has("¿NO ESTÁ EN BUDDY? SUGIÉRELO"))
        assertTrue("el texto viejo ya no sale", !has("Compartir aquí") && !has("Compartir un lugar"))

        rule.onNode(hasContentDescription("Atrás")).performClick()
        rule.waitUntil(5_000) { !has("Sugerir este lugar") }
        assertTrue("atrás vuelve al formulario", has("PASO 1 DE 3"))
        rule.onNode(hasContentDescription("Cancelar")).performClick()
        rule.waitUntil(5_000) { !has("PASO 1 DE 3") }
    }
}
