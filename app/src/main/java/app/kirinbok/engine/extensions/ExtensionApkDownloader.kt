package app.kirinbok.engine.extensions

import app.kirinbok.engine.extensions.http.ExtensionHttpClient
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

object ExtensionApkDownloader {
    private const val MAX_APK_BYTES = 128L * 1024L * 1024L

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.MINUTES)
        .followRedirects(true)
        .build()

    suspend fun download(
        filesDirectory: File,
        apkUrl: String,
        packageName: String,
        versionCode: String,
    ): File = withContext(Dispatchers.IO) {
        ExtensionHttpClient.requireHttpsUrl(apkUrl)
        require(packageName.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) {
            "Extension package ID is invalid."
        }
        val safeVersion = versionCode.replace(Regex("[^A-Za-z0-9._-]"), "_")
        require(safeVersion.isNotBlank()) { "Extension version code is invalid." }

        val directory = File(filesDirectory, "extension-packages")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Unable to create private extension download storage.")
        }

        val target = File(directory, packageName + "-" + safeVersion + ".apk")
        val temporary = File(directory, target.name + ".part")
        temporary.delete()

        try {
            val request = Request.Builder()
                .url(apkUrl)
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream")
                .header("User-Agent", "KirinBok-Android")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP " + response.code + " while downloading extension APK.")
                }
                ExtensionHttpClient.requireHttpsUrl(response.request.url.toString())

                val body = response.body ?: throw IOException("Extension server returned an empty response.")
                if (body.contentLength() > MAX_APK_BYTES) {
                    throw IOException("Extension APK exceeds the 128 MiB download limit.")
                }

                FileOutputStream(temporary).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(32 * 1024)
                        var total = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_APK_BYTES) {
                                throw IOException("Extension APK exceeds the 128 MiB download limit.")
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                    output.flush()
                    output.fd.sync()
                }
            }

            if (!temporary.isFile || temporary.length() == 0L) {
                throw IOException("Extension APK download was empty.")
            }

            if (target.exists() && !target.delete()) {
                throw IOException("Unable to replace the previous extension APK file.")
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                if (!temporary.delete()) temporary.deleteOnExit()
            }
            target
        } catch (error: Throwable) {
            temporary.delete()
            throw error
        }
    }

    fun delete(apkFile: File) {
        val root = File(apkFile.parentFile?.parentFile, "extension-packages").canonicalFile
        val candidate = apkFile.canonicalFile
        require(candidate.parentFile == root) { "Refusing to delete a file outside extension storage." }
        candidate.delete()
    }
}
