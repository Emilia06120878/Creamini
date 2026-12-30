package com.creamini.core.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class WebDavConfig(
    val baseUrl: String,
    val username: String,
    val password: String,
    val remoteDir: String = "/Creamini"
)

class WebDavException(val statusCode: Int, message: String) : IOException(message)

/**
 * Standard WebDAV client tuned for Nutstore (坚果云), Nextcloud, Alist, and Synology NAS:
 * - Concurrency strictly capped at 2 permits to avoid rate-limit bans
 * - Automatic exponential backoff on HTTP 429 / 503
 */
class WebDavClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val concurrencyGate = Semaphore(permits = 2)

    private fun resolveUrl(config: WebDavConfig, relativePath: String): String {
        val base = config.baseUrl.trimEnd('/')
        val dir = config.remoteDir.trim('/').let { if (it.isEmpty()) "" else "/$it" }
        val rel = relativePath.trimStart('/')
        return if (rel.isEmpty()) "$base$dir" else "$base$dir/$rel"
    }

    private fun authHeader(config: WebDavConfig): String =
        Credentials.basic(config.username, config.password, Charsets.UTF_8)

    private suspend fun <T> executeWithBackoff(block: () -> T): T = withContext(Dispatchers.IO) {
        concurrencyGate.withPermit {
            var backoffMs = 800L
            var lastError: WebDavException? = null
            for (attempt in 0..4) {
                try {
                    return@withPermit block()
                } catch (e: WebDavException) {
                    if ((e.statusCode == 429 || e.statusCode == 503) && attempt < 4) {
                        lastError = e
                        delay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(12_000L)
                    } else {
                        throw e
                    }
                }
            }
            throw lastError ?: WebDavException(503, "WebDAV retries exhausted")
        }
    }

    suspend fun testConnection(config: WebDavConfig): Result<Unit> = runCatching {
        ensureDirectory(config, "")
    }

    suspend fun ensureDirectory(config: WebDavConfig, relativeDir: String) {
        val segments = relativeDir.trim('/').split('/').filter { it.isNotBlank() }
        // First ensure root remoteDir exists
        mkcolSingle(config, resolveUrl(config, ""))
        var current = ""
        for (seg in segments) {
            current = if (current.isEmpty()) seg else "$current/$seg"
            mkcolSingle(config, resolveUrl(config, current))
        }
    }

    private suspend fun mkcolSingle(config: WebDavConfig, url: String) = executeWithBackoff {
        val req = Request.Builder()
            .url(url.trimEnd('/') + "/")
            .header("Authorization", authHeader(config))
            .method("MKCOL", ByteArray(0).toRequestBody(null))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            // 201 Created, 405 Method Not Allowed (already exists), 301/200 acceptable
            if (resp.code !in setOf(200, 201, 204, 301, 405)) {
                throw WebDavException(resp.code, "MKCOL failed ($url): HTTP ${resp.code}")
            }
        }
    }

    suspend fun getBytes(config: WebDavConfig, relativePath: String): ByteArray? = executeWithBackoff {
        val url = resolveUrl(config, relativePath)
        val req = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(config))
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            when {
                resp.code == 404 -> null
                resp.isSuccessful -> resp.body?.bytes() ?: ByteArray(0)
                else -> throw WebDavException(resp.code, "GET failed ($relativePath): HTTP ${resp.code}")
            }
        }
    }

    suspend fun putBytes(
        config: WebDavConfig,
        relativePath: String,
        bytes: ByteArray,
        contentType: String = "application/octet-stream"
    ) = executeWithBackoff {
        val url = resolveUrl(config, relativePath)
        val req = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(config))
            .put(bytes.toRequestBody(contentType.toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 201 && resp.code != 204) {
                throw WebDavException(resp.code, "PUT failed ($relativePath): HTTP ${resp.code}")
            }
        }
    }

    suspend fun delete(config: WebDavConfig, relativePath: String) = executeWithBackoff {
        val url = resolveUrl(config, relativePath)
        val req = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(config))
            .delete()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code != 404 && !resp.isSuccessful && resp.code != 204) {
                throw WebDavException(resp.code, "DELETE failed ($relativePath): HTTP ${resp.code}")
            }
        }
    }
}
