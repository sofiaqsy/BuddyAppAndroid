package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.BusinessInboxSkeleton
import com.buddy.app.core.designsystem.components.ChatListSkeleton
import com.buddy.app.core.designsystem.components.ProfileSkeleton
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Esqueletos de carga (iOS 5f2a600 y a4cf6ba): se leen con su nombre y se guardan como skeleton-N.png. */
@RunWith(AndroidJUnit4::class)
class SkeletonGalleryTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String) {
        compose.mainClock.advanceTimeBy(700)
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun profileSkeleton_isReadAsLoading() {
        compose.setContent { Column(Modifier.fillMaxSize().background(BuddyColor.Canvas)) { ProfileSkeleton() } }
        compose.onNodeWithContentDescription("Cargando tu perfil").assertExists()
        shot("skeleton-1-profile")
    }

    @Test fun chatListSkeleton_isReadAsLoading() {
        compose.setContent { Column(Modifier.fillMaxSize().background(BuddyColor.Canvas)) { ChatListSkeleton(showsSearch = true) } }
        compose.onNodeWithContentDescription("Cargando conversaciones").assertExists()
        shot("skeleton-2-chats")
    }

    /** Yo (iOS a4cf6ba): la forma de «Tu perfil» y nunca más ancho que la pantalla. */
    @Test fun profileSkeleton_neverWiderThanTheScreen() {
        compose.setContent { Column(Modifier.fillMaxSize().background(BuddyColor.Canvas)) { ProfileSkeleton() } }
        val screen = compose.onRoot().fetchSemanticsNode().size.width
        val skeleton = compose.onNodeWithTag("profileSkeleton").fetchSemanticsNode().size.width
        assertTrue("esqueleto $skeleton px, pantalla $screen px", skeleton <= screen)
    }

    /** Conexiones (iOS BusinessInboxSkeleton): buscador, Todas / Sin leer y filas en tarjeta blanca. */
    @Test fun businessInboxSkeleton_isReadAsLoading() {
        compose.setContent { Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo)) { BusinessInboxSkeleton() } }
        compose.onNodeWithContentDescription("Cargando conversaciones").assertExists()
        shot("skeleton-3-inbox")
    }

    /** La bandeja real usa ese esqueleto mientras carga (también al tocar Conexiones otra vez). */
    @Test fun inbox_whileLoading_showsTheInboxSkeleton() {
        compose.setContent {
            com.buddy.app.features.businesschat.VisitorInboxContent(
                com.buddy.app.features.businesschat.VisitorInboxViewModel.UiState(loading = true),
                asBusiness = false, onRefresh = {}, onOpen = {}, empty = {})
        }
        compose.onNodeWithTag("businessInboxSkeleton").assertExists()
    }
}
