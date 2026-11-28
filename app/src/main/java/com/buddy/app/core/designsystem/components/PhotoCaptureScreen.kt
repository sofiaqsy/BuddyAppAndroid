package com.buddy.app.core.designsystem.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import android.view.HapticFeedbackConstants
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.buddy.app.core.designsystem.BuddyType
import java.io.File

/**
 * "Agregar foto" en toda la app (iOS PhotoCaptureView, 26 Nov 2026): la cámara se
 * abre sola y, en la misma pantalla, "Galería" para elegir fotos. Devuelve Uris
 * (de la cámara, un archivo en caché; de la galería, el del selector).
 */
@Composable
fun PhotoCaptureScreen(maxCount: Int = 1, onDismiss: () -> Unit, onPick: (List<android.net.Uri>) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    // Varias fotos (Keyla, 28 Nov 2026, como iOS): la cámara sigue abierta, las fotos
    // tomadas y las de la galería se juntan en una tira y se terminan con "Listo".
    val continuous = maxCount > 1
    val shots = remember { mutableStateListOf<android.net.Uri>() }
    val remaining = maxCount - shots.size
    var confirmDiscard by remember { mutableStateOf(false) }
    val view = LocalView.current
    val flash = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    fun finish(extra: List<android.net.Uri> = emptyList()) {
        val all = (shots + extra).take(maxCount)
        shots.clear()
        if (all.isNotEmpty()) onPick(all)
        onDismiss()
    }
    fun close() { if (shots.isEmpty()) onDismiss() else confirmDiscard = true }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { onPick(listOf(uri)); onDismiss() }
    }
    val multi = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxOf(2, maxCount))) { uris ->
        // La galería se suma a la tira; la cámara sigue abierta.
        if (uris.isNotEmpty()) shots.addAll(uris.take(maxCount - shots.size))
    }
    fun openGallery() {
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (maxCount > 1) multi.launch(req) else single.launch(req)
    }
    val hasCamera = remember { ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    // Sin cámara (o permiso negado), la galería se abre sola (iOS, Keyla 26 Nov 2026).
    LaunchedEffect(hasCamera, granted, asked) {
        if (!hasCamera || (asked && !granted)) openGallery()
    }
    val controller = remember {
        LifecycleCameraController(ctx).apply {
            setEnabledUseCases(LifecycleCameraController.IMAGE_CAPTURE)
            // Disparo rápido: prioriza la latencia del obturador.
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        }
    }
    DisposableEffect(granted) {
        if (granted && hasCamera) controller.bindToLifecycle(owner)
        onDispose { controller.unbind() }
    }

    Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { close() }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (granted && hasCamera) {
                AndroidView(factory = { c -> PreviewView(c).apply { this.controller = controller } }, modifier = Modifier.fillMaxSize())
            } else {
                Column(Modifier.align(Alignment.Center).padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.PhotoCamera, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(34.dp))
                    Text(
                        when {
                            !hasCamera -> "La cámara no está disponible. Elige una foto de tu galería."
                            asked -> "Buddy no tiene permiso para usar la cámara. Actívalo en Ajustes, o elige una foto de tu galería."
                            else -> "Abriendo la cámara…"
                        },
                        style = BuddyType.Footnote, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                    )
                }
            }
            Box(
                Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 40.dp).size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f))
                    .clickable { close() }.semantics { contentDescription = "Cerrar" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, null, tint = Color.White) }
            if (shots.isNotEmpty()) {
                Box(
                    Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 16.dp, top = 40.dp).height(44.dp)
                        .clip(RoundedCornerShape(50)).background(Color.White).clickable { finish() }
                        .padding(horizontal = 18.dp).semantics { contentDescription = "Listo, ${shots.size} fotos" },
                    contentAlignment = Alignment.Center,
                ) { Text("Listo (${shots.size})", color = Color(0xFF1F2A24), fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }

            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()) {
            if (shots.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    shots.forEach { uri ->
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))) {
                            AsyncImage(model = uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f)).clickable { shots.remove(uri) }
                                    .semantics { contentDescription = "Quitar foto" },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 56.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    Modifier.size(72.dp, 60.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.35f))
                        .clickable(enabled = remaining > 0) { openGallery() }.semantics { contentDescription = "Elegir de la galería" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, null, tint = Color.White)
                    Text("Galería", color = Color.White, fontSize = 12.sp)
                }
                val ready = granted && hasCamera && !capturing && remaining > 0
                Box(
                    Modifier.size(78.dp).border(4.dp, Color.White.copy(alpha = if (ready) 1f else 0.4f), CircleShape).padding(7.dp)
                        .clip(CircleShape).background(Color.White.copy(alpha = if (ready) 1f else 0.4f))
                        .clickable(enabled = ready) {
                            // Vibración y destello AL TOCAR, sin esperar a que se guarde (Keyla, 28 Nov 2026).
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            scope.launch { flash.snapTo(0.55f); flash.animateTo(0f, tween(180)) }
                            capturing = true
                            val file = File(ctx.cacheDir, "captura_${System.currentTimeMillis()}.jpg")
                            controller.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(),
                                ContextCompat.getMainExecutor(ctx),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                                        capturing = false
                                        val uri = android.net.Uri.fromFile(file)
                                        if (continuous) {
                                            shots.add(uri)
                                            if (shots.size >= maxCount) finish()
                                        } else { onPick(listOf(uri)); onDismiss() }
                                    }
                                    override fun onError(e: ImageCaptureException) { capturing = false }
                                })
                        }.semantics { contentDescription = "Tomar foto" },
                )
                Box(
                    Modifier.size(72.dp, 60.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.35f))
                        .clickable(enabled = granted && hasCamera) {
                            controller.cameraSelector = if (controller.cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA)
                                CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                        }.semantics { contentDescription = "Cambiar de cámara" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Cameraswitch, null, tint = Color.White.copy(alpha = if (granted && hasCamera) 1f else 0.4f)) }
            }
            }
            // Destello del obturador.
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value)))
            if (confirmDiscard) {
                AlertDialog(
                    onDismissRequest = { confirmDiscard = false },
                    containerColor = Color.White,
                    title = { Text(if (shots.size == 1) "¿Descartar la foto?" else "¿Descartar las ${shots.size} fotos?") },
                    confirmButton = { TextButton(onClick = { confirmDiscard = false; shots.clear(); onDismiss() }) { Text("Descartar", color = Color(0xFFC0392B)) } },
                    dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Seguir tomando fotos") } },
                )
            }
        }
    }
}

/** Como un selector de fotos, pero abre la cámara con la galería en la misma
 *  pantalla. Devuelve la función que la abre. */
@Composable
fun rememberPhotoCapture(maxCount: Int = 1, onPick: (List<android.net.Uri>) -> Unit): () -> Unit {
    var open by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(onPick)
    if (open) PhotoCaptureScreen(maxCount, onDismiss = { open = false }) { latest(it) }
    return remember { { open = true } }
}
