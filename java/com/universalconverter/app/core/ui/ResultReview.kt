package com.universalconverter.app.core.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.universalconverter.app.core.io.ResultStore
import com.universalconverter.app.core.io.StagedFile
import com.universalconverter.app.core.util.FileUtils
import com.universalconverter.app.tools.pdf.PdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class Preview(val bitmap: Bitmap?, val text: String?, val pages: Int)

private fun isTextLike(item: StagedFile): Boolean {
    val n = item.name.lowercase()
    return item.mime.startsWith("text/") || n.endsWith(".csv") || n.endsWith(".txt") || n.endsWith(".md") || n.endsWith(".json")
}

private fun readHead(file: File): String = file.inputStream().use { s ->
    val buffer = ByteArray(6000)
    val n = s.read(buffer)
    if (n <= 0) "" else String(buffer, 0, n, Charsets.UTF_8)
}

/**
 * Shows the real result of a tool before anything is written to Downloads.
 * It waits a moment after the last file arrives so batch tools show one screen, not many.
 */
@Composable
fun ResultReviewHost(bengali: Boolean, onKeepWorking: (List<StagedFile>) -> Unit) {
    val items = ResultStore.items
    val stamp = ResultStore.changedAt
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(items.size, stamp) {
        ready = false
        if (items.isNotEmpty()) {
            delay(700)
            ready = true
        }
    }

    if (ready && items.isNotEmpty()) {
        ReviewDialog(items.toList(), bengali, onKeepWorking)
    }
}

@Composable
private fun ReviewDialog(list: List<StagedFile>, bengali: Boolean, onKeepWorking: (List<StagedFile>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selected by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(1) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var text by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun tr(en: String, bn: String): String = if (bengali) bn else en

    val current = list[selected.coerceIn(0, list.size - 1)]

    LaunchedEffect(current.id, page) {
        val file = current.file
        val mime = current.mime
        val result = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    mime == "application/pdf" -> {
                        val count = PdfEngine.pageCount(context, Uri.fromFile(file))
                        val index = page.coerceIn(0, maxOf(0, count - 1))
                        Preview(PdfEngine.renderPageFromFile(file, index, 1.5f), null, count)
                    }
                    mime.startsWith("image/") ->
                        Preview(FileUtils.loadBitmap(context, Uri.fromFile(file), 1600), null, 1)
                    isTextLike(current) -> Preview(null, readHead(file), 1)
                    else -> Preview(null, null, 1)
                }
            }.getOrNull()
        }
        preview = result?.bitmap
        text = result?.text
        pageCount = result?.pages ?: 1
    }

    val canKeepWorking = list.any { it.mime == "application/pdf" || it.mime.startsWith("image/") }

    Dialog(
        onDismissRequest = { ResultStore.discard() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr("Your result is ready", "আপনার ফলাফল তৈরি"), style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${current.name}  •  ${FileUtils.formatSize(current.file.length())}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (list.size > 1) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        list.take(40).forEachIndexed { i, f ->
                            FilterChip(
                                selected = i == selected,
                                onClick = { selected = i; page = 0 },
                                label = { Text(f.name, maxLines = 1) }
                            )
                        }
                    }
                    if (list.size > 40) Text("+${list.size - 40}", style = MaterialTheme.typography.bodySmall)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = preview
                    val t = text
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = current.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else if (t != null) {
                        Text(
                            t,
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Text(
                            tr("No preview for this file type. Tap “Open” to look at it.", "এই ফাইলের প্রিভিউ নেই। দেখতে “অন্য অ্যাপে খুলুন” চাপুন।"),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (pageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { page = maxOf(0, page - 1) }, enabled = page > 0) { Text("‹") }
                        Text("${page + 1} / $pageCount", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = { page = minOf(pageCount - 1, page + 1) }, enabled = page < pageCount - 1) { Text("›") }
                    }
                }

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                    onClick = {
                        saving = true
                        val toSave = list
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                toSave.count { FileUtils.commitToDownloads(context, it) != null }
                            }
                            val message = if (saved == toSave.size)
                                tr("Saved $saved file(s) to Downloads/UniversalConverter", "$saved টি ফাইল সেভ হয়েছে (Downloads/UniversalConverter)")
                            else
                                tr("Saved $saved of ${toSave.size}. ${FileUtils.lastError ?: ""}", "${toSave.size} এর মধ্যে $saved টি সেভ হয়েছে। ${FileUtils.lastError ?: ""}")
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            ResultStore.discard()
                        }
                    }
                ) { Text(if (saving) tr("Saving…", "সেভ হচ্ছে…") else tr("Save to Downloads", "Downloads এ সেভ করুন")) }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.converter.fileprovider", current.file)
                            val intent = Intent(Intent.ACTION_VIEW)
                                .setDataAndType(uri, current.mime)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            runCatching { context.startActivity(intent) }.onFailure {
                                Toast.makeText(context, tr("No app can open this file", "এই ফাইল খোলার মতো অ্যাপ নেই"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) { Text(tr("Open in another app", "অন্য অ্যাপে খুলুন")) }
                    if (canKeepWorking) {
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = { onKeepWorking(list) }) {
                            Text(tr("Keep working on it", "এটা নিয়েই কাজ চালান"))
                        }
                    }
                }
                TextButton(modifier = Modifier.fillMaxWidth(), onClick = { ResultStore.discard() }) {
                    Text(tr("← Not happy? Go back and change", "← পছন্দ না হলে ফিরে গিয়ে বদলান"))
                }
            }
        }
    }
}
