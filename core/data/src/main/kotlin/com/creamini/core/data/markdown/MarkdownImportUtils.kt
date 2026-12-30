package com.creamini.core.data.markdown

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.concurrent.TimeUnit

object MarkdownImportUtils {
    /**
     * Decodes raw markdown bytes safely: handles UTF-8 BOM, strict UTF-8, UTF-16 BOM,
     * and falls back to GB18030 (superset of GBK) for legacy Windows exports.
     */
    fun decodeTextBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // UTF-8 BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        // UTF-16 LE / BE BOM
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        // Strict UTF-8 validation
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        runCatching {
            return utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString()
        }
        // Fallback to GB18030 (Windows Chinese ANSI / GBK)
        val gbCharset = runCatching { Charset.forName("GB18030") }.getOrDefault(Charsets.UTF_8)
        return String(bytes, gbCharset)
    }

    fun extractTitle(markdown: String, fallbackFileName: String? = null): String {
        val h1 = Regex("^#\\s+(.+)$", RegexOption.MULTILINE).find(markdown)?.groupValues?.get(1)?.trim()
        if (!h1.isNullOrBlank()) return h1.take(120)
        if (!fallbackFileName.isNullOrBlank()) {
            val base = fallbackFileName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .removeSuffix(".md")
                .removeSuffix(".markdown")
                .removeSuffix(".txt")
                .trim()
            if (base.isNotBlank()) return base.take(120)
        }
        val firstNonEmpty = markdown.lineSequence().map { it.trim().trimStart('#', '>', '-', '*', ' ') }.firstOrNull { it.isNotBlank() }
        return firstNonEmpty?.take(60) ?: "AI Chat"
    }

    fun detectAiModel(markdown: String, fileName: String? = null): String {
        val probe = ((fileName ?: "") + "\n" + markdown.take(3000)).lowercase()
        return when {
            probe.contains("deepseek") || probe.contains("<think>") -> "DeepSeek"
            probe.contains("gemini") || probe.contains("google ai") -> "Gemini"
            probe.contains("claude") || probe.contains("anthropic") -> "Claude"
            probe.contains("chatgpt") || probe.contains("openai") || probe.contains("gpt-4") || probe.contains("gpt-5") -> "ChatGPT"
            probe.contains("kimi") || probe.contains("moonshot") -> "Kimi"
            probe.contains("grok") || probe.contains("xai") -> "Grok"
            else -> "Other"
        }
    }
}

data class LinkPreviewMetadata(
    val url: String,
    val title: String,
    val description: String?,
    val faviconUrl: String?
)

class LinkPreviewFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetch(url: String, allowNetwork: Boolean): LinkPreviewMetadata {
        val fallbackHost = runCatching { URI(url).host?.removePrefix("www.") }.getOrNull() ?: url
        val fallback = LinkPreviewMetadata(
            url = url,
            title = fallbackHost,
            description = url,
            faviconUrl = null
        )
        if (!allowNetwork) return fallback
        if (!url.startsWith("http://") && !url.startsWith("https://")) return fallback

        return withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Android; Creamini)")
                    .get()
                    .build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use fallback
                    val html = resp.body?.string()?.take(65_536) ?: return@use fallback
                    val ogTitle = Regex(
                        """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
                        RegexOption.IGNORE_CASE
                    ).find(html)?.groupValues?.get(1)
                    val titleTag = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.get(1)
                    val ogDesc = Regex(
                        """<meta[^>]+(?:property=["']og:description["']|name=["']description["'])[^>]+content=["']([^"']+)["']""",
                        RegexOption.IGNORE_CASE
                    ).find(html)?.groupValues?.get(1)
                    val host = URI(url).let { "${it.scheme}://${it.host}" }
                    LinkPreviewMetadata(
                        url = url,
                        title = (ogTitle ?: titleTag ?: fallbackHost).trim().take(120),
                        description = ogDesc?.trim()?.take(200),
                        faviconUrl = "$host/favicon.ico"
                    )
                }
            }.getOrDefault(fallback)
        }
    }
}
