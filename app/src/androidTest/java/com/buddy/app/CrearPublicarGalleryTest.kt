package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.features.home.data.ApiNearbySpot
import com.buddy.app.features.trips.memoir.CrearPublicarContent
import com.buddy.app.features.trips.memoir.CrearPublicarViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Paso 3 «Nueva publicación» (iOS CrearPublicarView) con datos inventados: publicar de
 * verdad escribiría en producción. Guarda files/crear-publicar-*.png para mirarlas.
 */
@RunWith(AndroidJUnit4::class)
class CrearPublicarGalleryTest {
    @get:Rule val compose = createComposeRule()

    private fun save(name: String) {
        val image = compose.onAllNodesWithTag("cp").onFirst().captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val nearby = listOf(
        ApiNearbySpot(id = "s1", name = "Moali Laboratorio", distanceMeters = 187),
        ApiNearbySpot(id = "s2", name = "Plaza de Villa Rica", distanceMeters = 1250),
    )

    @Test fun cityFromLocation_tagSpot_publish() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val foto = "android.resource://${ctx.packageName}/${com.buddy.app.R.drawable.buddy_logo}"
        var state by mutableStateOf(CrearPublicarViewModel.State(
            cityName = "Villa Rica", destinationId = "d1", resolvingCity = false, nearby = nearby, caption = "Café rico"))
        var published = 0; var drafts = 0
        compose.setContent {
            Box(Modifier.testTag("cp").width(390.dp).height(780.dp)) {
                CrearPublicarContent(
                    state = state, previewPages = listOf(foto, foto, foto), onBack = {},
                    onCaption = { state = state.copy(caption = it) }, onChangeCity = { state = state.copy(changingCity = true) },
                    onCityQuery = {}, onPickCity = {}, onSpotQuery = {},
                    onToggleSpot = { s -> state = state.copy(selected = if (state.selected.any { it.id == s.id }) emptyList() else listOf(s)) },
                    onSaveDraft = { drafts++ }, onPublish = { published++ },
                )
            }
        }
        compose.onNodeWithText("PASO 3 DE 3").assertExists()
        compose.onNodeWithText("Nueva publicación").assertExists()
        compose.onNodeWithText("1/3").assertExists()
        compose.onNodeWithText("9/300").assertExists()
        compose.onNodeWithText("Villa Rica").assertExists()
        compose.onNodeWithText("Lo tomamos de tu ubicación").assertExists()
        compose.onNodeWithText("Obligatorio").assertExists()
        compose.onNodeWithText("Cerca de ti").assertExists()
        compose.onNodeWithText("187 m").assertExists()
        compose.onNodeWithText("1.3 km").assertExists()
        compose.onNodeWithText("Buscar en Villa Rica").assertExists()
        compose.onNodeWithText("Moali Laboratorio").performClick()
        compose.waitForIdle()
        assertEquals(listOf("s1"), state.selected.map { it.id })
        save("crear-publicar-1.png")
        compose.onNodeWithTag("crearPublish").assertHasClickAction().performClick()
        compose.onNodeWithTag("crearDraft").performClick()
        assertEquals(1, published); assertEquals(1, drafts)
    }

    @Test fun withoutCity_cannotPublish_andErrorShows() {
        var state by mutableStateOf(CrearPublicarViewModel.State(resolvingCity = false))
        compose.setContent {
            Box(Modifier.testTag("cp").width(390.dp).height(780.dp)) {
                CrearPublicarContent(state = state, previewPages = emptyList(), onBack = {}, onCaption = {}, onChangeCity = {},
                    onCityQuery = {}, onPickCity = {}, onSpotQuery = {}, onToggleSpot = {}, onSaveDraft = {}, onPublish = {})
            }
        }
        // Sin ubicación: el buscador de ciudad a la vista y «Publicar» apagado.
        compose.onNodeWithTag("crearCitySearch").assertExists()
        compose.onNodeWithText("Elige dónde fue para publicar.").assertExists()
        compose.onNodeWithTag("crearPublish").assertHasNoClickAction()
        compose.waitForIdle()
        save("crear-publicar-sin-ciudad.png")
        // Sin señal al crear: el aviso en rojo, el borrador sigue.
        compose.runOnIdle { state = state.copy(destinationId = "d1", cityName = "Villa Rica",
            error = "No pudimos publicar. Revisa tu conexión e intenta de nuevo.") }
        compose.onNodeWithTag("crearError").assertExists()
        assertTrue(compose.onAllNodesWithTag("crearPublish").fetchSemanticsNodes().isNotEmpty())
    }
}
