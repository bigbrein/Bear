package com.bigbrein.bear

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One downloaded file. */
data class HistoryItem(
    val uri: String,
    val name: String,
    val mime: String,
    val sourceUrl: String,
    val thumbnail: String?,
    val savedAt: Long,
)

/** Files Bear has saved, newest first. */
object History {
    private const val MAX_ITEMS = 1000
    private val _items = MutableStateFlow<List<HistoryItem>>(emptyList())
    val items: StateFlow<List<HistoryItem>> = _items.asStateFlow()

    fun restore(items: List<HistoryItem>) { _items.value = items }
    fun add(new: List<HistoryItem>) = _items.update { (new + it).take(MAX_ITEMS) }
    fun remove(uri: String) = _items.update { list -> list.filterNot { it.uri == uri } }
}

/** Keeps the queue and history on disk so they survive Android closing the app. */
object Store {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: Context) {
        val queueFile = AtomicFile(File(context.filesDir, "queue.json"))
        val historyFile = AtomicFile(File(context.filesDir, "history.json"))
        History.restore(read(historyFile, Json::historyFrom))
        DownloadQueue.restore(read(queueFile, Json::tasksFrom))

        // Partial files of unfinished tasks are kept so they resume; everything else is junk.
        val keep = DownloadQueue.tasks.value.filterNot { it.state.isFinished }.map { it.id }.toSet()
        val junk = File(context.cacheDir, "downloads").listFiles().orEmpty().filter { it.name !in keep }
        scope.launch { junk.forEach { it.deleteRecursively() } }

        scope.launch {
            // Progress changes many times a second and isn't worth saving.
            DownloadQueue.tasks.map { list -> list.map { it.copy(progress = 0f, etaSeconds = 0, playlistItem = null) } }
                .distinctUntilChanged().drop(1).collect { write(queueFile, Json.tasksToString(it)) }
        }
        scope.launch { History.items.drop(1).collect { write(historyFile, Json.historyToString(it)) } }
    }

    private fun <T> read(file: AtomicFile, parse: (String) -> List<T>): List<T> {
        if (!file.baseFile.exists()) return emptyList()
        return runCatching { parse(file.readFully().decodeToString()) }
            .onFailure { Log.w("Bear", "Ignoring unreadable ${file.baseFile.name}", it) }
            .getOrDefault(emptyList())
    }

    private fun write(file: AtomicFile, text: String) {
        runCatching {
            val out = file.startWrite()
            try {
                out.write(text.encodeToByteArray())
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        }.onFailure { Log.w("Bear", "Couldn't save ${file.baseFile.name}", it) }
    }
}

object Json {
    private fun JSONObject.str(key: String): String? = if (isNull(key)) null else getString(key)
    private fun <T> JSONArray.mapObjects(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }

    fun tasksToString(tasks: List<DownloadTask>): String = JSONArray(tasks.map { t ->
        JSONObject()
            .put("id", t.id).put("url", t.url).put("title", t.title).put("thumbnail", t.thumbnail)
            .put("playlistItems", t.playlistItems).put("state", t.state.name).put("message", t.message)
            .put("mode", t.options.mode.name).put("maxHeight", t.options.maxHeight)
            .put("audioFormat", t.options.audioFormat.name).put("audioQuality", t.options.audioQuality.name)
            .put("subtitles", t.options.subtitles.name).put("subtitleLanguages", t.options.subtitleLanguages)
    }).toString()

    fun tasksFrom(text: String): List<DownloadTask> = JSONArray(text).mapObjects { j ->
        val state = TaskState.valueOf(j.getString("state"))
        DownloadTask(
            id = j.getString("id"),
            url = j.getString("url"),
            title = j.getString("title"),
            thumbnail = j.str("thumbnail"),
            playlistItems = j.str("playlistItems"),
            // Whatever was running when the app was closed goes back in the queue.
            state = if (state.isActive) TaskState.QUEUED else state,
            message = j.str("message"),
            options = DownloadOptions(
                mode = Mode.valueOf(j.getString("mode")),
                maxHeight = if (j.isNull("maxHeight")) null else j.getInt("maxHeight"),
                audioFormat = AudioFormat.valueOf(j.getString("audioFormat")),
                audioQuality = AudioQuality.valueOf(j.getString("audioQuality")),
                subtitles = Subtitles.valueOf(j.getString("subtitles")),
                subtitleLanguages = j.getString("subtitleLanguages"),
            ),
        )
    }

    fun historyToString(items: List<HistoryItem>): String = JSONArray(items.map { h ->
        JSONObject()
            .put("uri", h.uri).put("name", h.name).put("mime", h.mime).put("sourceUrl", h.sourceUrl)
            .put("thumbnail", h.thumbnail).put("savedAt", h.savedAt)
    }).toString()

    fun historyFrom(text: String): List<HistoryItem> = JSONArray(text).mapObjects { j ->
        HistoryItem(j.getString("uri"), j.getString("name"), j.getString("mime"), j.getString("sourceUrl"),
            j.str("thumbnail"), j.getLong("savedAt"))
    }
}
