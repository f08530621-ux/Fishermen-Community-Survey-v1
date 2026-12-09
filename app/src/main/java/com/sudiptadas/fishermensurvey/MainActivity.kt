package com.sudiptadas.fishermensurvey

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SurveyApplication() }
    }
}

private enum class AppScreen { HOME, FORM, CAMERA, REVIEW, PREVIEW, HISTORY, SETTINGS }
private enum class FolderPickPurpose { SAVE_NOW, SETTINGS }

@Composable
private fun SurveyApplication() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fields = remember { mutableStateMapOf<String, String>() }
    var screen by remember { mutableStateOf(AppScreen.HOME) }
    var captureRole by remember { mutableStateOf("Respondent") }
    var capturedImage by remember { mutableStateOf<File?>(null) }
    var respondentSignature by remember { mutableStateOf("") }
    var investigatorSignature by remember { mutableStateOf("") }
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pdfFileName by remember { mutableStateOf("") }
    var busyGenerating by remember { mutableStateOf(false) }
    var busySaving by remember { mutableStateOf(false) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var folderPickPurpose by remember { mutableStateOf(FolderPickPurpose.SETTINGS) }

    fun saveToFolder(uri: android.net.Uri) {
        val currentPdf = pdfFile ?: return
        if (busySaving) return
        busySaving = true
        saveMessage = null
        scope.launch {
            try {
                val person = fields["respondent_name"].orEmpty()
                val saved = withContext(Dispatchers.IO) {
                    DocumentStore.saveToSelectedFolder(context, currentPdf, person, uri, pdfFileName)
                }
                DocumentStore.markSaved(context, currentPdf.absolutePath, saved.fileName, saved.uri)
                pdfFileName = saved.fileName
                saveMessage = "Saved to ${DocumentStore.folderDisplayName(context)} as ${saved.fileName}"
            } catch (error: Exception) {
                saveMessage = error.message ?: "Could not save this PDF. Choose another folder and retry."
            } finally {
                busySaving = false
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            DocumentStore.saveFolder(context, uri)
            if (folderPickPurpose == FolderPickPurpose.SAVE_NOW) saveToFolder(uri)
            else saveMessage = "Save folder set to ${DocumentStore.folderDisplayName(context)}"
        } else if (folderPickPurpose == FolderPickPurpose.SAVE_NOW) {
            saveMessage = "Folder selection cancelled. The PDF is still available in preview."
        }
    }

    BackHandler(enabled = screen != AppScreen.HOME) {
        screen = when (screen) {
            AppScreen.FORM, AppScreen.HISTORY, AppScreen.SETTINGS -> AppScreen.HOME
            AppScreen.CAMERA, AppScreen.REVIEW, AppScreen.PREVIEW -> AppScreen.FORM
            AppScreen.HOME -> AppScreen.HOME
        }
    }

    fun beginCapture(role: String) {
        captureRole = role
        screen = AppScreen.CAMERA
    }

    fun generatePdf() {
        val name = fields["respondent_name"].orEmpty().trim()
        val date = fields["survey_date"].orEmpty().trim()
        val missing = buildList {
            if (name.isBlank()) add("Respondent Name")
            if (date.isBlank()) add("Date")
            if (respondentSignature.isBlank()) add("Respondent Signature / Thumb Impression")
            if (investigatorSignature.isBlank()) add("Investigator Signature")
        }
        if (missing.isNotEmpty()) {
            validationMessage = "Complete the required items: ${missing.joinToString(", ")}."
            return
        }
        if (busyGenerating) return
        validationMessage = null
        saveMessage = null
        busyGenerating = true
        scope.launch {
            try {
                val snapshot = fields.toMap()
                val generated = withContext(Dispatchers.IO) {
                    PdfGenerator.generate(context, snapshot, respondentSignature, investigatorSignature)
                }
                val suggested = DocumentStore.suggestedName(context, name)
                DocumentStore.addGenerated(context, generated, suggested)
                pdfFile = generated
                pdfFileName = suggested
                screen = AppScreen.PREVIEW
            } catch (error: Exception) {
                validationMessage = error.message ?: "PDF generation failed. Check the completed form and captured signatures."
                screen = AppScreen.FORM
            } finally {
                busyGenerating = false
            }
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF111111), onPrimary = Color.White,
            secondary = Color(0xFF444444), onSecondary = Color.White,
            background = Color(0xFFF5F5F5), surface = Color.White,
            onSurface = Color(0xFF161616), outline = Color(0xFF9A9A9A)
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                if (screen != AppScreen.HOME) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (screen) {
                                AppScreen.FORM -> "New survey"
                                AppScreen.CAMERA -> "Signature camera"
                                AppScreen.REVIEW -> "Signature review"
                                AppScreen.PREVIEW -> "Document preview"
                                AppScreen.HISTORY -> "Generated documents"
                                AppScreen.SETTINGS -> "Storage settings"
                                else -> "Fishermen Survey"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (screen == AppScreen.FORM || screen == AppScreen.HISTORY || screen == AppScreen.SETTINGS) {
                            Text("Offline mode", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Box(Modifier.weight(1f)) {
                when (screen) {
                    AppScreen.HOME -> HomeScreen(
                        onCreate = {
                            fields.clear()
                            respondentSignature = ""
                            investigatorSignature = ""
                            pdfFile = null
                            pdfFileName = ""
                            validationMessage = null
                            saveMessage = null
                            screen = AppScreen.FORM
                        },
                        onHistory = { screen = AppScreen.HISTORY },
                        onSettings = { screen = AppScreen.SETTINGS }
                    )
                    AppScreen.FORM -> SurveyFormScreen(
                        fields = fields,
                        respondentSignatureReady = respondentSignature.isNotBlank(),
                        investigatorSignatureReady = investigatorSignature.isNotBlank(),
                        onCaptureRespondent = { beginCapture("Respondent") },
                        onCaptureInvestigator = { beginCapture("Investigator") },
                        onGeneratePreview = { generatePdf() },
                        validationMessage = if (busyGenerating) "Preparing your two-page PDF…" else validationMessage
                    )
                    AppScreen.CAMERA -> SignatureCameraScreen(
                        roleLabel = captureRole,
                        onCaptured = { file -> capturedImage = file; screen = AppScreen.REVIEW },
                        onBack = { screen = AppScreen.FORM }
                    )
                    AppScreen.REVIEW -> {
                        val capture = capturedImage
                        if (capture == null) {
                            Text("No captured photo was found.", modifier = Modifier.padding(20.dp))
                        } else {
                            SignatureReviewScreen(
                                roleLabel = captureRole,
                                capturedFile = capture,
                                onRetake = { screen = AppScreen.CAMERA },
                                onBack = { screen = AppScreen.FORM },
                                onAccept = { path ->
                                    if (captureRole == "Respondent") respondentSignature = path else investigatorSignature = path
                                    screen = AppScreen.FORM
                                }
                            )
                        }
                    }
                    AppScreen.PREVIEW -> {
                        val current = pdfFile
                        if (current == null) Text("PDF is not available.", modifier = Modifier.padding(20.dp))
                        else PdfPreviewScreen(
                            file = current,
                            fileName = pdfFileName,
                            onSave = {
                                val folder = DocumentStore.selectedFolder(context)
                                if (folder == null) {
                                    folderPickPurpose = FolderPickPurpose.SAVE_NOW
                                    folderPicker.launch(null)
                                } else saveToFolder(folder)
                            },
                            onBack = { screen = AppScreen.FORM },
                            saving = busySaving,
                            message = saveMessage
                        )
                    }
                    AppScreen.HISTORY -> HistoryScreen(
                        records = DocumentStore.history(context),
                        onOpen = { record ->
                            val existing = File(record.localPath)
                            if (existing.exists()) {
                                pdfFile = existing
                                pdfFileName = record.displayName
                                saveMessage = if (record.savedUri.isNotBlank()) "Previously saved to device storage" else null
                                screen = AppScreen.PREVIEW
                            } else saveMessage = "The local preview file is no longer available."
                        },
                        onBack = { screen = AppScreen.HOME }
                    )
                    AppScreen.SETTINGS -> SettingsScreen(
                        folderName = DocumentStore.folderDisplayName(context),
                        onChooseFolder = { folderPickPurpose = FolderPickPurpose.SETTINGS; folderPicker.launch(null) },
                        onBack = { screen = AppScreen.HOME }
                    )
                }
                }
                FooterCredit()
            }
        }
    }
}

@Composable
private fun HomeScreen(onCreate: () -> Unit, onHistory: () -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF171717))
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("FISHERMEN COMMUNITY", color = Color.White.copy(alpha = .7f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text("Socio-economic Survey", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Native offline form filling · Real signature capture · Two-page PDF", color = Color.White.copy(alpha = .82f), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) { Text("Create new survey") }
            }
        }
        HomeAction("Generated documents", "Open previously generated survey PDFs", onHistory)
        HomeAction("Save location", "Choose Downloads or another folder on this device", onSettings)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color(0xFFE0E0E0))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Before you start", fontWeight = FontWeight.Bold)
                Text("Keep a dark pen and plain white paper ready for both signature captures. The camera image is processed on this phone; review each cleaned signature before it is placed in the PDF.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeAction(title: String, description: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryScreen(records: List<DocumentRecord>, onOpen: (DocumentRecord) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (records.isEmpty()) {
            Text("No documents generated yet.", style = MaterialTheme.typography.bodyLarge)
            Text("Completed PDFs are listed here. The app keeps a local preview copy and remembers the saved device URI.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(records) { record ->
                    Card(onClick = { onOpen(record) }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(record.displayName, fontWeight = FontWeight.SemiBold)
                            Text(DocumentStore.formatDate(record.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(if (record.savedUri.isBlank()) "Generated · not yet saved to a selected folder" else "Saved to device storage", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to home") }
    }
}

@Composable
private fun SettingsScreen(folderName: String, onChooseFolder: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("PDF destination", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Choose a folder once. Android’s folder picker lets you select Downloads or another folder that your file manager exposes. Access is granted by Android’s Storage Access Framework; no broad storage permission is requested.", style = MaterialTheme.typography.bodyMedium)
        Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Text(folderName, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) { Text("Choose save folder") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to home") }
    }
}

@Composable
private fun FooterCredit() {
    Column(
        Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text("DEVELOPED BY", fontSize = 8.sp, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("MR. SUDIPTA DAS", fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
    }
}
