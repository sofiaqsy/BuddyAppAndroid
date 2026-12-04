package com.buddy.app.features.trips.memoir

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddy.app.core.designsystem.BuddyColor

/** Lo que se elige en «¿Cómo quieres usarla?». */
enum class UsarFoto { STICKER, BACKGROUND, FRAMED, NEW_PAGE }

/**
 * «¿Cómo quieres usarla?» (iOS UsarFotoSheet, tablero 2a, Keyla 1 Dic 2026): después de
 * «Foto», el viajero elige si la foto va como sticker, fondo, con marco o en una página nueva.
 * Hoja corta de opciones como en iOS (no una pantalla de detalle).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsarFotoSheet(
    photos: List<Bitmap>,
    pageNumber: Int,
    nextPageNumber: Int,
    onDismiss: () -> Unit,
    onPick: (UsarFoto) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color.White,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp).width(40.dp).height(5.dp).background(Color(0xFFD9D9D1), CircleShape))
        },
    ) {
        UsarFotoContent(photos, pageNumber, nextPageNumber, onPick)
    }
}

@Composable
internal fun UsarFotoContent(
    photos: List<Bitmap>,
    pageNumber: Int,
    nextPageNumber: Int,
    onPick: (UsarFoto) -> Unit,
) {
    var choice by remember { mutableStateOf(UsarFoto.STICKER) }
    val many = photos.size > 1
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 20.dp)
            .navigationBarsPadding()
            .testTag("usarFoto"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            photos.firstOrNull()?.let { first ->
                val img = remember(first) { first.asImageBitmap() }
                Image(
                    img, contentDescription = "Foto elegida",
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            Column {
                Text(
                    if (many) "${photos.size} FOTOS ELEGIDAS" else "FOTO ELEGIDA",
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
                    color = BuddyColor.Terracota600,
                )
                Text(
                    if (many) "¿Cómo quieres usarlas?" else "¿Cómo quieres usarla?",
                    fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = BuddyColor.Verde900,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Option(choice == UsarFoto.STICKER, Icons.Filled.ContentCut, "Recortar como sticker",
                "Quitamos el fondo y queda solo la figura", isNew = true) { choice = UsarFoto.STICKER }
            Option(choice == UsarFoto.BACKGROUND, Icons.Outlined.Image, "Usar como fondo",
                "Reemplaza el fondo de esta página") { choice = UsarFoto.BACKGROUND }
            Option(choice == UsarFoto.FRAMED, Icons.Outlined.Collections, "Pegar encima con marco",
                "Como una foto impresa sobre el fondo") { choice = UsarFoto.FRAMED }
            Option(choice == UsarFoto.NEW_PAGE, Icons.Outlined.ContentCopy, "Nueva página",
                "La foto va sola, en la página $nextPageNumber") { choice = UsarFoto.NEW_PAGE }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(CircleShape)
                .background(BuddyColor.Verde900)
                .clickable { onPick(choice) }
                .testTag("usarFotoAgregar"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (choice == UsarFoto.NEW_PAGE) "Agregar como página $nextPageNumber" else "Agregar a la página $pageNumber",
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun Option(
    on: Boolean,
    icon: ImageVector,
    title: String,
    detail: String,
    isNew: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BuddyColor.Lienzo)
            .border(2.dp, if (on) BuddyColor.Verde900 else Color.Transparent, RoundedCornerShape(18.dp))
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(if (on) BuddyColor.Verde900 else Color(0xFFDEE6DB), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (on) Color.White else BuddyColor.Verde900, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900)
                if (isNew) {
                    Box(
                        Modifier.height(20.dp).background(Color(0xFFE88A4F), CircleShape).padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("NUEVO", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, lineHeight = 10.sp)
                    }
                }
            }
            Text(detail, fontSize = 12.sp, color = Color(0xFF546159))
        }
    }
}
