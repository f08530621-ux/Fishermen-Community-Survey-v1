package com.sudiptadas.fishermensurvey

import android.Manifest
import android.graphics.RectF
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.min
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ImageCapture.OutputFileOptions
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SignatureCameraScreen(
    roleLabel: String,
    onCaptured: (File) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    var hasPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var permissionDenied by remember { mutableStateOf(false) }
    var cameraReady by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var providerRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    DisposableEffect(Unit) {
        onDispose { providerRef?.unbindAll() }
    }
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && !capturing) {
            capturing = true
            cameraError = null
            scope.launch {
                try {
                    val selectedFile = withContext(Dispatchers.IO) {
                        val destination = File(context.cacheDir, "signature_gallery_${System.currentTimeMillis()}.image")
                        val input = context.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("The selected image could not be opened.")
                        input.use { source -> destination.outputStream().use { output -> source.copyTo(output) } }
                        destination
                    }
                    onCaptured(selectedFile)
                } catch (error: Exception) {
                    cameraError = error.message ?: "Could not load the selected image."
                } finally {
                    capturing = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    LaunchedEffect(hasPermission, lifecycleOwner) {
        if (hasPermission) {
            try {
                val providerFuture = ProcessCameraProvider.getInstance(context)
                providerFuture.addListener({
                    try {
                        val provider = providerFuture.get()
                        providerRef = provider
                        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                        cameraReady = true
                        cameraError = null
                    } catch (error: Exception) {
                        cameraError = error.message ?: "Camera could not be started on this device."
                    }
                }, executor)
            } catch (error: Exception) {
                cameraError = error.message ?: "Camera could not be initialized."
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(19.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("$roleLabel signature", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("Use a real handwritten signature on white paper", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text("Keep the signature inside the frame. Use dark ink, even light and a clear background. Avoid nearby text, shadows and paper edges.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
        when {
            !hasPermission -> {
                Spacer(Modifier.weight(1f))
                Text(if (permissionDenied) "Camera permission is required to photograph the genuine handwritten signature." else "Requesting camera permission…")
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Grant camera permission") }
                OutlinedButton(onClick = onBack) { Text("Back to form") }
                Spacer(Modifier.weight(1f))
            }
            cameraError != null -> {
                Spacer(Modifier.weight(1f))
                Text(cameraError!!, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onBack) { Text("Back to form") }
                Spacer(Modifier.weight(1f))
            }
            else -> {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .border(BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(24.dp))
                )
                if (!cameraReady) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(28.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).height(52.dp), enabled = !capturing, shape = RoundedCornerShape(15.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (capturing) return@Button
                            capturing = true
                            cameraError = null
                            imageCapture.targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0
                            val file = File(context.cacheDir, "signature_capture_${System.currentTimeMillis()}.jpg")
                            val output = OutputFileOptions.Builder(file).build()
                            imageCapture.takePicture(output, executor, object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    Handler(Looper.getMainLooper()).post {
                                        capturing = false
                                        onCaptured(file)
                                    }
                                }
                                override fun onError(exception: ImageCaptureException) {
                                    Handler(Looper.getMainLooper()).post {
                                        capturing = false
                                        cameraError = exception.message ?: "Could not capture the signature. Please try again."
                                    }
                                }
                            })
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                        enabled = cameraReady && !capturing,
                        shape = RoundedCornerShape(15.dp)
                    ) { Text(if (capturing) "Capturing…" else "Capture signature", fontWeight = FontWeight.Bold) }
                }
            }
        }
        OutlinedButton(
            onClick = { galleryPicker.launch(arrayOf("image/*")) },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = !capturing,
            shape = RoundedCornerShape(15.dp)
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (capturing) "Loading image…" else "Choose signature from gallery")
        }
    }
}

@Composable
fun SignatureReviewScreen(
    roleLabel: String,
    capturedFile: File,
    onRetake: () -> Unit,
    onAccept: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var originalBitmap by remember(capturedFile) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var bitmap by remember(capturedFile) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var sensitivity by remember(capturedFile) { mutableStateOf(0f) }
    var cropRect by remember(capturedFile) { mutableStateOf(Rect(0.04f, 0.08f, 0.96f, 0.92f)) }
    var busy by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun process() {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { SignatureProcessor.decodeAndProcess(capturedFile, sensitivity.toInt()) }
                originalBitmap = result
                bitmap = result
                cropRect = Rect(0.04f, 0.08f, 0.96f, 0.92f)
            } catch (error: Exception) {
                message = error.message ?: "Signature processing failed. Retake the photo."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(capturedFile) { process() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF16834A), modifier = Modifier.size(22.dp))
            Text("Review cleaned signature", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text("Confirm that the processed image remains a genuine representation of the paper signature. Retake it if any stroke has been lost or altered.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
        if (busy) {
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            Text("Processing signature…", modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(12.dp))
        } else if (bitmap != null) {
            Card(
                modifier = Modifier.fillMaxWidth().height(170.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Drag the box to move it. Drag any corner or edge to resize.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    ManualSignatureCropEditor(
                        bitmap = bitmap!!,
                        cropRect = cropRect,
                        onCropRectChange = { cropRect = it },
                        modifier = Modifier.fillMaxWidth().height(205.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cleanup sensitivity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Text(sensitivity.toInt().toString(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
            Slider(value = sensitivity, onValueChange = { sensitivity = it }, valueRange = -15f..15f, steps = 29)
            OutlinedButton(onClick = { process() }, modifier = Modifier.fillMaxWidth(), enabled = !saving, shape = RoundedCornerShape(14.dp)) { Text("Apply contrast adjustment") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { cropRect = Rect(0f, 0f, 1f, 1f) },
                    modifier = Modifier.weight(1f),
                    enabled = !busy && !saving,
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Reset crop") }
                Text(
                    "Free crop · no fixed aspect ratio",
                    modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

        } else {
            Spacer(Modifier.height(12.dp))
            Text(message ?: "No signature preview available.", color = MaterialTheme.colorScheme.error)
            Button(onClick = onRetake, modifier = Modifier.fillMaxWidth()) { Text("Retake photo") }
            Spacer(Modifier.height(12.dp))
        }
        if (message != null && bitmap != null) Text(message!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedButton(
                onClick = onRetake,
                modifier = Modifier.weight(1f).height(52.dp),
                enabled = !busy && !saving,
                shape = RoundedCornerShape(15.dp)
            ) { Text("Retake") }
            Button(
                onClick = {
                    val source = originalBitmap ?: return@Button
                    if (saving) return@Button
                    saving = true
                    val directory = File(context.filesDir, "signatures").apply { mkdirs() }
                    val saved = File(directory, "${roleLabel.lowercase().replace(' ', '_')}_${System.currentTimeMillis()}.png")
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                val finalBitmap = SignatureProcessor.crop(
                                    source,
                                    cropRect.left,
                                    cropRect.top,
                                    1f - cropRect.right,
                                    1f - cropRect.bottom
                                )
                                try {
                                    SignatureProcessor.savePng(finalBitmap, saved)
                                } finally {
                                    finalBitmap.recycle()
                                }
                            }
                            onAccept(saved.absolutePath)
                        } catch (error: Exception) {
                            message = error.message ?: "Could not save the cleaned signature."
                        } finally {
                            saving = false
                        }
                    }
                },
                modifier = Modifier.weight(1f).height(52.dp),
                enabled = originalBitmap != null && !busy && !saving,
                shape = RoundedCornerShape(15.dp)
            ) {
                if (saving) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("Use signature", fontWeight = FontWeight.Bold)
            }
        }
    }
}


 
private enum class CropDragMode {
    NONE, MOVE, NEW, LEFT, RIGHT, TOP, BOTTOM, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

/**
 * Freeform crop editor. The user can move the crop window and resize it from all four
 * corners or edges. The selected rectangle is stored in normalized bitmap coordinates.
 */
@Composable
private fun ManualSignatureCropEditor(
    bitmap: android.graphics.Bitmap,
    cropRect: Rect,
    onCropRectChange: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    var imageBounds by remember(bitmap) { mutableStateOf(Rect.Zero) }
    val latestBounds by rememberUpdatedState(imageBounds)
    val latestCrop by rememberUpdatedState(cropRect)
    val latestOnCropChange by rememberUpdatedState(onCropRectChange)
    val density = LocalDensity.current
    val handleRadiusPx = with(density) { 27.dp.toPx() }
    val minimumCropSize = 0.035f

    Canvas(
        modifier = modifier
            .onSizeChanged { canvasSize ->
                val scale = min(
                    canvasSize.width.toFloat() / bitmap.width.toFloat(),
                    canvasSize.height.toFloat() / bitmap.height.toFloat()
                )
                val imageWidth = bitmap.width * scale
                val imageHeight = bitmap.height * scale
                val left = (canvasSize.width - imageWidth) / 2f
                val top = (canvasSize.height - imageHeight) / 2f
                imageBounds = Rect(left, top, left + imageWidth, top + imageHeight)
            }
            .pointerInput(bitmap) {
                var mode = CropDragMode.NONE
                var workingCrop = latestCrop
                var dragAnchor = Offset.Zero
                var lastPoint = Offset.Zero

                detectDragGestures(
                    onDragStart = { point ->
                        val bounds = latestBounds
                        if (bounds.width <= 0f || bounds.height <= 0f) return@detectDragGestures
                        val normalized = Offset(
                            ((point.x - bounds.left) / bounds.width).coerceIn(0f, 1f),
                            ((point.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                        )
                        workingCrop = latestCrop
                        dragAnchor = normalized
                        lastPoint = normalized

                        val leftPx = bounds.left + workingCrop.left * bounds.width
                        val rightPx = bounds.left + workingCrop.right * bounds.width
                        val topPx = bounds.top + workingCrop.top * bounds.height
                        val bottomPx = bounds.top + workingCrop.bottom * bounds.height
                        val nearLeft = abs(point.x - leftPx) <= handleRadiusPx
                        val nearRight = abs(point.x - rightPx) <= handleRadiusPx
                        val nearTop = abs(point.y - topPx) <= handleRadiusPx
                        val nearBottom = abs(point.y - bottomPx) <= handleRadiusPx

                        mode = when {
                            nearLeft && nearTop -> CropDragMode.TOP_LEFT
                            nearRight && nearTop -> CropDragMode.TOP_RIGHT
                            nearLeft && nearBottom -> CropDragMode.BOTTOM_LEFT
                            nearRight && nearBottom -> CropDragMode.BOTTOM_RIGHT
                            nearLeft && point.y in topPx..bottomPx -> CropDragMode.LEFT
                            nearRight && point.y in topPx..bottomPx -> CropDragMode.RIGHT
                            nearTop && point.x in leftPx..rightPx -> CropDragMode.TOP
                            nearBottom && point.x in leftPx..rightPx -> CropDragMode.BOTTOM
                            workingCrop.contains(normalized) -> CropDragMode.MOVE
                            bounds.contains(point) -> CropDragMode.NEW
                            else -> CropDragMode.NONE
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (mode == CropDragMode.NONE) return@detectDragGestures
                        val bounds = latestBounds
                        if (bounds.width <= 0f || bounds.height <= 0f) return@detectDragGestures
                        val dx = dragAmount.x / bounds.width
                        val dy = dragAmount.y / bounds.height
                        val currentPoint = Offset(
                            (lastPoint.x + dx).coerceIn(0f, 1f),
                            (lastPoint.y + dy).coerceIn(0f, 1f)
                        )
                        lastPoint = currentPoint
                        val c = workingCrop

                        fun makeRect(left: Float, top: Float, right: Float, bottom: Float): Rect {
                            val l = left.coerceIn(0f, 1f - minimumCropSize)
                            val t = top.coerceIn(0f, 1f - minimumCropSize)
                            val r = right.coerceIn(l + minimumCropSize, 1f)
                            val b = bottom.coerceIn(t + minimumCropSize, 1f)
                            return Rect(l, t, r, b)
                        }

                        val next = when (mode) {
                            CropDragMode.MOVE -> {
                                val width = c.width
                                val height = c.height
                                val left = (c.left + dx).coerceIn(0f, 1f - width)
                                val top = (c.top + dy).coerceIn(0f, 1f - height)
                                Rect(left, top, left + width, top + height)
                            }
                            CropDragMode.NEW -> {
                                val left = min(dragAnchor.x, currentPoint.x)
                                val top = min(dragAnchor.y, currentPoint.y)
                                val right = maxOf(dragAnchor.x, currentPoint.x)
                                val bottom = maxOf(dragAnchor.y, currentPoint.y)
                                makeRect(left, top, right, bottom)
                            }
                            CropDragMode.LEFT -> makeRect(min(c.right - minimumCropSize, c.left + dx), c.top, c.right, c.bottom)
                            CropDragMode.RIGHT -> makeRect(c.left, c.top, maxOf(c.left + minimumCropSize, c.right + dx), c.bottom)
                            CropDragMode.TOP -> makeRect(c.left, min(c.bottom - minimumCropSize, c.top + dy), c.right, c.bottom)
                            CropDragMode.BOTTOM -> makeRect(c.left, c.top, c.right, maxOf(c.top + minimumCropSize, c.bottom + dy))
                            CropDragMode.TOP_LEFT -> makeRect(
                                min(c.right - minimumCropSize, c.left + dx),
                                min(c.bottom - minimumCropSize, c.top + dy),
                                c.right, c.bottom
                            )
                            CropDragMode.TOP_RIGHT -> makeRect(
                                c.left,
                                min(c.bottom - minimumCropSize, c.top + dy),
                                maxOf(c.left + minimumCropSize, c.right + dx),
                                c.bottom
                            )
                            CropDragMode.BOTTOM_LEFT -> makeRect(
                                min(c.right - minimumCropSize, c.left + dx),
                                c.top,
                                c.right,
                                maxOf(c.top + minimumCropSize, c.bottom + dy)
                            )
                            CropDragMode.BOTTOM_RIGHT -> makeRect(
                                c.left, c.top,
                                maxOf(c.left + minimumCropSize, c.right + dx),
                                maxOf(c.top + minimumCropSize, c.bottom + dy)
                            )
                            CropDragMode.NONE -> c
                        }
                        workingCrop = next
                        latestOnCropChange(next)
                        change.consume()
                    },
                    onDragEnd = { mode = CropDragMode.NONE },
                    onDragCancel = { mode = CropDragMode.NONE }
                )
            }
    ) {
        drawRect(Color(0xFFF3F6FA))
        val bounds = imageBounds
        if (bounds.width <= 0f || bounds.height <= 0f) return@Canvas

        val destination = RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)
        drawContext.canvas.nativeCanvas.drawBitmap(
            bitmap,
            null,
            destination,
            AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
        )

        val crop = Rect(
            bounds.left + cropRect.left * bounds.width,
            bounds.top + cropRect.top * bounds.height,
            bounds.left + cropRect.right * bounds.width,
            bounds.top + cropRect.bottom * bounds.height
        )
        val shade = Color.Black.copy(alpha = 0.58f)
        drawRect(shade, Offset(bounds.left, bounds.top), Size(bounds.width, crop.top - bounds.top))
        drawRect(shade, Offset(bounds.left, crop.bottom), Size(bounds.width, bounds.bottom - crop.bottom))
        drawRect(shade, Offset(bounds.left, crop.top), Size(crop.left - bounds.left, crop.height))
        drawRect(shade, Offset(crop.right, crop.top), Size(bounds.right - crop.right, crop.height))

        val thirdX1 = crop.left + crop.width / 3f
        val thirdX2 = crop.left + crop.width * 2f / 3f
        val thirdY1 = crop.top + crop.height / 3f
        val thirdY2 = crop.top + crop.height * 2f / 3f
        val gridColor = Color.White.copy(alpha = 0.52f)
        drawLine(gridColor, Offset(thirdX1, crop.top), Offset(thirdX1, crop.bottom), 1.dp.toPx())
        drawLine(gridColor, Offset(thirdX2, crop.top), Offset(thirdX2, crop.bottom), 1.dp.toPx())
        drawLine(gridColor, Offset(crop.left, thirdY1), Offset(crop.right, thirdY1), 1.dp.toPx())
        drawLine(gridColor, Offset(crop.left, thirdY2), Offset(crop.right, thirdY2), 1.dp.toPx())
        drawRect(Color.White, Offset(crop.left, crop.top), Size(crop.width, crop.height), style = Stroke(2.dp.toPx()))

        val handlePoints = listOf(
            Offset(crop.left, crop.top), Offset((crop.left + crop.right) / 2f, crop.top), Offset(crop.right, crop.top),
            Offset(crop.left, (crop.top + crop.bottom) / 2f), Offset(crop.right, (crop.top + crop.bottom) / 2f),
            Offset(crop.left, crop.bottom), Offset((crop.left + crop.right) / 2f, crop.bottom), Offset(crop.right, crop.bottom)
        )
        handlePoints.forEach { point ->
            drawCircle(Color(0xFF061A3C), radius = 10.dp.toPx(), center = point)
            drawCircle(Color.White, radius = 6.5.dp.toPx(), center = point)
        }
    }
}
