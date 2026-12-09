package com.sudiptadas.fishermensurvey

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DocumentRecord(
    val displayName: String,
    val localPath: String,
    val savedUri: String,
    val createdAt: Long
)

data class SavedDocument(val fileName: String, val uri: Uri)

object DocumentStore {
    private const val PREFS = "survey_documents"
    private const val KEY_HISTORY = "history_json"
    private const val KEY_FOLDER = "output_tree_uri"
    private const val DOWNLOADS_SUBFOLDER = "Fishermen Community Survey"

    fun suggestedName(context: Context, personName: String): String {
        val clean = cleanName(personName)
        val tree = selectedFolder(context)
        val next = nextSequence(context, clean, tree)
        return "$clean ${next.toString().padStart(3, '0')}.pdf"
    }

    /**
     * Publishes every completed PDF to the device's Downloads collection on Android 10+.
     * Android 8/9 use this app's external Documents directory as the safe no-permission fallback.
     */
    fun saveToDownloads(context: Context, source: File, preferredName: String): SavedDocument {
        require(source.isFile) { "The generated PDF file is missing." }
        val fileName = cleanPdfName(preferredName)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStoreDownloads(context, source, fileName)
        } else {
            saveToAppDocuments(context, source, fileName)
        }
    }

    private fun saveToMediaStoreDownloads(
        context: Context,
        source: File,
        preferredName: String
    ): SavedDocument {
        val resolver = context.contentResolver
        val relativePath = Environment.DIRECTORY_DOWNLOADS + "/" + DOWNLOADS_SUBFOLDER
        val name = unusedDownloadsName(context, preferredName, relativePath)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Android could not create the PDF in Downloads.")
        try {
            resolver.openOutputStream(uri, "w")?.use { output ->
                FileInputStream(source).use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Android could not open the Downloads PDF for writing.")
            val published = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, published, null, null)
            return SavedDocument(name, uri)
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun unusedDownloadsName(context: Context, preferredName: String, relativePath: String): String {
        val used = HashSet<String>()
        val projection = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        runCatching {
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                arrayOf(relativePath),
                null
            )?.use { cursor ->
                val column = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                if (column >= 0) while (cursor.moveToNext()) used.add(cursor.getString(column))
            }
        }
        if (preferredName !in used) return preferredName
        val base = preferredName.removeSuffix(".pdf")
        var index = 2
        while (true) {
            val candidate = "$base ($index).pdf"
            if (candidate !in used) return candidate
            index++
        }
    }

    private fun saveToAppDocuments(context: Context, source: File, preferredName: String): SavedDocument {
        val root = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val directory = File(root, DOWNLOADS_SUBFOLDER).apply { mkdirs() }
        check(directory.isDirectory) { "The app's Documents folder could not be created." }
        var name = preferredName
        var index = 2
        while (File(directory, name).exists()) {
            name = "${preferredName.removeSuffix(".pdf")} ($index).pdf"
            index++
        }
        val destination = File(directory, name)
        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output -> input.copyTo(output) }
        }
        check(destination.length() > 0L) { "The device copy of the PDF is empty." }
        return SavedDocument(name, Uri.fromFile(destination))
    }

    fun automaticSaveLocation(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Downloads / $DOWNLOADS_SUBFOLDER"
        } else {
            "App Documents / $DOWNLOADS_SUBFOLDER"
        }

    fun saveFolder(context: Context, uri: Uri) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_FOLDER, uri.toString()).apply()
    }

    fun selectedFolder(context: Context): Uri? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_FOLDER, null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun addGenerated(context: Context, file: File, displayName: String) {
        val records = history(context).filterNot { it.localPath == file.absolutePath }.toMutableList()
        records.add(0, DocumentRecord(displayName, file.absolutePath, "", System.currentTimeMillis()))
        writeHistory(context, records.take(100))
    }

    fun markSaved(context: Context, localPath: String, displayName: String, uri: Uri) {
        val records = history(context).toMutableList()
        val index = records.indexOfFirst { it.localPath == localPath }
        if (index >= 0) records[index] = records[index].copy(displayName = displayName, savedUri = uri.toString())
        else records.add(0, DocumentRecord(displayName, localPath, uri.toString(), System.currentTimeMillis()))
        writeHistory(context, records)
    }

    fun history(context: Context): List<DocumentRecord> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_HISTORY, "[]") ?: "[]"
        return runCatching {
            val json = JSONArray(raw)
            (0 until json.length()).map { index ->
                val item = json.getJSONObject(index)
                DocumentRecord(
                    item.optString("displayName"),
                    item.optString("localPath"),
                    item.optString("savedUri"),
                    item.optLong("createdAt")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveToSelectedFolder(context: Context, source: File, personName: String, treeUri: Uri, preferredName: String): SavedDocument {
        val directory = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("The selected folder is no longer available. Choose it again.")
        if (!directory.canWrite()) throw IllegalStateException("The selected folder is not writable.")

        val clean = cleanName(personName)
        var fileName = preferredName
        if (directory.findFile(fileName)?.exists() == true) {
            var sequence = nextSequence(context, clean, treeUri)
            do {
                fileName = "$clean ${sequence.toString().padStart(3, '0')}.pdf"
                sequence++
            } while (directory.findFile(fileName)?.exists() == true)
        }
        val usedSequence = Regex("^${Regex.escape(clean)} ([0-9]+)\\.pdf$", RegexOption.IGNORE_CASE)
            .matchEntire(fileName)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val counterKey = "seq_${clean.lowercase(Locale.ROOT)}"
        val previous = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(counterKey, 0)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(counterKey, maxOf(previous, usedSequence)).apply()
        val created = directory.createFile("application/pdf", fileName)
            ?: throw IllegalStateException("Android could not create the PDF in the selected folder.")
        try {
            context.contentResolver.openOutputStream(created.uri, "w")?.use { output ->
                FileInputStream(source).use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not open the destination PDF for writing.")
        } catch (error: Exception) {
            created.delete()
            throw error
        }
        return SavedDocument(fileName, created.uri)
    }

    fun folderDisplayName(context: Context): String {
        val tree = selectedFolder(context)
            ?: return "Downloads / $DOWNLOADS_SUBFOLDER (automatic)"
        return DocumentFile.fromTreeUri(context, tree)?.name ?: "Selected folder"
    }

    fun formatDate(timestamp: Long): String = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(timestamp))

    private fun nextSequence(context: Context, cleanName: String, treeUri: Uri?): Int {
        var maximum = 0
        val pattern = Regex("^${Regex.escape(cleanName)} ([0-9]+)\\.pdf$", RegexOption.IGNORE_CASE)
        history(context).forEach { record ->
            val match = pattern.matchEntire(record.displayName)
            val value = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            if (value > maximum) maximum = value
        }
        if (treeUri != null) {
            val folder = DocumentFile.fromTreeUri(context, treeUri)
            folder?.listFiles()?.forEach { item ->
                val match = pattern.matchEntire(item.name.orEmpty())
                val value = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                if (value > maximum) maximum = value
            }
        }
        val key = "seq_${cleanName.lowercase(Locale.ROOT)}"
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(key, 0)
        return maxOf(maximum, stored) + 1
    }

    private fun cleanName(value: String): String {
        val cleaned = value.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifBlank { "Survey Respondent" }.take(80)
    }

    private fun cleanPdfName(value: String): String {
        val cleaned = value.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val base = cleaned.removeSuffix(".pdf").ifBlank { "Survey Respondent 001" }
        return "$base.pdf"
    }

    private fun writeHistory(context: Context, records: List<DocumentRecord>) {
        val json = JSONArray()
        records.forEach { record ->
            json.put(JSONObject().apply {
                put("displayName", record.displayName)
                put("localPath", record.localPath)
                put("savedUri", record.savedUri)
                put("createdAt", record.createdAt)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_HISTORY, json.toString()).apply()
    }
}
