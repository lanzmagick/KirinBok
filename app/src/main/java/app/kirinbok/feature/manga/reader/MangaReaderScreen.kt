package app.kirinbok.feature.manga.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.imageLoader
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import java.security.MessageDigest
import app.kirinbok.data.manga.MangaPageDirection
import app.kirinbok.data.manga.MangaReaderBrightness
import app.kirinbok.data.manga.MangaReaderOrientation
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
    previousChapter: MangaChapter?,
    nextChapter: MangaChapter?,
    onNavigateChapter: (MangaChapter) -> Unit,
    onBack: () -> Unit,
    onPageProgress: (Int, Int) -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val window = activity?.window
    val preferences by MangaReaderPreferencesStore.preferences.collectAsState()
    var currentPage by remember(chapter.id, pages.size) { mutableIntStateOf(0) }
    var zoom by remember(chapter.id) { mutableFloatStateOf(1f) }
    var retryToken by remember(chapter.id) { mutableIntStateOf(0) }
    var fullScreen by remember { mutableStateOf(false) }

    val originalBrightness = remember(window) {
        window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    val originalOrientation = remember(activity) {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    val originallyKeptScreenOn = remember(window) {
        window?.let { (it.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0 } ?: false
    }

    LaunchedEffect(context) { MangaReaderPreferencesStore.load(context) }
    SideEffect {
        window?.let { currentWindow ->
            val attributes = currentWindow.attributes
            attributes.screenBrightness = when (preferences.brightness) {
                MangaReaderBrightness.SYSTEM -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                MangaReaderBrightness.LOW -> 0.25f
                MangaReaderBrightness.MEDIUM -> 0.60f
                MangaReaderBrightness.HIGH -> 1f
            }
            currentWindow.attributes = attributes
            if (preferences.keepScreenOn || originallyKeptScreenOn) {
                currentWindow.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                currentWindow.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val controller = WindowInsetsControllerCompat(currentWindow, currentWindow.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullScreen) controller.hide(WindowInsetsCompat.Type.systemBars())
            else controller.show(WindowInsetsCompat.Type.systemBars())
        }
        activity?.requestedOrientation = when (preferences.orientation) {
            MangaReaderOrientation.SYSTEM -> originalOrientation
            MangaReaderOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            MangaReaderOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
    DisposableEffect(window, activity) {
        onDispose {
            window?.let { currentWindow ->
                val attributes = currentWindow.attributes
                attributes.screenBrightness = originalBrightness
                currentWindow.attributes = attributes
                if (originallyKeptScreenOn) currentWindow.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else currentWindow.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                WindowInsetsControllerCompat(currentWindow, currentWindow.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = originalOrientation
        }
    }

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

    // Preload the next three page images with their source-specific request headers.
    LaunchedEffect(currentPage, pages, preferences.mode) {
        val start = (currentPage + 1).coerceAtMost(pages.size)
        val end = (currentPage + 4).coerceAtMost(pages.size)
        for (index in start until end) context.imageLoader.enqueue(pages[index].toImageRequest(context, 0))
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(manga.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(chapter.name, style = MaterialTheme.typography.labelSmall)
                }
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(1f) }) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                }
                IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(5f) }) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                }
                IconButton(onClick = { zoom = 1f; retryToken++ }) {
                    Icon(Icons.Filled.FitScreen, contentDescription = "Reset zoom and retry image")
                }
                TextButton(onClick = { fullScreen = !fullScreen }) {
                    Text(if (fullScreen) "Show bars" else "Full screen")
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
            Text(
                "Page " + (currentPage + 1) + " / " + pages.size,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = preferences.brightness != MangaReaderBrightness.SYSTEM,
                onClick = {
                    MangaReaderPreferencesStore.update(context) {
                        it.copy(brightness = when (it.brightness) {
                            MangaReaderBrightness.SYSTEM -> MangaReaderBrightness.LOW
                            MangaReaderBrightness.LOW -> MangaReaderBrightness.MEDIUM
                            MangaReaderBrightness.MEDIUM -> MangaReaderBrightness.HIGH
                            MangaReaderBrightness.HIGH -> MangaReaderBrightness.SYSTEM
                        })
                    }
                },
                label = { Text("Brightness: " + preferences.brightness.name.lowercase()) },
            )
            FilterChip(
                selected = preferences.orientation != MangaReaderOrientation.SYSTEM,
                onClick = {
                    MangaReaderPreferencesStore.update(context) {
                        it.copy(orientation = when (it.orientation) {
                            MangaReaderOrientation.SYSTEM -> MangaReaderOrientation.PORTRAIT
                            MangaReaderOrientation.PORTRAIT -> MangaReaderOrientation.LANDSCAPE
                            MangaReaderOrientation.LANDSCAPE -> MangaReaderOrientation.SYSTEM
                        })
                    }
                },
                label = { Text("Orientation: " + preferences.orientation.name.lowercase()) },
            )
            FilterChip(
                selected = preferences.keepScreenOn,
                onClick = { MangaReaderPreferencesStore.update(context) { it.copy(keepScreenOn = !it.keepScreenOn) } },
                label = { Text("Keep awake") },
            )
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
                    MangaPageImage(page, retryToken, zoom, preferences.scale, onZoomChange = { zoom = it }) { retryToken++ }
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
                        MangaPageImage(page, retryToken, zoom, preferences.scale, Modifier.weight(1f),
                            onZoomChange = { zoom = it }) { retryToken++ }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(enabled = previousChapter != null, onClick = { previousChapter?.let(onNavigateChapter) }) {
                Text("Previous chapter")
            }
            TextButton(enabled = nextChapter != null, onClick = { nextChapter?.let(onNavigateChapter) }) {
                Text("Next chapter")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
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
    onZoomChange: (Float) -> Unit,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    var failed by remember(page.imageUrl, retryToken) { mutableStateOf(false) }
    val contentScale = when (scale) {
        MangaPageScale.FIT_WIDTH -> ContentScale.FillWidth
        MangaPageScale.FIT_HEIGHT -> ContentScale.FillHeight
        MangaPageScale.FIT_SCREEN -> ContentScale.Fit
    }
    val request = remember(page.imageUrl, page.headers, retryToken) { page.toImageRequest(context, retryToken) }
    Column(
        modifier
            .pointerInput(page.imageUrl) {
                detectTapGestures(onDoubleTap = { onZoomChange(if (zoom > 1.05f) 1f else 2f) })
            }
            .pointerInput(page.imageUrl, zoom) {
                detectTransformGestures { _, _, zoomChange, _ ->
                    if (zoomChange != 1f) onZoomChange((zoom * zoomChange).coerceIn(1f, 5f))
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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

private fun MangaPage.toImageRequest(context: Context, retryToken: Int): ImageRequest {
    val safeHeaders = headers.filterKeys {
        !it.equals("host", ignoreCase = true) &&
            !it.equals("content-length", ignoreCase = true) &&
            !it.equals("connection", ignoreCase = true) &&
            !it.equals("transfer-encoding", ignoreCase = true)
    }
    val cacheInput = buildString {
        append(imageUrl)
        safeHeaders.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (name, value) ->
            append('\n').append(name.lowercase()).append(':').append(value)
        }
    }
    val cacheDigest = MessageDigest.getInstance("SHA-256")
        .digest(cacheInput.toByteArray())
        .joinToString("") { "%02x".format(it) }
    val requestKey = "kirinbok-manga-page:" + cacheDigest
    val builder = ImageRequest.Builder(context)
        .data(imageUrl)
        .memoryCacheKey(requestKey + ":" + retryToken)
        .diskCacheKey(requestKey)
    if (safeHeaders.isNotEmpty()) {
        val networkHeaders = NetworkHeaders.Builder().apply {
            safeHeaders.forEach { (name, value) -> set(name, value) }
        }.build()
        builder.httpHeaders(networkHeaders)
    }
    return builder.build()
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
