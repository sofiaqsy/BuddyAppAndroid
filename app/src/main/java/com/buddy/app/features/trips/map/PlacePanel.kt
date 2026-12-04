package com.buddy.app.features.trips.map

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.designsystem.BuddyColor

/**
 * Tarjeta del rail — espejo de PlacePhotoCard (iOS).
 *
 * Con FOTO, y no un pin con el nombre al lado. Un rail de filas idénticas no
 * agrega nada sobre los marcadores que ya están en el mapa; la foto sí: dice
 * cómo se ve el sitio, que es lo que decide si vale la pena ir.
 *
 * Sin foto cae a un degradado por índice en vez de a un gris: cuatro paletas
 * cálidas alternándose mantienen el rail legible como una fila de lugares
 * distintos aunque ninguno tenga imagen todavía.
 */
private val paletas = listOf(
    listOf(Color(0xFF4A2820), Color(0xFF6E3B2D)),
    listOf(Color(0xFF3D2B1A), Color(0xFF6B4226)),
    listOf(Color(0xFF4A3D35), Color(0xFF7A6558)),
    listOf(Color(0xFF5C3E1A), Color(0xFF8B6428)),
)

@Composable
fun PlacePhotoCard(
    spot: ApiGuideSpot,
    index: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    /** Dos tarjetas llenan el ancho del panel (Keyla, 23 Nov 2026). */
    width: androidx.compose.ui.unit.Dp = 145.dp,
) {
    Column(
        Modifier
            .testTag("mapPlaceCard")
            .width(width)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, BuddyColor.Brand, RoundedCornerShape(14.dp))
                } else Modifier,
            )
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(140.dp)) {
            if (spot.coverUrl != null) {
                AsyncImage(
                    model = spot.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(paletas[index % paletas.size].map { it.copy(alpha = 0.82f) }),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Photo, contentDescription = null,
                        Modifier.size(26.dp), tint = Color.White.copy(alpha = 0.75f),
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Text(
                spot.name,
                fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Ink,
                maxLines = 1,
            )
            Text(
                spot.categoryName ?: "Lugar",
                fontSize = 12.sp, color = BuddyColor.InkMuted, maxLines = 1,
            )
        }
    }
}
