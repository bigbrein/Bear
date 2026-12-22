package com.bigbrein.bear

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/** Shows a site's own login page. Closes by itself once the site has logged the user in. */
class LoginActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_SITE = "site"
        fun intent(context: Context, site: Site): Intent =
            Intent(context, LoginActivity::class.java).putExtra(EXTRA_SITE, site.name)
    }

    private var webView: WebView? = null

    @SuppressLint("SetJavaScriptEnabled") // login pages need it
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val site = Site.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_SITE) }
        val web = runCatching { WebView(this) }.getOrNull()
        if (site == null || web == null) {
            finish()
            return
        }
        webView = web
        var host by mutableStateOf("")

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient = object : WebViewClient() {
            // Stay on web pages; ignore links that try to open other apps.
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                request.url.scheme != "https"

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                host = view.url?.let { android.net.Uri.parse(it).host }.orEmpty()
                closeIfLoggedIn(site)
            }

            override fun onPageFinished(view: WebView, url: String?) = closeIfLoggedIn(site)
        }
        web.loadUrl(site.loginUrl)

        setContent {
            BearTheme {
                BackHandler { if (web.canGoBack()) web.goBack() else finish() }
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text("Log in to ${site.label}", style = MaterialTheme.typography.titleMedium)
                                    Text(host, style = MaterialTheme.typography.bodySmall)
                                }
                            },
                            actions = { TextButton(onClick = ::finish) { Text("Close") } },
                        )
                    },
                ) { padding ->
                    AndroidView(factory = { web }, modifier = Modifier.fillMaxSize().padding(padding).imePadding())
                }
            }
        }
    }

    private fun closeIfLoggedIn(site: Site) {
        if (isFinishing || !Accounts.isLoggedIn(site)) return
        CookieManager.getInstance().flush()
        setResult(RESULT_OK)
        finish()
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }
}
