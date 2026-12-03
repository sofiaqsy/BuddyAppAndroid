package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.components.SegmentOption
import com.buddy.app.core.designsystem.components.SegmentedTabs
import com.buddy.app.features.profile.EditProfileScreen
import com.buddy.app.features.profile.ProfileTripsGrid
import com.buddy.app.features.profile.MySharesScreen
import com.buddy.app.features.profile.ProfileIdentity
import com.buddy.app.features.profile.RecommendationsSection
import com.buddy.app.features.profile.SeeAllPhotosButton
import com.buddy.app.features.profile.YoHeader
import com.buddy.app.features.profile.YoLogic
import com.buddy.app.features.profile.YoSettingsScreen
import com.buddy.app.features.profile.data.ApiUser
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Yo · Tu perfil, Ajustes, Editar perfil y «Ver N» con datos inventados: la cuenta de
 * prueba casi no tiene publicaciones y guardar, borrar o editar escribiría en producción.
 * Sin servidor ni sesión. Guarda files/yo-*.png para mirarlas.
 */
@RunWith(AndroidJUnit4::class)
class YoGalleryTest {
    @get:Rule val compose = createComposeRule()

    private fun save(tag: String, name: String) {
        val image = compose.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val shares = listOf(
        ApiPlaceCard(id = "s1", name = "Café Rosal", category = "Cafeterías", destinationName = "Villa Rica"),
        ApiPlaceCard(id = "s2", name = "Mirador La Cumbre", category = "Miradores", destinationName = "Villa Rica"),
        ApiPlaceCard(id = "s3", name = "Tostaduría Mashin", category = "Cafeterías", destinationName = "Oxapampa"),
    )
    private val journeys = (1..7).map { ApiJourney(id = "t$it", status = "completed", isPublic = it != 2) }
    private val user = ApiUser(id = "me", fullName = "Keyla Prueba", memberSince = "2026-05-01T00:00:00Z")

    @Test fun main_headerIdentityRecommendationsAndPhotos() {
        val opened = mutableListOf<String>()
        var seeAll = 0
        var settings = 0
        compose.setContent {
            var showAll by remember { mutableStateOf(false) }
            Box(Modifier.testTag("yo").width(390.dp).height(780.dp).background(BuddyColor.Lienzo)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    YoHeader(onAccounts = null, onShare = {}, onSettings = { settings++ })
                    Spacer(Modifier.height(16.dp))
                    ProfileIdentity(user, "mayo 2026", 3, uploading = false, topCategories = YoLogic.topCategories(shares),
                                    onAvatar = {}, onStatus = {}, onEdit = {}, statusEditor = null)
                    Spacer(Modifier.height(36.dp))
                    RecommendationsSection(shares, canRecommend = true, openingId = null, onRecommend = {},
                                           onOpen = { opened += it.id }, onSeeAll = { seeAll++ }, onDelete = null)
                    Spacer(Modifier.height(28.dp))
                    SegmentedTabs(listOf(SegmentOption("fotos", YoLogic.photosLabel(journeys.size)), SegmentOption("guardados", "Guardados")),
                                  "fotos", {}, Modifier.padding(horizontal = 20.dp))
                    Spacer(Modifier.height(14.dp))
                    ProfileTripsGrid(journeys, currentTrip = null, limit = if (showAll) null else 5, onAdd = {}, onCancelTrip = {},
                                 onOpen = { opened += it.id }, onDelete = {},
                                 thumb = { Box(Modifier.fillMaxSize().background(Color(0xFF9DB8A6))) })
                    if (!showAll) YoLogic.seeAllPhotos(journeys.size)?.let { SeeAllPhotosButton(it) { showAll = true } }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Tu perfil").assertExists()
        compose.onNodeWithText("Keyla Prueba").assertExists()
        compose.onNodeWithText("Viajando desde mayo 2026").assertExists()
        compose.onNodeWithText("3 seguidores").assertExists()
        compose.onNodeWithText("Agrega tu estado").assertExists()
        compose.onNodeWithText("Lo que más recomiendas").assertExists()
        compose.onNodeWithText("Mis fotos · 7").assertExists()
        compose.onNodeWithText("Subir foto").assertExists()
        compose.onAllNodesWithText("Privado").onFirst().assertExists()
        assertEquals(5, compose.onAllNodesWithTag("yoPhotoCell").fetchSemanticsNodes().size)
        save("yo", "yo-main.png")

        compose.onNodeWithText("Ver 3").performClick()
        assertEquals(1, seeAll)
        compose.onNodeWithText("Café Rosal").performClick()
        compose.onAllNodesWithTag("yoPhotoCell").onFirst().performClick()
        assertEquals(listOf("s1", "t1"), opened)
        compose.onNodeWithText("Ver las 7 fotos").performScrollTo().performClick()
        assertEquals(7, compose.onAllNodesWithTag("yoPhotoCell").fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Ajustes").performScrollTo().performClick()
        assertEquals(1, settings)
    }

    @Test fun settings_rowsAndActions() {
        var personal = 0
        var logout = 0
        compose.setContent {
            Box(Modifier.testTag("settings").width(390.dp).height(800.dp)) {
                YoSettingsScreen(hasBusinesses = false, onBack = {}, onPersonalData = { personal++ }, onSwitchAccount = {},
                                 onLogout = { logout++ }, onDelete = {})
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("TU CUENTA").assertExists()
        // Sin negocios en Android no hay «Cambiar de cuenta».
        compose.onNodeWithText("Cambiar de cuenta").assertDoesNotExist()
        compose.onNodeWithText("Español").assertExists()
        compose.onNodeWithText("Borra tu perfil, tus fotos y tus recomendaciones. Te pediremos confirmar antes.").assertExists()
        compose.onAllNodesWithText("Buddy · versión", substring = true).onFirst().assertExists()
        save("settings", "yo-settings.png")
        compose.onNodeWithText("Datos personales").performClick()
        compose.onNodeWithTag("settingsLogout").performClick()
        assertEquals(1, personal)
        assertEquals(1, logout)
    }

    @Test fun editProfile_needsNameAndShowsSaveError() {
        val calls = mutableListOf<Pair<String, String>>()
        compose.setContent {
            Box(Modifier.width(390.dp).height(800.dp)) {
                EditProfileScreen("Keyla Prueba", "", onBack = {}) { n, b, done -> calls += n to b; done(false) }
            }
        }
        compose.onNodeWithTag("editName").performTextClearance()
        compose.onNodeWithTag("editSave").performClick()
        assertTrue(calls.isEmpty())
        compose.onNodeWithTag("editName").performTextInput("  Keyla  ")
        compose.onNodeWithTag("editStatus").performTextInput("De paso por Villa Rica")
        compose.onNodeWithTag("editSave").performClick()
        assertEquals(listOf("Keyla" to "De paso por Villa Rica"), calls)
        compose.onNodeWithText("No se pudo guardar. Revisa tu conexión e intenta de nuevo.").assertExists()
    }

    @Test fun myShares_filtersGroupsAndOpens() {
        val opened = mutableListOf<String>()
        compose.setContent {
            Box(Modifier.testTag("shares").width(390.dp).height(780.dp)) {
                MySharesScreen(load = { shares }, openingId = null, canDelete = false, onBack = {},
                               onOpen = { opened += it.id }, onRecommend = {}, onDelete = { _, done -> done(false) })
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Villa Rica").assertExists()
        compose.onNodeWithText("Oxapampa").assertExists()
        compose.onNodeWithText("Un lugar que te gustó").assertExists()
        save("shares", "yo-shares.png")
        // «Miradores» también es la categoría de su tarjeta: el filtro es el botón seleccionable.
        compose.onNode(hasText("Miradores") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        compose.onNodeWithText("Oxapampa").assertDoesNotExist()
        assertEquals(1, compose.onAllNodesWithTag("recommendedPlaceTile").fetchSemanticsNodes().size)
        compose.onNodeWithText("Mirador La Cumbre").performScrollTo().performClick()
        assertEquals(listOf("s2"), opened)
    }
}
