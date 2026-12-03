package com.buddy.app

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.features.community.CommunityNav
import com.buddy.app.features.place.PlaceNav
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Ficha del negocio, detalle de producto y pedir reserva (iOS BusinessPageView,
 * ProductDetailView y ServiceReserveView, 2 Dic 2026). Solo lectura: nunca guarda,
 * nunca pide por chat ni envía la solicitud.
 */
@RunWith(AndroidJUnit4::class)
class BusinessPageJourneysTest {
    @get:Rule(order = 0) val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(tag: String, ms: Long = 25_000) =
        rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun waitGone(tag: String, ms: Long = 5_000) =
        rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }

    private fun back() = rule.onAllNodes(hasContentDescription("Volver")).onFirst().performClick()

    /** Las páginas son de toda la app (objetos): una abierta taparía la prueba siguiente. */
    @After fun closeLayers() {
        rule.runOnUiThread { CommunityNav.closePost(); PlaceNav.closeAll() }
    }

    /** Un negocio de Inicio abre su ficha (no el mapa); volver regresa a Inicio. */
    @Test fun businessRow_opensBusinessPage_thenBack() {
        waitFor("businessRow")
        rule.onAllNodesWithTag("businessRow").onFirst().performScrollTo().performClick()
        waitFor("businessPageScreen", 5_000)
        rule.onNodeWithTag("businessName").assertExists()
        rule.onAllNodesWithText("VILLA RICA", substring = true).onFirst().assertExists()
        back()
        waitGone("businessPageScreen")
        rule.onAllNodesWithTag("inicioSearch").onFirst().assertExists()
    }

    /**
     * Producto de Inicio → su detalle → «Lo vende» abre el negocio → «Ver N» → otro
     * producto. Volver deshace cada paso en orden, como iOS.
     */
    @Test fun productTile_detail_seller_seeAll_backInOrder() {
        // «Productos locales» está abajo en Inicio y llega después: bajar hasta la fila.
        waitFor("inicioList")
        rule.waitUntil(30_000) {
            runCatching { rule.onNodeWithTag("inicioList").performScrollToNode(hasTestTag("productTile")) }.isSuccess
        }
        rule.onAllNodesWithTag("productTile").onFirst().performClick()
        waitFor("productDetailScreen", 5_000)
        rule.onAllNodesWithText("Pedir por chat", substring = true).onFirst().assertExists()
        rule.onNodeWithTag("productSeller").performScrollTo().performClick()
        waitFor("businessPageScreen", 5_000)
        waitFor("businessProductRow", 15_000)
        rule.onAllNodesWithText("Productos y servicios").onFirst().performScrollTo()
        rule.onAllNodes(hasContentDescription("productos y servicios", substring = true)).onFirst().performClick()
        waitFor("businessProductsScreen", 5_000)
        waitFor("businessProductTile", 15_000)
        rule.onAllNodesWithTag("businessProductTile").onFirst().performClick()
        // Detalle encima del detalle: dos a la vez en la pila.
        rule.waitUntil(5_000) { PlaceNav.stack.count { it is PlaceNav.Screen.Product } == 2 }
        rule.runOnUiThread { PlaceNav.back() }
        waitFor("businessProductsScreen")
        rule.runOnUiThread { PlaceNav.back() }
        waitFor("businessPageScreen")
        rule.runOnUiThread { PlaceNav.back() }
        waitFor("productDetailScreen")
        rule.runOnUiThread { PlaceNav.back() }
        waitGone("productDetailScreen")
    }

    // ── Pantallas con datos fijos (sin red): elegir y contar, nunca enviar ──

    private val card = ApiPlaceCard(id = "00000000-0000-0000-0000-000000000001", name = "PRUEBA CAFÉ",
                                    category = "Cafeterías", lat = -10.7368955, lng = -75.2714488)

    private fun pres(id: String, price: Double, size: Double = 250.0, unit: String = "g") =
        FincasProduct.Presentation(id = id, packSize = size, unit = unit, price = price)

    /** Dos presentaciones: elegir otra cambia el precio y el total; la cantidad lo multiplica. */
    @Test fun productDetail_pickPresentation_andQuantity() {
        waitFor("inicioSearch")
        val p = FincasProduct(id = "prueba-1", name = "Café de prueba", presentations = listOf(pres("a", 12.0), pres("b", 10.0)))
        rule.runOnUiThread { PlaceNav.openProduct(card, p) }
        waitFor("productDetailScreen", 5_000)
        rule.onAllNodesWithText("Elige una presentación").onFirst().assertExists()
        rule.onAllNodesWithText("Pedir por chat · S/ 12.00").onFirst().assertExists()
        rule.onAllNodesWithTag("presentationRow")[1].performScrollTo().performClick()
        rule.onAllNodesWithTag("presentationRow")[1].assertIsSelected()
        rule.onAllNodesWithText("Pedir por chat · S/ 10.00").onFirst().assertExists()
        rule.onNode(hasContentDescription("Más")).performClick()
        rule.onNode(hasContentDescription("Más")).performClick()
        rule.onAllNodesWithText("Pedir por chat · S/ 30.00").onFirst().assertExists()
        rule.onNode(hasContentDescription("Menos")).performClick()
        rule.onAllNodesWithText("Pedir por chat · S/ 20.00").onFirst().assertExists()
        // Un nombre todo en mayúsculas se lee normal en «Lo vende» (iOS readableBusinessName).
        rule.onAllNodesWithText("Prueba Café").onFirst().assertExists()
    }

    /** Un servicio por persona: «Pedir reserva» → fecha desde mañana, personas y total. */
    @Test fun service_reserve_daysPeopleAndTotal() {
        waitFor("inicioSearch")
        val tour = FincasProduct(id = "prueba-2", name = "Tour de prueba",
                                 presentations = listOf(pres("t", 60.0, size = 1.0, unit = "por persona")))
        rule.runOnUiThread { PlaceNav.openProduct(card, tour) }
        waitFor("productDetailScreen", 5_000)
        rule.onAllNodesWithText("Pides la reserva y el negocio la confirma por chat. Pagas directamente al negocio.").onFirst().assertExists()
        rule.onNodeWithTag("productReserve").performClick()
        waitFor("serviceReserveScreen", 5_000)
        rule.onAllNodesWithTag("reserveDay").fetchSemanticsNodes().let { assert(it.size >= 5) }
        rule.onAllNodesWithText("S/ 60.00").onFirst().assertExists()
        rule.onNode(hasContentDescription("Más personas")).performClick()
        rule.onAllNodesWithText("S/ 120.00").onFirst().assertExists()
        rule.onNodeWithTag("reserveSummary").assert(hasText("· 9:00 · 2 personas", substring = true))
        // Otro día: el resumen cambia de fecha, la hora y las personas quedan.
        rule.onAllNodesWithTag("reserveDay")[2].performClick()
        rule.onAllNodesWithTag("reserveDay")[2].assertIsSelected()
        rule.onNodeWithTag("reserveSummary").assert(hasText("· 9:00 · 2 personas", substring = true))
        rule.onAllNodesWithText("Aún no pagas nada", substring = true).onFirst().assertExists()
        // No se toca «Enviar solicitud»: escribiría al negocio de verdad.
        back()
        waitGone("serviceReserveScreen")
        rule.onNodeWithTag("productDetailScreen").assertExists()
    }
}
