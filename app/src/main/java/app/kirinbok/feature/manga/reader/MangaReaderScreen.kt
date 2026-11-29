package app.kirinbok.feature.manga.reader

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import app.kirinbok.data.manga.MangaPageDirection
import app.kirinbok.data.manga.MangaReaderPreferencesStore
import app.kirinbok.data.manga.MangaReadingMode
import app.kirinbok.data.manga.MangaPageScale
import app.kirinbok.data.manga.MangaReadingStore
import app.kirinbok.engine.extensions.manga.MangaChapter
import app.kirinbok.engine.extensions.manga.MangaDetails
import app.kirinbok.engine.extensions.manga.MangaPage
import app.kirinbok.engine.extensions.manga.MangaSourceContract
import app.kirinbok.engine.reader.MangaReaderLogic
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MangaReaderScreen(
    manga: MangaDetails,
    source: MangaSourceContract,
    chapter: MangaChapter,
    pages: List<MangaPage>,
    onBack: () -> Unit,
    onPageProgress: (Int, Int) -> Unit,
) {
    val context = LocalContext.current
    val preferences by MangaReaderPreferencesStore.preferences.collectAsState()
    var currentPage by remember(chapter.id, pages.size) { mutableIntStateOf(0) }
    var zoom by remember(chapter.id) { mutableFloatStateOf(1f) }
    var retryToken by remember(chapter.id) { mutableIntStateOf(0) }

    LaunchedEffect(context) { MangaReaderPreferencesStore.load(context) }
    LaunchedEffect(source.id, manga.id, chapter.id, pages.size) {
        currentPage = MangaReadingStore.state(context, source.id, manga.id, chapter.id)?.currentPage
            ?.let { MangaReaderLogic.clampPage(it, pages.size) } ?: 0
    }

    val spreadSize = if (preferences.mode == MangaReadingMode.HORIZONTAL && preferences.doublePage) 2 else 1
    val spreads = pages.chunked(spreadSize)
    val initialSpread = currentPage / spreadSize
    val pagerState = rememberPagerState(initialPage = initialSpread.coerceIn(0, (spreads.size - 1).coerceAtLeast(0))) {
        spreads.size
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)

    // The saved page is loaded asynchronously from app-private storage. Move the
    // active viewer after that value is restored instead of leaving it at page 1.
    LaunchedEffect(currentPage, spreadSize, preferences.mode) {
        if (preferences.mode == MangaReadingMode.HORIZONTAL && spreads.isNotEmpty()) {
            pagerState.scrollToPage((currentPage / spreadSize).coerceIn(0, spreads.lastIndex))
        } else if (preferences.mode == MangaReadingMode.VERTICAL && pages.isNotEmpty()) {
            listState.scrollToItem(currentPage.coerceIn(0, pages.lastIndex))
        }
    }

    fun persistPage(pageIndex: Int) {
        val clamped = MangaReaderLogic.clampPage(pageIndex, pages.size)
        currentPage = clamped
        onPageProgress(clamped, pages.size)
    }

    LaunchedEffect(pagerState, preferences.mode, spreadSize) {
        if (preferences.mode == MangaReadingMode.HORIZONTAL) {
            snapshotFlow { pagerState.currentPage }.distinctUntilChanged().collect { spread ->
                persistPage((spread * spreadSize).coerceAtMost((pages.size - 1).coerceAtLeast(0)))
            }
        }
    }
    LaunchedEffect(listState, preferences.mode) {
        if (preferences.mode == MangaReadingMode.VERTICAL) {
            snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().collect { index ->
                persistPage(index)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(manga.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(chapter.name, style = MaterialTheme.typography.labelSmall)
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            },
            actions = {
                IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(1f) }) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                }
                IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(4f) }) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                }
                IconButton(onClick = { zoom = 1f; retryToken++ }) {
                    Icon(Icons.Filled.FitScreen, contentDescription = "Reset zoom and retry image")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = preferences.mode == MangaReadingMode.VERTICAL,
                onClick = { MangaReaderPreferencesStore.update(context) { it.copy(mode = MangaReadingMode.VERTICAL) } },
                label = { Text("Vertical") },
            )
            FilterChip(
                selected = preferences.mode == MangaReadingMode.HORIZONTAL,
                onClick = { MangaReaderPreferencesStore.update(context) { it.copy(mode = MangaReadingMode.HORIZONTAL) } },
                label = { Text("Paged") },
            )
            FilterChip(
                selected = preferences.direction == MangaPageDirection.RIGHT_TO_LEFT,
                onClick = {
                    MangaReaderPreferencesStore.update(context) {
                        it.copy(direction = if (it.direction == MangaPageDirection.RIGHT_TO_LEFT) MangaPageDirection.LEFT_TO_RIGHT else MangaPageDirection.RIGHT_TO_LEFT)
                    }
                },
                label = { Text(if (preferences.direction == MangaPageDirection.RIGHT_TO_LEFT) "RTL" else "LTR") },
            )
            if (preferences.mode == MangaReadingMode.HORIZONTAL) {
                FilterChip(
                    selected = preferences.doublePage,
                    onClick = { MangaReaderPreferencesStore.update(context) { it.copy(doublePage = !it.doublePage) } },
                    label = { Text("2 pages") },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Page " + (currentPage + 1) + " / " + pages.size, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = {
                MangaReaderPreferencesStore.update(context) {
                    it.copy(scale = when (it.scale) {
                        MangaPageScale.FIT_WIDTH -> MangaPageScale.FIT_HEIGHT
                        MangaPageScale.FIT_HEIGHT -> MangaPageScale.FIT_SCREEN
                        MangaPageScale.FIT_SCREEN -> MangaPageScale.FIT_WIDTH
                    })
                }
            }) {
                Text(
                    when (preferences.scale) {
                        MangaPageScale.FIT_WIDTH -> "Fit width"
                        MangaPageScale.FIT_HEIGHT -> "Fit height"
                        MangaPageScale.FIT_SCREEN -> "Fit screen"
                    },
                )
            }
        }
        if (pages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("This chapter has no pages.")
            }
        } else if (preferences.mode == MangaReadingMode.VERTICAL) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(pages, key = { _, page -> page.index }) { _, page ->
                    MangaPageImage(page, retryToken, zoom, preferences.scale) { retryToken++ }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                reverseLayout = MangaReaderLogic.pageDirectionIsReversed(preferences),
                key = { it },
            ) { spreadIndex ->
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
                    spreads[spreadIndex].forEach { page ->
                        MangaPageImage(page, retryToken, zoom, preferences.scale, Modifier.weight(1f)) { retryToken++ }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (preferences.mode == MangaReadingMode.HORIZONTAL) {
                        pagerState.requestScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                    } else {
                        listState.requestScrollToItem((listState.firstVisibleItemIndex - 1).coerceAtLeast(0))
                    }
                },
                enabled = currentPage > 0,
            ) { Icon(Icons.Filled.NavigateBefore, contentDescription = "Previous page") }
            IconButton(
                onClick = {
                    if (preferences.mode == MangaReadingMode.HORIZONTAL) {
                        pagerState.requestScrollToPage((pagerState.currentPage + 1).coerceAtMost((spreads.size - 1).coerceAtLeast(0)))
                    } else {
                        listState.requestScrollToItem((listState.firstVisibleItemIndex + 1).coerceAtMost(pages.lastIndex))
                    }
                },
                enabled = currentPage < pages.lastIndex,
            ) { Icon(Icons.Filled.NavigateNext, contentDescription = "Next page") }
        }
    }
}

@Composable
private fun MangaPageImage(
    page: MangaPage,
    retryToken: Int,
    zoom: Float,
    scale: MangaPageScale,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    var failed by remember(page.imageUrl, retryToken) { mutableStateOf(false) }
    val contentScale = when (scale) {
        MangaPageScale.FIT_WIDTH -> ContentScale.FillWidth
        MangaPageScale.FIT_HEIGHT -> ContentScale.FillHeight
        MangaPageScale.FIT_SCREEN -> ContentScale.Fit
    }
    val request = remember(page.imageUrl, retryToken) {
        ImageRequest.Builder(context)
            .data(page.imageUrl)
            .memoryCacheKey(page.imageUrl + "#" + retryToken)
            .build()
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AsyncImage(
            model = request,
            contentDescription = "Manga page " + (page.index + 1),
            modifier = Modifier.fillMaxWidth().height(760.dp).graphicsLayer {
                scaleX = zoom
                scaleY = zoom
            },
            contentScale = contentScale,
            onError = { failed = true },
            onSuccess = { failed = false },
        )
        if (failed) TextButton(onClick = onRetry) { Text("Image failed — retry") }
    }
}
