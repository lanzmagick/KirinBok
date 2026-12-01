package app.kirinbok.feature.manga

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import app.kirinbok.engine.extensions.manga.MangaDownloadManager
import app.kirinbok.data.library.LibraryEntry
import app.kirinbok.data.library.LibraryStore
import app.kirinbok.data.manga.MangaOfflineStore
import app.kirinbok.data.manga.MangaReadingStore
import app.kirinbok.data.manga.MangaSourcePreferencesStore
import app.kirinbok.engine.extensions.ExtensionKind
import app.kirinbok.engine.extensions.manga.MangaChapter
import app.kirinbok.engine.extensions.manga.MangaDetails
import app.kirinbok.engine.extensions.manga.MangaPage
import app.kirinbok.engine.extensions.manga.MangaSearchResult
import app.kirinbok.engine.extensions.manga.MangaSourceFilterGroup
import app.kirinbok.engine.extensions.manga.MangaSourceFilterControl
import app.kirinbok.engine.extensions.manga.MangaSourceFilterOption
import app.kirinbok.engine.extensions.manga.MangaSourceFilterLogic
import app.kirinbok.engine.extensions.manga.MangaSourceRegistry
import app.kirinbok.engine.extensions.manga.RegisteredMangaSource
import app.kirinbok.feature.manga.reader.MangaReaderScreen
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MangaBrowseMode { POPULAR, LATEST }

@Composable
fun MangaScreen(onOpenExtensions: () -> Unit) {
    val context = LocalContext.current
    val sources by MangaSourceRegistry.sources.collectAsState()
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var languageFilter by rememberSaveable { mutableStateOf("") }
    var selectedSourceId by rememberSaveable { mutableStateOf("all") }
    var browseMode by rememberSaveable { mutableStateOf(MangaBrowseMode.POPULAR) }
    var browseFilterGroups by remember { mutableStateOf<List<MangaSourceFilterGroup>>(emptyList()) }
    var selectedBrowseFilters by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var browseFilterError by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Pair<RegisteredMangaSource, MangaSearchResult>>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedManga by remember { mutableStateOf<Pair<RegisteredMangaSource, MangaDetails>?>(null) }
    var chapters by remember { mutableStateOf<List<MangaChapter>>(emptyList()) }
    var chapterLoading by remember { mutableStateOf(false) }
    var selectedChapter by remember { mutableStateOf<MangaChapter?>(null) }
    var selectedPages by remember { mutableStateOf<List<MangaPage>>(emptyList()) }
    var readerLoading by remember { mutableStateOf(false) }
    var reverseChapterOrder by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(sources, query, languageFilter, selectedSourceId, browseMode, selectedBrowseFilters) {
        if (selectedManga != null || selectedChapter != null) return@LaunchedEffect
        if (sources.isEmpty()) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(if (query.isBlank()) 100 else 350)
        loading = true
        error = null
        val selected = sources.filter {
            (selectedSourceId == "all" || it.source.id.toString() == selectedSourceId) &&
                (languageFilter.isBlank() || it.source.language.equals(languageFilter.trim(), ignoreCase = true))
        }
        val collected = mutableListOf<Pair<RegisteredMangaSource, MangaSearchResult>>()
        selected.forEach { registered ->
            try {
                val sourceFilters = if (selectedSourceId == "all") {
                    MangaSourcePreferencesStore.load(context, registered.source.id)
                } else {
                    selectedBrowseFilters
                }
                val entries = when {
                    query.isNotBlank() -> registered.source.search(query.trim(), sourceFilters)
                    browseMode == MangaBrowseMode.LATEST -> registered.source.getLatest(1, sourceFilters)
                    else -> registered.source.getPopular(1, sourceFilters)
                }
                collected += entries.map { registered to it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                if (collected.isEmpty()) error = exception.message ?: "One or more Manga sources could not be searched."
            }
        }
        results = collected.distinctBy { it.first.source.id to it.second.id }
        loading = false
    }

    LaunchedEffect(sources, selectedSourceId) {
        val registered = sources.firstOrNull { it.source.id.toString() == selectedSourceId }
        browseFilterGroups = emptyList()
        selectedBrowseFilters = emptyMap()
        browseFilterError = null
        if (registered != null) {
            try {
                val groups = registered.source.getBrowseFilters()
                MangaSourceFilterLogic.validate(groups)
                browseFilterGroups = groups
                selectedBrowseFilters = MangaSourcePreferencesStore.saveAvailable(
                    context,
                    registered.source.id,
                    MangaSourcePreferencesStore.load(context, registered.source.id),
                    groups,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                browseFilterError = exception.message ?: "Unable to load this source's browse filters."
            }
        }
    }

    val selected = selectedManga
    val chapter = selectedChapter
    if (selected != null && chapter != null) {
        val readerOrder = if (reverseChapterOrder) {
            chapters.sortedByDescending { it.number ?: Float.MIN_VALUE }
        } else {
            chapters.sortedBy { it.number ?: Float.MAX_VALUE }
        }
        val readerIndex = readerOrder.indexOfFirst { it.id == chapter.id }
        MangaReaderScreen(
            manga = selected.second,
            source = selected.first.source,
            chapter = chapter,
            pages = selectedPages,
            previousChapter = readerOrder.getOrNull(readerIndex - 1),
            nextChapter = readerOrder.getOrNull(readerIndex + 1),
            onNavigateChapter = { target ->
                scope.launch {
                    readerLoading = true
                    error = null
                    try {
                        val offlinePages = MangaOfflineStore.getDownloadedPages(context, selected.second.id, target)
                        selectedPages = offlinePages ?: selected.first.source.getPages(target.id).sortedBy { it.index }
                        require(selectedPages.isNotEmpty()) { "This chapter does not contain any pages." }
                        selectedChapter = target
                    } catch (exception: Exception) {
                        error = exception.message ?: "Unable to load the selected chapter."
                    } finally {
                        readerLoading = false
                    }
                }
            },
            onBack = { selectedChapter = null },
            onPageProgress = { currentPage, pageCount ->
                MangaReadingStore.saveProgress(context, selected.first.source.id, selected.second.id, chapter.id, currentPage, pageCount)
                LibraryStore.updateProgress(
                    context,
                    libraryEntryId(selected.first, selected.second),
                    if (pageCount <= 0) 0f else (currentPage + 1).toFloat() / pageCount,
                    chapter.name,
                )
            },
        )
        return
    }

    if (selected != null) {
        MangaDetailsPanel(
            registered = selected.first,
            manga = selected.second,
            chapters = chapters,
            loading = chapterLoading,
            reverseOrder = reverseChapterOrder,
            readerLoading = readerLoading,
            error = error,
            onBack = { selectedManga = null; chapters = emptyList() },
            onReverseOrder = { reverseChapterOrder = !reverseChapterOrder },
            onToggleRead = { item ->
                val current = MangaReadingStore.state(context, selected.first.source.id, selected.second.id, item.id)
                MangaReadingStore.markRead(context, selected.first.source.id, selected.second.id, item.id, current?.isRead != true)
            },
            onOpenChapter = { item ->
                scope.launch {
                    readerLoading = true
                    error = null
                    try {
                        val offlinePages = MangaOfflineStore.getDownloadedPages(context, selected.second.id, item)
                        selectedPages = offlinePages ?: selected.first.source.getPages(item.id).sortedBy { it.index }
                        require(selectedPages.isNotEmpty()) { "This chapter does not contain any pages." }
                        LibraryStore.load(context)
                        LibraryStore.upsert(
                            context,
                            LibraryEntry(
                                id = libraryEntryId(selected.first, selected.second),
                                kind = ExtensionKind.MANGA,
                                remoteId = selected.second.id,
                                sourceId = selected.first.source.id.toString(),
                                sourceName = selected.first.source.name,
                                title = selected.second.title,
                                coverUrl = selected.second.coverUrl,
                                description = selected.second.description,
                                progressFraction = MangaReadingStore.mangaProgress(context, selected.first.source.id, selected.second.id),
                                progressLabel = item.name,
                            ),
                        )
                        selectedChapter = item
                    } catch (exception: Exception) {
                        error = exception.message ?: "Unable to load chapter pages."
                    } finally {
                        readerLoading = false
                    }
                }
            },
            onDownloadChapter = { item ->
                MangaDownloadManager.enqueue(context, selected.first, selected.second, item)
            },
            onAddToLibrary = {
                LibraryStore.load(context)
                LibraryStore.upsert(
                    context,
                    LibraryEntry(
                        id = libraryEntryId(selected.first, selected.second),
                        kind = ExtensionKind.MANGA,
                        remoteId = selected.second.id,
                        sourceId = selected.first.source.id.toString(),
                        sourceName = selected.first.source.name,
                        title = selected.second.title,
                        coverUrl = selected.second.coverUrl,
                        description = selected.second.description,
                        progressFraction = MangaReadingStore.mangaProgress(context, selected.first.source.id, selected.second.id),
                    ),
                )
            },
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Manga", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Browse and read from installed Manga sources. Anime extensions use a separate runtime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search Manga") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            )
        }
        item {
            OutlinedTextField(
                value = languageFilter,
                onValueChange = { languageFilter = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Language filter (e.g. en)") },
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = browseMode == MangaBrowseMode.POPULAR,
                    onClick = { browseMode = MangaBrowseMode.POPULAR },
                    label = { Text("Popular") },
                )
                FilterChip(
                    selected = browseMode == MangaBrowseMode.LATEST,
                    onClick = { browseMode = MangaBrowseMode.LATEST },
                    label = { Text("Latest") },
                )
                Spacer(Modifier.weight(1f))
                Text(sources.size.toString() + " sources", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (sources.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedSourceId == "all",
                        onClick = { selectedSourceId = "all" },
                        label = { Text("All sources") },
                    )
                }
            }
            items(sources, key = { it.source.id }) { registered ->
                FilterChip(
                    selected = selectedSourceId == registered.source.id.toString(),
                    onClick = { selectedSourceId = registered.source.id.toString() },
                    label = { Text(registered.source.name + " • " + registered.source.language) },
                )
            }
        }
        if (selectedSourceId != "all" && browseFilterGroups.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Browse filters", style = MaterialTheme.typography.titleSmall)
                    browseFilterGroups.forEach { group ->
                        val currentValues = selectedBrowseFilters[group.id].orEmpty()
                        val currentValue = currentValues.firstOrNull().orEmpty()
                        val updateValue: (String) -> Unit = { value ->
                            val updated = MangaSourceFilterLogic.setValue(selectedBrowseFilters, group, value)
                            selectedBrowseFilters = updated
                            sources.firstOrNull { it.source.id.toString() == selectedSourceId }?.let {
                                MangaSourcePreferencesStore.save(context, it.source.id, updated)
                            }
                        }
                        when (group.control) {
                            MangaSourceFilterControl.HEADER -> {
                                Text(group.title, style = MaterialTheme.typography.titleSmall)
                            }
                            MangaSourceFilterControl.SEPARATOR -> HorizontalDivider()
                            MangaSourceFilterControl.TEXT -> {
                                OutlinedTextField(
                                    value = currentValue,
                                    onValueChange = updateValue,
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text(group.title) },
                                )
                            }
                            MangaSourceFilterControl.CHECKBOX -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = currentValue == "true",
                                        onCheckedChange = { checked -> updateValue(checked.toString()) },
                                    )
                                    Text(group.hint ?: group.title, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            MangaSourceFilterControl.MULTI_SELECT,
                            MangaSourceFilterControl.SINGLE_SELECT,
                            MangaSourceFilterControl.TRI_STATE,
                            MangaSourceFilterControl.SORT -> {
                                val options = if (
                                    group.control == MangaSourceFilterControl.TRI_STATE && group.options.isEmpty()
                                ) {
                                    listOf(
                                        MangaSourceFilterOption("0", "Ignore"),
                                        MangaSourceFilterOption("1", "Include"),
                                        MangaSourceFilterOption("2", "Exclude"),
                                    )
                                } else {
                                    group.options
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        group.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        options.forEach { option ->
                                            FilterChip(
                                                selected = option.id in currentValues,
                                                onClick = {
                                                    val updated = MangaSourceFilterLogic.toggle(
                                                        selectedBrowseFilters,
                                                        group,
                                                        option.id,
                                                    )
                                                    selectedBrowseFilters = updated
                                                    sources.firstOrNull { it.source.id.toString() == selectedSourceId }?.let {
                                                        MangaSourcePreferencesStore.save(context, it.source.id, updated)
                                                    }
                                                },
                                                label = { Text(option.label) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        browseFilterError?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        if (loading) item { CircularProgressIndicator(Modifier.size(28.dp)) }
        error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
        if (sources.isEmpty()) {
            item {
                Card {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("No Manga source is connected yet.", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Add a Yuzono Manga or Keiyoushi repository and install a trusted Manga extension. Their current libVersion 1.6 API needs a host runtime bridge; installed APKs are not executed until that bridge passes compatibility checks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onOpenExtensions) { Text("Open Extensions") }
                    }
                }
            }
        } else if (!loading && results.isEmpty()) {
            item {
                Text(
                    if (query.isBlank()) "No Manga entries were returned by these sources." else "No Manga matched your search.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(results, key = { it.first.source.id.toString() + ":" + it.second.id }) { (registered, manga) ->
                MangaResultCard(registered, manga) {
                    scope.launch {
                        loading = true
                        error = null
                        try {
                            val details = registered.source.getDetails(manga.id)
                            selectedManga = registered to details
                            chapterLoading = true
                            chapters = registered.source.getChapters(manga.id)
                        } catch (exception: Exception) {
                            error = exception.message ?: "Unable to open Manga details."
                        } finally {
                            chapterLoading = false
                            loading = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MangaResultCard(
    registered: RegisteredMangaSource,
    manga: MangaSearchResult,
    onClick: () -> Unit,
) {
    Card(onClick = onClick) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(model = manga.coverUrl, contentDescription = manga.title, modifier = Modifier.size(width = 84.dp, height = 116.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(manga.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(registered.source.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(registered.source.language, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MangaDetailsPanel(
    registered: RegisteredMangaSource,
    manga: MangaDetails,
    chapters: List<MangaChapter>,
    loading: Boolean,
    reverseOrder: Boolean,
    onBack: () -> Unit,
    onReverseOrder: () -> Unit,
    onToggleRead: (MangaChapter) -> Unit,
    onOpenChapter: (MangaChapter) -> Unit,
    onDownloadChapter: (MangaChapter) -> Unit,
    onAddToLibrary: () -> Unit,
    readerLoading: Boolean,
    error: String?,
) {
    val context = LocalContext.current
    var readVersion by remember { mutableStateOf(0) }
    LaunchedEffect(chapters) { readVersion++ }
    val readStates = remember(readVersion) { MangaReadingStore.states(context) }
    val ordered = if (reverseOrder) chapters.sortedByDescending { it.number ?: Float.MIN_VALUE }
        else chapters.sortedBy { it.number ?: Float.MAX_VALUE }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            Text(manga.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onAddToLibrary) { Icon(Icons.Filled.BookmarkAdd, contentDescription = "Add to library") }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AsyncImage(model = manga.coverUrl, contentDescription = manga.title, modifier = Modifier.size(width = 112.dp, height = 156.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(manga.title, style = MaterialTheme.typography.titleLarge)
                        manga.author?.let { Text("Author: " + it, style = MaterialTheme.typography.bodySmall) }
                        manga.artist?.let { Text("Artist: " + it, style = MaterialTheme.typography.bodySmall) }
                        manga.status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Text(registered.source.name + " • " + registered.source.language, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            manga.genres.takeIf { it.isNotEmpty() }?.let { genres ->
                item { Text(genres.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            }
            manga.description?.takeIf { it.isNotBlank() }?.let { description ->
                item { Text(description, style = MaterialTheme.typography.bodyMedium) }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Chapters (" + chapters.size + ")", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onReverseOrder) { Text(if (reverseOrder) "Newest first" else "Oldest first") }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (loading || readerLoading) CircularProgressIndicator(Modifier.size(22.dp))
            }
            items(ordered, key = { it.id }) { chapter ->
                val state = readStates.firstOrNull {
                    it.sourceId == registered.source.id && it.mangaId == manga.id && it.chapterId == chapter.id
                }
                Card {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(chapter.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOfNotNull(
                                    chapter.scanlator,
                                    chapter.uploadDate?.takeIf { it > 0L }?.let {
                                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
                                    },
                                ).joinToString(" • ").ifBlank { "Chapter " + (chapter.number?.toString() ?: "") },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (state?.isRead == true) "Read" else "Unread",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state?.isRead == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onToggleRead(chapter); readVersion++ }) {
                            Text(if (state?.isRead == true) "✓" else "○")
                        }
                        IconButton(onClick = { onDownloadChapter(chapter) }) {
                            Icon(Icons.Filled.Download, contentDescription = "Download chapter")
                        }
                        TextButton(onClick = { onOpenChapter(chapter) }) { Text("Read") }
                    }
                }
            }
        }
    }
}

private fun libraryEntryId(registered: RegisteredMangaSource, manga: MangaDetails): String =
    "MANGA:" + registered.source.id + ":" + manga.id
