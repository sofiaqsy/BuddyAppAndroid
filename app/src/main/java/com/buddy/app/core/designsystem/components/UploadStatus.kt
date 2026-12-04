package com.buddy.app.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.buddy.app.core.designsystem.BuddyColor
import com.buddy.app.core.designsystem.BuddyType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Estado de la subida de fotos al publicar (iOS UploadStatus, Keyla 25 Nov 2026): en Villa
 * Rica el 3G/4G es lento y la persona tiene que saber que su foto se está subiendo, que
 * terminó, o que falló y puede reintentar sin volver a agregarla.
 */
object UploadStatus {
    sealed interface Phase {
        data object Hidden : Phase
        data class Uploading(val current: Int, val total: Int) : Phase
        data object Done : Phase
        data object Failed : Phase
    }

    var phase by mutableStateOf<Phase>(Phase.Hidden); private set

    /**
     * Sube cada vez que termina una subida o se publica algo nuevo (iOS uploadsFinished +
     * journeyPublished, 4 Dic 2026): Comunidad lo observa y recarga «Recientes» en silencio,
     * porque antes la publicación nueva no aparecía hasta volver a abrir la app.
     */
    var contentVersion by mutableIntStateOf(0); private set
    private var retry: (suspend () -> Unit)? = null
    private var total = 0
    private var hideJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun start(total: Int) {
        hideJob?.cancel()
        this.total = total
        phase = Phase.Uploading(1, total)
    }

    fun progress(current: Int) { phase = Phase.Uploading(current, maxOf(total, current)) }

    /** Solo avisa «listo» si se estaba mostrando la subida. */
    fun finished() {
        if (phase !is Phase.Uploading) return
        phase = Phase.Done
        contentVersion++
        hideJob?.cancel()
        hideJob = scope.launch { delay(3_000); phase = Phase.Hidden }
    }

    /** Una publicación quedó lista: avisa «listo» si se mostraba la subida y, con o sin
     *  fotos que subir, avisa a Comunidad que hay algo nuevo. */
    fun published() {
        if (phase is Phase.Uploading) finished() else contentVersion++
    }

    fun failed(retry: suspend () -> Unit) {
        hideJob?.cancel()
        this.retry = retry
        phase = Phase.Failed
    }

    fun tapRetry() {
        val r = retry ?: return
        retry = null
        phase = Phase.Uploading(1, maxOf(total, 1))
        scope.launch { r() }
    }

    fun dismiss() { hideJob?.cancel(); retry = null; phase = Phase.Hidden }
}

/** El aviso arriba de todas las pantallas (iOS UploadStatusBanner). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun UploadStatusBanner(modifier: Modifier = Modifier) {
    val phase = UploadStatus.phase
    AnimatedVisibility(
        visible = phase !is UploadStatus.Phase.Hidden,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .shadow(12.dp, RoundedCornerShape(16.dp))
                .background(BuddyColor.Surface, RoundedCornerShape(16.dp))
                .then(if (phase is UploadStatus.Phase.Failed) Modifier.combinedClickable(
                    onClick = {}, onDoubleClick = { UploadStatus.dismiss() }) else Modifier)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .testTag("uploadBanner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (phase) {
                is UploadStatus.Phase.Uploading -> {
                    CircularProgressIndicator(Modifier.size(22.dp), color = BuddyColor.Brand, strokeWidth = 2.5.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(if (phase.total > 1) "Subiendo foto ${phase.current} de ${phase.total}…" else "Subiendo tu foto…",
                             style = BuddyType.Headline, color = BuddyColor.Ink)
                        Text("Con señal lenta puede tardar un poco. Puedes seguir usando la app.",
                             style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                    }
                }
                UploadStatus.Phase.Done -> {
                    Icon(Icons.Filled.CheckCircle, null, tint = BuddyColor.Brand)
                    Text("Listo, tu publicación ya está arriba", style = BuddyType.Headline, color = BuddyColor.Ink)
                }
                UploadStatus.Phase.Failed -> {
                    Icon(Icons.Filled.WifiOff, null, tint = BuddyColor.ErrorRed)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("No se pudo subir la foto", style = BuddyType.Headline, color = BuddyColor.Ink)
                        Text("Revisa tu señal. Tus fotos siguen guardadas, no las agregues otra vez.",
                             style = BuddyType.Footnote, color = BuddyColor.InkMuted)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Reintentar", style = BuddyType.Headline, color = BuddyColor.Brand,
                         modifier = Modifier.clickable { UploadStatus.tapRetry() }.padding(vertical = 8.dp).testTag("uploadRetry"))
                }
                UploadStatus.Phase.Hidden -> {}
            }
        }
    }
}
