package com.buddy.app

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.designsystem.components.UploadStatus
import com.buddy.app.core.designsystem.components.UploadStatusBanner
import com.buddy.app.features.home.data.ApiNearbySpot
import com.buddy.app.features.trips.RecomendarLugarScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * «Recomendar un lugar» en 3 pasos y Listo (iOS RecomendarLugarView) con datos inventados:
 * recomendar de verdad escribiría en producción. Sin servidor ni sesión.
 * Guarda files/recomendar-*.png para mirarlas.
 */
@RunWith(AndroidJUnit4::class)
class RecomendarGalleryTest {
    @get:Rule val compose = createComposeRule()

    private fun save(tag: String, name: String) {
        val image = compose.onAllNodesWithTag(tag).onFirst().captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val nearby = listOf(
        ApiNearbySpot(id = "s1", name = "Moali Laboratorio", distanceMeters = 187),
        ApiNearbySpot(id = "s2", name = "Café Rosal", distanceMeters = 1250, status = "pending"),
    )

    @After fun hideBanner() { compose.runOnUiThread { UploadStatus.dismiss() } }

    @Test fun threeSteps_thenListo() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val foto = Uri.parse("android.resource://${ctx.packageName}/${com.buddy.app.R.drawable.buddy_logo}")
        val otra = Uri.parse("android.resource://${ctx.packageName}/${com.buddy.app.R.drawable.buddy_logo_white}")
        var chosen by mutableStateOf<ApiNearbySpot?>(null)
        var sent: Triple<List<Uri>, List<String>, String>? = null
        compose.setContent {
            Box(Modifier.testTag("rec").width(390.dp).height(780.dp)) {
                RecomendarLugarScreen(
                    firstName = "Ana", nearbySpots = nearby, chosenSpot = chosen, chosenNewName = null,
                    onToggleSpot = { chosen = if (chosen?.id == it.id) null else it }, onPickOnMap = {},
                    search = { emptyList() }, onClose = {}, onReset = { chosen = null },
                    onRecommend = { p, t, c -> sent = Triple(p, t, c) },
                    initialPhotos = listOf(foto, otra, foto),
                )
            }
        }
        // Paso 1: «Cerca de ti», la distancia y «Por aprobar»; sin lugar no se sigue.
        compose.onNodeWithText("PASO 1 DE 3").assertExists()
        compose.onNodeWithText("Cerca de ti").assertExists()
        compose.onNodeWithText("a 187 m").assertExists()
        compose.onNode(hasText("Por aprobar", substring = true)).assertExists()
        compose.onNodeWithTag("recomendarNext").assertHasNoClickAction()
        compose.onNodeWithText("Moali Laboratorio").performClick()
        compose.waitForIdle()
        save("rec", "recomendar-1.png")
        compose.onNodeWithText("Siguiente: agregar fotos").performClick()

        // Paso 2: «Recomiendas … Cambiar», las fotos con «Portada».
        compose.onNodeWithText("Muestra cómo es").assertExists()
        compose.waitForIdle()
        save("rec", "recomendar-2.png")
        compose.onNodeWithText("Recomiendas").assertExists()
        compose.onNodeWithText("Tus fotos · 3 de 5").assertExists()
        // Una sola portada aunque la misma foto esté dos veces; quitar la 3.ª deja 2.
        compose.onNodeWithText("Portada").assertExists()
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Quitar foto 3")).performClick()
        compose.onNodeWithText("Tus fotos · 2 de 5").assertExists()
        compose.onNodeWithText("Portada").assertExists()
        compose.onNodeWithText("Siguiente").performClick()

        // Paso 3: etiquetas, comentario y la vista previa.
        compose.onNodeWithText("¿Qué te gustó?").assertExists()
        compose.onNodeWithText("Limpio").performClick()
        compose.onNodeWithTag("recomendarComment").performTextInput("Volvería")
        compose.onNodeWithText("Recomendado por ti").assertExists()
        compose.onNodeWithText("8/280").assertExists()
        compose.waitForIdle()
        save("rec", "recomendar-3.png")
        compose.onNodeWithText("Recomendar Moali Laboratorio").performClick()

        // Listo al instante; la subida sigue en segundo plano.
        compose.onNodeWithText("RECOMENDACIÓN ENVIADA").assertExists()
        compose.onNodeWithText("¡Gracias, Ana!").assertExists()
        compose.onNodeWithText("Limpio · 2 fotos").assertExists()
        assertEquals(listOf("Limpio"), sent?.second)
        assertEquals("Volvería", sent?.third)
        assertEquals(listOf(foto, otra), sent?.first)
        compose.waitForIdle()
        save("rec", "recomendar-listo.png")

        // «Recomendar otro lugar» vuelve al paso 1 sin nada elegido.
        compose.onNodeWithText("Recomendar otro lugar").performClick()
        compose.onNodeWithText("PASO 1 DE 3").assertExists()
        assertEquals(null, chosen)
    }

    @Test fun uploadBanner_progressAndRetry() {
        compose.setContent { Box(Modifier.testTag("banner").width(390.dp).height(120.dp)) { UploadStatusBanner() } }
        compose.runOnUiThread { UploadStatus.start(3); UploadStatus.progress(2) }
        compose.onNodeWithText("Subiendo foto 2 de 3…").assertExists()
        var retried = false
        compose.runOnUiThread { UploadStatus.failed { retried = true } }
        compose.onNodeWithText("No se pudo subir la foto").assertExists()
        compose.waitForIdle()
        save("banner", "recomendar-banner.png")
        compose.onNodeWithTag("uploadRetry").performClick()
        compose.waitUntil(3_000) { retried }
        compose.onNodeWithText("Subiendo foto 1 de 3…").assertExists()
    }
}
