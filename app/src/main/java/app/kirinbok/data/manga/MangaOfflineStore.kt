package app.kirinbok.data.manga

import android.content.Context
import android.net.Uri
import app.kirinbok.engine.extensions.manga.MangaChapter
import app.kirinbok.engine.extensions.manga.MangaPage
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request

data class OfflineMangaChapter(
    val mangaId: String,
    val chapterId: String,
    val title: String,
    val pages: List<MangaPage>,
    val directory: File,
)

@Serializable
private data class OfflineChapterManifest(
    val mangaId: String,
    val chapterId: String,
    val title: String,
    val pageFiles: List<String>,
    val completedAt: Long,
)

object MangaOfflineStore {
    private const val MAX_PAGES_PER_CHAPTER = 500
    private const val MAX_PAGE_BYTES = 64L * 1024L * 1024L
    private const val MAX_CHAPTER_BYTES = 512L * 1024L * 1024L
    private const val MANIFEST = "chapter.json"
    private val client = OkHttpClient.Builder().build()
    private val json = Json { ignoreUnknownKeys = true }

    fun chapterDirectory(context: Context, mangaId: String, chapterId: String): File {
        val root = File(context.applicationContext.filesDir, "offline/manga")
        return File(root, safeSegment(mangaId) + "/" + safeSegment(chapterId))
    }

    fun hasChapter(context: Context, mangaId: String, chapterId: String, pageCount: Int): Boolean {
        if (pageCount <= 0) return false
        val directory = chapterDirectory(context, mangaId, chapterId)
        val manifest = readManifest(directory) ?: return false
        return manifest.pageFiles.size == pageCount && manifest.pageFiles.all { File(directory, it).isFile }
    }

    suspend fun downloadChapter(
        context: Context,
        mangaId: String,
        chapter: MangaChapter,
        pages: List<MangaPage>,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): OfflineMangaChapter = withContext(Dispatchers.IO) {
        require(pages.isNotEmpty()) { "This chapter has no pages." }
        require(pages.size <= MAX_PAGES_PER_CHAPTER) { "This chapter exceeds the 500-page offline safety limit." }
        val orderedPages = pages.sortedBy { it.index }
        require(orderedPages.map { it.index }.distinct().size == orderedPages.size) {
            "This chapter contains duplicate page indexes."
        }

        val directory = chapterDirectory(context, mangaId, chapter.id)
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Unable to create the offline chapter folder.")
        }
        var totalBytes = directory.walkTopDown().filter { it.isFile && !it.name.endsWith(".part") }.sumOf { it.length() }
        var completed = 0
        val pageFiles = orderedPages.map { pageFileName(it) }
        val activeContext = currentCoroutineContext()

        orderedPages.forEachIndexed { position, page ->
            activeContext.ensureActive()
            val fileName = pageFiles[position]
            val target = File(directory, fileName)
            if (!target.isFile || target.length() == 0L) {
                require(page.imageUrl.startsWith("https://", ignoreCase = true)) {
                    "Offline page URL must use HTTPS."
                }
                val request = Request.Builder()
                    .url(page.imageUrl)
                    .headers(Headers.Builder().apply {
                        page.headers.forEach { (name, value) -> add(name, value) }
                    }.build())
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val message = "Page " + (position + 1) + " returned HTTP " + response.code + "."
                        if (response.code == 408 || response.code == 429 || response.code in 500..599) {
                            throw IOException(message)
                        }
                        throw IllegalStateException(message)
                    }
                    check(response.request.url.scheme == "https") { "Page redirect downgraded from HTTPS." }
                    val body = response.body
                        ?: throw IllegalStateException("Page " + (position + 1) + " has an empty response.")
                    require(body.contentLength() <= MAX_PAGE_BYTES) {
                        "Page " + (position + 1) + " is larger than 64 MiB."
                    }
                    val temporary = File(directory, fileName + ".part")
                    try {
                        body.byteStream().use { input ->
                            FileOutputStream(temporary).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var pageBytes = 0L
                                while (true) {
                                    activeContext.ensureActive()
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    pageBytes += read
                                    require(pageBytes <= MAX_PAGE_BYTES) {
                                        "Page " + (position + 1) + " is larger than 64 MiB."
                                    }
                                    totalBytes += read
                                    require(totalBytes <= MAX_CHAPTER_BYTES) {
                                        "Chapter exceeds the 512 MiB offline storage limit."
                                    }
                                    output.write(buffer, 0, read)
                                }
                                output.fd.sync()
                            }
                        }
                        if (!temporary.renameTo(target)) {
                            throw IllegalStateException("Unable to save offline page " + (position + 1) + ".")
                        }
                    } finally {
                        temporary.delete()
                    }
                }
            }
            completed += 1
            onProgress(completed, orderedPages.size)
        }

        val manifest = OfflineChapterManifest(
            mangaId = mangaId,
            chapterId = chapter.id,
            title = chapter.name,
            pageFiles = pageFiles,
            completedAt = System.currentTimeMillis(),
        )
        writeManifest(directory, manifest)
        val localPages = pageFiles.mapIndexed { index, fileName ->
            MangaPage(index, Uri.fromFile(File(directory, fileName)).toString())
        }
        OfflineMangaChapter(mangaId, chapter.id, chapter.name, localPages, directory)
    }

    /** Reads a fully downloaded chapter without contacting the source. */
    fun getDownloadedPages(context: Context, mangaId: String, chapter: MangaChapter): List<MangaPage>? {
        val directory = chapterDirectory(context, mangaId, chapter.id)
        val manifest = readManifest(directory) ?: return null
        if (manifest.pageFiles.isEmpty() || manifest.pageFiles.any { !File(directory, it).isFile }) return null
        return manifest.pageFiles.mapIndexed { index, fileName ->
            MangaPage(index, Uri.fromFile(File(directory, fileName)).toString())
        }
    }

    fun isDownloaded(context: Context, mangaId: String, chapterId: String): Boolean {
        val directory = chapterDirectory(context, mangaId, chapterId)
        val manifest = readManifest(directory) ?: return false
        return manifest.pageFiles.isNotEmpty() && manifest.pageFiles.all { File(directory, it).isFile }
    }

    fun deleteChapter(context: Context, mangaId: String, chapterId: String): Boolean {
        val directory = chapterDirectory(context, mangaId, chapterId)
        if (!directory.exists()) return true
        return directory.deleteRecursively()
    }

    fun storageBytes(context: Context): Long =
        File(context.applicationContext.filesDir, "offline/manga")
            .takeIf { it.exists() }
            ?.walkTopDown()
            ?.filter { it.isFile }
            ?.sumOf { it.length() }
            ?: 0L

    internal fun testSafeSegment(value: String): String = safeSegment(value)

    private fun readManifest(directory: File): OfflineChapterManifest? {
        val file = File(directory, MANIFEST)
        if (!file.isFile) return null
        return runCatching { json.decodeFromString<OfflineChapterManifest>(file.readText()) }.getOrNull()
    }

    private fun writeManifest(directory: File, manifest: OfflineChapterManifest) {
        val target = File(directory, MANIFEST)
        val temporary = File(directory, MANIFEST + ".part")
        try {
            temporary.writeText(json.encodeToString(manifest))
            if (!temporary.renameTo(target)) {
                target.delete()
                check(temporary.renameTo(target)) { "Unable to save offline chapter information." }
            }
        } finally {
            temporary.delete()
        }
    }

    private fun pageFileName(page: MangaPage): String {
        val extension = Uri.parse(page.imageUrl).lastPathSegment
            ?.substringAfterLast('.', "")
            ?.lowercase()
            ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif", "avif") }
            ?: "img"
        return page.index.coerceAtLeast(0).toString().padStart(4, '0') + "." + extension
    }

    private fun safeSegment(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.take(16).joinToString("") { "%02x".format(it) }
    }
}
