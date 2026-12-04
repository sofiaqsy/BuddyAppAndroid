package com.buddy.app.features.trips.memoir

import android.graphics.ImageDecoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image as ImageIcon
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.buddy.app.core.designsystem.BuddyColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ActivePanel { NONE, EDGE, BORDER, LAYOUT, STICKERS }

/** Qué se hace con las fotos que vuelven de la cámara (iOS addMode). */
private enum class AddMode {
    /** Una foto por página: «+ Página», lienzo vacío, al empezar. */
    NEW_PAGES,
    /** «Foto»: primero se elige cómo usarla («¿Cómo quieres usarla?»). */
    ASK,
    /** «Fondo»: la primera es el fondo de esta página. */
    BACKGROUND,
}

// Colores exactos de iOS (DesignSystem.swift + AccentColor asset):
// Color.sand = Color.teal = brand #6E3B2D; Color.accent = sage #6F9885;
// Color.accentColor (stroke de selección) = asset #7A5C3A; .red = #FF3B30.
private val MemoirSand = Color(0xFF6E3B2D)
private val MemoirSelectionStroke = Color(0xFF7A5C3A)
private val MemoirSnapAccent = Color(0xFF6F9885)
private val MemoirRed = Color(0xFFFF3B30)

/** Paleta de bordes — espejo de memoirBorderPalette (iOS). */
private val borderPalette: List<Pair<String, Long>> = listOf(
    "Blanco" to 0xFFFFFFFF, "Negro" to 0xFF000000,
    "Crema" to 0xFFFAF2E0, "Azul" to 0xFF8CCCFF,
    "Rosa" to 0xFFFFB8C4, "Menta" to 0xFFB3F2CC, "Arena" to 0xFFEDD9AD,
)

/**
 * Editor de página — port de TripCanvasEditorView (iOS):
 * lienzo screenWidth×480dp sobre letterbox oscuro, gestos drag/pinch/rotate
 * con guías de snap + háptica, columna de herramientas, píldora inferior,
 * paneles de bordes/marcos/layouts, cámara y galería.
 */
@Composable
fun TripCanvasEditor(
    book: TripBookState,
    /**
     * El editor se abrió para documentar un LUGAR recomendado, no una página
     * más de un trip.
     *
     * Guardar no alcanza ahí: la foto tiene que quedar publicada o el lugar no
     * la muestra. El botón cambia de nombre porque cambia lo que hace — decir
     * "Guardar" y además publicar sería mentir sobre el alcance de ese toque.
     */
    publicaAlGuardar: Boolean = false,
    /** Trip en curso (Keyla, 28 Nov 2026): el editor es la pantalla del trip —
     *  "Guardar" deja el borrador y "Publicar" (con confirmación) publica. */
    onPublishTrip: (() -> Unit)? = null,
    /** Abrir la cámara al entrar si la página está vacía. */
    autoOpenCamera: Boolean = false,
    /** Sin sesión verificada: antes de publicar, iniciar sesión. */
    signInBeforePublish: Boolean = false,
    onSignIn: () -> Unit = {},
    /** Borrador: al confirmar se elige el lugar (Keyla, 28 Nov 2026). */
    onChoosePlace: (() -> Unit)? = null,
    /** Nuevo trip sin fotos: la cámara (con galería) es lo primero que se ve; cerrarla
     *  sin fotos cierra todo, con fotos queda el editor (iOS cameraFirst, 1 Dic 2026). */
    cameraFirst: Boolean = false,
) {
    val canvas = book.editingCanvas
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    // Página retrato como iOS: lienzo LÓGICO de máx 390dp (iPhone) × 480.
    // Las coordenadas de los items viven en ese espacio lógico (independiente
    // del dispositivo); en pantallas grandes el lienzo se ESCALA visualmente
    // para llenar el ancho manteniendo la proporción — responsive sin romper
    // las coordenadas guardadas.
    val conf = LocalConfiguration.current
    val pageW = MemoirPage.width(conf.screenWidthDp.toFloat())
    val pageH = MemoirPage.HEIGHT_DP
    canvas.canvasW = pageW
    canvas.canvasH = pageH
    // Como iOS: barra arriba (52 + 44) y la foto 16 más abajo; abajo la tira, las
    // herramientas y «Siguiente». La página se achica solo si no cabe entre ambas.
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val canvasTop = topInset + 8.dp + 44.dp + 16.dp

    var activePanel by remember { mutableStateOf(ActivePanel.NONE) }
    var addMode by remember { mutableStateOf(AddMode.NEW_PAGES) }
    // Fotos de «Foto» esperando la respuesta de «¿Cómo quieres usarla?».
    var pendingPhotos by remember { mutableStateOf<List<android.graphics.Bitmap>?>(null) }
    var showTextTool by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    var confirmDeletePage by remember { mutableStateOf(false) }
    var showPublishConfirm by remember { mutableStateOf(false) }
    var showNothingToPublish by remember { mutableStateOf(false) }
    var showSignIn by remember { mutableStateOf(false) }
    // Al terminar de iniciar sesión, seguir con la confirmación de publicar.
    androidx.compose.runtime.LaunchedEffect(signInBeforePublish) {
        if (!signInBeforePublish && showSignIn) {
            showSignIn = false
            if (onChoosePlace != null) onChoosePlace() else showPublishConfirm = true
        }
    }
    var showFreeCrop by remember { mutableStateOf(false) }

    // Espejo de onChange(vm.selectedItemId): deselección → cerrar panel
    androidx.compose.runtime.LaunchedEffect(canvas.selectedItemId) {
        if (canvas.selectedItemId == null) activePanel = ActivePanel.NONE
    }

    // Fotos de la cámara o la galería (hasta 10, como iOS), según el modo con que se abrió.
    fun addPicked(uris: List<android.net.Uri>, mode: AddMode) {
        if (uris.isEmpty()) return
        scope.launch {
            val bitmaps = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val bmp = if (Build.VERSION.SDK_INT >= 28) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                                // Decodificar ya reducida (Keyla, 28 Nov 2026): no abrir la foto completa.
                                val longest = maxOf(info.size.width, info.size.height)
                                if (longest > CanvasState.MAX_IMAGE_PX) {
                                    val k = CanvasState.MAX_IMAGE_PX.toFloat() / longest
                                    d.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
                                }
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            android.provider.MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                        BitmapEffects.limitedToMaxDimension(bmp, CanvasState.MAX_IMAGE_PX)
                    }.getOrNull()
                }
            }
            if (bitmaps.isEmpty()) {
                // Se eligieron fotos pero ninguna se pudo leer: decirlo, nunca callar.
                book.editingCanvas.errorMessage = "No pudimos abrir esas fotos. Prueba con otras."
                return@launch
            }
            when (mode) {
                AddMode.ASK -> pendingPhotos = bitmaps
                AddMode.BACKGROUND -> {
                    val target = book.editingCanvas
                    target.canvasW = pageW; target.canvasH = pageH
                    target.setBackgroundPhoto(bitmaps[0])
                    bitmaps.drop(1).forEach { target.addPhoto(it, fill = false) }
                }
                AddMode.NEW_PAGES -> bitmaps.forEachIndexed { i, bmp ->
                    // Una foto por página: la primera va a la página actual si está vacía;
                    // cada otra, a una página nueva (iOS .newPages).
                    val cur = book.editingCanvas
                    if (!(i == 0 && cur.items.isEmpty() && !cur.hasPhotoBackground)) book.addPage()
                    val target = book.editingCanvas
                    target.canvasW = pageW; target.canvasH = pageH
                    target.addPhoto(bmp)
                }
            }
        }
    }
    val photoPicker = com.buddy.app.core.designsystem.components.rememberPhotoCapture(CanvasState.MAX_ITEMS) { uris ->
        val mode = addMode
        addMode = AddMode.NEW_PAGES
        addPicked(uris, mode)
    }
    var cameraFirstOpen by remember { mutableStateOf(cameraFirst) }
    if (cameraFirstOpen) {
        com.buddy.app.core.designsystem.components.PhotoCaptureScreen(
            maxCount = CanvasState.MAX_ITEMS,
            onDismiss = {
                // Sin fotos: cerrar todo. Con fotos (onPick ya lo apagó): queda el editor.
                if (cameraFirstOpen) { cameraFirstOpen = false; book.exitEdit(pageW, pageH) }
            },
        ) { uris ->
            cameraFirstOpen = false
            addPicked(uris, AddMode.NEW_PAGES)
        }
    }
    androidx.compose.runtime.LaunchedEffect(autoOpenCamera) {
        if (autoOpenCamera && canvas.items.isEmpty()) {
            kotlinx.coroutines.delay(450)
            if (canvas.items.isEmpty()) { addMode = AddMode.NEW_PAGES; photoPicker() }
        }
    }
    // Cámara a resolución completa — espejo de UIImagePickerController(.camera)
    // con originalImage (TakePicturePreview solo devuelve un thumbnail).
    var cameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { ok ->
        val uri = cameraUri
        if (ok && uri != null) {
            scope.launch {
                // Mismo camino que la galería: ImageDecoder solo existe desde
                // Android 9 (API 28) y minSdk es 26 — en Android 8 la foto de la
                // cámara fallaba en silencio. Y el tope de tamaño: una foto de
                // cámara a resolución completa podía agotar la memoria del editor.
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = if (Build.VERSION.SDK_INT >= 28) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
                                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            android.provider.MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                        BitmapEffects.limitedToMaxDimension(raw, CanvasState.MAX_IMAGE_PX)
                    }.getOrNull()
                }
                if (bmp != null) canvas.addPhoto(bmp)
            }
        }
    }
    fun launchCamera() {
        val dir = java.io.File(context.cacheDir, "camera").apply { mkdirs() }
        val file = java.io.File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file,
        )
        cameraUri = uri
        cameraLauncher.launch(uri)
    }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF141414))) {
        // Tira 56 + herramientas ~58 + «Siguiente» 52 + espacios: lo que queda arriba es de la página.
        val bottomStack = 56.dp + 58.dp + 52.dp + 12.dp * 3 + 12.dp + bottomInset
        val visualScale = minOf(maxWidth.value / pageW, (maxHeight - canvasTop - bottomStack).value / pageH)
            .coerceAtLeast(0.5f)

        // ── Lienzo (lógico 390×480, escalado visualmente) bajo la barra superior ──
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = canvasTop)
                .width(pageW.dp)
                .height(pageH.dp)
                .graphicsLayer {
                    scaleX = visualScale
                    scaleY = visualScale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .clip(RoundedCornerShape(0.dp))
                .background(Color(MemoirPersistence.rgbaToArgb(canvas.backgroundRGBA))),
        ) {
            // Capa de fondo: tap = deseleccionar. Es un hijo (no el padre) para
            // que los taps sobre items no lleguen aquí — solo el lienzo vacío.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures {
                            canvas.selectedItemId = null
                            activePanel = ActivePanel.NONE
                        }
                    },
            )
            // Fondo: la franja de Buddy con velo blanco, o la foto del viajero tal cual (iOS).
            canvas.backgroundBitmap?.let { bg ->
                Image(
                    bitmap = bg.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                )
                if (!canvas.hasPhotoBackground) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.55f)))
            }

            // key(item.id): identidad por item, como el ForEach(id:) de iOS.
            // Sin esto, al subir un item de capa la lista reordenada reasigna
            // items por posición y REINICIA los pointerInput en pleno gesto —
            // el drag siguiente se "traga" el primer intento.
            canvas.sortedItems.forEachIndexed { stackIndex, item ->
                androidx.compose.runtime.key(item.id) {
                    CanvasItemView(
                        item = item,
                        isSelected = canvas.selectedItemId == item.id,
                        stackIndex = stackIndex,
                        canvas = canvas,
                        onGestureEnd = { canvas.snapGuides = emptySet() },
                        onSnap = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    )
                }
            }

            // Guías de snap — Color.accent (sage) 0.55, fade easeInOut 0.1s como iOS
            val vGuideAlpha by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (SnapGuide.verticalCenter in canvas.snapGuides) 0.55f else 0f,
                animationSpec = androidx.compose.animation.core.tween(100),
                label = "vGuide",
            )
            val hGuideAlpha by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (SnapGuide.horizontalCenter in canvas.snapGuides) 0.55f else 0f,
                animationSpec = androidx.compose.animation.core.tween(100),
                label = "hGuide",
            )
            Canvas(Modifier.fillMaxSize().zIndex(999f)) {
                if (vGuideAlpha > 0f) {
                    drawLine(
                        MemoirSnapAccent.copy(alpha = vGuideAlpha),
                        Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.dp.toPx(),
                    )
                }
                if (hGuideAlpha > 0f) {
                    drawLine(
                        MemoirSnapAccent.copy(alpha = hGuideAlpha),
                        Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx(),
                    )
                }
            }

            // Marca «Fondo»: la foto de atrás es un fondo, no una foto más (iOS).
            if (canvas.hasPhotoBackground) {
                Row(
                    Modifier
                        .align(Alignment.BottomStart)
                        .zIndex(1000f)
                        .padding(10.dp)
                        .height(26.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 10.dp)
                        .testTag("fondoBadge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.size(9.dp).border(1.5.dp, Color.White, RoundedCornerShape(2.dp)))
                    Text("Fondo", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Lienzo vacío: invitación directa
            if (canvas.items.isEmpty() && !canvas.hasPhotoBackground && !canvas.isProcessing) {
                // Icono 34 light + teal (=brand), texto callout inkMuted — como iOS
                Column(
                    Modifier
                        .fillMaxSize()
                        .clickable { addMode = AddMode.NEW_PAGES; photoPicker() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Filled.AddPhotoAlternate, contentDescription = null,
                        Modifier.size(34.dp), tint = BuddyColor.Brand,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Toca para agregar tus fotos", color = BuddyColor.InkMuted, fontSize = 16.sp)
                }
            }
        }

        // ── Barra superior: volver · «Página 1 de 2» · Deshacer (iOS) ────────
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = topInset + 8.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DarkCircleButton("Volver a elegir fotos", onClick = {
                activePanel = ActivePanel.NONE
                book.exitEdit(pageW, pageH)
            }) {
                com.buddy.app.core.designsystem.components.BuddyIcon(
                    com.buddy.app.core.designsystem.BuddyIconName.Atras, size = 20.dp, color = Color.White, duotone = false,
                )
            }
            Text(
                "Página ${book.currentPageIndex + 1} de ${max(1, book.pages.size)}",
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f).testTag("editorPageTitle"),
            )
            DarkCircleButton("Deshacer", enabled = canvas.canUndo, onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                canvas.undo()
            }) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo, contentDescription = null,
                    tint = Color.White.copy(alpha = if (canvas.canUndo) 1f else 0.35f), modifier = Modifier.size(20.dp),
                )
            }
        }

        // ── Columna de herramientas (item seleccionado) ──────────────────────
        // Transición: entra/sale por la derecha con fade — spring(0.32, 0.8) en iOS
        androidx.compose.animation.AnimatedVisibility(
            visible = canvas.selectedItemId != null,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, bottom = 110.dp),
            enter = androidx.compose.animation.slideInHorizontally(
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f),
            ) { it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutHorizontally(
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f),
            ) { it } + androidx.compose.animation.fadeOut(),
        ) {
            val selected = canvas.selectedItem
            Column(
                Modifier
                    .shadow(12.dp, RoundedCornerShape(24.dp), clip = false)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF292929).copy(alpha = 0.96f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Orden de iOS: Copiar · Silueta/Foto · Recortar · Marco · Fondo · Bordes · Borrar.
                if (selected != null) {
                    ToolButton(Icons.Filled.CopyAll, "Copiar") { canvas.duplicateItem(selected.id) }
                    if (selected.isSticker) {
                        ToolButton(Icons.Filled.ImageIcon, "Foto") {
                            activePanel = ActivePanel.NONE
                            canvas.revertToPhoto(selected.id)
                        }
                    } else {
                        ToolButton(Icons.Filled.ContentCut, "Silueta") {
                            activePanel = ActivePanel.NONE
                            scope.launch { canvas.makeSticker(selected.id) }
                        }
                        ToolButton(Icons.Filled.Crop, "Recortar") {
                            activePanel = ActivePanel.NONE
                            showFreeCrop = true
                        }
                        ToolButton(Icons.Filled.CropSquare, "Marco", active = activePanel == ActivePanel.BORDER) {
                            activePanel = if (activePanel == ActivePanel.BORDER) ActivePanel.NONE else ActivePanel.BORDER
                        }
                        ToolButton(Icons.Filled.Wallpaper, "Fondo") {
                            canvas.useAsBackground(selected.id)
                            activePanel = ActivePanel.NONE
                        }
                        ToolButton(Icons.Filled.RoundedCorner, "Bordes", active = activePanel == ActivePanel.EDGE) {
                            activePanel = if (activePanel == ActivePanel.EDGE) ActivePanel.NONE else ActivePanel.EDGE
                        }
                    }
                    ToolDivider()
                    ToolButton(Icons.Filled.Delete, "Borrar", tint = MemoirRed) {
                        canvas.deleteItem(selected.id)
                        activePanel = ActivePanel.NONE
                    }
                }
            }
        }

        // ── Paneles · tira «PÁGINAS» · herramientas · «Siguiente» (iOS) ──────
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = bottomInset + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Panel activo: entra/sale por abajo con fade — spring(0.35, 0.78) en iOS.
            // lastPanel conserva el contenido durante la animación de salida.
            var lastPanel by remember { mutableStateOf(ActivePanel.EDGE) }
            if (activePanel != ActivePanel.NONE) lastPanel = activePanel
            androidx.compose.animation.AnimatedVisibility(
                visible = activePanel != ActivePanel.NONE,
                enter = androidx.compose.animation.slideInVertically(
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 320f),
                ) { it } + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.slideOutVertically(
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 320f),
                ) { it } + androidx.compose.animation.fadeOut(),
            ) {
                when (lastPanel) {
                    ActivePanel.EDGE -> EdgePanel(canvas) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                    ActivePanel.BORDER -> BorderPanel(canvas, scope) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                    ActivePanel.LAYOUT -> LayoutPanel(canvas) {
                        haptic.performHapticFeedbackType()
                        activePanel = ActivePanel.NONE
                    }
                    ActivePanel.STICKERS -> StickerPanel { bmp ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        canvas.addStickerImage(bmp)
                        activePanel = ActivePanel.NONE
                    }
                    ActivePanel.NONE -> {}
                }
            }

            PageStrip(
                book = book, pageW = pageW, pageH = pageH,
                onSelect = { i -> activePanel = ActivePanel.NONE; book.goToPage(i) },
                onAskRemove = { i -> activePanel = ActivePanel.NONE; book.goToPage(i); confirmDeletePage = true },
                onAddPage = { activePanel = ActivePanel.NONE; addMode = AddMode.NEW_PAGES; photoPicker() },
            )

            // Agregar a esta página. Lo que se hace con UNA capa vive en la columna derecha.
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                fun tap(action: () -> Unit) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); action() }
                ToolTab(Icons.Outlined.Image, "Fondo", on = false) {
                    tap { activePanel = ActivePanel.NONE; addMode = AddMode.BACKGROUND; photoPicker() }
                }
                ToolTab(Icons.Filled.AddPhotoAlternate, "Foto", on = false) {
                    tap { activePanel = ActivePanel.NONE; addMode = AddMode.ASK; photoPicker() }
                }
                ToolTab(Icons.Outlined.EmojiEmotions, "Stickers", on = activePanel == ActivePanel.STICKERS) {
                    tap { activePanel = if (activePanel == ActivePanel.STICKERS) ActivePanel.NONE else ActivePanel.STICKERS }
                }
                ToolTab(Icons.Filled.TextFields, "Texto", on = false) {
                    tap { activePanel = ActivePanel.NONE; showTextTool = true }
                }
                ToolTab(Icons.Filled.GridView, "Collage", on = activePanel == ActivePanel.LAYOUT) {
                    tap {
                        if (canvas.items.isNotEmpty()) {
                            activePanel = if (activePanel == ActivePanel.LAYOUT) ActivePanel.NONE else ActivePanel.LAYOUT
                        }
                    }
                }
            }

            // «Siguiente» → paso 3 (borrador). En los otros modos guarda o publica, como antes.
            val isTrip = onPublishTrip != null
            Row(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable {
                        activePanel = ActivePanel.NONE
                        if (isTrip) {
                            val hasContent = canvas.items.isNotEmpty() || canvas.hasPhotoBackground || book.pages.any {
                                it.itemSnapshots.isNotEmpty() || it.backgroundImageFile?.startsWith("bg_strip_") == false
                            }
                            if (!hasContent) showNothingToPublish = true
                            else if (signInBeforePublish) showSignIn = true
                            else if (onChoosePlace != null) onChoosePlace()
                            else showPublishConfirm = true
                        } else book.exitEdit(pageW, pageH)
                    }
                    .testTag("editorNext"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isTrip) "Siguiente" else if (publicaAlGuardar) "Publicar" else "Guardar",
                    color = BuddyColor.Verde900, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (isTrip) Icons.AutoMirrored.Filled.ArrowForward else Icons.Filled.Check,
                    contentDescription = null, tint = BuddyColor.Verde900, modifier = Modifier.size(18.dp),
                )
            }
        }

        if (showPublishConfirm) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showPublishConfirm = false },
                containerColor = Color.White,
                title = { Text("¿Publicar ahora?") },
                text = { Text("Tus fotos se verán en tu perfil y en Comunidad.") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = {
                    showPublishConfirm = false
                    if (onChoosePlace != null) onChoosePlace() else { book.exitEdit(pageW, pageH); onPublishTrip?.invoke() }
                }) { Text("Publicar", color = BuddyColor.Brand) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { showPublishConfirm = false }) { Text("Seguir editando") } },
            )
        }
        if (showSignIn) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showSignIn = false },
                containerColor = Color.White,
                title = { Text("Publica tu trip") },
                text = { Text("Inicia sesión para que la comunidad sepa quién comparte este trip. Tus fotos siguen guardadas.") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = onSignIn) { Text("Continuar con Google", color = BuddyColor.Brand) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { showSignIn = false }) { Text("Ahora no") } },
            )
        }
        if (showNothingToPublish) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showNothingToPublish = false },
                containerColor = Color.White,
                title = { Text("Agrega al menos una foto") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { showNothingToPublish = false; addMode = AddMode.NEW_PAGES; photoPicker() }) { Text("Agregar fotos", color = BuddyColor.Brand) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { showNothingToPublish = false }) { Text("Cerrar") } },
            )
        }
        // ── Overlays — dims exactos de iOS (0.45/28/20 vs 0.55/32/22) ───────
        if (canvas.isProcessing) ProcessingOverlay("Recortando sujeto…", scrim = 0.45f, boxPadding = 28.dp, corner = 20.dp)
        if (book.isLoadingPage) ProcessingOverlay("Cargando portada…", scrim = 0.55f, boxPadding = 32.dp, corner = 22.dp)

        canvas.errorMessage?.let { msg ->
            AlertDialog(
                onDismissRequest = { canvas.errorMessage = null },
                containerColor = Color.White,
                title = { Text("Aviso") },
                text = { Text(msg) },
                confirmButton = {
                    TextButton(onClick = { canvas.errorMessage = null }) { Text("Entendido", color = BuddyColor.Brand) }
                },
            )
        }
        if (confirmDeletePage) {
            AlertDialog(
                onDismissRequest = { confirmDeletePage = false },
                containerColor = Color.White,
                title = { Text("¿Quitar esta página?") },
                text = { Text("Se quita de esta publicación. Tus fotos de la galería no cambian.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDeletePage = false
                        activePanel = ActivePanel.NONE
                        if (book.pages.size > 1) book.removePageInEditor(book.currentPageIndex)
                        else book.editingCanvas.removeAllItems()
                    }) { Text("Quitar página", color = BuddyColor.ErrorRed) }
                },
                dismissButton = { TextButton(onClick = { confirmDeletePage = false }) { Text("Cancelar") } },
            )
        }
        pendingPhotos?.let { photos ->
            UsarFotoSheet(
                photos = photos,
                pageNumber = book.currentPageIndex + 1,
                nextPageNumber = book.pages.size + 1,
                onDismiss = { pendingPhotos = null },
            ) { choice ->
                pendingPhotos = null
                val target = book.editingCanvas
                target.canvasW = pageW; target.canvasH = pageH
                when (choice) {
                    UsarFoto.STICKER -> photos.forEach { img ->
                        target.addPhoto(img, fill = false)
                        target.items.lastOrNull()?.id?.let { id -> scope.launch { target.makeSticker(id) } }
                    }
                    UsarFoto.BACKGROUND -> {
                        target.setBackgroundPhoto(photos[0])
                        photos.drop(1).forEach { target.addFramedPhoto(it) }
                    }
                    UsarFoto.FRAMED -> photos.forEach { target.addFramedPhoto(it) }
                    UsarFoto.NEW_PAGE -> photos.forEach { img ->
                        book.addPage()
                        val page = book.editingCanvas
                        page.canvasW = pageW; page.canvasH = pageH
                        page.addPhoto(img)
                    }
                }
            }
        }
        if (showTextTool) {
            AlertDialog(
                onDismissRequest = { showTextTool = false; textDraft = "" },
                containerColor = Color.White,
                title = { Text("Texto") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Se agrega como sticker sobre la página.")
                        androidx.compose.material3.OutlinedTextField(
                            textDraft, { textDraft = it }, singleLine = true,
                            placeholder = { Text("Escribe aquí") },
                            modifier = Modifier.fillMaxWidth().testTag("textoSticker"),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val t = textDraft.trim()
                        if (t.isNotEmpty()) book.editingCanvas.addStickerImage(TextSticker.render(t.uppercase()))
                        textDraft = ""; showTextTool = false
                    }) { Text("Agregar", color = BuddyColor.Brand) }
                },
                dismissButton = { TextButton(onClick = { showTextTool = false; textDraft = "" }) { Text("Cancelar") } },
            )
        }
    }

    // ── FreeCrop fullscreen ──────────────────────────────────────────────────
    if (showFreeCrop) {
        val sel = canvas.selectedItem
        if (sel != null && !sel.isSticker) {
            FreeCropScreen(
                image = sel.bitmap,
                original = sel.originalBitmap,
                onCancel = { showFreeCrop = false },
                onApply = { cropped ->
                    canvas.setCroppedImage(sel.id, cropped)
                    showFreeCrop = false
                },
            )
        } else showFreeCrop = false
    }
}

// Pequeño helper para no repetir el import del tipo de háptica en LayoutPanel
private fun androidx.compose.ui.hapticfeedback.HapticFeedback.performHapticFeedbackType() {
    performHapticFeedback(HapticFeedbackType.LongPress)
}

// ── Item del lienzo ──────────────────────────────────────────────────────────

/**
 * Port de CanvasItemView: base 180dp de ancho, escala/rotación con
 * graphicsLayer, drag+pinch+rotate simultáneos, botón X a tamaño constante.
 * El pan llega en coordenadas locales del layer: se rota y escala para
 * convertirlo al espacio del lienzo antes del snap.
 */
@Composable
private fun CanvasItemView(
    item: CollageItem,
    isSelected: Boolean,
    stackIndex: Int,
    canvas: CanvasState,
    onGestureEnd: () -> Unit,
    onSnap: () -> Unit,
) {
    val density = LocalDensity.current
    val displayBmp = if (item.isSticker) (item.cachedBorderedBitmap ?: item.bitmap) else item.bitmap
    val wDp = CanvasState.BASE_WIDTH_DP
    val hDp = wDp * displayBmp.height / max(displayBmp.width, 1)
    val rotationDeg = Math.toDegrees(item.rotationRad.toDouble()).toFloat()

    Box(
        Modifier
            .zIndex(stackIndex.toFloat())
            .offset {
                IntOffset(
                    with(density) { (item.x - wDp / 2).dp.roundToPx() },
                    with(density) { (item.y - hDp / 2).dp.roundToPx() },
                )
            }
            .width(wDp.dp)
            .height(hDp.dp)
            .graphicsLayer {
                scaleX = item.scale
                scaleY = item.scale
                rotationZ = rotationDeg
                transformOrigin = TransformOrigin.Center
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown()
                    // Espejo de iOS: DragGesture(minimumDistance: 2) — el drag no
                    // arranca hasta mover 2pt; un tap limpio selecciona y sube de
                    // capa (selectAndBringToFront); un drag solo selecciona al final.
                    val minDragPx = 2.dp.toPx()
                    var transforming = false
                    var pendingPan = Offset.Zero
                    // Posición CRUDA acumulada del gesto — como el dragDelta de
                    // iOS: el snap se calcula sobre esta, no sobre la snapeada.
                    var rawX = 0f
                    var rawY = 0f
                    var rawInit = false
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) break
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        val rot = event.calculateRotation()
                        pendingPan += pan
                        val multiTouch = event.changes.count { it.pressed } > 1
                        if (!transforming &&
                            (multiTouch || zoom != 1f || rot != 0f || pendingPan.getDistance() > minDragPx)
                        ) {
                            transforming = true
                        }
                        if (transforming && (pendingPan != Offset.Zero || zoom != 1f || rot != 0f)) {
                            val current = canvas.items.firstOrNull { it.id == item.id } ?: break
                            if (!rawInit) { rawX = current.x; rawY = current.y; rawInit = true }
                            // pan local (px) → dp → espacio del lienzo (rotar + escalar)
                            val panDpX = pendingPan.x / density.density
                            val panDpY = pendingPan.y / density.density
                            val cosR = cos(current.rotationRad)
                            val sinR = sin(current.rotationRad)
                            rawX += (panDpX * cosR - panDpY * sinR) * current.scale
                            rawY += (panDpX * sinR + panDpY * cosR) * current.scale
                            pendingPan = Offset.Zero
                            val guidesBefore = canvas.snapGuides
                            canvas.applyTransform(item.id, rawX, rawY, zoom, Math.toRadians(rot.toDouble()).toFloat())
                            // Háptica al ENTRAR a una guía (rigid impact en iOS)
                            if (canvas.snapGuides != guidesBefore && canvas.snapGuides.isNotEmpty()) onSnap()
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    }
                    if (transforming) {
                        canvas.selectedItemId = item.id   // drag end: solo selección
                        onGestureEnd()
                    } else {
                        canvas.selectAndBringToFront(item.id)   // tap: selección + al frente
                    }
                }
            },
    ) {
        val edge = if (item.isSticker) PhotoEdgeShape.none else item.edgeShape
        val shape = EdgeShape(edge)

        Image(
            bitmap = displayBmp.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
            contentScale = ContentScale.FillBounds,
        )
        // Borde de foto: stroke del mismo shape (los stickers usan pre-render)
        if (!item.isSticker && item.borderWidth > 0) {
            Canvas(Modifier.fillMaxSize()) {
                drawPath(edgePath(edge, Size(size.width, size.height)), Color(item.borderArgb), style = Stroke(item.borderWidth.dp.toPx()))
            }
        }
        if (isSelected) {
            // Stroke de selección — Color.accentColor del asset (#7A5C3A), 2.5pt
            Canvas(Modifier.fillMaxSize()) {
                drawPath(edgePath(edge, Size(size.width, size.height)), MemoirSelectionStroke, style = Stroke(2.5.dp.toPx()))
            }
            // Botón eliminar — xmark.circle.fill .title2 (22pt) blanco/rojo,
            // tamaño visual constante (contra-escala) y DENTRO de la esquina (-2, +2)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer {
                        val inv = 1f / max(item.scale, 0.01f)
                        scaleX = inv; scaleY = inv
                        transformOrigin = TransformOrigin(1f, 0f)
                        translationX = with(density) { (-2).dp.toPx() } * inv
                        translationY = with(density) { 2.dp.toPx() } * inv
                    }
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { canvas.deleteItem(item.id) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Cancel, contentDescription = "Eliminar", tint = MemoirRed, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

// ── Paneles ──────────────────────────────────────────────────────────────────

@Composable
private fun EdgePanel(canvas: CanvasState, onHaptic: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 12.dp)
            .height(72.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoEdgeShape.entries.forEach { shape ->
            val isActive = canvas.selectedItem?.edgeShape == shape
            Column(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) Color.White else Color.White.copy(alpha = 0.12f))
                    .clickable {
                        canvas.selectedItemId?.let { canvas.setEdgeShape(shape, it); onHaptic() }
                    }
                    .size(width = 56.dp, height = 56.dp)
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Canvas(Modifier.size(width = 36.dp, height = 28.dp)) {
                    val p = edgePath(shape, Size(size.width, size.height))
                    drawPath(p, Color.White.copy(alpha = if (isActive) 0.9f else 0.5f))
                }
                Spacer(Modifier.height(4.dp))
                Text(shape.label, fontSize = 9.sp, color = if (isActive) Color.Black else Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun BorderPanel(canvas: CanvasState, scope: kotlinx.coroutines.CoroutineScope, onHaptic: () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0f, 7f, 14f, 25f).forEach { w ->
                val isActive = canvas.selectedItem?.borderWidth == w
                Box(
                    Modifier
                        .size(width = 52.dp, height = 32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) Color.White else Color.White.copy(alpha = 0.12f))
                        .clickable {
                            canvas.selectedItemId?.let { id ->
                                val col = canvas.selectedItem?.borderArgb ?: 0xFFFFFFFF
                                scope.launch { canvas.setBorder(w, col, id) }
                                onHaptic()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (w == 0f) "Off" else "${w.toInt()}pt",
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = if (isActive) Color.Black else Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        }
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            borderPalette.forEach { (_, argb) ->
                val isActive = canvas.selectedItem?.borderArgb == argb &&
                    (canvas.selectedItem?.borderWidth ?: 0f) > 0f
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            if (isActive) 2.5.dp else 1.dp,
                            if (isActive) Color(0xFFC48A3A) else Color.White.copy(alpha = 0.3f),
                            CircleShape,
                        )
                        .clickable {
                            canvas.selectedItemId?.let { id ->
                                val w = max(7f, canvas.selectedItem?.borderWidth ?: 7f)
                                scope.launch { canvas.setBorder(w, argb, id) }
                                onHaptic()
                            }
                        },
                )
            }
        }
    }
}

@Composable
private fun LayoutPanel(canvas: CanvasState, onApplied: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 12.dp)
            .height(76.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            CanvasLayout.one to "1 foto", CanvasLayout.twoColumns to "2 vert.",
            CanvasLayout.twoRows to "2 horiz.", CanvasLayout.grid4 to "4 fotos",
        ).forEach { (layout, label) ->
            Column(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable { canvas.applyLayout(layout); onApplied() }
                    .size(60.dp)
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Canvas(Modifier.size(width = 34.dp, height = 30.dp)) {
                    val stroke = Stroke(1.5.dp.toPx())
                    drawRoundRect(
                        Color.White.copy(alpha = 0.85f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                        style = stroke,
                    )
                    when (layout) {
                        CanvasLayout.one -> {}
                        CanvasLayout.twoColumns ->
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.5.dp.toPx())
                        CanvasLayout.twoRows ->
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx())
                        CanvasLayout.grid4 -> {
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.5.dp.toPx())
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx())
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(label, fontSize = 9.sp, color = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

// ── Piezas pequeñas ──────────────────────────────────────────────────────────

/** Espejo de IGToolBtn (iOS): zona de icono 46×46, icono 20, label 10 medium;
 *  activo → círculo blanco 0.18 y tinte Color.sand (#6E3B2D). */
@Composable
private fun ToolButton(
    icon: ImageVector, label: String,
    tint: Color = Color.White, active: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (active) Color.White.copy(alpha = 0.18f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = if (active) MemoirSand else tint, modifier = Modifier.size(20.dp))
        }
        Text(
            label, fontSize = 10.sp, fontWeight = FontWeight.Medium,
            color = if (active) MemoirSand else tint.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun ToolDivider() {
    Box(
        Modifier
            .padding(vertical = 4.dp)
            .width(28.dp)
            .height(0.5.dp)
            .background(Color.White.copy(alpha = 0.15f)),
    )
}

/** Botón redondo oscuro de la barra superior del editor (iOS: blanco 12 %, 44). */
@Composable
private fun DarkCircleButton(label: String, enabled: Boolean = true, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label; role = androidx.compose.ui.semantics.Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(44.dp).background(Color.White.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) { icon() }
    }
}

/** Pestaña de la barra de herramientas (iOS toolTab): icono 20 y texto 11. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.ToolTab(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (on) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { selected = on }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Stickers de texto de Buddy (iOS stickerPanel): toca uno y queda en la página. */
@Composable
private fun StickerPanel(onPick: (android.graphics.Bitmap) -> Unit) {
    val stickers = remember { (TextSticker.texts + TextSticker.today()).map { it to TextSticker.render(it) } }
    Row(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stickers.forEach { (text, bmp) ->
            val img = remember(bmp) { bmp.asImageBitmap() }
            // Al 80 %, como el scaleEffect(0.8) de iOS (la imagen está a 3 px por punto).
            Image(
                img, contentDescription = "Sticker $text",
                modifier = Modifier
                    .height((bmp.height / 3f * 0.8f).dp)
                    .width((bmp.width / 3f * 0.8f).dp)
                    .clickable { onPick(bmp) },
            )
        }
    }
}

/**
 * Tira «PÁGINAS» (iOS thumbStrip): una miniatura por página, la actual con borde blanco.
 * Mantener presionada una página la deja quitar; «+ Página» agrega fotos en páginas nuevas.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PageStrip(
    book: TripBookState,
    pageW: Float, pageH: Float,
    onSelect: (Int) -> Unit,
    onAskRemove: (Int) -> Unit,
    onAddPage: () -> Unit,
) {
    var thumbs by remember { mutableStateOf<List<androidx.compose.ui.graphics.ImageBitmap?>>(emptyList()) }
    // Se redibuja poco después de cada cambio (no en cada cuadro mientras mueves una foto).
    androidx.compose.runtime.LaunchedEffect(book) {
        androidx.compose.runtime.snapshotFlow {
            Triple(book.editingCanvas.items.toList(), book.editingCanvas.backgroundBitmap, book.pages.toList() to book.currentPageIndex)
        }.collectLatest {
            kotlinx.coroutines.delay(200)
            val sources = book.stripSources()
            thumbs = withContext(Dispatchers.Default) {
                sources.map { book.stripThumb(it, pageW, pageH)?.asImageBitmap() }
            }
        }
    }
    val canRemove = book.pages.size > 1 || book.editingCanvas.items.isNotEmpty()
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "PÁGINAS", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            color = Color(0xFFA8B0AB),
        )
        book.pages.forEachIndexed { i, page ->
            androidx.compose.runtime.key(page.id) {
                val on = i == book.currentPageIndex
                var menu by remember { mutableStateOf(false) }
                Box {
                    Box(
                        Modifier
                            .size(width = 42.dp, height = 56.dp)
                            .graphicsLayer { alpha = if (on) 1f else 0.7f }
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .combinedClickable(
                                onClickLabel = "Abrir página",
                                onLongClickLabel = if (canRemove) "Quitar página" else null,
                                onLongClick = if (canRemove) ({ menu = true }) else null,
                                onClick = { onSelect(i) },
                            )
                            .semantics { contentDescription = "Página ${i + 1}" + if (on) ", seleccionada" else "" }
                            .testTag("editorPageThumb"),
                    ) {
                        thumbs.getOrNull(i)?.let {
                            Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        if (on) Box(Modifier.fillMaxSize().border(2.dp, Color.White, RoundedCornerShape(9.dp)))
                        Box(
                            Modifier
                                .padding(3.dp)
                                .size(16.dp)
                                .background(if (on) Color.White else Color.Black.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${i + 1}", fontSize = 10.sp, fontWeight = FontWeight.Black,
                                color = if (on) BuddyColor.Verde900 else Color.White,
                                lineHeight = 10.sp,
                            )
                        }
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = menu, onDismissRequest = { menu = false },
                        containerColor = Color.White,
                    ) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Quitar página", color = BuddyColor.ErrorRed) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = BuddyColor.ErrorRed) },
                            onClick = { menu = false; onAskRemove(i) },
                        )
                    }
                }
            }
        }
        // «+ Página»: borde punteado, abre la cámara para fotos en páginas nuevas.
        Row(
            Modifier
                .height(56.dp)
                .clip(RoundedCornerShape(9.dp))
                .clickable(onClick = onAddPage)
                .drawBehind {
                    drawRoundRect(
                        Color.White.copy(alpha = 0.45f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(9.dp.toPx()),
                        style = Stroke(
                            1.5.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                        ),
                    )
                }
                .semantics(mergeDescendants = true) { contentDescription = "Agregar una página" }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // El set de Buddy no tiene «+» (Mas son tres puntos): Material, como el plus de iOS.
            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text("Página", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PillNav(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(width = 52.dp, height = 60.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) Color.White else Color.White.copy(alpha = 0.25f))
    }
}

@Composable
private fun PillAction(icon: ImageVector, label: String, tint: Color = Color.White, width: androidx.compose.ui.unit.Dp = 68.dp, onClick: () -> Unit) {
    // Botón principal (verde) con fondo blanco, como iOS: verde sobre negro no se leía.
    val main = tint == BuddyColor.Brand
    Column(
        Modifier
            .then(if (main) Modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color.White) else Modifier)
            .size(width = if (main) 72.dp else width, height = if (main) 52.dp else 60.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 10.sp, color = tint, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PillDivider() {
    Box(Modifier.width(0.5.dp).height(28.dp).background(Color.White.copy(alpha = 0.15f)))
}

@Composable
private fun ProcessingOverlay(
    label: String,
    scrim: Float = 0.45f,
    boxPadding: androidx.compose.ui.unit.Dp = 28.dp,
    corner: androidx.compose.ui.unit.Dp = 20.dp,
) {
    // Bloquea los toques mientras carga: una foto agregada a medio cargar se perdía
    // cuando la página terminaba de cargar y reemplazaba al lienzo.
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrim))
            .pointerInput(Unit) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(corner))
                .background(Color(0xFF222222).copy(alpha = 0.9f))
                .padding(boxPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = Color.White)
            Spacer(Modifier.height(12.dp))
            Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
