package app.kirinbok.feature.downloads
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

@Composable
fun DownloadsScreen() {
    val context = LocalContext.current
    var tasks by remember { mutableStateOf(DownloadQueueStore.tasks(context)) }
    LaunchedEffect(context) { tasks = DownloadQueueStore.tasks(context) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Downloads", style = MaterialTheme.typography.headlineMedium)
                Text("Queue storage is ready. Anime episode and manga chapter download engines will be added with their media phases.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (tasks.isEmpty()) item { Text("No downloads yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else items(tasks, key = { it.id }) { task ->
            Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium)
                Text(task.kind.name + " • " + task.state.name)
                Text((task.progressFraction * 100f).toInt().toString() + "% • " + task.destination,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                task.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } }
        }
    }
}
