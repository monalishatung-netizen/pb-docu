package com.universalconverter.app.core.io

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import java.io.File

/** A finished tool result that waits in the cache until the user chooses to save it. */
class StagedFile(
    val id: Long,
    val file: File,
    val name: String,
    val mime: String,
    val subFolder: String
)

object ResultStore {

    val items = mutableStateListOf<StagedFile>()

    /** Changes whenever a file is added, so the review screen can wait until a tool has finished. */
    var changedAt by mutableLongStateOf(0L)

    private var counter = System.currentTimeMillis()

    @Synchronized
    fun nextId(): Long {
        counter += 1
        return counter
    }

    fun root(context: Context): File = File(context.cacheDir, "staged").apply { mkdirs() }

    fun add(item: StagedFile) {
        items.add(item)
        changedAt = System.currentTimeMillis()
    }

    /** Throws the waiting results away (the user chose to go back). */
    fun discard() {
        items.toList().forEach { it.file.parentFile?.deleteRecursively() }
        items.clear()
        changedAt = System.currentTimeMillis()
    }

    /** Forget the entries without deleting files (they were moved elsewhere). */
    fun forget() {
        items.clear()
        changedAt = System.currentTimeMillis()
    }

    fun purge(context: Context) {
        File(context.cacheDir, "staged").deleteRecursively()
        items.clear()
    }
}
