package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiJourneySpotRef
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.features.community.CommentRow
import com.buddy.app.features.community.PlainCaption
import com.buddy.app.features.community.RecommendationCaption
import com.buddy.app.features.community.TripComment
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Partes de la Publicación que los datos reales aún no muestran (nadie ha comentado y
 * no hay recomendaciones en Recientes): comentario, respuesta con «Autor», menú ⋯,
 * pie con lugares y recomendación con «Lo que le gustó». Sin servidor ni sesión.
 * Guarda files/publication-parts.png para revisarla a ojo.
 */
@RunWith(AndroidJUnit4::class)
class PublicationPartsGalleryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun commentsAndCaptionsDraw() {
        val root = TripComment(id = "c1", body = "¡Qué buen lugar! ¿Abren los domingos?", createdAt = "2026-12-02T15:00:00Z",
            author = TripComment.Author("u2", "ana pérez"), canDelete = false)
        val reply = TripComment(id = "c2", parentId = "c1", body = "Sí, de 8 a 6.", createdAt = "2026-12-03T09:00:00Z",
            author = TripComment.Author("u1", "keyla cusi"), isTripAuthor = true, canDelete = true)
        val post = ApiJourney(id = "j", status = "completed", title = "Villa Rica", description = "Un café increíble",
            spotNames = listOf("Moali", "Mirador La Cumbre"))
        val rec = ApiJourney(id = "r", status = "completed", description = "Tranquilo · Bien ubicado\nVolvería con mi familia.",
            spot = ApiJourneySpotRef(id = "s", name = "Finca Rosal"))
        var replied = 0; var reported = 0
        compose.setContent {
            Column(Modifier.testTag("parts").width(390.dp).background(BuddyColor.Lienzo)) {
                PlainCaption(post, "Keyla Cusi", "Villa Rica")
                RecommendationCaption(rec, "Finca Rosal", null, "Villa Rica") {}
                CommentRow(root, verified = true, isMine = false, onReply = { replied++ }, onDelete = {}, onReport = { reported++ }, onBlock = {})
                CommentRow(reply, verified = true, isMine = true, onReply = {}, onDelete = {}, onReport = {}, onBlock = {})
            }
        }
        compose.waitForIdle()
        // El título igual al destino no se repite; los lugares sí se ven.
        compose.onNodeWithText("Moali").assertExists()
        compose.onAllNodesWithText("RECOMIENDA").onFirst().assertExists()
        compose.onNodeWithText("Bien ubicado").assertExists()
        compose.onNodeWithText("Volvería con mi familia.").assertExists()
        compose.onNodeWithText("Autor").assertExists()
        compose.onAllNodesWithText("Responder").onFirst().performClick()
        assertEquals(1, replied)
        // Comentario ajeno: Reportar y Bloquear, sin Borrar.
        compose.onAllNodesWithContentDescription("Opciones del comentario").onFirst().performClick()
        compose.onNodeWithText("Reportar").assertExists()
        compose.onNodeWithText("Bloquear").assertExists()
        assertEquals(0, compose.onAllNodesWithText("Borrar").fetchSemanticsNodes().size)
        compose.onNodeWithText("Reportar").performClick()
        assertEquals(1, reported)
        compose.waitForIdle()

        val image = compose.onNodeWithTag("parts").captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), "publication-parts.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
