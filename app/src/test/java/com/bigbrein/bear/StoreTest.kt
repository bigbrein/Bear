package com.bigbrein.bear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreTest {
    private val options = DownloadOptions(Mode.VIDEO, 1080, AudioFormat.OPUS, AudioQuality.K192, Subtitles.AUTO, "en, id")
    private fun task(state: TaskState, items: String? = null) =
        DownloadTask("id-$state", "https://x.com/a", "A \"quoted\" title ✓", null, options, items, state, message = "m")

    @Test fun tasksRoundTrip() {
        val tasks = listOf(task(TaskState.DONE), task(TaskState.QUEUED, "1-3,7"), task(TaskState.FAILED),
            task(TaskState.CANCELLED).copy(options = DownloadOptions(), thumbnail = "https://t/x.jpg"))
        assertEquals(tasks, Json.tasksFrom(Json.tasksToString(tasks)))
    }

    @Test fun interruptedTasksAreQueuedAgain() {
        val restored = Json.tasksFrom(Json.tasksToString(listOf(task(TaskState.DOWNLOADING), task(TaskState.SAVING))))
        assertTrue(restored.all { it.state == TaskState.QUEUED })
    }

    @Test fun historyRoundTrips() {
        val items = listOf(HistoryItem("content://1", "a.mp4", "video/mp4", "https://x", null, 5_000_000_000),
            HistoryItem("content://2", "b.mp3", "audio/mpeg", "https://y", "https://t", 1))
        assertEquals(items, Json.historyFrom(Json.historyToString(items)))
    }
}

class AccountsTest {
    @Test fun matchesSitesByExactDomain() {
        assertEquals(Site.X, Site.forUrl("https://twitter.com/a/status/1"))
        assertEquals(Site.INSTAGRAM, Site.forUrl("https://www.instagram.com/reel/abc/?x=1"))
        assertEquals(Site.REDDIT, Site.forUrl("https://v.redd.it/abc"))
        assertEquals(Site.TIKTOK, Site.forUrl("https://vm.tiktok.com/abc/"))
        // Must never hand a login to a look-alike address.
        assertNull(Site.forUrl("https://notx.com/a"))
        assertNull(Site.forUrl("https://instagram.com.evil.example/a"))
        assertNull(Site.forUrl("https://instagram.com@evil.example/a"))
        assertNull(Site.forUrl("not a link"))
    }

    @Test fun writesCookieFile() {
        val cookies = parseCookieHeader("sessionid=a%3D=b; csrftoken=xyz; ; flag")
        assertEquals(mapOf("sessionid" to "a%3D=b", "csrftoken" to "xyz"), cookies)
        assertTrue(cookieFileText("x.com", cookies).contains("\n.x.com\tTRUE\t/\tTRUE\t4102444800\tsessionid\ta%3D=b\n"))
    }

    @Test fun subtitleLanguagesAreSanitised() {
        assertEquals("en,en-orig,en-([A-Z][A-Z]|Han[st])",
            DownloadOptions(subtitleLanguages = "en, --exec, .*").subtitlePattern())
        assertTrue(DownloadOptions(subtitleLanguages = "").subtitlePattern().startsWith("en,"))
    }
}
