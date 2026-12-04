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
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.ui.graphics.graphicsLayer
import com.buddy.app.core.designsystem.BuddyColor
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
 *
 * Como iOS (tablero «Crear publicación · Elegir fotos», 1-2 Dic 2026): flash, «Siguiente»
 * con el número de fotos, miniaturas numeradas con «N de 10 fotos», estados claros sin
 * cámara o sin permiso, y aviso si una foto de la galería no se puede abrir.
 */
@Composable
fun PhotoCaptureScreen(maxCount: Int = 1, onDismiss: () -> Unit, onPick: (List<android.net.Uri>) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    fun hasPermission() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(hasPermission()) }
    var asked by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    // Varias fotos (Keyla, 28 Nov 2026, como iOS): la cámara sigue abierta, las fotos
    // tomadas y las de la galería se juntan en una tira y se terminan con «Siguiente».
    val continuous = maxCount > 1
    val shots = remember { mutableStateListOf<android.net.Uri>() }
    val remaining = maxOf(0, maxCount - shots.size)
    var confirmDiscard by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var loadingGallery by remember { mutableStateOf(false) }
    var galleryError by remember { mutableStateOf(false) }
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
    // Al volver de Ajustes con el permiso dado, la cámara se abre sin salir de la pantalla.
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME && !granted && hasPermission()) granted = true
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    // Fotos de la galería: se comprueba que se puedan abrir (pueden estar en la nube y
    // no bajar con señal débil). Si ninguna se abre, se avisa (iOS galleryError).
    fun received(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        loadingGallery = true
        scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { uris.filter { ctx.canOpenImage(it) } }
            loadingGallery = false
            if (ok.isEmpty()) { galleryError = true; return@launch }
            if (continuous) shots.addAll(ok.take(maxCount - shots.size)) else finish(ok)
        }
    }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) received(listOf(uri))
    }
    val multi = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxOf(2, maxCount))) { uris ->
        // La galería se suma a la tira; la cámara sigue abierta.
        received(uris)
    }
    fun openGallery() {
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (maxCount > 1) multi.launch(req) else single.launch(req)
    }
    val hasCamera = remember { ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val running = granted && hasCamera
    val denied = hasCamera && asked && !granted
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
    LaunchedEffect(flashOn) {
        controller.imageCaptureFlashMode = if (flashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }
    DisposableEffect(granted) {
        if (granted && hasCamera) controller.bindToLifecycle(owner)
        onDispose { controller.unbind() }
    }
    fun shoot() {
        if (!running || capturing || remaining == 0) return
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
    }

    Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { close() }
        // La ventana del diálogo quedaba bajo la barra de estado pero medía la pantalla entera:
        // el obturador y «Galería» se cortaban abajo. Pantalla completa de verdad, como iOS.
        val dialogView = LocalView.current
        SideEffect {
            (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { w ->
                w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                w.attributes = w.attributes.apply {
                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                        fitInsetsTypes = 0
                        layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else if (android.os.Build.VERSION.SDK_INT >= 28) {
                        layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (running) {
                AndroidView(factory = { c -> PreviewView(c).apply { this.controller = controller } }, modifier = Modifier.fillMaxSize())
            } else {
                Column(Modifier.align(Alignment.Center).padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.PhotoCamera, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(34.dp))
                    if (hasCamera && !asked) {
                        Text("Abriendo la cámara…", style = BuddyType.Footnote, color = Color.White.copy(alpha = 0.85f))
                    } else {
                        // Sin cámara o sin permiso: decirlo claro y dar la salida (iOS, Keyla 2 Dic 2026).
                        Text(if (denied) "Permite la cámara en Ajustes" else "Cámara no disponible",
                            style = BuddyType.Footnote, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                        Text(
                            if (denied) "Buddy necesita permiso para tomar fotos. También puedes elegir una de tu galería."
                            else "Elige una foto de tu galería.",
                            style = BuddyType.Footnote, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                        )
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (denied) {
                                Box(
                                    Modifier.height(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                                        .clickable {
                                            ctx.startActivity(android.content.Intent(
                                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                android.net.Uri.fromParts("package", ctx.packageName, null),
                                            ))
                                        }.padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text("Abrir Ajustes", style = BuddyType.Footnote, fontWeight = FontWeight.Bold, color = Color.White) }
                            }
                            Box(
                                Modifier.height(44.dp).clip(CircleShape).background(Color.White)
                                    .clickable { openGallery() }.padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("Elegir de Galería", style = BuddyType.Footnote, fontWeight = FontWeight.Bold, color = BuddyColor.Verde900) }
                        }
                    }
                }
            }

            Column(Modifier.fillMaxSize()) {
                // Arriba: cancelar · flash · «Siguiente» con el número de fotos.
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f))
                            .clickable { close() }.semantics { contentDescription = "Cancelar" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Close, null, tint = Color.White) }
                    Spacer(Modifier.weight(1f))
                    if (running) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f))
                                .clickable { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); flashOn = !flashOn }
                                .semantics { contentDescription = if (flashOn) "Flash encendido" else "Flash apagado" },
                            contentAlignment = Alignment.Center,
                        ) { Icon(if (flashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff, null, tint = Color.White) }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.height(44.dp).graphicsLayer { alpha = if (shots.isEmpty()) 0.45f else 1f }
                            .clip(CircleShape).background(Color.White)
                            .clickable(enabled = shots.isNotEmpty()) { finish() }
                            .semantics(mergeDescendants = true) { contentDescription = "Siguiente, ${shots.size} fotos" }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(if (continuous) "Siguiente" else "Listo", color = BuddyColor.Verde900, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        if (shots.isNotEmpty()) {
                            Box(Modifier.defaultMinSize(22.dp, 22.dp).background(BuddyColor.Verde900, CircleShape).padding(horizontal = 5.dp),
                                contentAlignment = Alignment.Center) {
                                Text("${shots.size}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 12.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (shots.isNotEmpty()) {
                    val strip = rememberScrollState()
                    LaunchedEffect(shots.size) { strip.animateScrollTo(strip.maxValue) }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(strip).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        shots.forEachIndexed { i, uri ->
                            key(uri) {
                                Box(Modifier.size(64.dp)) {
                                    AsyncImage(model = uri, contentDescription = "Foto ${i + 1}", contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).border(2.dp, Color.White, RoundedCornerShape(14.dp)))
                                    Box(Modifier.align(Alignment.TopStart).padding(4.dp).size(20.dp).background(BuddyColor.Verde900, CircleShape),
                                        contentAlignment = Alignment.Center) {
                                        Text("${i + 1}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, lineHeight = 11.sp)
                                    }
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.6f)).clickable { shots.remove(uri) }
                                            .semantics { contentDescription = "Quitar foto ${i + 1}" },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                                }
                            }
                        }
                        Text(
                            "${shots.size} de $maxCount fotos", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp,
                            style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 6f)),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
                // Abajo: Galería · obturador · cambiar de cámara.
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        Modifier.size(72.dp, 60.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.35f))
                            .clickable(enabled = remaining > 0) { openGallery() }.semantics { contentDescription = "Elegir de la galería" },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Text("Galería", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    val ready = running && !capturing && remaining > 0
                    val shown = if (running && remaining > 0) 1f else 0.4f
                    Box(
                        Modifier.size(78.dp).graphicsLayer { alpha = shown }.border(4.dp, Color.White, CircleShape)
                            .clip(CircleShape).clickable(enabled = ready) { shoot() }
                            .semantics { contentDescription = "Tomar foto" },
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.size(64.dp).background(Color.White, CircleShape)) }
                    Box(
                        Modifier.size(72.dp, 60.dp).graphicsLayer { alpha = if (running) 1f else 0.4f }
                            .clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.35f))
                            .clickable(enabled = running) {
                                controller.cameraSelector = if (controller.cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA)
                                    CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            }.semantics { contentDescription = "Cambiar de cámara" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Cameraswitch, null, tint = Color.White) }
                }
            }
            // Destello del obturador.
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value)))
            if (loadingGallery) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center).size(44.dp))
            }
            if (confirmDiscard) {
                AlertDialog(
                    onDismissRequest = { confirmDiscard = false },
                    containerColor = Color.White,
                    title = { Text(if (shots.size == 1) "¿Descartar la foto?" else "¿Descartar las ${shots.size} fotos?") },
                    confirmButton = { TextButton(onClick = { confirmDiscard = false; shots.clear(); onDismiss() }) { Text("Descartar", color = BuddyColor.ErrorRed) } },
                    dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Seguir tomando fotos") } },
                )
            }
            if (galleryError) {
                AlertDialog(
                    onDismissRequest = { galleryError = false },
                    containerColor = Color.White,
                    title = { Text("No pudimos abrir esa foto") },
                    text = { Text("Puede estar guardada en la nube y no se pudo descargar. Revisa tu conexión y prueba otra vez, o elige otra foto.") },
                    confirmButton = { TextButton(onClick = { galleryError = false; openGallery() }) { Text("Elegir otra", color = BuddyColor.Brand) } },
                    dismissButton = { TextButton(onClick = { galleryError = false }) { Text("Cerrar") } },
                )
            }
        }
    }
}

/** La foto se puede leer (solo sus medidas, sin abrirla entera). */
internal fun android.content.Context.canOpenImage(uri: android.net.Uri): Boolean = runCatching {
    contentResolver.openInputStream(uri)?.use { s ->
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeStream(s, null, o)
        o.outWidth > 0 && o.outHeight > 0
    } ?: false
}.getOrDefault(false)

/** Como un selector de fotos, pero abre la cámara con la galería en la misma
 *  pantalla. Devuelve la función que la abre. */
@Composable
fun rememberPhotoCapture(maxCount: Int = 1, onPick: (List<android.net.Uri>) -> Unit): () -> Unit {
    var open by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(onPick)
    if (open) PhotoCaptureScreen(maxCount, onDismiss = { open = false }) { latest(it) }
    return remember { { open = true } }
}
