package com.universalconverter.app.core.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.universalconverter.app.core.io.ResultStore
import com.universalconverter.app.core.io.StagedFile
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileUtils {

    /** Message of the last failed save, so screens can show a useful reason. */
    @Volatile
    var lastError: String? = null

    fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    /** Saves into Downloads/UniversalConverter using MediaStore (no permission needed, API 29+). */
    fun saveToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        write: (OutputStream) -> Unit
    ): Uri? = saveToDownloadsIn(context, null, fileName, mimeType, write)

    /**
     * Every tool "saves" through here, but the file is only parked in the app cache. The review screen
     * shows the real result and writes it to Downloads only after the user taps Save
     * (see [commitToDownloads]).
     */
    fun saveToDownloadsIn(
        context: Context,
        subFolder: String?,
        fileName: String,
        mimeType: String,
        write: (OutputStream) -> Unit
    ): Uri? {
        return try {
            val id = ResultStore.nextId()
            val dir = File(ResultStore.root(context), id.toString())
            dir.mkdirs()
            val clean = safeName(fileName).ifEmpty { "file" }
            val file = File(dir, clean)
            file.outputStream().buffered().use { write(it) }
            ResultStore.add(StagedFile(id, file, clean, mimeType, cleanSubFolder(subFolder)))
            FileProvider.getUriForFile(context, "${context.packageName}.converter.fileprovider", file)
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            null
        }
    }

    private fun cleanSubFolder(subFolder: String?): String =
        subFolder
            ?.split('/')
            ?.map { safeName(it) }
            ?.filter { it.isNotEmpty() && it != "." && it != ".." }
            ?.joinToString("/")
            .orEmpty()

    /** Copies one reviewed result into Downloads/UniversalConverter (no permission needed, API 29+). */
    fun commitToDownloads(context: Context, item: StagedFile): Uri? {
        val resolver = context.contentResolver
        val relative = if (item.subFolder.isEmpty()) "${Environment.DIRECTORY_DOWNLOADS}/UniversalConverter"
        else "${Environment.DIRECTORY_DOWNLOADS}/UniversalConverter/${item.subFolder}"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, item.name)
            put(MediaStore.Downloads.MIME_TYPE, item.mime)
            put(MediaStore.Downloads.RELATIVE_PATH, relative)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            val stream = resolver.openOutputStream(uri) ?: throw IllegalStateException("No output stream")
            stream.use { out -> item.file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            resolver.delete(uri, null, null)
            null
        }
    }

    /** Removes characters Android does not allow in file / folder names. */
    fun safeName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.').take(120)

    fun displayName(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: "document"

    fun fileSize(context: Context, uri: Uri): Long = runCatching {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.SIZE), null, null, null
        )?.use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }
    }.getOrNull() ?: -1L

    fun formatSize(bytes: Long): String =
        if (bytes >= 1024L * 1024L) "%.2f MB".format(bytes / 1048576.0)
        else "%.1f KB".format(bytes / 1024.0)

    /** Decodes with down-sampling (max side) and applies EXIF rotation. */
    fun loadBitmap(context: Context, uri: Uri, maxSide: Int = 3000): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null

        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { s ->
                when (ExifInterface(s).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrNull() ?: 0f

        if (rotation == 0f) return bmp
        val m = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }
}
