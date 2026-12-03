package com.buddy.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.ui.graphics.vector.ImageVector
import com.buddy.app.R

/**
 * Espejo de `enum AppTab` (iOS): inicio, trips, conexiones, yo.
 * Misma terminología y orden; iconos outline/filled equivalen a
 * los pares SF Symbols (house / house.fill, etc.).
 */
enum class AppTab(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
    val activeIcon: ImageVector,
    /** Íconos propios de Buddy de la barra (iOS tabIcon): contorno inactivo, relleno activo. */
    val buddyIcon: com.buddy.app.core.designsystem.BuddyIconName,
    val buddyIconActive: com.buddy.app.core.designsystem.BuddyIconName,
) {
    Inicio("inicio", R.string.tab_inicio, Icons.Outlined.Home, Icons.Filled.Home,
           com.buddy.app.core.designsystem.BuddyIconName.Explorar, com.buddy.app.core.designsystem.BuddyIconName.ExplorarActivo),
    // "Comunidad" (antes Trips), ícono de globo como iOS globe.americas.
    Trips("trips", R.string.tab_trips, Icons.Outlined.Public, Icons.Filled.Public,
          com.buddy.app.core.designsystem.BuddyIconName.Comunidad, com.buddy.app.core.designsystem.BuddyIconName.ComunidadActivo),
    Conexiones("conexiones", R.string.tab_conexiones, Icons.Outlined.People, Icons.Filled.People,
               com.buddy.app.core.designsystem.BuddyIconName.Conexiones, com.buddy.app.core.designsystem.BuddyIconName.ConexionesActivo),
    Yo("yo", R.string.tab_yo, Icons.Outlined.AccountCircle, Icons.Filled.AccountCircle,
       com.buddy.app.core.designsystem.BuddyIconName.Yo, com.buddy.app.core.designsystem.BuddyIconName.YoActivo),
}
