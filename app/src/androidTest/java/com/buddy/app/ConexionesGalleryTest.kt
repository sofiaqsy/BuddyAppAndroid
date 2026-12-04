package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.features.businesschat.BizCard
import com.buddy.app.features.businesschat.BizConversation
import com.buddy.app.features.businesschat.BizMessage
import com.buddy.app.features.businesschat.BusinessChatContent
import com.buddy.app.features.businesschat.BusinessChatTarget
import com.buddy.app.features.businesschat.BusinessChatViewModel
import com.buddy.app.features.businesschat.ChatActions
import com.buddy.app.features.businesschat.VisitorInboxContent
import com.buddy.app.features.businesschat.VisitorInboxViewModel
import androidx.compose.material3.Text
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Conexiones · Lista y Chat con conversaciones inventadas (la cuenta de prueba no tiene
 * conversaciones con negocios y abrir una nueva escribiría en producción). Sin servidor
 * ni sesión. Guarda files/conexiones-list.png y files/conexiones-chat.png para mirarlas.
 */
@RunWith(AndroidJUnit4::class)
class ConexionesGalleryTest {
    @get:Rule val compose = createComposeRule()

    private val now = Instant.now()
    private fun ago(minutes: Long) = now.minus(minutes, ChronoUnit.MINUTES).toString()

    private fun save(tag: String, name: String) {
        val image = compose.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun list_filtersSearchAndOpens() {
        val items = listOf(
            BizConversation(id = "c1", spotId = null, businessName = "CAFÉ ROSAL", lastMessage = "Sí, tenemos molido y en grano",
                            lastSender = "business", lastAt = ago(5), unread = 2, category = "Cafeterías", about = "Café molido"),
            BizConversation(id = "c2", businessName = "Hospedaje Las Orquídeas", lastMessage = "¿Tienen disponibilidad?",
                            lastSender = "traveler", lastAt = ago(60 * 26), unread = 0, otherReadAt = ago(60 * 25), category = "Hospedaje"),
            BizConversation(id = "c3", businessName = "Tienda Mashin", lastMessage = "Gracias", lastSender = "traveler",
                            lastAt = ago(60 * 24 * 9), unread = 0, category = "Tiendas"),
        )
        var opened: BusinessChatTarget? = null
        compose.setContent {
            Box(Modifier.testTag("list").width(390.dp).height(760.dp).background(BuddyColor.Lienzo)) {
                VisitorInboxContent(VisitorInboxViewModel.UiState(loading = false, items = items), asBusiness = false,
                                    onRefresh = {}, onOpen = { opened = it }, empty = { Text("vacía") })
            }
        }
        compose.waitForIdle()
        // Nombre en mayúsculas se lee normal; categoría y «Sobre»; «Tú:» en lo mío; nota para empezar.
        compose.onNodeWithText("Café Rosal").assertExists()
        compose.onNodeWithText("Cafeterías · Sobre: Café molido").assertExists()
        compose.onNodeWithText("Tú: ¿Tienen disponibilidad?").assertExists()
        compose.onAllNodesWithContentDescription("Leído").onFirst().assertExists()
        compose.onAllNodesWithText("Para empezar una conversación", substring = true).onFirst().assertExists()
        save("list", "conexiones-list.png")

        compose.onNodeWithText("Sin leer").performClick()
        assertEquals(1, compose.onAllNodesWithTag("conversationRow").fetchSemanticsNodes().size)
        // Solo «Todas» y «Sin leer» (iOS, Keyla 3 Dic 2026).
        assertEquals(0, compose.onAllNodesWithText("Servicios").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Negocios").fetchSemanticsNodes().size)
        compose.onNodeWithText("Todas").performClick()
        // El aviso «Para empezar una conversación…» lleva a Inicio, a Negocios.
        compose.onNodeWithTag("conexionesStartTip").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(true, com.buddy.app.features.home.inicio.InicioNav.pendingNegocios)
            assertEquals(com.buddy.app.navigation.AppTab.Inicio, com.buddy.app.navigation.PendingTabNavigation.target.value)
            com.buddy.app.features.home.inicio.InicioNav.pendingNegocios = false
            com.buddy.app.navigation.PendingTabNavigation.consume()
        }
        compose.onNodeWithTag("conexionesSearch").performTextInput("orquideas")
        assertEquals(1, compose.onAllNodesWithTag("conversationRow").fetchSemanticsNodes().size)
        compose.onNodeWithText("Hospedaje Las Orquídeas").performClick()
        assertEquals("c2", opened?.conversationId)
        assertEquals("Hospedaje", opened?.category)
    }

    @Test fun chat_headerPinnedDaysQuickQuestionsAndSend() {
        val product = BizCard(kind = "product", title = "Café molido", subtitle = "250 g", price = "S/ 20.00", productId = "p1")
        val messages = listOf(
            BizMessage("m1", "traveler", "Hola, ¿tienen café molido?", product, ago(60 * 24 + 30)),
            BizMessage("m2", "business", "Sí, de 250 g y 500 g.", null, ago(60 * 24 + 20)),
            BizMessage("m3", "business", "¿Cuál prefieres?", null, ago(60 * 24 + 19)),
            BizMessage("m4", "traveler", "El de 250 g, por favor.", null, ago(10)),
            BizMessage("m5", "traveler", "¿Lo recojo hoy?", null, ago(9)),
        )
        val state = BusinessChatViewModel.UiState(loading = false, conversationId = "c1", side = "traveler", messages = messages,
                                                  otherReadAt = ago(1))
        val target = BusinessChatTarget(title = "CAFÉ ROSAL", conversationId = "c1", category = "Cafeterías")
        val sent = mutableListOf<String>()
        compose.setContent {
            Box(Modifier.testTag("chat").width(390.dp).height(800.dp)) {
                BusinessChatContent(target, state, onClose = {},
                    actions = ChatActions(send = { t, done -> sent += t; done() }, removeCard = {}, draftUsed = {}, report = {}, block = {}))
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Café Rosal").assertExists()
        compose.onNodeWithText("Cafeterías").assertExists()
        // La última tarjeta queda fija arriba y no se repite en la conversación.
        compose.onNodeWithText("PREGUNTAS SOBRE").assertExists()
        assertEquals(1, compose.onAllNodesWithText("Café molido").fetchSemanticsNodes().size)
        compose.onNodeWithText("Ayer").assertExists()
        compose.onNodeWithText("Hoy").assertExists()
        compose.onAllNodesWithContentDescription("Leído").onFirst().assertExists()
        compose.onNodeWithText("Pagas directamente al negocio. Buddy no cobra ni guarda pagos.").assertExists()
        save("chat", "conexiones-chat.png")

        // Una pregunta rápida va al cuadro de escribir; con texto, las preguntas se esconden.
        compose.onNodeWithText("¿Está abierto ahora?").performClick()
        compose.onNodeWithTag("chatInput").assertTextContains("¿Está abierto ahora?")
        assertEquals(0, compose.onAllNodesWithTag("chatQuickQuestion").fetchSemanticsNodes().size)
        compose.onAllNodesWithContentDescription("Enviar").onFirst().performClick()
        assertEquals(listOf("¿Está abierto ahora?"), sent)
        compose.onAllNodesWithTag("chatQuickQuestion").onFirst().assertExists()
    }
}
