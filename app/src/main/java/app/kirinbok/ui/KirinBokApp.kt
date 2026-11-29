package app.kirinbok.ui
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.kirinbok.feature.anime.AnimeScreen
import app.kirinbok.feature.downloads.DownloadsScreen
import app.kirinbok.feature.extensions.ExtensionsScreen
import app.kirinbok.feature.home.HomeScreen
import app.kirinbok.feature.library.LibraryScreen
import app.kirinbok.feature.manga.MangaScreen
import app.kirinbok.feature.settings.SettingsScreen

private enum class MainTab(val title: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home), Anime("Anime", Icons.Filled.LiveTv), Manga("Manga", Icons.Filled.MenuBook), Library("Library", Icons.Filled.Bookmarks)
}
private enum class SecondaryPage { NONE, EXTENSIONS, DOWNLOADS, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KirinBokApp() {
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var secondaryPage by rememberSaveable { mutableStateOf(SecondaryPage.NONE) }
    BackHandler(enabled = secondaryPage != SecondaryPage.NONE) { secondaryPage = SecondaryPage.NONE }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(title = { Text(when (secondaryPage) {
                SecondaryPage.EXTENSIONS -> "Extensions"
                SecondaryPage.DOWNLOADS -> "Downloads"
                SecondaryPage.SETTINGS -> "Settings"
                SecondaryPage.NONE -> "KirinBok"
            }) },
                navigationIcon = {
                    if (secondaryPage != SecondaryPage.NONE) IconButton(onClick = { secondaryPage = SecondaryPage.NONE }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (secondaryPage == SecondaryPage.NONE) {
                        IconButton(onClick = { secondaryPage = SecondaryPage.EXTENSIONS }) { Icon(Icons.Filled.Extension, contentDescription = "Extensions") }
                        IconButton(onClick = { secondaryPage = SecondaryPage.DOWNLOADS }) { Icon(Icons.Filled.Download, contentDescription = "Downloads") }
                        IconButton(onClick = { secondaryPage = SecondaryPage.SETTINGS }) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        },
        bottomBar = {
            if (secondaryPage == SecondaryPage.NONE) NavigationBar {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(selected = selectedTab == tab, onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.title) }, label = { Text(tab.title) })
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            when (secondaryPage) {
                SecondaryPage.EXTENSIONS -> ExtensionsScreen()
                SecondaryPage.DOWNLOADS -> DownloadsScreen()
                SecondaryPage.SETTINGS -> SettingsScreen()
                SecondaryPage.NONE -> when (selectedTab) {
                    MainTab.Home -> HomeScreen(onAnimeClick = { selectedTab = MainTab.Anime }, onMangaClick = { selectedTab = MainTab.Manga })
                    MainTab.Anime -> AnimeScreen(onOpenExtensions = { secondaryPage = SecondaryPage.EXTENSIONS })
                    MainTab.Manga -> MangaScreen(onOpenExtensions = { secondaryPage = SecondaryPage.EXTENSIONS })
                    MainTab.Library -> LibraryScreen()
                }
            }
        }
    }
}
