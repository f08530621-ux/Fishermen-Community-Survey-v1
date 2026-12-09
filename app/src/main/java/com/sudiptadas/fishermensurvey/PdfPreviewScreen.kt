package com.sudiptadas.fishermensurvey

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.graphics.Matrix
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfPreviewScreen(
    file: File,
    fileName: String,
    onSave: () -> Unit,
    onBack: () -> Unit,
    saving: Boolean,
    message: String?
) {
    var pages by remember(file) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var loadingError by remember(file) { mutableStateOf<String?>(null) }
    LaunchedEffect(file) {
        try {
            pages = withContext(Dispatchers.IO) { renderPages(file) }
            if (pages.size != 2) loadingError = "The generated questionnaire did not render as exactly two pages."
        } catch (error: Exception) {
            loadingError = error.message ?: "Could not render the PDF preview."
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("PDF preview", style = MaterialTheme.typography.titleLarge)
        Text(fileName, style = MaterialTheme.typography.bodyMedium)
        Text("Black & white · 2 pages · No watermark", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            loadingError != null -> Text(loadingError!!, color = MaterialTheme.colorScheme.error)
            pages.isEmpty() -> CircularProgressIndicator()
            else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(pages) { index, page ->
                    Card {
                        Column(Modifier.padding(8.dp)) {
                            Text("Page ${index + 1} of 2", style = MaterialTheme.typography.labelLarge)
                            Image(page.asImageBitmap(), contentDescription = "PDF page ${index + 1}", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                        }
                    }
                }
            }
        }
        if (message != null) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f), enabled = !saving) { Text("Back") }
            Button(onClick = onSave, modifier = Modifier.weight(1f), enabled = pages.size == 2 && loadingError == null && !saving) {
                if (saving) CircularProgressIndicator(strokeWidth = 2.dp) else Text("Save PDF")
            }
        }
    }
}

private fun renderPages(file: File): List<Bitmap> {
    require(file.exists()) { "PDF file not found." }
    val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    descriptor.use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            val output = ArrayList<Bitmap>(renderer.pageCount)
            for (index in 0 until renderer.pageCount) {
                renderer.openPage(index).use { page ->
                    val scale = 2f
                    val bitmap = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, Matrix().apply { postScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    output.add(bitmap)
                }
            }
            return output
        }
    }
}
