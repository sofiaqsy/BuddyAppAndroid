package com.buddy.app.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas de ícono por categoría: las mismas que iOS (CategoryIcon.buddyIcon). */
class CategoryIconsTest {

    @Test fun villaRicaCategoriesGetTheirBuddyIcon() {
        assertEquals(BuddyIconName.Miradores, CategoryIcons.buddyIcon("Miradores"))
        assertEquals(BuddyIconName.Naturaleza, CategoryIcons.buddyIcon("Naturaleza"))
        assertEquals(BuddyIconName.Cataratas, CategoryIcons.buddyIcon("Cataratas"))
        assertEquals(BuddyIconName.Fincas, CategoryIcons.buddyIcon("Fincas"))
        assertEquals(BuddyIconName.Tostadurias, CategoryIcons.buddyIcon("Tostadurías"))
        assertEquals(BuddyIconName.Cafeterias, CategoryIcons.buddyIcon("Cafeterías"))
        assertEquals(BuddyIconName.Restaurantes, CategoryIcons.buddyIcon("Restaurantes"))
        assertEquals(BuddyIconName.Hospedaje, CategoryIcons.buddyIcon("Hospedaje"))
        assertEquals(BuddyIconName.Productos, CategoryIcons.buddyIcon("Productos locales"))
        assertEquals(BuddyIconName.Transporte, CategoryIcons.buddyIcon("Transporte con conductor"))
        assertEquals(BuddyIconName.Eventos, CategoryIcons.buddyIcon("Eventos"))
        assertEquals(BuddyIconName.Artesania, CategoryIcons.buddyIcon("Artesanía"))
    }

    @Test fun ignoresAccentsAndCase() {
        assertEquals(BuddyIconName.Tostadurias, CategoryIcons.buddyIcon("TOSTADURIAS"))
        assertEquals(BuddyIconName.Naturaleza, CategoryIcons.buddyIcon("laguna"))
    }

    @Test fun firstRuleWins() {
        // «finca» va antes que «cafe»; «tostad» también.
        assertEquals(BuddyIconName.Fincas, CategoryIcons.buddyIcon("Finca cafetalera"))
        assertEquals(BuddyIconName.Tostadurias, CategoryIcons.buddyIcon("Tostaduría y café"))
    }

    @Test fun categoriesWithoutDrawingFallBackToMaterial() {
        assertNull(CategoryIcons.buddyIcon("Plaza y centro"))
        assertEquals("museum", CategoryIcons.key("Plaza y centro"))
        assertNull(CategoryIcons.buddyIcon("Actividades"))
        assertEquals("more", CategoryIcons.key("Otro"))
    }

    @Test fun keysOfPinsMapToBuddyIcons() {
        assertEquals(BuddyIconName.Fincas, CategoryIcons.buddyIconForKey("tree"))
        assertEquals(BuddyIconName.Cafeterias, CategoryIcons.buddyIconForKey("cup"))
        assertEquals(BuddyIconName.Naturaleza, CategoryIcons.buddyIconForKey("leaf"))
        assertNull(CategoryIcons.buddyIconForKey("museum"))
    }

    @Test fun categoryIconsHaveFillAndSeed_interfaceIconsOnlyLine() {
        BuddyIconName.entries.filter { it.isCategory }.forEach {
            assertNotNull("$it fill", it.fill); assertNotNull("$it seed", it.seed)
            assertEquals(0.16f, it.fillAlpha)
        }
        listOf(BuddyIconName.Buscar, BuddyIconName.Atras, BuddyIconName.Distancia, BuddyIconName.Yo).forEach {
            assertNull("$it fill", it.fill); assertNull("$it seed", it.seed); assertFalse(it.isCategory)
        }
        // Activo de la barra: relleno sólido; solo Explorar lleva semilla.
        assertEquals(1f, BuddyIconName.YoActivo.fillAlpha)
        assertTrue(BuddyIconName.ExplorarActivo.seed != null && BuddyIconName.YoActivo.seed == null)
    }
}
