package com.sudiptadas.fishermensurvey

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Navy = Color(0xFF071B45)
private val DeepBlue = Color(0xFF103E91)
private val AccentBlue = Color(0xFF1769D2)
private val Cyan = Color(0xFF21C7E8)
private val Gold = Color(0xFFFFC94D)
private val AppBackground = Color(0xFFF3F7FC)
private val MutedText = Color(0xFF64748B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = android.graphics.Color.rgb(7, 27, 69)
        window.navigationBarColor = android.graphics.Color.rgb(243, 247, 252)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = true
        }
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

    fun navigateBack() {
        screen = when (screen) {
            AppScreen.FORM, AppScreen.HISTORY, AppScreen.SETTINGS -> AppScreen.HOME
            AppScreen.CAMERA, AppScreen.REVIEW, AppScreen.PREVIEW -> AppScreen.FORM
            AppScreen.HOME -> AppScreen.HOME
        }
    }

    BackHandler(enabled = screen != AppScreen.HOME) { navigateBack() }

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
            primary = AccentBlue,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE4F0FF),
            onPrimaryContainer = Navy,
            secondary = Cyan,
            onSecondary = Navy,
            tertiary = Gold,
            background = AppBackground,
            surface = Color.White,
            surfaceVariant = Color(0xFFEAF1F8),
            onSurface = Color(0xFF13233F),
            onSurfaceVariant = MutedText,
            outline = Color(0xFFD5E0ED),
            error = Color(0xFFB42318)
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = AppBackground) {
            Column(Modifier.fillMaxSize()) {
                if (screen != AppScreen.HOME) {
                    AppTopBar(
                        title = when (screen) {
                            AppScreen.FORM -> "New survey"
                            AppScreen.CAMERA -> "Signature camera"
                            AppScreen.REVIEW -> "Review signature"
                            AppScreen.PREVIEW -> "PDF preview"
                            AppScreen.HISTORY -> "Saved documents"
                            AppScreen.SETTINGS -> "Storage location"
                            AppScreen.HOME -> "Fishermen Survey"
                        },
                        subtitle = when (screen) {
                            AppScreen.FORM -> "Questionnaire"
                            AppScreen.CAMERA, AppScreen.REVIEW -> captureRole + " sign-off"
                            AppScreen.PREVIEW -> "Two-page document"
                            AppScreen.HISTORY -> "On this device"
                            AppScreen.SETTINGS -> "Offline storage"
                            AppScreen.HOME -> "Offline survey workspace"
                        },
                        onBack = ::navigateBack
                    )
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Crossfade(targetState = screen, label = "app-screen") { activeScreen ->
                        when (activeScreen) {
                            AppScreen.HOME -> HomeScreen(
                                documentCount = DocumentStore.history(context).size,
                                folderName = DocumentStore.folderDisplayName(context),
                                onCreate = {
                                    fields.clear()
                                    respondentSignature = ""
                                    investigatorSignature = ""
                                    capturedImage = null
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
                                validationMessage = validationMessage,
                                isGenerating = busyGenerating
                            )
                            AppScreen.CAMERA -> SignatureCameraScreen(
                                roleLabel = captureRole,
                                onCaptured = { file -> capturedImage = file; screen = AppScreen.REVIEW },
                                onBack = { screen = AppScreen.FORM }
                            )
                            AppScreen.REVIEW -> {
                                val capture = capturedImage
                                if (capture == null) {
                                    EmptyStateCard(
                                        title = "No photo to review",
                                        description = "Return to the questionnaire and capture the handwritten signature again.",
                                        actionLabel = "Back to form",
                                        onAction = { screen = AppScreen.FORM }
                                    )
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
                                if (current == null) {
                                    EmptyStateCard(
                                        title = "PDF is not available",
                                        description = "Generate the questionnaire again to create a fresh preview.",
                                        actionLabel = "Back to form",
                                        onAction = { screen = AppScreen.FORM }
                                    )
                                } else {
                                    PdfPreviewScreen(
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
                            }
                            AppScreen.HISTORY -> HistoryScreen(
                                records = DocumentStore.history(context),
                                onCreateNew = {
                                    fields.clear()
                                    respondentSignature = ""
                                    investigatorSignature = ""
                                    pdfFile = null
                                    pdfFileName = ""
                                    validationMessage = null
                                    saveMessage = null
                                    screen = AppScreen.FORM
                                },
                                onOpen = { record ->
                                    val existing = File(record.localPath)
                                    if (existing.exists()) {
                                        pdfFile = existing
                                        pdfFileName = record.displayName
                                        saveMessage = if (record.savedUri.isNotBlank()) "Previously saved to device storage" else null
                                        screen = AppScreen.PREVIEW
                                    } else {
                                        saveMessage = "The local preview file is no longer available."
                                    }
                                }
                            )
                            AppScreen.SETTINGS -> SettingsScreen(
                                folderName = DocumentStore.folderDisplayName(context),
                                message = saveMessage,
                                onChooseFolder = {
                                    folderPickPurpose = FolderPickPurpose.SETTINGS
                                    folderPicker.launch(null)
                                }
                            )
                        }
                    }
                }

                FooterCredit()
            }
        }
    }
}

@Composable
private fun AppTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Surface(color = Navy, tonalElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Go back", tint = Color.White)
            }
            Image(
                painter = painterResource(R.drawable.ic_survey_logo),
                contentDescription = "Fishermen Survey logo",
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.labelSmall)
            }
            Surface(color = Color.White.copy(alpha = .12f), shape = CircleShape) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.WifiOff, contentDescription = null, tint = Cyan, modifier = Modifier.size(13.dp))
                    Text("OFFLINE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    documentCount: Int,
    folderName: String,
    onCreate: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 17.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(
                painter = painterResource(R.drawable.ic_survey_logo),
                contentDescription = "Fishermen Survey logo",
                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(17.dp)),
                contentScale = ContentScale.Crop
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("FISHERMEN COMMUNITY", color = AccentBlue, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                Text("Survey workspace", color = Navy, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Surface(color = Color(0xFFE2F8F6), shape = CircleShape) {
                Text("OFFLINE", color = Color(0xFF087E79), modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .6.sp)
            }
        }

        Box(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Navy, DeepBlue, Color(0xFF1267BD))))
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Surface(color = Color.White.copy(alpha = .12f), shape = CircleShape) {
                            Text(
                                "FIELD DATA · PDF GENERATOR",
                                color = Color(0xFFB9F4FF),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = .8.sp
                            )
                        }
                        Text(
                            "Socio-economic\nsurvey",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 31.sp
                        )
                        Text(
                            "Fill the original questionnaire, capture genuine signatures and create a clean two-page PDF.",
                            color = Color.White.copy(alpha = .78f),
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 19.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Image(
                        painter = painterResource(R.drawable.ic_survey_logo),
                        contentDescription = null,
                        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(21.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                Button(
                    onClick = onCreate,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBDF6FF), contentColor = Navy)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create new survey", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowForward, contentDescription = null)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniStat(
                value = documentCount.toString(),
                label = "Documents",
                modifier = Modifier.weight(1f)
            )
            MiniStat(value = "2", label = "PDF pages", modifier = Modifier.weight(1f))
            MiniStat(value = "100%", label = "On-device", modifier = Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Manage your work", color = Navy, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                HomeActionCard(
                    title = "Documents",
                    description = "View generated PDFs",
                    icon = Icons.Filled.History,
                    modifier = Modifier.weight(1f),
                    onClick = onHistory
                )
                HomeActionCard(
                    title = "Save location",
                    description = "Choose Downloads or a folder",
                    icon = Icons.Filled.FolderOpen,
                    modifier = Modifier.weight(1f),
                    onClick = onSettings
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE1EAF4)),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Current save destination", color = Navy, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                }
                Text(folderName, color = MutedText, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp)
                Text(
                    "Your forms, signature images and PDFs stay on this phone. Nothing is uploaded to a cloud service.",
                    color = MutedText,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 18.sp
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF5FF)),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Before your visit", color = Navy, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(
                    "Keep a dark pen and plain white paper ready. Capture each real handwritten signature separately and review the cleaned result before using it.",
                    color = Color(0xFF4B607D),
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2EAF3))
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 13.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = Navy, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(label, color = MutedText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun HomeActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE0E9F3)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(color = Color(0xFFE9F3FF), shape = RoundedCornerShape(13.dp)) {
                Icon(icon, contentDescription = null, tint = AccentBlue, modifier = Modifier.padding(10.dp).size(21.dp))
            }
            Text(title, color = Navy, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(description, color = MutedText, style = MaterialTheme.typography.bodySmall, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun HistoryScreen(records: List<DocumentRecord>, onCreateNew: () -> Unit, onOpen: (DocumentRecord) -> Unit) {
    if (records.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center) {
            EmptyStateCard(
                title = "No documents yet",
                description = "Your generated survey PDFs will appear here. Create a survey to start your local document history.",
                actionLabel = "Create a survey",
                onAction = onCreateNew
            )
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 17.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Your documents", color = Navy, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Stored locally on this device", color = MutedText, style = MaterialTheme.typography.bodySmall)
            }
            items(records, key = { it.localPath }) { record ->
                Card(
                    onClick = { onOpen(record) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(19.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2EAF3))
                ) {
                    Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = Color(0xFFEAF3FF), shape = RoundedCornerShape(13.dp)) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = AccentBlue, modifier = Modifier.padding(11.dp).size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(record.displayName, color = Navy, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(DocumentStore.formatDate(record.createdAt), color = MutedText, style = MaterialTheme.typography.bodySmall)
                            Text(
                                if (record.savedUri.isBlank()) "Generated · not yet saved" else "Saved to device storage",
                                color = if (record.savedUri.isBlank()) Color(0xFF9A6700) else Color(0xFF087E79),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(Icons.Filled.ArrowForward, contentDescription = "Open PDF", tint = MutedText, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(folderName: String, message: String?, onChooseFolder: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Where should PDFs be saved?", color = Navy, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Choose a destination once. Android's folder picker lets you select Downloads or another folder exposed by your file manager.",
            color = MutedText,
            style = MaterialTheme.typography.bodyMedium,
            lineHeight = 20.sp
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE1EAF4)),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(color = Color(0xFFEAF3FF), shape = RoundedCornerShape(13.dp)) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = AccentBlue, modifier = Modifier.padding(11.dp).size(24.dp))
                }
                Text("Selected folder", color = MutedText, style = MaterialTheme.typography.labelMedium)
                Text(folderName, color = Navy, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp)) {
                    Text("Choose folder", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (message != null) {
            val success = message.startsWith("Save folder set")
            Surface(
                color = if (success) Color(0xFFE7F7EE) else Color(0xFFFFF3E8),
                shape = RoundedCornerShape(15.dp)
            ) {
                Text(
                    message,
                    color = if (success) Color(0xFF147A43) else Color(0xFF9A4D0B),
                    modifier = Modifier.padding(13.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF5FF)),
            shape = RoundedCornerShape(20.dp)
        ) {
            Text(
                "Privacy note: the app uses Android's Storage Access Framework. It does not request broad storage access or upload your questionnaire to the internet.",
                color = Color(0xFF4B607D),
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, description: String, actionLabel: String, onAction: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE1EAF4))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_survey_logo),
                contentDescription = null,
                modifier = Modifier.size(78.dp).clip(RoundedCornerShape(20.dp))
            )
            Text(title, color = Navy, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(description, color = MutedText, style = MaterialTheme.typography.bodyMedium, lineHeight = 19.sp)
            OutlinedButton(onClick = onAction, shape = RoundedCornerShape(14.dp)) { Text(actionLabel) }
        }
    }
}

@Composable
private fun FooterCredit() {
    Surface(color = Color.White, tonalElevation = 2.dp) {
        Column(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Text("DEVELOPED BY", fontSize = 8.sp, letterSpacing = 1.7.sp, color = MutedText, fontWeight = FontWeight.SemiBold)
            Text("MR. SUDIPTA DAS", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .7.sp, color = Navy)
        }
    }
}
