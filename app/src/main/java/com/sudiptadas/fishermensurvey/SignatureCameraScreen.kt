package com.sudiptadas.fishermensurvey

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionDenied = !granted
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
    var bitmap by remember(capturedFile) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var sensitivity by remember(capturedFile) { mutableStateOf(0f) }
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
                bitmap = result
            } catch (error: Exception) {
                message = error.message ?: "Signature processing failed. Retake the photo."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(capturedFile) { process() }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF16834A), modifier = Modifier.size(22.dp))
            Text("Review cleaned signature", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text("Confirm that the processed image remains a genuine representation of the paper signature. Retake it if any stroke has been lost or altered.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
        if (busy) {
            Spacer(Modifier.weight(1f))
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            Text("Processing signature…", modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.weight(1f))
        } else if (bitmap != null) {
            Card(
                modifier = Modifier.fillMaxWidth().weight(1f),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Processed preview", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Image(bitmap!!.asImageBitmap(), contentDescription = "Processed handwritten signature", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cleanup sensitivity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(sensitivity.toInt().toString(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
            Slider(value = sensitivity, onValueChange = { sensitivity = it }, valueRange = -15f..15f, steps = 29)
            OutlinedButton(onClick = { process() }, modifier = Modifier.fillMaxWidth(), enabled = !saving, shape = RoundedCornerShape(14.dp)) { Text("Apply adjustment") }
        } else {
            Spacer(Modifier.weight(1f))
            Text(message ?: "No signature preview available.", color = MaterialTheme.colorScheme.error)
            Button(onClick = onRetake, modifier = Modifier.fillMaxWidth()) { Text("Retake photo") }
            Spacer(Modifier.weight(1f))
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
                    val current = bitmap ?: return@Button
                    if (saving) return@Button
                    saving = true
                    val directory = File(context.filesDir, "signatures").apply { mkdirs() }
                    val saved = File(directory, "${roleLabel.lowercase().replace(' ', '_')}_${System.currentTimeMillis()}.png")
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { SignatureProcessor.savePng(current, saved) }
                            onAccept(saved.absolutePath)
                        } catch (error: Exception) {
                            message = error.message ?: "Could not save the cleaned signature."
                        } finally {
                            saving = false
                        }
                    }
                },
                modifier = Modifier.weight(1f).height(52.dp),
                enabled = bitmap != null && !busy && !saving,
                shape = RoundedCornerShape(15.dp)
            ) {
                if (saving) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("Use signature", fontWeight = FontWeight.Bold)
            }
        }
    }
}
