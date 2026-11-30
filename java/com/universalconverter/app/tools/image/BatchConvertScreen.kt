package com.universalconverter.app.tools.image

import android.graphics.Bitmap
import android.net.Uri
import com.universalconverter.app.core.io.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.ui.FormatSelector
import com.universalconverter.app.core.ui.LabeledSlider
import com.universalconverter.app.core.ui.NoteText
import com.universalconverter.app.core.ui.StatusText
import com.universalconverter.app.core.ui.ToolScaffold
import com.universalconverter.app.core.util.FileUtils
import com.universalconverter.app.core.util.ImageResizer
import com.universalconverter.app.core.util.OutFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private class SizeOption(val label: String, val maxSide: Int)

private val sizeOptions = listOf(
    SizeOption("Original", 0),
    SizeOption("3000 px", 3000),
    SizeOption("2000 px", 2000),
    SizeOption("1600 px", 1600),
    SizeOption("1280 px", 1280),
    SizeOption("1024 px", 1024),
    SizeOption("800 px", 800)
)

/** Converts many images at once (JPG / PNG / WEBP) with optional quality and size reduction. */
@Composable
fun BatchConvertScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val picked = remember { mutableStateListOf<Uri>() }
    var format by remember { mutableStateOf(OutFormat.JPG) }
    var quality by remember { mutableFloatStateOf(90f) }
    var sizeIndex by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { if (!picked.contains(it)) picked.add(it) }
    }

    ToolScaffold(title = "Image Format Converter", mode = ToolMode.OFFLINE, onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(arrayOf("image/*")) }, enabled = !busy) { Text("Add images") }
            if (picked.isNotEmpty()) OutlinedButton(onClick = { picked.clear(); status = "" }, enabled = !busy) { Text("Clear") }
        }

        if (picked.isNotEmpty()) {
            Text("${picked.size} image(s) selected", style = MaterialTheme.typography.titleSmall)
            picked.take(6).forEach { Text("• " + FileUtils.displayName(context, it), style = MaterialTheme.typography.bodySmall) }
            if (picked.size > 6) NoteText("…and ${picked.size - 6} more")

            Text("Convert to", style = MaterialTheme.typography.titleSmall)
            FormatSelector(format, { format = it })

            if (format.lossy) {
                LabeledSlider("Quality: ${quality.roundToInt()}%", quality, 30f..100f, { quality = it })
            }

            Text("Longest side", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sizeOptions.forEachIndexed { i, o ->
                    FilterChip(selected = sizeIndex == i, onClick = { sizeIndex = i }, label = { Text(o.label) })
                }
            }

            Button(
                enabled = !busy,
                onClick = {
                    val list = picked.toList()
                    val target = format
                    val q = quality.roundToInt()
                    val side = sizeOptions[sizeIndex].maxSide
                    busy = true
                    progress = 0f
                    status = "Converting…"
                    scope.launch {
                        var ok = 0
                        val failed = ArrayList<String>()
                        withContext(Dispatchers.IO) {
                            list.forEachIndexed { i, uri ->
                                val name = FileUtils.displayName(context, uri)
                                val base = FileUtils.safeName(name.substringBeforeLast('.')).ifEmpty { "image" }
                                var bmp: Bitmap? = null
                                var flat: Bitmap? = null
                                try {
                                    val loaded = FileUtils.loadBitmap(context, uri, if (side == 0) 8000 else side * 2)
                                    bmp = loaded
                                    if (loaded == null) {
                                        failed.add(name)
                                    } else {
                                        var current: Bitmap = loaded
                                        if (side > 0 && maxOf(current.width, current.height) > side) {
                                            val k = side.toFloat() / maxOf(current.width, current.height)
                                            val w = maxOf(1, (current.width * k).roundToInt())
                                            val h = maxOf(1, (current.height * k).roundToInt())
                                            val scaled = Bitmap.createScaledBitmap(current, w, h, true)
                                            if (scaled !== current) {
                                                current.recycle()
                                                current = scaled
                                                bmp = scaled
                                            }
                                        }
                                        val flattened: Bitmap? =
                                            if (target == OutFormat.JPG) ImageResizer.flattenOnWhite(current) else null
                                        flat = flattened
                                        val source: Bitmap = flattened ?: current
                                        val saved = FileUtils.saveToDownloads(context, "$base.${target.ext}", target.mime) { out ->
                                            source.compress(target.compressFormat(), if (target.lossy) q else 100, out)
                                        }
                                        if (saved != null) ok++ else failed.add(name)
                                    }
                                } catch (e: Exception) {
                                    failed.add(name)
                                } catch (e: OutOfMemoryError) {
                                    failed.add(name)
                                } finally {
                                    flat?.recycle()
                                    bmp?.recycle()
                                }
                                progress = (i + 1).toFloat() / list.size
                            }
                        }
                        status = buildString {
                            append("Converted $ok of ${list.size} image(s) to ${target.label}. Ready. Check them, then tap Save.")
                            if (failed.isNotEmpty()) append(" Failed: ").append(failed.take(5).joinToString(", "))
                        }
                        busy = false
                    }
                }
            ) { Text(if (busy) "Converting…" else "Convert ${picked.size} image(s)") }
        }

        if (busy) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        StatusText(status)
        NoteText("PNG keeps transparency. JPG has no transparency, so transparent areas become white. Photos are never uploaded.")
    }
}
