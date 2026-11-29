package app.kirinbok.data.extensions

import app.kirinbok.engine.extensions.ExtensionKind
import app.kirinbok.engine.extensions.ExtensionRepositorySetting

object DefaultExtensionRepositories {
    val all = listOf(
        ExtensionRepositorySetting(
            id = "yuzono-anime",
            name = "Yuzono Anime Extensions",
            kind = ExtensionKind.ANIME,
            indexUrl = "https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.min.json",
            description = "Anikku / Aniyomi-compatible anime catalogue.",
        ),
        ExtensionRepositorySetting(
            id = "yuzono-manga",
            name = "Yuzono Manga Extensions",
            kind = ExtensionKind.MANGA,
            indexUrl = "https://github.com/yuzono/manga-repo/raw/repo/index.pb",
            description = "Komikku / Mihon-compatible manga catalogue.",
        ),
        ExtensionRepositorySetting(
            id = "keiyoushi-manga",
            name = "Keiyoushi Extensions",
            kind = ExtensionKind.MANGA,
            indexUrl = "https://github.com/keiyoushi/extensions/raw/repo/index.pb",
            description = "Mihon-compatible manga catalogue.",
        ),
    )
}
