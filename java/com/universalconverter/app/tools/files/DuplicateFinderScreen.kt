package com.universalconverter.app.tools.files

import android.net.Uri
import android.provider.DocumentsContract
import com.universalconverter.app.core.io.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.ui.NoteText
import com.universalconverter.app.core.ui.StatusText
import com.universalconverter.app.core.ui.ToolScaffold
import com.universalconverter.app.core.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private class Candidate(val uri: Uri, val name: String, val path: String, val size: Long)

private class DupGroup(val size: Long, val files: List<Candidate>)

private const val MAX_FILES = 20_000

/** Walks a folder picked with the system folder picker (no storage permission needed). */
private fun collectTree(context: android.content.Context, tree: Uri, out: MutableList<Candidate>) {
    val rootId = DocumentsContract.getTreeDocumentId(tree)
    fun walk(docId: String, path: String) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val cursor = context.contentResolver.query(children, projection, null, null, null) ?: return
        cursor.use { c ->
            while (c.moveToNext() && out.size < MAX_FILES) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: "file"
                val mime = c.getString(2)
                val size = if (c.isNull(3)) -1L else c.getLong(3)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    walk(id, "$path/$name")
                } else {
                    out.add(Candidate(DocumentsContract.buildDocumentUriUsingTree(tree, id), name, "$path/$name", size))
                }
            }
        }
    }
    walk(rootId, "")
}

private fun sha256(context: android.content.Context, uri: Uri): Pair<String, Long>? {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    input.use {
        while (true) {
            val n = it.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
            total += n
        }
    }
    val hex = digest.digest().joinToString("") { b -> "%02x".format(b) }
    return hex to total
}

@Composable
fun DuplicateFinderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var candidates by remember { mutableStateOf<List<Candidate>>(emptyList()) }
    var fromFolder by remember { mutableStateOf(false) }
    var groups by remember { mutableStateOf<List<DupGroup>>(emptyList()) }
    var scanned by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            candidates = uris.map { u ->
                val name = FileUtils.displayName(context, u)
                Candidate(u, name, name, FileUtils.fileSize(context, u))
            }
            fromFolder = false
            groups = emptyList()
            scanned = false
            status = "${uris.size} file(s) selected."
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            busy = true
            status = "Reading the folder…"
            groups = emptyList()
            scanned = false
            scope.launch {
                val found = withContext(Dispatchers.IO) {
                    runCatching {
                        val list = ArrayList<Candidate>()
                        collectTree(context, tree, list)
                        list.toList()
                    }
                }
                found.onSuccess {
                    candidates = it
                    fromFolder = true
                    status = if (it.size >= MAX_FILES) "Showing the first $MAX_FILES files of the folder." else "${it.size} file(s) found in the folder."
                }.onFailure { status = "Could not read the folder: ${it.message}" }
                busy = false
            }
        }
    }

    ToolScaffold(title = "Duplicate File Finder", mode = ToolMode.OFFLINE, onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { folderPicker.launch(null) }, enabled = !busy) { Text("Scan a folder") }
            OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Pick files") }
        }

        if (candidates.size > 1) {
            Button(
                enabled = !busy,
                onClick = {
                    val list = candidates
                    busy = true
                    progress = 0f
                    status = "Comparing files…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                // 1) files of different size can never be identical, so only same-size files are read.
                                val bySize = list.filter { it.size != 0L }.groupBy { it.size }
                                val suspects = ArrayList<Candidate>()
                                for ((size, items) in bySize) {
                                    if (size < 0 || items.size > 1) suspects.addAll(items)
                                }
                                // 2) SHA-256 of every suspect.
                                val byHash = HashMap<String, MutableList<Candidate>>()
                                val sizes = HashMap<String, Long>()
                                suspects.forEachIndexed { i, cand ->
                                    val h = sha256(context, cand.uri)
                                    if (h != null) {
                                        val key = h.first + ":" + h.second
                                        byHash.getOrPut(key) { ArrayList() }.add(cand)
                                        sizes[key] = h.second
                                    }
                                    progress = (i + 1).toFloat() / suspects.size
                                }
                                byHash.entries
                                    .filter { it.value.size > 1 }
                                    .map { DupGroup(sizes[it.key] ?: 0L, it.value) }
                                    .sortedByDescending { it.size * (it.files.size - 1) }
                            }
                        }
                        result.onSuccess {
                            groups = it
                            scanned = true
                            status = if (it.isEmpty()) "No identical files found." else ""
                        }.onFailure { status = "Scan failed: ${it.message}" }
                        busy = false
                    }
                }
            ) { Text("Find duplicates") }
        }

        if (busy) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        StatusText(status)

        if (scanned && groups.isNotEmpty()) {
            val extraFiles = groups.sumOf { it.files.size - 1 }
            val wasted = groups.sumOf { it.size * (it.files.size - 1) }
            Text(
                "${groups.size} group(s) of identical files. $extraFiles extra copies use ${FileUtils.formatSize(wasted)}.",
                style = MaterialTheme.typography.titleSmall
            )
            groups.forEachIndexed { i, g ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Group ${i + 1} • ${g.files.size} files • ${FileUtils.formatSize(g.size)} each", style = MaterialTheme.typography.labelLarge)
                        g.files.forEachIndexed { j, f ->
                            Text((if (j == 0) "✔ keep: " else "✖ copy: ") + f.path, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val report = buildReport(groups)
                    clipboard.setText(AnnotatedString(report))
                    status = "Report copied."
                }) { Text("Copy report") }
                if (fromFolder) {
                    Button(onClick = { confirmDelete = true }, enabled = !busy) { Text("Delete extra copies") }
                }
            }
            if (!fromFolder) NoteText("To delete duplicates, use “Scan a folder”: Android only lets the app delete files inside a folder you grant.")
        }

        NoteText("Files are compared by their content (SHA-256), not by name. Nothing is deleted unless you choose “Delete extra copies” and confirm; the first file of each group is always kept.")
    }

    if (confirmDelete) {
        val extra = groups.sumOf { it.files.size - 1 }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete $extra extra file(s)?") },
            text = { Text("The first file of every group is kept. The other copies are deleted permanently and cannot be recovered.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val victims = groups.flatMap { it.files.drop(1) }
                    busy = true
                    status = "Deleting…"
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) {
                            var ok = 0
                            for (v in victims) {
                                val done = runCatching { DocumentsContract.deleteDocument(context.contentResolver, v.uri) }.getOrDefault(false)
                                if (done) ok++
                            }
                            ok
                        }
                        status = "Deleted $deleted of ${victims.size} file(s)."
                        groups = emptyList()
                        scanned = false
                        candidates = emptyList()
                        busy = false
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

private fun buildReport(groups: List<DupGroup>): String {
    val sb = StringBuilder()
    groups.forEachIndexed { i, g ->
        sb.append("Group ").append(i + 1).append(" (").append(FileUtils.formatSize(g.size)).append(" each)\n")
        g.files.forEach { sb.append("  ").append(it.path).append('\n') }
        sb.append('\n')
    }
    return sb.toString()
}
