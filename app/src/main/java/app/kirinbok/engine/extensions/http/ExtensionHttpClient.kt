package app.kirinbok.engine.extensions.http

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

object ExtensionHttpClient {
    private const val MAX_INDEX_BYTES = 16L * 1024L * 1024L
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun getBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        requireHttpsUrl(url)
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, application/octet-stream")
            .header("User-Agent", "KirinBok-Android")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP " + response.code + " while fetching repository index.")
            }
            requireHttpsUrl(response.request.url.toString())
            val body = response.body ?: throw IOException("Repository returned an empty response.")
            if (body.contentLength() > MAX_INDEX_BYTES) {
                throw IOException("Repository index is larger than the 16 MiB safety limit.")
            }
            val output = ByteArrayOutputStream()
            body.byteStream().use { input ->
                val buffer = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_INDEX_BYTES) {
                        throw IOException("Repository index is larger than the 16 MiB safety limit.")
                    }
                    output.write(buffer, 0, count)
                }
            }
            val bytes = output.toByteArray()
            if (bytes.isEmpty()) throw IOException("Repository returned an empty index.")
            bytes
        }
    }

    fun requireHttpsUrl(url: String) {
        val parsed = java.net.URI(url.trim())
        require(parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()) {
            "Repository URL must be a valid HTTPS address."
        }
    }

    fun resolveUrl(baseUrl: String, relativeOrAbsoluteUrl: String): String {
        val candidate = relativeOrAbsoluteUrl.trim()
        val resolved = try {
            java.net.URI(baseUrl).resolve(candidate).toString()
        } catch (_: Exception) {
            candidate
        }
        requireHttpsUrl(resolved)
        return resolved
    }
}
