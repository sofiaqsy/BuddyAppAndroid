package com.buddy.app.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.features.home.inicio.pressable

/**
 * Buscador en píldora blanca (iOS SearchPill): Conexiones, Guardados y Crear publicación.
 * [testTag] va en el campo de texto.
 */
@Composable
fun SearchPill(
    text: String,
    onText: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Row(modifier.fillMaxWidth().height(48.dp).background(Color.White, CircleShape).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BuddyIcon(BuddyIconName.Buscar, size = 18.dp, color = BuddyColor.InkMuted, duotone = false)
        Box(Modifier.weight(1f)) {
            val style = TextStyle(fontSize = 15.sp, color = BuddyColor.Verde900)
            if (text.isEmpty()) Text(placeholder, style = style.copy(color = BuddyColor.InkMuted), maxLines = 1)
            BasicTextField(text, onText, singleLine = true, textStyle = style, cursorBrush = SolidColor(BuddyColor.Verde900),
                           keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                           modifier = Modifier.fillMaxWidth().then(if (testTag != null) Modifier.testTag(testTag) else Modifier))
        }
        if (text.isNotEmpty()) {
            Box(Modifier.size(44.dp).pressable { onText("") }.semantics { contentDescription = "Borrar búsqueda" },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Cancel, null, tint = BuddyColor.InkMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}
