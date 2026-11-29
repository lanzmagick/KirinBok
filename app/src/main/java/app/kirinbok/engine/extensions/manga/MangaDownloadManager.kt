package app.kirinbok.engine.extensions.manga

import android.content.Context
import app.kirinbok.data.downloads.DownloadQueueStore
import app.kirinbok.data.downloads.DownloadTask
import app.kirinbok.data.downloads.DownloadTaskState
import app.kirinbok.data.manga.MangaOfflineStore
import app.kirinbok.engine.extensions.ExtensionKind
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Manages Manga transfers independently from a Compose screen's lifecycle. */
object MangaDownloadManager {
    private const val MAX_RETRIES = 2
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()

    fun enqueue(context: Context, registered: RegisteredMangaSource, manga: MangaDetails, chapter: MangaChapter) {
        val id = taskId(registered.source.id, manga.id, chapter.id)
        if (jobs[id]?.isActive == true) return
        val previous = DownloadQueueStore.tasks(context).firstOrNull { it.id == id }
        val complete = MangaOfflineStore.isDownloaded(context, manga.id, chapter.id)
        val task = DownloadTask(
            id = id,
            kind = ExtensionKind.MANGA,
            title = manga.title + " — " + chapter.name,
            destination = "Offline Manga",
            state = if (complete) DownloadTaskState.COMPLETED else DownloadTaskState.QUEUED,
            progressFraction = if (complete) 1f else previous?.progressFraction ?: 0f,
            createdAt = previous?.createdAt ?: System.currentTimeMillis(),
            sourceId = registered.source.id,
            mangaId = manga.id,
            chapterId = chapter.id,
            chapterTitle = chapter.name,
            chapterNumber = chapter.number,
            chapterUploadDate = chapter.uploadDate,
            chapterScanlator = chapter.scanlator,
        )
        DownloadQueueStore.upsert(context, task)
        if (!complete) start(context, task, registered.source, chapter)
    }

    fun pause(context: Context, taskId: String) {
        val task = DownloadQueueStore.tasks(context).firstOrNull { it.id == taskId } ?: return
        DownloadQueueStore.upsert(context, task.copy(state = DownloadTaskState.PAUSED, errorMessage = null))
        jobs[taskId]?.cancel(CancellationException("Paused by user"))
    }

    fun resume(context: Context, taskId: String): Boolean {
        if (jobs[taskId]?.isActive == true) return true
        val task = DownloadQueueStore.tasks(context).firstOrNull { it.id == taskId } ?: return false
        if (task.kind != ExtensionKind.MANGA || task.sourceId == null ||
            task.mangaId.isNullOrBlank() || task.chapterId.isNullOrBlank()
        ) {
            DownloadQueueStore.upsert(
                context,
                task.copy(state = DownloadTaskState.FAILED, errorMessage = "This queue item has no Manga resume information."),
            )
            return false
        }
        val registered = MangaSourceRegistry.source(task.sourceId)
        if (registered == null) {
            DownloadQueueStore.upsert(
                context,
                task.copy(state = DownloadTaskState.PAUSED, errorMessage = "Reconnect this Manga source before resuming."),
            )
            return false
        }
        val chapter = MangaChapter(
            id = task.chapterId,
            name = task.chapterTitle ?: task.title,
            number = task.chapterNumber,
            uploadDate = task.chapterUploadDate,
            scanlator = task.chapterScanlator,
        )
        val resumable = task.copy(state = DownloadTaskState.QUEUED, errorMessage = null)
        DownloadQueueStore.upsert(context, resumable)
        start(context, resumable, registered.source, chapter)
        return true
    }

    fun cancel(context: Context, taskId: String) {
        val task = DownloadQueueStore.tasks(context).firstOrNull { it.id == taskId } ?: return
        DownloadQueueStore.upsert(context, task.copy(state = DownloadTaskState.CANCELLED, errorMessage = null))
        val job = jobs[taskId]
        scope.launch {
            if (job != null) job.cancelAndJoin()
            deletePartialNow(context, task)
        }
    }

    fun remove(context: Context, taskId: String, deleteOfflineChapter: Boolean = false) {
        val task = DownloadQueueStore.tasks(context).firstOrNull { it.id == taskId }
        if (deleteOfflineChapter && task?.mangaId != null && task.chapterId != null) {
            scope.launch { MangaOfflineStore.deleteChapter(context, task.mangaId, task.chapterId) }
        }
        DownloadQueueStore.remove(context, taskId)
    }

    /** Converts jobs interrupted by process death into resumable paused entries. */
    fun reconcile(context: Context) {
        DownloadQueueStore.tasks(context)
            .filter { it.state == DownloadTaskState.DOWNLOADING && jobs[it.id]?.isActive != true }
            .forEach {
                DownloadQueueStore.upsert(
                    context,
                    it.copy(state = DownloadTaskState.PAUSED, errorMessage = "Paused after the app stopped. Resume to continue."),
                )
            }
    }

    private fun start(context: Context, task: DownloadTask, source: MangaSourceContract, chapter: MangaChapter) {
        synchronized(jobs) {
            if (jobs[task.id]?.isActive == true) return
            val appContext = context.applicationContext
            val job = scope.launch(start = CoroutineStart.LAZY) {
                val active = task.copy(state = DownloadTaskState.DOWNLOADING, errorMessage = null)
                DownloadQueueStore.upsert(appContext, active)
                var retries = 0
                while (true) {
                    try {
                        val pages = source.getPages(chapter.id).sortedBy { it.index }
                        MangaOfflineStore.downloadChapter(appContext, task.mangaId ?: "", chapter, pages) { done, total ->
                            if (jobs[task.id]?.isActive == true) {
                                DownloadQueueStore.upsert(
                                    appContext,
                                    active.copy(progressFraction = done.toFloat() / total.coerceAtLeast(1), errorMessage = null),
                                )
                            }
                        }
                        DownloadQueueStore.upsert(
                            appContext,
                            active.copy(state = DownloadTaskState.COMPLETED, progressFraction = 1f, errorMessage = null),
                        )
                        return@launch
                    } catch (cancelled: CancellationException) {
                        // pause/cancel persists its state before cancelling the transfer Job
                        throw cancelled
                    } catch (io: IOException) {
                        currentCoroutineContext().ensureActive()
                        if (retries >= MAX_RETRIES) {
                            DownloadQueueStore.upsert(
                                appContext,
                                active.copy(state = DownloadTaskState.FAILED, errorMessage = io.message ?: "Network download failed."),
                            )
                            return@launch
                        }
                        retries += 1
                        DownloadQueueStore.upsert(
                            appContext,
                            active.copy(errorMessage = "Connection interrupted. Retrying (" + retries + "/" + MAX_RETRIES + ")…"),
                        )
                        delay(500L shl (retries - 1))
                    } catch (exception: Exception) {
                        currentCoroutineContext().ensureActive()
                        DownloadQueueStore.upsert(
                            appContext,
                            active.copy(state = DownloadTaskState.FAILED, errorMessage = exception.message ?: "Chapter download failed."),
                        )
                        return@launch
                    }
                }
            }
            jobs[task.id] = job
            job.invokeOnCompletion { jobs.remove(task.id, job) }
            job.start()
        }
    }

    private fun deletePartialNow(context: Context, task: DownloadTask) {
        val mangaId = task.mangaId ?: return
        val chapterId = task.chapterId ?: return
        MangaOfflineStore.deleteChapter(context, mangaId, chapterId)
    }

    private fun taskId(sourceId: Long, mangaId: String, chapterId: String): String =
        "manga:" + sourceId + ":" + mangaId + ":" + chapterId
}
