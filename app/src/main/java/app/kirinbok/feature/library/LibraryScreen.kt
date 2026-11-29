package app.kirinbok.feature.library
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.kirinbok.data.library.LibraryEntry
import app.kirinbok.data.library.LibraryStore
import app.kirinbok.engine.extensions.ExtensionKind

@Composable
fun LibraryScreen() {
    val context = LocalContext.current
    val entries by LibraryStore.entries.collectAsState()
    var selectedFilter by rememberSaveable { mutableStateOf("All") }

    LaunchedEffect(context) { LibraryStore.load(context) }

    val visible = entries.filter { entry ->
        when (selectedFilter) {
            "Anime" -> entry.kind == ExtensionKind.ANIME
            "Manga" -> entry.kind == ExtensionKind.MANGA
            "Favourites" -> entry.isFavorite
            else -> true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Your library", style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Anime", "Manga", "Favourites").forEach { filter ->
                        FilterChip(selected = selectedFilter == filter, onClick = { selectedFilter = filter }, label = { Text(filter) })
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            item {
                Text("Nothing saved here yet. Entries added by Anime and Manga detail screens will appear here.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(visible, key = { it.id }) { entry ->
                LibraryEntryCard(
                    entry = entry,
                    onFavorite = { LibraryStore.setFavorite(context, entry.id, !entry.isFavorite) },
                    onRemove = { LibraryStore.remove(context, entry.id) },
                )
            }
        }
    }
}

@Composable
private fun LibraryEntryCard(entry: LibraryEntry, onFavorite: () -> Unit, onRemove: () -> Unit) {
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium)
                    Text(entry.kind.name + " • " + entry.sourceName,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onFavorite) {
                    Icon(if (entry.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (entry.isFavorite) "Remove from favourites" else "Add to favourites")
                }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = "Remove from library") }
            }
            if (entry.progressLabel.isNotBlank()) {
                Text(entry.progressLabel + " • " + (entry.progressFraction * 100f).toInt() + "%", style = MaterialTheme.typography.bodySmall)
            }
            entry.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
        }
    }
}
