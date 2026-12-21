package com.bigbrein.bear

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Full-screen list for choosing which playlist items to download. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistPicker(
    info: MediaInfo,
    selected: Set<Int>,
    onSelect: (Set<Int>) -> Unit,
    onDone: () -> Unit,
) {
    var range by rememberSaveable { mutableStateOf("") }
    val parsed = ItemSelection.parse(range, info.entries.size)
    BackHandler(onBack = onDone)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${selected.size} of ${info.entries.size} selected") },
                actions = {
                    TextButton(onClick = { onSelect(info.defaultSelection()) }) { Text("All") }
                    TextButton(onClick = { onSelect(emptySet()) }) { Text("None") }
                },
            )
        },
        bottomBar = {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("Done") }
        },
        modifier = Modifier.imePadding(),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = range,
                    onValueChange = { range = it },
                    label = { Text("By number, e.g. 1-20, 35") },
                    singleLine = true,
                    isError = range.isNotBlank() && parsed == null,
                    modifier = Modifier.weight(1f),
                )
                TextButton(enabled = parsed != null, onClick = { parsed?.let(onSelect) }) { Text("Select") }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(info.entries, key = { it.index }) { entry ->
                    val checked = entry.index in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(value = checked, role = Role.Checkbox) { on ->
                                onSelect(if (on) selected + entry.index else selected - entry.index)
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Thumbnail(entry.thumbnail, Modifier.width(80.dp).height(46.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${entry.index}. ${entry.title}", style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val details = listOfNotNull(
                                entry.durationSeconds?.let { formatDuration(it.toLong()) }, entry.uploader)
                            if (details.isNotEmpty()) {
                                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
