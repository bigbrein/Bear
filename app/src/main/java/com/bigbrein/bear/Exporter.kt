package com.bigbrein.bear

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SavedFile(val path: String, val uri: Uri, val mime: String)

/**
 * Moves finished files from the app's private cache into the public
 * Download/Bear folder using MediaStore (no storage permission needed on Android 10+).
 */
object Exporter {
    private const val ROOT = "Download/Bear"

    // Leftovers yt-dlp may leave behind that the user doesn't want.
    private val skipExtensions = setOf("part", "ytdl", "json", "temp")
    private val imageExtensions = setOf("jpg", "jpeg", "webp", "png")

    /** Thumbnails next to a video/audio file of the same name are leftovers; a lone image is the download. */
    private fun isLeftover(file: File): Boolean {
        val ext = file.extension.lowercase()
        if (ext in skipExtensions) return true
        if (ext !in imageExtensions) return false
        return file.parentFile?.listFiles()?.any {
            it != file && it.nameWithoutExtension == file.nameWithoutExtension &&
                it.extension.lowercase() !in imageExtensions
        } == true
    }

    suspend fun exportAll(context: Context, workDir: File): List<SavedFile> = withContext(Dispatchers.IO) {
        val saved = mutableListOf<SavedFile>()
        workDir.walkTopDown()
            .filter { it.isFile && !isLeftover(it) }
            .forEach { file ->
                val subDir = file.parentFile!!.relativeTo(workDir).path
                val relativePath = if (subDir.isEmpty()) "$ROOT/" else "$ROOT/$subDir/"
                copyToDownloads(context, file, relativePath)?.let { saved += it }
            }
        workDir.deleteRecursively()
        saved
    }

    private fun copyToDownloads(context: Context, file: File, relativePath: String): SavedFile? {
        val resolver = context.contentResolver
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: return null
        return try {
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            SavedFile(relativePath + file.name, uri, mime)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }
}
