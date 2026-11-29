package com.buddy.app.features.business

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import com.buddy.app.features.home.inicio.InicioRowsLogic

/**
 * Productos y servicios (Keyla, 29 Nov 2026, igual que iOS OfferUnits): un negocio de
 * servicios (transporte, guías, hospedaje, recreo) cobra "por noche", "por persona"…
 * La unidad se guarda tal cual ("por noche"); con cantidad 1 la etiqueta es solo la unidad.
 */
object OfferUnits {
    val product = listOf("g", "kg", "ml", "L", "unidad")
    val service = listOf("por persona", "por noche", "por día", "por hora", "por recorrido", "por viaje")
    fun isService(unit: String): Boolean = unit.startsWith("por ")

    /** farmId -> negocio de servicios (lo llena el panel al leer sus categorías). */
    private val serviceFarms = mutableStateMapOf<String, Boolean>()
    fun isServiceFarm(farmId: String): Boolean = serviceFarms[farmId] == true

    fun remember(farmId: String, cats: FarmCategories?, catalog: List<CatalogCategory>) {
        val name = catalog.firstOrNull { it.id == cats?.main }?.name
        serviceFarms[farmId] = InicioRowsLogic.isServiceCategory(name)
    }
}

/** Las dos listas en el menú; primero la del tipo de negocio. */
@Composable
fun OfferUnitMenuItems(isService: Boolean, onPick: (String) -> Unit) {
    val groups = if (isService) listOf("Servicios" to OfferUnits.service, "Productos" to OfferUnits.product)
                 else listOf("Productos" to OfferUnits.product, "Servicios" to OfferUnits.service)
    groups.forEachIndexed { i, (title, units) ->
        if (i > 0) HorizontalDivider()
        Text(title, style = BuddyType.Caption1, color = BuddyColor.InkMuted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        units.forEach { u -> DropdownMenuItem(text = { Text(u) }, onClick = { onPick(u) }) }
    }
}
