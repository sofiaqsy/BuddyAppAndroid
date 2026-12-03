package com.buddy.app.features.community

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyIconName
import com.buddy.app.core.designsystem.Spacing
import com.buddy.app.core.designsystem.components.BuddyIcon
import com.buddy.app.core.designsystem.components.CircleBackButton

/**
 * «Comunidad · Ciudad» (iOS CommunityCityView, Keyla 1 Dic 2026): portada con el nombre
 * y las fotos, «Lugares etiquetados» por los viajeros y «Fotos compartidas» en dos
 * columnas. Cada foto abre la Publicación.
 */
@Composable
fun CommunityCityScreen(
    route: CommunityNav.CityRoute,
    onClose: () -> Unit,
    onOpenProfile: (String, String?, String?) -> Unit,
) {
    val cover = route.journeys.firstNotNullOfOrNull { it.pageThumbs?.firstOrNull() ?: it.coverUrl }
    val photos = CommunityLogic.photoCount(route.journeys)
    val tagged = CommunityLogic.taggedPlaces(route.journeys)
    val half = (LocalConfiguration.current.screenWidthDp.dp - Spacing.edge * 2 - 12.dp) / 2
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(BuddyColor.Hueso).testTag("communityCity")) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottom + 40.dp)) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().height(260.dp + top).background(BuddyColor.Arena)) {
                    if (cover != null) AsyncImage(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.25f), 0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
                    Column(Modifier.align(Alignment.BottomStart).padding(start = Spacing.edge, end = Spacing.edge, bottom = 18.dp),
                           verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(route.name, fontSize = 32.sp, fontWeight = Heavy, color = Color.White, modifier = Modifier.semantics { heading() })
                        Text(CommunityLogic.photosText(photos), fontSize = 15.sp, color = Color.White.copy(alpha = 0.9f))
                    }
                }
            }
            if (tagged.isNotEmpty()) item(key = "tagged") {
                Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.edge), verticalAlignment = Alignment.Bottom) {
                        Text("Lugares etiquetados", fontSize = 18.sp, fontWeight = Heavy, color = BuddyColor.Verde900,
                             modifier = Modifier.weight(1f).semantics { heading() })
                        Text("Por los viajeros", fontSize = 13.sp, color = BuddyColor.InkMuted)
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = Spacing.edge), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(tagged) { name ->
                            Row(Modifier.background(Color.White, RoundedCornerShape(18.dp)).padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(40.dp).border(2.dp, BuddyColor.Terracotta, CircleShape), contentAlignment = Alignment.Center) {
                                    BuddyIcon(BuddyIconName.Distancia, size = 18.dp, duotone = false)
                                }
                                Text(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BuddyColor.Verde900)
                            }
                        }
                    }
                }
            }
            item(key = "photosTitle") {
                Text("Fotos compartidas", fontSize = 18.sp, fontWeight = Heavy, color = BuddyColor.Verde900,
                     modifier = Modifier.padding(start = Spacing.edge, end = Spacing.edge, top = 26.dp, bottom = 12.dp).semantics { heading() })
            }
            items(route.journeys.chunked(2), key = { "city-" + it.first().id }) { pair ->
                Row(Modifier.padding(horizontal = Spacing.edge).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { j ->
                        CompactTripCard(j, width = half, height = 220.dp, onOpen = { CommunityNav.openPost(j) }, onOpenProfile = onOpenProfile)
                    }
                }
            }
            item { Spacer(Modifier.width(1.dp)) }
        }
        CircleBackButton(onClose, Modifier.padding(start = 14.dp, top = top + 8.dp), label = "Volver a Comunidad")
    }
}
