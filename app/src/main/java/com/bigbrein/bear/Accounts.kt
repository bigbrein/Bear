package com.bigbrein.bear

import android.content.Context
import android.webkit.CookieManager
import java.io.File
import java.net.URI
import java.util.UUID

/** Sites Bear can log in to. [loginCookie] only exists while logged in. */
enum class Site(
    val label: String,
    val loginUrl: String,
    val cookieDomain: String,
    val loginCookie: String,
    private val hosts: Set<String>,
) {
    INSTAGRAM("Instagram", "https://www.instagram.com/accounts/login/", "instagram.com", "sessionid",
        setOf("instagram.com", "instagr.am")),
    X("X", "https://x.com/i/flow/login", "x.com", "auth_token", setOf("x.com", "twitter.com", "t.co")),
    TIKTOK("TikTok", "https://www.tiktok.com/login", "tiktok.com", "sessionid", setOf("tiktok.com")),
    REDDIT("Reddit", "https://www.reddit.com/login/", "reddit.com", "reddit_session",
        setOf("reddit.com", "redd.it"));

    val cookieUrl get() = "https://www.$cookieDomain/"

    companion object {
        fun forUrl(url: String): Site? {
            val host = runCatching { URI(url.trim()).host }.getOrNull()?.lowercase() ?: return null
            return entries.firstOrNull { s -> s.hosts.any { host == it || host.endsWith(".$it") } }
        }
    }
}

/**
 * Logins live in the app's private WebView cookie store. They are handed to yt-dlp through a
 * short-lived file, and only the cookies of the site being downloaded from.
 */
object Accounts {
    private fun cookies(site: Site): Map<String, String> =
        // Throws if the phone has no usable WebView; treat that as "not logged in".
        runCatching { CookieManager.getInstance().getCookie(site.cookieUrl) }.getOrNull()
            ?.let(::parseCookieHeader).orEmpty()

    fun isLoggedIn(site: Site): Boolean = !cookies(site)[site.loginCookie].isNullOrEmpty()

    fun logOut(site: Site) {
        val manager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        for (name in cookies(site).keys) {
            // The same name can be set for the exact host or the whole domain; expire both.
            for (domain in listOf("", "; Domain=.${site.cookieDomain}")) {
                manager.setCookie(site.cookieUrl, "$name=; Path=/; Max-Age=0; Secure$domain")
            }
        }
        manager.flush()
    }

    private fun dir(context: Context) = File(context.noBackupFilesDir, "cookies")

    /** Removes cookie files left over if the app was killed mid-download. */
    fun cleanUp(context: Context) {
        dir(context).deleteRecursively()
    }

    /** Runs [block] with a cookie file for [url]'s site, or null if not logged in there. */
    fun <T> withCookieFile(context: Context, url: String, block: (File?) -> T): T {
        val site = Site.forUrl(url)
        val cookies = site?.let(::cookies).orEmpty()
        if (site == null || cookies[site.loginCookie].isNullOrEmpty()) return block(null)
        val file = File(dir(context).apply { mkdirs() }, "${UUID.randomUUID()}.txt")
        return try {
            file.writeText(cookieFileText(site.cookieDomain, cookies))
            block(file)
        } finally {
            file.delete()
        }
    }
}

/** Parses "a=1; b=2". Values may themselves contain "=". */
internal fun parseCookieHeader(header: String): Map<String, String> =
    header.split(';').mapNotNull { part ->
        val name = part.substringBefore('=').trim()
        if (name.isEmpty() || '=' !in part) null else name to part.substringAfter('=').trim()
    }.toMap()

/** Netscape cookies.txt format, which yt-dlp's --cookies reads. */
internal fun cookieFileText(domain: String, cookies: Map<String, String>): String = buildString {
    append("# Netscape HTTP Cookie File\n")
    for ((name, value) in cookies) {
        if ((name + value).any { it == '\t' || it == '\n' || it == '\r' }) continue
        append(".$domain\tTRUE\t/\tTRUE\t4102444800\t$name\t$value\n")
    }
}
