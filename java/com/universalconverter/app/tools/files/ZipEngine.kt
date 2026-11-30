package com.universalconverter.app.tools.files

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.universalconverter.app.core.util.FileUtils
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ZipItem(val name: String, val size: Long)

class ExtractReport(
    val extracted: Int,
    val bytes: Long,
    val skipped: List<String>,
    val error: String?
)

/** ZIP create / list / extract that streams everything (no big temp copies) and rejects unsafe paths. */
object ZipEngine {

    /** Hard limits so a malicious "zip bomb" cannot fill the phone. */
    private const val MAX_ENTRIES = 20_000
    private const val MAX_TOTAL_BYTES = 6L * 1024 * 1024 * 1024

    /** Creates a ZIP from the picked files. Names inside the ZIP are made unique. */
    fun create(
        context: Context,
        uris: List<Uri>,
        out: OutputStream,
        onProgress: (Int, Int) -> Unit
    ) {
        val used = HashSet<String>()
        ZipOutputStream(out.buffered()).use { zip ->
            zip.setLevel(6)
            uris.forEachIndexed { index, uri ->
                onProgress(index, uris.size)
                val base = FileUtils.safeName(FileUtils.displayName(context, uri)).ifEmpty { "file_${index + 1}" }
                val name = uniqueName(base, used)
                zip.putNextEntry(ZipEntry(name))
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot read $name")
                input.use { it.copyTo(zip) }
                zip.closeEntry()
            }
            onProgress(uris.size, uris.size)
        }
    }

    private fun uniqueName(base: String, used: MutableSet<String>): String {
        if (used.add(base)) return base
        val dot = base.lastIndexOf('.')
        val stem = if (dot > 0) base.substring(0, dot) else base
        val ext = if (dot > 0) base.substring(dot) else ""
        var n = 2
        while (true) {
            val candidate = "$stem ($n)$ext"
            if (used.add(candidate)) return candidate
            n++
        }
    }

    /** Lists the files inside a ZIP (names and sizes) without extracting anything. */
    fun list(context: Context, uri: Uri, limit: Int = 500): List<ZipItem> {
        val result = ArrayList<ZipItem>()
        val raw = context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open the ZIP")
        ZipInputStream(raw.buffered()).use { zin ->
            val buffer = ByteArray(32 * 1024)
            while (result.size < limit) {
                val entry = zin.nextEntry ?: break
                if (entry.isDirectory) continue
                var size = entry.size
                if (size < 0) {
                    size = 0
                    while (true) {
                        val n = zin.read(buffer)
                        if (n < 0) break
                        size += n
                    }
                }
                result.add(ZipItem(entry.name, size))
            }
        }
        return result
    }

    /**
     * Turns an entry name into a safe relative path, or null when it tries to escape the target folder
     * (for example "../../x" or an absolute path).
     */
    fun safeRelative(entryName: String): String? {
        val parts = entryName.replace('\\', '/').split('/')
        val clean = ArrayList<String>()
        for (part in parts) {
            if (part.isEmpty() || part == ".") continue
            if (part == "..") return null
            if (part.contains(':') && clean.isEmpty()) return null // "C:" style absolute paths
            val safe = FileUtils.safeName(part)
            if (safe.isEmpty()) return null
            clean.add(safe)
        }
        return if (clean.isEmpty()) null else clean.joinToString("/")
    }

    fun mimeFor(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    /** Extracts every file into Downloads/UniversalConverter/<folder>/ keeping the inner folder structure. */
    fun extractAll(
        context: Context,
        uri: Uri,
        folder: String,
        onProgress: (Int) -> Unit
    ): ExtractReport {
        var count = 0
        var total = 0L
        val skipped = ArrayList<String>()
        var failure: String? = null
        val raw = context.contentResolver.openInputStream(uri)
            ?: return ExtractReport(0, 0, emptyList(), "Cannot open the ZIP")
        try {
            ZipInputStream(raw.buffered()).use { zin ->
                var seen = 0
                while (true) {
                    val entry = zin.nextEntry ?: break
                    if (entry.isDirectory) continue
                    seen++
                    if (seen > MAX_ENTRIES) {
                        failure = "Too many files in the ZIP (limit $MAX_ENTRIES)."
                        break
                    }
                    val rel = safeRelative(entry.name)
                    if (rel == null) {
                        skipped.add(entry.name)
                        continue
                    }
                    val dir = rel.substringBeforeLast('/', "")
                    val fileName = rel.substringAfterLast('/')
                    val sub = if (dir.isEmpty()) folder else "$folder/$dir"
                    val budget = MAX_TOTAL_BYTES - total
                    var written = 0L
                    val saved = FileUtils.saveToDownloadsIn(context, sub, fileName, mimeFor(fileName)) { out ->
                        written = copyLimited(zin, out, budget)
                    }
                    if (saved == null) {
                        failure = FileUtils.lastError ?: "Could not save $fileName"
                        break
                    }
                    total += written
                    count++
                    onProgress(count)
                }
            }
        } catch (e: Exception) {
            failure = e.message ?: e.javaClass.simpleName
        }
        return ExtractReport(count, total, skipped, failure)
    }

    /** Copies at most [limit] bytes; throws when the entry is larger (zip-bomb protection). */
    private fun copyLimited(input: InputStream, out: OutputStream, limit: Long): Long {
        val buffer = ByteArray(64 * 1024)
        var done = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            done += n
            if (done > limit) throw IllegalStateException("The ZIP is larger than the safe limit")
            out.write(buffer, 0, n)
        }
        return done
    }
}
