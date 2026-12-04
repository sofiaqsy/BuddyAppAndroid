package com.buddy.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.core.data.model.FincasProduct
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.features.business.DayHours
import com.buddy.app.features.business.EntryInfo
import com.buddy.app.features.business.SpotInfo
import com.buddy.app.features.place.BusinessPageBody
import com.buddy.app.features.place.FreeEntryNote
import com.buddy.app.features.place.PlaceNav
import com.buddy.app.features.place.VisitInfo
import com.buddy.app.features.place.VisitStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * «Ficha · Negocio que también es lugar turístico» (iOS 3fd4ed3 y f2bbd4a, Keyla 3 Dic 2026)
 * con datos de ejemplo: en el servidor aún ningún negocio activó «Lugar turístico». Sin red ni
 * sesión: solo dibuja y toca. Guarda files/tourist-business-N.png para revisarla a ojo.
 */
@RunWith(AndroidJUnit4::class)
class TouristBusinessGalleryTest {
    @get:Rule val compose = createComposeRule()

    private val card = ApiPlaceCard(
        id = "00000000-0000-0000-0000-0000000000a1", name = "FINCA EL MIRADOR", destinationId = "d",
        destinationName = "Villa Rica", lat = -10.7290, lng = -75.2610, category = "Fincas",
    )
    private val info = SpotInfo(
        about = "Finca cafetalera con un mirador sobre el valle.",
        hours = (0..6).map { DayHours(it, it < 6, 8 * 60, 17 * 60) },
        paymentMethods = listOf("yape", "efectivo"),
        attendant = SpotInfo.Attendant(name = "Rosa"),
        reference = "A 200 m del puente colgante",
        entry = EntryInfo(true, listOf(EntryInfo.Rate("Adultos", null, 10.0), EntryInfo.Rate("Niños", "Hasta 12 años", 5.0)),
                          listOf("Guía", "Taza de café")),
        touristKind = "Mirador",
    )
    private val visit = VisitInfo(
        entryFee = "S/ 99", walkMinutes = 15, difficulty = "moderada", bestTime = "Mañana",
        steps = listOf(VisitStep("Desde la Plaza de Villa Rica", "Mototaxi · 10 min"), VisitStep("Camina al mirador")),
        bring = listOf("Agua", "Gorra"), safetyNote = "El sendero resbala con lluvia.", hasSignal = true,
    )
    private val products = listOf(
        FincasProduct(id = "p1", name = "Café tostado", presentations = listOf(
            FincasProduct.Presentation("a", 250.0, "g", 25.0), FincasProduct.Presentation("b", 500.0, "g", 45.0))),
        FincasProduct(id = "p2", name = "Tour del café", presentations = listOf(FincasProduct.Presentation("c", 1.0, "por persona", 30.0))),
    )
    private val transport = listOf(ApiPlaceCard(id = "t1", name = "Mashin", category = "Transporte con conductor", lat = -10.73, lng = -75.26))

    @After fun closeLayers() { InstrumentationRegistry.getInstrumentation().runOnMainSync { PlaceNav.closeAll() } }

    private fun top(text: String): Float =
        compose.onAllNodesWithText(text).onFirst().fetchSemanticsNode().positionInRoot.y

    private fun save(name: String, node: SemanticsNodeInteraction) {
        val image = node.captureToImage().asAndroidBitmap()
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.getExternalFilesDir(null), "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun touristBusiness_sectionsInOrder_andActions() {
        compose.setContent {
            Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).verticalScroll(rememberScrollState())
                       .padding(horizontal = 20.dp, vertical = 20.dp).testTag("body"),
                   verticalArrangement = Arrangement.spacedBy(28.dp)) {
                BusinessPageBody(card, open = null, info = info, touristVisit = visit, products = products,
                                 ownerUrls = listOf("https://example.invalid/a.jpg"), visits = emptyList(), canUpload = false,
                                 transportPlaces = transport, onOpenPhotos = { _, _, _ -> })
            }
        }
        compose.waitForIdle()
        save("tourist-business-1", compose.onRoot())

        // Título: el tipo turístico y «Lugar privado · te atiende Rosa»; sin «Escribir» bajo el nombre.
        compose.onAllNodesWithText("LUGAR TURÍSTICO · MIRADOR").onFirst().assertExists()
        compose.onAllNodesWithText("Lugar privado · te atiende Rosa").onFirst().assertExists()
        assertEquals(0, compose.onAllNodesWithText("Escribir").fetchSemanticsNodes().size)
        // Recuadros: la entrada sale de la fila «Entrada» del negocio, no del texto de la visita; «Media».
        assertTrue(compose.onAllNodesWithText("Desde S/ 5.00").fetchSemanticsNodes().size >= 2)
        assertEquals(0, compose.onAllNodesWithText("S/ 99").fetchSemanticsNodes().size)
        compose.onAllNodesWithText("Media").onFirst().assertExists()
        compose.onAllNodesWithText("Sobre el lugar").onFirst().assertExists()
        // Cómo llegar: referencia, señal sí/no y transporte.
        compose.onAllNodesWithText("A 200 m del puente colgante").onFirst().assertExists()
        compose.onAllNodesWithText("Hay señal de celular: sí").onFirst().assertExists()
        compose.onAllNodesWithText("Pagas al llegar · no necesitas reservar").onFirst().assertExists()
        compose.onAllNodesWithText("Lunes a sábado").onFirst().assertExists()
        compose.onAllNodesWithText("Cómo es el lugar").onFirst().assertExists()

        // Orden del tablero (Entrada después de Qué llevar, f2bbd4a).
        // «Entrada» también es el nombre de un recuadro: la sección se busca por su etiqueta.
        val order = listOf("TU VISITA", "Cómo llegar", "Qué llevar", "#businessEntry", "Horario", "Para tu visita",
                           "DEL NEGOCIO", "Productos y servicios", "Cómo es el lugar")
        val tops = order.map {
            if (it.startsWith("#")) compose.onNodeWithTag(it.drop(1)).fetchSemanticsNode().positionInRoot.y else top(it)
        }
        assertEquals("Orden: $order → $tops", tops.sorted(), tops)

        compose.onNodeWithTag("touristHowToGet").performScrollTo()
        save("tourist-business-2", compose.onRoot())
        compose.onAllNodesWithText("Horario").onFirst().performScrollTo()
        save("tourist-business-3", compose.onRoot())
        compose.onAllNodesWithText("Cómo es el lugar").onFirst().performScrollTo()
        save("tourist-business-4", compose.onRoot())

        // El mapa pequeño abre el mapa con el lugar elegido; el transporte, su lista.
        compose.onNodeWithTag("touristSmallMap").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(PlaceNav.stack.last() is PlaceNav.Screen.FocusMap) }
        compose.onNodeWithTag("touristTransport").performScrollTo().performClick()
        compose.runOnIdle {
            // Transporte (iOS 041729a): los servicios de los negocios de transporte y la visita.
            val t = PlaceNav.stack.last() as PlaceNav.Screen.Transport
            assertEquals("Finca El Mirador", t.route.placeName)
            assertEquals(listOf("t1"), t.route.businesses.map { it.id })
            assertEquals(visit, t.route.visit)
        }
    }

    /** Un negocio normal: «Entrada» arriba, sin separadores ni chip. */
    @Test fun plainBusiness_entryFirst_noTouristParts() {
        compose.setContent {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                BusinessPageBody(card, open = null, info = info.copy(touristKind = null), touristVisit = visit, products = products,
                                 ownerUrls = emptyList(), visits = emptyList(), canUpload = false,
                                 transportPlaces = transport, onOpenPhotos = { _, _, _ -> })
            }
        }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("TU VISITA").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Lugar privado", substring = true).fetchSemanticsNodes().size)
        compose.onAllNodesWithText("Sobre el negocio").onFirst().assertExists()
        assertTrue(top("Entrada") < top("Sobre el negocio"))
    }

    /** iOS 5f2a600 (Keyla 3-4 Dic 2026): todo negocio con ubicación muestra «Cómo llegar» (los
     *  pasos del dueño con «Desde …» y su resumen) en lugar de «Ubicación»; la señal no sale. */
    @Test fun plainBusiness_howToGet_insteadOfLocation() {
        val owner = VisitInfo(startPoint = "Plaza de Villa Rica", hasSignal = false, steps = listOf(
            VisitStep("Toma un mototaxi al puente", mode = "mototaxi", minutes = 10, cost = 5.0),
            VisitStep("Sube por la escalera", mode = "a_pie", minutes = 5)))
        compose.setContent {
            Column(Modifier.fillMaxSize().background(BuddyColor.Lienzo).verticalScroll(rememberScrollState())
                       .padding(horizontal = 20.dp, vertical = 20.dp).testTag("body"),
                   verticalArrangement = Arrangement.spacedBy(28.dp)) {
                BusinessPageBody(card, open = null, info = info.copy(touristKind = null, entry = null), touristVisit = owner,
                                 products = emptyList(), ownerUrls = emptyList(), visits = emptyList(), canUpload = false,
                                 transportPlaces = transport, onOpenPhotos = { _, _, _ -> })
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("touristHowToGet").performScrollTo()
        compose.onNodeWithText("Desde Plaza de Villa Rica").assertExists()
        compose.onNodeWithText("Mototaxi · 10 min · S/ 5 aprox.").assertExists()
        compose.onNodeWithText("A pie · 5 min").assertExists()
        compose.onNodeWithText("A 200 m del puente colgante").assertExists()
        assertEquals(0, compose.onAllNodesWithTag("touristSignal").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithTag("placeLocationCard").fetchSemanticsNodes().size)
        compose.onNodeWithTag("touristTransport").assertExists()
        save("business-howtoget", compose.onNodeWithTag("body"))
    }

    /** Sin pasos del dueño: solo el último paso (el negocio, su referencia y el mapa pequeño). */
    @Test fun plainBusiness_withoutSteps_showsOnlyTheLastStep() {
        compose.setContent {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                BusinessPageBody(card, open = null, info = info.copy(touristKind = null), touristVisit = null,
                                 products = emptyList(), ownerUrls = emptyList(), visits = emptyList(), canUpload = false,
                                 transportPlaces = emptyList(), onOpenPhotos = { _, _, _ -> })
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("touristHowToGet").performScrollTo()
        compose.onAllNodesWithText("Cómo llegar").onFirst().assertExists()
        assertEquals(0, compose.onAllNodesWithTag("howToGetStart").fetchSemanticsNodes().size)
        compose.onNodeWithTag("touristSmallMap").assertExists()
    }

    /** Nota verde: con un negocio de alrededor que cobra, lo dice y «Ver cuáles» baja a ellos. */
    @Test fun freeNote_withNearbyCharging_offersSeeWhich() {
        var seeWhich = 0
        compose.setContent { FreeEntryNote(someNearbyCharge = true, onSeeWhich = { seeWhich++ }) }
        compose.onAllNodesWithText("Este lugar es gratis y de libre acceso").onFirst().assertExists()
        compose.onNodeWithTag("touristSeeWhich").performClick()
        compose.runOnIdle { assertEquals(1, seeWhich) }
    }
}
