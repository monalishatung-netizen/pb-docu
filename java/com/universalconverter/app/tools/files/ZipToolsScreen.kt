package com.universalconverter.app.tools.files

import android.net.Uri
import com.universalconverter.app.core.io.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.ui.NoteText
import com.universalconverter.app.core.ui.StatusText
import com.universalconverter.app.core.ui.ToolScaffold
import com.universalconverter.app.core.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class PickedFile(val uri: Uri, val name: String, val size: Long)

@Composable
fun ZipToolsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var extractMode by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("") }

    // ---- create
    val files = remember { mutableStateListOf<PickedFile>() }
    var zipName by remember { mutableStateOf("archive") }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { u ->
            files.add(PickedFile(u, FileUtils.displayName(context, u), FileUtils.fileSize(context, u)))
        }
    }

    // ---- extract
    var zipUri by remember { mutableStateOf<Uri?>(null) }
    var zipLabel by remember { mutableStateOf("") }
    var contents by remember { mutableStateOf<List<ZipItem>>(emptyList()) }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            zipUri = uri
            zipLabel = FileUtils.displayName(context, uri)
            contents = emptyList()
            status = "Reading the ZIP…"
            busy = true
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching { ZipEngine.list(context, uri) } }
                r.onSuccess {
                    contents = it
                    status = if (it.isEmpty()) "This ZIP has no files." else ""
                }.onFailure { status = "Could not read this ZIP: ${it.message}" }
                busy = false
            }
        }
    }

    ToolScaffold(title = "ZIP / Unzip", mode = ToolMode.OFFLINE, onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !extractMode, onClick = { extractMode = false; status = "" }, label = { Text("Create ZIP") })
            FilterChip(selected = extractMode, onClick = { extractMode = true; status = "" }, label = { Text("Extract ZIP") })
        }

        if (!extractMode) {
            Button(onClick = { filePicker.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Add files") }

            files.forEachIndexed { pos, f ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${pos + 1}. ${f.name}", style = MaterialTheme.typography.bodyLarge)
                            if (f.size >= 0) Text(FileUtils.formatSize(f.size), style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { files.removeAt(pos) }, enabled = !busy) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                        }
                    }
                }
            }

            if (files.isNotEmpty()) {
                OutlinedTextField(
                    value = zipName,
                    onValueChange = { zipName = it.take(60) },
                    label = { Text("ZIP file name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !busy,
                    onClick = {
                        val list = files.map { it.uri }
                        val base = FileUtils.safeName(zipName).ifEmpty { "archive" }
                        busy = true
                        status = "Creating the ZIP…"
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                runCatching {
                                    FileUtils.saveToDownloads(context, "$base.zip", "application/zip") { out ->
                                        ZipEngine.create(context, list, out) { done, total ->
                                            progressText = "$done / $total files"
                                        }
                                    }
                                }
                            }
                            saved.onSuccess { u ->
                                status = if (u != null) {
                                    val size = FileUtils.fileSize(context, u)
                                    val sizeText = if (size > 0) " (${FileUtils.formatSize(size)})" else ""
                                    "$base.zip$sizeText is ready. Check it, then tap Save."
                                } else "Could not create the ZIP: ${FileUtils.lastError ?: "unknown error"}"
                            }.onFailure { status = "Could not create the ZIP: ${it.message}" }
                            progressText = ""
                            busy = false
                        }
                    }
                ) { Text("Create ZIP") }
            }
        } else {
            Button(onClick = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }, enabled = !busy) {
                Text(if (zipUri == null) "Choose ZIP" else "Change ZIP")
            }
            if (zipUri != null) {
                Text(zipLabel, style = MaterialTheme.typography.titleSmall)
            }
            if (contents.isNotEmpty()) {
                val total = contents.sumOf { it.size }
                Text("${contents.size} file(s), ${FileUtils.formatSize(total)} when extracted", style = MaterialTheme.typography.bodyMedium)
                contents.take(40).forEach { item ->
                    Text("• ${item.name}  (${FileUtils.formatSize(item.size)})", style = MaterialTheme.typography.bodySmall)
                }
                if (contents.size > 40) NoteText("…and ${contents.size - 40} more")
                Button(
                    enabled = !busy,
                    onClick = {
                        val uri = zipUri ?: return@Button
                        val folder = FileUtils.safeName(zipLabel.substringBeforeLast('.')).ifEmpty { "extracted" }
                        busy = true
                        status = "Extracting…"
                        scope.launch {
                            val report = withContext(Dispatchers.IO) {
                                ZipEngine.extractAll(context, uri, folder) { n -> progressText = "$n file(s) extracted" }
                            }
                            val skippedNote = if (report.skipped.isEmpty()) "" else " ${report.skipped.size} unsafe path(s) were skipped."
                            status = if (report.error == null)
                                "Extracted ${report.extracted} file(s) (${FileUtils.formatSize(report.bytes)}). Check them, then tap Save.$skippedNote"
                            else
                                "Stopped after ${report.extracted} file(s): ${report.error}$skippedNote"
                            progressText = ""
                            busy = false
                        }
                    }
                ) { Text("Extract & review") }
            }
        }

        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (progressText.isNotBlank()) Text(progressText, style = MaterialTheme.typography.bodySmall)
        StatusText(status)
        NoteText(
            if (extractMode) "Files are extracted into their own folder. Paths that try to leave that folder (zip-slip) are skipped, and a size limit protects against zip bombs. Password-protected ZIPs are not supported."
            else "Everything happens on your phone. Duplicate file names inside the ZIP are renamed automatically."
        )
    }
}
