package com.buddy.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType

/**
 * Tab bar propia — espejo del GlassTabBar de iOS.
 * Superficie clara cálida con hairline superior; tab activo en Buddy Brown,
 * inactivo en TabBarInactive. Ripple es la adaptación Android (feedback táctil).
 * Re-tap del tab activo dispara onReselect (scroll-to-top / reload, como iOS).
 */
@Composable
fun BuddyTabBar(
    selected: AppTab,
    /** Posición de la página (0..3 con decimales mientras se mueve): el fondo verde la sigue. */
    position: () -> Float = { selected.ordinal.toFloat() },
    /** "Negocio" cuando hay una cuenta de negocio activa. */
    yoLabel: String? = null,
    unreadChats: Int,
    onSelect: (AppTab) -> Unit,
    onReselect: (AppTab) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(BuddyColor.TabBarBg)) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(BuddyColor.Hairline))
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 6.dp, bottom = 4.dp),
        ) {
        // Un solo fondo verde que se desliza al tab elegido, como iOS (Keyla, 29 Nov 2026).
        val slot = maxWidth / AppTab.entries.size
        val slotPx = with(androidx.compose.ui.platform.LocalDensity.current) { slot.toPx() }
        val shownTab by androidx.compose.runtime.remember { androidx.compose.runtime.derivedStateOf { kotlin.math.round(position()).toInt() } }
        Box(
            // Se lee en la fase de dibujo: seguir a la página no recompone la barra en cada cuadro.
            Modifier.offset { androidx.compose.ui.unit.IntOffset((position() * slotPx).toInt() + 4.dp.roundToPx(), 0) }
                .width(slot - 8.dp).height(50.dp)
                .background(BuddyColor.SageTint, androidx.compose.foundation.shape.CircleShape),
        )
        Row(
            Modifier.fillMaxWidth().height(50.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val active = tab.ordinal == shownTab
                val badge = if (tab == AppTab.Conexiones) unreadChats else 0
                // Cada tab ocupa un cuarto del ancho: con letra grande (130 %) y
                // zoom de pantalla, el padding fijo dejaba "Yo" fuera (Keyla, 24 Nov 2026).
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = false, color = BuddyColor.Brand),
                        ) {
                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            if (active) onReselect(tab) else onSelect(tab)
                        }
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                ) {
                    BadgedBox(badge = {
                        if (badge > 0) com.buddy.app.core.designsystem.components.UnreadBadge(badge)
                    }) {
                        val tint = androidx.compose.animation.animateColorAsState(if (active) BuddyColor.Brand else BuddyColor.TabBarInactive, label = "tabTint").value
                        if (tab == AppTab.Yo && yoLabel != null) {
                            // Modo negocio: tienda, como iOS (storefront); Buddy aún no tiene ese dibujo.
                            Icon(
                                imageVector = if (active) androidx.compose.material.icons.Icons.Filled.Storefront
                                              else androidx.compose.material.icons.Icons.Outlined.Storefront,
                                contentDescription = null, tint = tint,
                            )
                        } else {
                            // Íconos propios de Buddy (iOS tabIcon, 1 Dic 2026); la etiqueta de abajo dice el nombre.
                            com.buddy.app.core.designsystem.components.BuddyIcon(
                                if (active) tab.buddyIconActive else tab.buddyIcon, size = 24.dp, color = tint,
                            )
                        }
                    }
                    // Con letra muy grande las etiquetas crecen hasta 1.1x como
                    // máximo, para que "Comunidad" y "Conexiones" quepan enteras.
                    val d = androidx.compose.ui.platform.LocalDensity.current
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides
                            androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(1.1f)),
                    ) {
                    Text(
                        text = if (tab == AppTab.Yo && yoLabel != null) yoLabel else stringResource(tab.label),
                        style = BuddyType.Caption1,
                        color = androidx.compose.animation.animateColorAsState(if (active) BuddyColor.Brand else BuddyColor.TabBarInactive, label = "tabText").value,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    }
                }
            }
        }
    }
    }
}
