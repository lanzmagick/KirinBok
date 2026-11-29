package app.kirinbok.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.kirinbok.data.downloads.DownloadQueueStore
import app.kirinbok.data.downloads.DownloadTaskState
import app.kirinbok.data.manga.MangaOfflineStore
import app.kirinbok.engine.extensions.manga.MangaDownloadManager
import kotlinx.coroutines.delay

@Composable
fun DownloadsScreen() {
    val context = LocalContext.current
    var tasks by remember { mutableStateOf(DownloadQueueStore.tasks(context)) }
    var offlineBytes by remember { mutableStateOf(MangaOfflineStore.storageBytes(context)) }

    LaunchedEffect(context) {
        MangaDownloadManager.reconcile(context)
        while (true) {
            tasks = DownloadQueueStore.tasks(context)
            offlineBytes = MangaOfflineStore.storageBytes(context)
            delay(500)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Downloads", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Manga chapters are saved in app-private storage. Anime episode downloads will use the separate Player/Anime engine.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Offline Manga: " + formatBytes(offlineBytes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (tasks.isEmpty()) {
            item { Text("No downloads in the queue.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(tasks, key = { it.id }) { task ->
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                        Text(task.kind.name + " • " + task.state.name)
                        Text(
                            (task.progressFraction * 100f).toInt().toString() + "% • " + task.destination,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        task.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            when (task.state) {
                                DownloadTaskState.DOWNLOADING -> TextButton(onClick = {
                                    MangaDownloadManager.pause(context, task.id)
                                }) { Text("Pause") }
                                DownloadTaskState.QUEUED,
                                DownloadTaskState.PAUSED,
                                DownloadTaskState.FAILED -> TextButton(onClick = {
                                    MangaDownloadManager.resume(context, task.id)
                                }) { Text(if (task.state == DownloadTaskState.FAILED) "Retry" else "Resume") }
                                DownloadTaskState.COMPLETED -> TextButton(onClick = {
                                    MangaDownloadManager.remove(context, task.id, deleteOfflineChapter = true)
                                    offlineBytes = MangaOfflineStore.storageBytes(context)
                                }) { Text("Delete offline") }
                                DownloadTaskState.CANCELLED -> TextButton(onClick = {
                                    MangaDownloadManager.remove(context, task.id)
                                }) { Text("Remove") }
                            }
                            if (task.state == DownloadTaskState.DOWNLOADING ||
                                task.state == DownloadTaskState.QUEUED ||
                                task.state == DownloadTaskState.PAUSED ||
                                task.state == DownloadTaskState.FAILED
                            ) {
                                TextButton(onClick = { MangaDownloadManager.cancel(context, task.id) }) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return bytes.toString() + " B"
    val kib = bytes / 1024.0
    if (kib < 1024.0) return "%.1f KiB".format(kib)
    val mib = kib / 1024.0
    if (mib < 1024.0) return "%.1f MiB".format(mib)
    return "%.2f GiB".format(mib / 1024.0)
}
