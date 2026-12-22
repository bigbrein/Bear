package com.bigbrein.bear

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val items by History.items.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by remember { mutableStateOf<HistoryItem?>(null) }
    BackHandler(onBack = onBack)

    fun launchFor(item: HistoryItem, intent: Intent) {
        scope.launch {
            val problem = when {
                !withContext(Dispatchers.IO) { fileExists(context, item) } -> "This file was moved or deleted"
                runCatching { context.startActivity(intent) }.isFailure -> "No app can open this file"
                else -> return@launch
            }
            snackbar.showSnackbar(problem)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("History") }, actions = { TextButton(onClick = onBack) { Text("Done") } })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (items.isEmpty()) {
            Text("Files you download will show up here.", Modifier.padding(padding).padding(16.dp))
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            items(items, key = { it.uri }) { item ->
                Column(
                    Modifier.fillMaxWidth().clickable { launchFor(item, openIntent(item)) }
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Thumbnail(item.thumbnail, Modifier.width(80.dp).height(46.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            Text(DateUtils.getRelativeTimeSpanString(item.savedAt).toString(),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { launchFor(item, shareIntent(item)) }) { Text("Share") }
                        TextButton(onClick = { History.remove(item.uri) }) { Text("Remove from list") }
                        TextButton(onClick = { confirmDelete = item }) { Text("Delete file") }
                    }
                }
            }
        }
    }

    confirmDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this file?") },
            text = { Text("${item.name} will be deleted from your phone.") },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    scope.launch {
                        val gone = withContext(Dispatchers.IO) {
                            runCatching { context.contentResolver.delete(Uri.parse(item.uri), null, null) }
                            !fileExists(context, item)
                        }
                        if (gone) History.remove(item.uri) else snackbar.showSnackbar("Couldn't delete this file")
                    }
                }) { Text("Delete") }
            },
        )
    }
}

private fun fileExists(context: Context, item: HistoryItem): Boolean = runCatching {
    context.contentResolver.openFileDescriptor(Uri.parse(item.uri), "r")?.use { true } ?: false
}.getOrDefault(false)

private fun openIntent(item: HistoryItem) = Intent(Intent.ACTION_VIEW)
    .setDataAndType(Uri.parse(item.uri), item.mime)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

private fun shareIntent(item: HistoryItem): Intent {
    val send = Intent(Intent.ACTION_SEND).setType(item.mime)
        .putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uri))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // Lets the share sheet read the file for its preview.
    send.clipData = android.content.ClipData.newRawUri(null, Uri.parse(item.uri))
    return Intent.createChooser(send, null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun current() = Site.entries.filter(Accounts::isLoggedIn).toSet()
    var loggedIn by remember { mutableStateOf(emptySet<Site>()) }
    LifecycleResumeEffect(Unit) { // also refreshes when coming back from the login page
        loggedIn = current()
        onPauseOrDispose { }
    }
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Accounts") }, actions = { TextButton(onClick = onBack) { Text("Done") } })
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Text(
                "Some posts only download when you're logged in. You log in on the site's own page, and the " +
                    "login stays on this phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Sites can limit or ban accounts that download a lot, so consider using a spare account.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Site.entries.forEach { site ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(site.label, style = MaterialTheme.typography.titleMedium)
                        Text(if (site in loggedIn) "Logged in" else "Not logged in",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (site in loggedIn) {
                        OutlinedButton(onClick = { Accounts.logOut(site); loggedIn = current() }) { Text("Log out") }
                    } else {
                        OutlinedButton(onClick = { context.startActivity(LoginActivity.intent(context, site)) }) {
                            Text("Log in")
                        }
                    }
                }
            }
        }
    }
}
