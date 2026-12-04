package com.buddy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.features.place.DetailGallery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * iOS f69c7a4 y 1255e64 (Keyla, 4 Dic 2026): volver se acierta más fácil (la zona de toque crece
 * 20 dp sin mover el diseño) y la foto entera de las fichas lleva detrás la misma foto
 * desenfocada. Sin red: la foto es un archivo creado aquí. Guarda files/photo-fill.png.
 */
@RunWith(AndroidJUnit4::class)
class BackHitAreaAndPhotoFillTest {
    @get:Rule val compose = createComposeRule()

    @Test fun backButton_nearbyTapGoesBack_neighbourKeepsItsTap_farTapDoesNothing() {
        var backs = 0
        var neighbour = 0
        compose.setContent {
            Row(Modifier.padding(60.dp)) {
                CircleBackButton(onClick = { backs++ }, modifier = Modifier.testTag("back"))
                Box(Modifier.size(48.dp).testTag("neighbour").clickable { neighbour++ })
            }
        }
        val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density

        // 15 dp a la izquierda y 15 dp arriba del botón: fuera de sus 48 dp, dentro de la zona grande.
        compose.onNodeWithTag("back").performTouchInput { click(Offset(-15 * dp, centerY)) }
        compose.onNodeWithTag("back").performTouchInput { click(Offset(centerX, -15 * dp)) }
        compose.runOnIdle { assertEquals(2, backs) }

        // Justo sobre el vecino de la derecha (también dentro de la zona grande): es del vecino.
        compose.onNodeWithTag("neighbour").performTouchInput { click(Offset(5 * dp, centerY)) }
        compose.runOnIdle { assertEquals(1, neighbour); assertEquals(2, backs) }

        // 40 dp a la izquierda: lejos, no vuelve.
        compose.onNodeWithTag("back").performTouchInput { click(Offset(-40 * dp, centerY)) }
        compose.runOnIdle { assertEquals(2, backs) }
    }

    @Test fun detailGallery_fillsAroundAWholePhotoWithItsBlurredCopy() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        // Foto vertical (no llena el ancho): naranja arriba, verde abajo.
        val file = File(ctx.cacheDir, "photo-fill-source.png")
        val bmp = Bitmap.createBitmap(300, 600, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawRect(0f, 0f, 300f, 600f, Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, 600f, 0xFFE8894E.toInt(), 0xFF2F5D3A.toInt(), Shader.TileMode.CLAMP)
        })
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        compose.setContent {
            val pager = rememberPagerState { 1 }
            Box(Modifier.testTag("gallery")) {
                DetailGallery(listOf(file.toURI().toString()), pager, "test", onOpen = {}) {}
            }
        }
        compose.waitUntil(10_000) {
            val img = compose.onNodeWithTag("gallery").captureToImage().asAndroidBitmap()
            img.getPixel(img.width / 2, img.height / 2) != 0xFFEDEDEA.toInt()   // la foto ya cargó
        }
        val shot = compose.onNodeWithTag("gallery").captureToImage().asAndroidBitmap()
        File(ctx.filesDir, "photo-fill.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // Al costado de la foto entera: Android 12+ pinta la foto desenfocada, no el gris de antes.
        val side = shot.getPixel(shot.width / 20, shot.height / 2)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            assertTrue("el costado sigue gris", side != 0xFFEDEDEA.toInt())
        }
    }
}
