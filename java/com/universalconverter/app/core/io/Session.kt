package com.universalconverter.app.core.io

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult as platformLauncher
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import java.io.File

/** Which kind of system picker inside a tool should receive the document that is already chosen. */
enum class Feed { DOC, CONTENT, MULTI }

/** The document the user picked or scanned once; every tool then works on it. */
class Workspace(val pdfs: List<Uri>, val images: List<Uri>, val name: String) {
    val hasPdf: Boolean get() = pdfs.isNotEmpty()
    val hasImages: Boolean get() = images.isNotEmpty()
    val count: Int get() = if (hasPdf) pdfs.size else images.size
}

object Session {

    var workspace by mutableStateOf<Workspace?>(null)

    private var armedFeed: Feed? = null
    private var armedUris: List<Uri> = emptyList()

    /** Called right before a tool opens: its first matching picker is answered with these files. */
    fun arm(feed: Feed?, uris: List<Uri>) {
        armedFeed = feed
        armedUris = uris
    }

    fun disarm() {
        armedFeed = null
        armedUris = emptyList()
    }

    /** Returns the value for a picker of this kind once, or null. */
    fun takeFor(feed: Feed): Any? {
        if (armedFeed != feed || armedUris.isEmpty()) return null
        val uris = armedUris
        disarm()
        return if (feed == Feed.MULTI) uris else uris.first()
    }
}

/** Where the picked / scanned working copies live. Cleared when the app starts. */
object SessionFiles {
    fun dir(context: Context): File = File(context.cacheDir, "session").apply { mkdirs() }

    fun clear(context: Context) {
        File(context.cacheDir, "session").deleteRecursively()
    }

    fun copyIn(context: Context, source: Uri, fileName: String): Uri? = runCatching {
        val target = File(dir(context), "${System.nanoTime()}_$fileName")
        val input = context.contentResolver.openInputStream(source) ?: return null
        input.use { i -> target.outputStream().use { o -> i.copyTo(o) } }
        Uri.fromFile(target)
    }.getOrNull()

    /** Result of the Google scanner: the PDF and the page images. */
    fun fromScan(context: Context, name: String, pdf: Uri?, pages: List<Uri>): Workspace? {
        val pdfCopy = if (pdf != null) copyIn(context, pdf, "scan.pdf") else null
        val imageCopies = pages.mapIndexedNotNull { i, u -> copyIn(context, u, "page_${i + 1}.jpg") }
        if (pdfCopy == null && imageCopies.isEmpty()) return null
        return Workspace(listOfNotNull(pdfCopy), imageCopies, name)
    }

    /** Files picked from the phone's folders. Nothing is copied. */
    fun fromPicked(context: Context, uris: List<Uri>): Workspace? {
        val types = uris.map { context.contentResolver.getType(it).orEmpty() }
        val pdfs = uris.filterIndexed { i, _ -> types[i] == "application/pdf" }
        val images = uris.filterIndexed { i, _ -> types[i].startsWith("image/") }
        if (pdfs.isEmpty() && images.isEmpty()) return null
        val first = if (pdfs.isNotEmpty()) pdfs.first() else images.first()
        val name = com.universalconverter.app.core.util.FileUtils.displayName(context, first)
        val label = if (uris.size > 1) "$name +${uris.size - 1}" else name
        return Workspace(pdfs, if (pdfs.isEmpty()) images else emptyList(), label)
    }

    /** A tool result the user wants to keep working on: move it out of the "staged" cache. */
    fun fromStaged(context: Context, items: List<StagedFile>): Workspace? {
        val pdfs = ArrayList<Uri>()
        val images = ArrayList<Uri>()
        for (item in items) {
            val target = File(dir(context), "${System.nanoTime()}_${item.name}")
            val moved = runCatching {
                if (!item.file.renameTo(target)) {
                    item.file.copyTo(target, overwrite = true)
                    item.file.delete()
                }
                true
            }.getOrDefault(false)
            if (!moved) continue
            if (item.mime == "application/pdf") pdfs.add(Uri.fromFile(target))
            else if (item.mime.startsWith("image/")) images.add(Uri.fromFile(target))
        }
        if (pdfs.isEmpty() && images.isEmpty()) return null
        val label = items.first().name + if (items.size > 1) " +${items.size - 1}" else ""
        return Workspace(pdfs, if (pdfs.isEmpty()) images else emptyList(), label)
    }
}

// ------------------------------------------------------------------------------------------
// Drop-in replacement for androidx.activity.compose.rememberLauncherForActivityResult.
// Tools keep their own code; the first matching picker is answered automatically when the tool
// was opened for an already chosen document. Later taps open the normal system picker.
// ------------------------------------------------------------------------------------------
class SmartLauncher<I>(private val real: ActivityResultLauncher<I>) {
    fun launch(input: I) {
        real.launch(input)
    }
}

private fun feedOf(contract: Any): Feed? = when (contract) {
    is ActivityResultContracts.OpenDocument -> Feed.DOC
    is ActivityResultContracts.GetContent -> Feed.CONTENT
    is ActivityResultContracts.OpenMultipleDocuments -> Feed.MULTI
    is ActivityResultContracts.GetMultipleContents -> Feed.MULTI
    else -> null
}

@Composable
fun <I, O> rememberLauncherForActivityResult(
    contract: ActivityResultContract<I, O>,
    onResult: (O) -> Unit
): SmartLauncher<I> {
    val real = platformLauncher(contract, onResult)
    val latest by rememberUpdatedState(onResult)
    val feed = remember(contract) { feedOf(contract) }
    if (feed != null) {
        LaunchedEffect(Unit) {
            val value = Session.takeFor(feed)
            if (value != null) {
                @Suppress("UNCHECKED_CAST")
                latest(value as O)
            }
        }
    }
    return remember(real) { SmartLauncher(real) }
}
