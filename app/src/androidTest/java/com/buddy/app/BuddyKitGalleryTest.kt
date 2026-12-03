package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.components.BuddyDropPin
import com.buddy.app.core.designsystem.components.BuddyFilterChip
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CategoryTag
import com.buddy.app.core.designsystem.components.CircleBackButton
import com.buddy.app.core.designsystem.components.DistanceTag
import com.buddy.app.core.designsystem.components.FilterPill
import com.buddy.app.core.designsystem.components.LocationPin
import com.buddy.app.core.designsystem.components.SegmentOption
import com.buddy.app.core.designsystem.components.SegmentedTabs
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Dibuja todos los íconos de Buddy y las piezas compartidas del rediseño. Si un ícono
 * convertido de iOS tuviera un trazo mal escrito, Android fallaría aquí al dibujarlo.
 * Guarda una imagen (files/buddykit-gallery.png) para revisarla a ojo. No toca la sesión
 * ni el servidor: solo piezas sueltas.
 */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalLayoutApi::class)
class BuddyKitGalleryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun everyIconAndSharedPieceDraws() {
        var back = 0
        compose.setContent {
            var pill by remember { mutableStateOf("todo") }
            var tab by remember { mutableStateOf("fotos") }
            Column(Modifier.testTag("gallery").background(BuddyColor.Lienzo).padding(12.dp),
                   verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BuddyIconName.entries.forEach { BuddyIcon(it, size = 32.dp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.background(BuddyColor.Verde900).padding(4.dp)) {
                        BuddyIcon(BuddyIconName.Miradores, size = 32.dp, color = BuddyColor.Surface,
                                  seedColor = BuddyColor.Terracota300, duotone = false)
                    }
                    LocationPin(height = 20.dp)
                    CircleBackButton(onClick = { back++ })
                    DistanceTag("463 m")
                    DistanceTag("1.9 km", dark = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Todo", selected = pill == "todo", onClick = { pill = "todo" })
                    FilterPill("Sin leer", selected = pill == "sin", onClick = { pill = "sin" }, badge = 2)
                    BuddyFilterChip("Cafeterías", selected = true, onClick = {}, category = "Cafeterías")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BuddyFilterChip("Miradores", selected = false, onClick = {}, category = "Miradores")
                    BuddyFilterChip("Cerca", selected = false, onClick = {})
                }
                SegmentedTabs(listOf(SegmentOption("fotos", "Mis fotos"), SegmentOption("guardados", "Guardados")),
                              selection = tab, onSelect = { tab = it }, modifier = Modifier.width(300.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                    CategoryTag("Tostadurías")
                    CategoryTag("Plaza y centro")
                    BuddyDropPin("Fincas")
                    BuddyDropPin("Cafeterías", selected = true, label = "Moali")
                    Box(Modifier.size(1.dp))
                }
            }
        }
        compose.waitForIdle()

        // Interacción mínima: el botón de volver se anuncia como «Atrás» y responde;
        // los chips y las pestañas marcan la opción elegida.
        compose.onNodeWithContentDescription("Atrás").performClick()
        assertEquals(1, back)
        compose.onNodeWithText("Sin leer").performClick()
        compose.onNodeWithText("Sin leer").assertIsSelected()
        compose.onNodeWithText("Todo").assertIsNotSelected()
        compose.onNodeWithText("Guardados").performClick()
        compose.onNodeWithText("Guardados").assertIsSelected()
        compose.waitForIdle()

        val image = compose.onNodeWithTag("gallery").captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), "buddykit-gallery.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
