package com.creamini.app.feature.aichat

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.Layout
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.widget.AppCompatEditText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Metadata for a single inline `data:` URI (typically an embedded Base64 image or data blob)
 * folded out of the editable Markdown text into a clean placeholder token.
 */
data class FoldedInlineAsset(
    val index: Int,              // 1-based display index within its category (images or non-image data)
    val token: String,           // e.g. "creamini-img://1" or "creamini-data://1"
    val mimeType: String,        // e.g. "image/jpeg", "image/png", "image/svg+xml"
    val originalDataUri: String, // exact original data:... URI
    val approxBytes: Int,        // estimated decoded byte size for user-friendly KB/MB badge
    val altHint: String          // extracted from preceding ![alt]( or alt="..." if present
) {
    val isImage: Boolean
        get() = mimeType.startsWith("image/", ignoreCase = true)
}

/**
 * Output of [MarkdownInlineAssetFolder.fold].
 */
data class FoldedMarkdownResult(
    val editableMarkdown: String,
    val assets: List<FoldedInlineAsset>
)

/**
 * Single-pass, zero-backtracking lossless folder/restorer for inline Base64 and long SVG `data:` URIs.
 *
 * Replaces multi-hundred-KB inline Base64 blobs with short tokens (`creamini-img://1`, `creamini-data://1`)
 * so users edit clean, readable Markdown while preserving 100% byte-for-byte restoration on save.
 */
object MarkdownInlineAssetFolder {
    const val MIN_BASE64_PAYLOAD_CHARS = 128
    const val MIN_SVG_TEXT_PAYLOAD_CHARS = 256
    private const val MAX_HEADER_SCAN_CHARS = 128
    private const val MAX_ALT_HINT_CHARS = 24
    private const val BASE_IMG_SCHEME_PREFIX = "creamini-img"
    private const val BASE_DATA_SCHEME_PREFIX = "creamini-data"

    private enum class EnclosingContext {
        DOUBLE_QUOTE,
        SINGLE_QUOTE,
        PAREN,
        ANGLE_BRACKET,
        BARE
    }

    /**
     * Scans [rawMarkdown] in a single character-level pass and folds eligible inline `data:` URIs
     * into compact collision-safe placeholder tokens.
     */
    fun fold(rawMarkdown: String): FoldedMarkdownResult {
        val len = rawMarkdown.length
        if (len < MIN_BASE64_PAYLOAD_CHARS + 18) {
            return FoldedMarkdownResult(rawMarkdown, emptyList())
        }

        // Fast pre-check: avoid allocating anything if there are no "data:" occurrences at all
        val firstHit = findNextDataScheme(rawMarkdown, 0)
        if (firstHit < 0) {
            return FoldedMarkdownResult(rawMarkdown, emptyList())
        }

        var imgScheme: String? = null
        var dataScheme: String? = null
        var imageCounter = 0
        var dataCounter = 0

        val assets = ArrayList<FoldedInlineAsset>(8)
        var sb: StringBuilder? = null
        var lastCopiedPos = 0
        var scanPos = firstHit

        while (scanPos in 0 until len) {
            val match = tryMatchFoldableDataUri(rawMarkdown, scanPos)
            if (match == null) {
                scanPos = findNextDataScheme(rawMarkdown, scanPos + 5)
                continue
            }

            val isImg = match.mimeType.startsWith("image/", ignoreCase = true)
            val token = if (isImg) {
                val scheme = imgScheme ?: chooseNonCollidingScheme(rawMarkdown, BASE_IMG_SCHEME_PREFIX).also {
                    imgScheme = it
                }
                imageCounter++
                "$scheme$imageCounter"
            } else {
                val scheme = dataScheme ?: chooseNonCollidingScheme(rawMarkdown, BASE_DATA_SCHEME_PREFIX).also {
                    dataScheme = it
                }
                dataCounter++
                "$scheme$dataCounter"
            }

            val displayIndex = if (isImg) imageCounter else dataCounter
            val altHint = extractAltHint(rawMarkdown, match.start, match.end, match.context)
            val originalUri = rawMarkdown.substring(match.start, match.end)

            assets.add(
                FoldedInlineAsset(
                    index = displayIndex,
                    token = token,
                    mimeType = match.mimeType,
                    originalDataUri = originalUri,
                    approxBytes = match.approxBytes,
                    altHint = altHint
                )
            )

            val out = sb ?: StringBuilder(minOf(len, 65_536)).also { sb = it }
            out.append(rawMarkdown, lastCopiedPos, match.start)
            out.append(token)
            lastCopiedPos = match.end

            scanPos = findNextDataScheme(rawMarkdown, match.end)
        }

        if (assets.isEmpty()) {
            return FoldedMarkdownResult(rawMarkdown, emptyList())
        }

        val out = sb!!
        if (lastCopiedPos < len) {
            out.append(rawMarkdown, lastCopiedPos, len)
        }
        return FoldedMarkdownResult(
            editableMarkdown = out.toString(),
            assets = assets
        )
    }

    /**
     * Losslessly expands every folded asset token present in [editedMarkdown] back to its exact
     * original `data:` URI in a single O(N) pass.
     */
    fun restore(editedMarkdown: String, assets: List<FoldedInlineAsset>): String {
        if (assets.isEmpty() || editedMarkdown.isEmpty()) return editedMarkdown

        val tokenMap = HashMap<String, String>(assets.size * 2)
        var estimatedAddedChars = 0
        for (asset in assets) {
            tokenMap[asset.token] = asset.originalDataUri
            estimatedAddedChars += asset.originalDataUri.length
        }

        val len = editedMarkdown.length
        val firstMarker = editedMarkdown.indexOf("creamini-", 0)
        if (firstMarker < 0) return editedMarkdown

        val sb = StringBuilder(editedMarkdown.length + estimatedAddedChars)
        var pos = 0
        var searchFrom = firstMarker

        while (searchFrom in 0 until len) {
            val schemeEnd = editedMarkdown.indexOf("://", searchFrom + 9)
            if (schemeEnd > 0 && schemeEnd - searchFrom <= 32) {
                var digitEnd = schemeEnd + 3
                while (digitEnd < len && editedMarkdown[digitEnd] in '0'..'9') {
                    digitEnd++
                }
                if (digitEnd > schemeEnd + 3) {
                    val candidate = editedMarkdown.substring(searchFrom, digitEnd)
                    val original = tokenMap[candidate]
                    if (original != null) {
                        sb.append(editedMarkdown, pos, searchFrom)
                        sb.append(original)
                        pos = digitEnd
                        searchFrom = editedMarkdown.indexOf("creamini-", pos)
                        continue
                    }
                }
            }
            searchFrom = editedMarkdown.indexOf("creamini-", searchFrom + 9)
        }

        if (pos == 0) return editedMarkdown
        if (pos < len) {
            sb.append(editedMarkdown, pos, len)
        }
        return sb.toString()
    }

    private data class MatchedDataUri(
        val start: Int,
        val end: Int,
        val mimeType: String,
        val approxBytes: Int,
        val context: EnclosingContext
    )

    private fun chooseNonCollidingScheme(rawMarkdown: String, basePrefix: String): String {
        val defaultScheme = "$basePrefix://"
        if (!rawMarkdown.contains(defaultScheme, ignoreCase = true)) {
            return defaultScheme
        }
        var suffix = 2
        while (true) {
            val candidate = "$basePrefix-$suffix://"
            if (!rawMarkdown.contains(candidate, ignoreCase = true)) {
                return candidate
            }
            suffix++
        }
    }

    /**
     * Ultra-fast case-insensitive scan for `data:` that ensures it is not glued to the end of an identifier
     * (like `metadata:` or `creamini-data:`).
     */
    private fun findNextDataScheme(text: String, fromIndex: Int): Int {
        val limit = text.length - 5
        var i = fromIndex.coerceAtLeast(0)
        while (i <= limit) {
            val c = text[i]
            if (c == 'd' || c == 'D') {
                val c1 = text[i + 1]
                val c2 = text[i + 2]
                val c3 = text[i + 3]
                val c4 = text[i + 4]
                if (
                    (c1 == 'a' || c1 == 'A') &&
                    (c2 == 't' || c2 == 'T') &&
                    (c3 == 'a' || c3 == 'A') &&
                    c4 == ':'
                ) {
                    if (i == 0 || !isIdentifierChar(text[i - 1])) {
                        return i
                    }
                }
            }
            i++
        }
        return -1
    }

    private fun isIdentifierChar(c: Char): Boolean {
        return c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_' || c == '-'
    }

    private fun tryMatchFoldableDataUri(text: String, start: Int): MatchedDataUri? {
        val len = text.length
        val headerStart = start + 5
        val headerLimit = minOf(len, headerStart + MAX_HEADER_SCAN_CHARS)
        var commaIdx = -1
        var i = headerStart
        while (i < headerLimit) {
            val c = text[i]
            if (c == ',') {
                commaIdx = i
                break
            }
            if (c == '\n' || c == '\r' || c == '"' || c == '\'' || c == ')' || c == '<' || c == '>') {
                return null
            }
            i++
        }
        if (commaIdx <= headerStart) return null

        val header = text.substring(headerStart, commaIdx)
        val headerLower = header.lowercase(Locale.US)
        val semiIdx = headerLower.indexOf(';')
        val mimeType = (if (semiIdx >= 0) headerLower.substring(0, semiIdx) else headerLower).trim()
        if (mimeType.isEmpty() || !mimeType.contains('/')) return null

        val isBase64 = if (semiIdx >= 0) {
            headerLower.substring(semiIdx + 1)
                .split(';')
                .any { it.trim() == "base64" }
        } else {
            false
        }

        val isFoldableBase64Mime = isBase64 && (
            mimeType.startsWith("image/") ||
                mimeType.startsWith("application/") ||
                mimeType.startsWith("audio/") ||
                mimeType.startsWith("video/")
            )
        val isFoldableTextSvg = !isBase64 && mimeType == "image/svg+xml"

        if (!isFoldableBase64Mime && !isFoldableTextSvg) return null

        val context = detectEnclosingContext(text, start)
        val payloadStart = commaIdx + 1
        if (payloadStart >= len) return null

        return if (isBase64) {
            scanBase64Payload(text, start, payloadStart, mimeType, context)
        } else {
            scanSvgTextPayload(text, start, payloadStart, mimeType, context)
        }
    }

    private fun detectEnclosingContext(text: String, start: Int): EnclosingContext {
        var idx = start - 1
        while (idx >= 0 && (text[idx] == ' ' || text[idx] == '\t')) {
            idx--
        }
        if (idx < 0) return EnclosingContext.BARE
        return when (text[idx]) {
            '"' -> EnclosingContext.DOUBLE_QUOTE
            '\'' -> EnclosingContext.SINGLE_QUOTE
            '(' -> EnclosingContext.PAREN
            '<' -> EnclosingContext.ANGLE_BRACKET
            else -> EnclosingContext.BARE
        }
    }

    private fun scanBase64Payload(
        text: String,
        start: Int,
        payloadStart: Int,
        mimeType: String,
        context: EnclosingContext
    ): MatchedDataUri? {
        val len = text.length
        var i = payloadStart
        var lastValidEnd = payloadStart
        var b64CharCount = 0
        var trailingPadCount = 0

        while (i < len) {
            val c = text[i]
            if (isBase64PayloadChar(c)) {
                b64CharCount++
                if (c == '=') {
                    trailingPadCount++
                } else {
                    trailingPadCount = 0
                }
                i++
                lastValidEnd = i
                continue
            }

            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                if (context == EnclosingContext.BARE) {
                    break
                }
                // Check whitespace run inside quotes / parens / angle brackets
                var wsIdx = i
                var newlineCount = 0
                while (wsIdx < len) {
                    val wc = text[wsIdx]
                    if (wc == '\n') {
                        newlineCount++
                        wsIdx++
                    } else if (wc == ' ' || wc == '\t' || wc == '\r') {
                        wsIdx++
                    } else {
                        break
                    }
                }
                // Blank paragraph break cannot belong to a wrapped Base64 image URI
                if (newlineCount >= 2 || wsIdx >= len) {
                    break
                }
                val afterWs = text[wsIdx]
                val terminatesContext = when (context) {
                    EnclosingContext.DOUBLE_QUOTE -> afterWs == '"'
                    EnclosingContext.SINGLE_QUOTE -> afterWs == '\''
                    EnclosingContext.PAREN -> afterWs == ')' || afterWs == '"' || afterWs == '\''
                    EnclosingContext.ANGLE_BRACKET -> afterWs == '>'
                    EnclosingContext.BARE -> true
                }
                if (terminatesContext || !isBase64PayloadChar(afterWs)) {
                    break
                }
                // Whitespace/newline-wrapped Base64 continues cleanly
                i = wsIdx
                continue
            }

            // Any non-base64 delimiter ends the URI cleanly
            break
        }

        if (b64CharCount < MIN_BASE64_PAYLOAD_CHARS) return null

        val pad = trailingPadCount.coerceAtMost(2)
        val approxBytes = (((b64CharCount.toLong() * 3L) / 4L) - pad).coerceAtLeast(0L).toInt()
        return MatchedDataUri(
            start = start,
            end = lastValidEnd,
            mimeType = mimeType,
            approxBytes = approxBytes,
            context = context
        )
    }

    private fun scanSvgTextPayload(
        text: String,
        start: Int,
        payloadStart: Int,
        mimeType: String,
        context: EnclosingContext
    ): MatchedDataUri? {
        val len = text.length
        var end = payloadStart

        when (context) {
            EnclosingContext.DOUBLE_QUOTE -> {
                val close = text.indexOf('"', payloadStart)
                if (close < 0) return null
                end = close
            }

            EnclosingContext.SINGLE_QUOTE -> {
                val close = text.indexOf('\'', payloadStart)
                if (close < 0) return null
                end = close
            }

            EnclosingContext.ANGLE_BRACKET -> {
                var i = payloadStart
                while (i < len) {
                    val c = text[i]
                    if (c == '>' || c == '\n' || c == '\r') break
                    i++
                }
                end = i
            }

            EnclosingContext.PAREN -> {
                // Support both URL-encoded `%3Csvg...%3E` and raw inline `<svg ...>...</svg>`
                if (startsWithIgnoreCase(text, payloadStart, "<svg")) {
                    val closeTag = findClosingSvgTagEnd(text, payloadStart)
                    if (closeTag > payloadStart) {
                        end = closeTag
                    } else {
                        val closeParen = text.indexOf(')', payloadStart)
                        end = if (closeParen > payloadStart) closeParen else payloadStart
                    }
                } else {
                    var i = payloadStart
                    while (i < len) {
                        val c = text[i]
                        if (c == ')' || c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '"' || c == '\'' || c == '<' || c == '>') {
                            break
                        }
                        i++
                    }
                    end = i
                }
            }

            EnclosingContext.BARE -> {
                var i = payloadStart
                while (i < len) {
                    val c = text[i]
                    if (c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == ')' || c == '"' || c == '\'' || c == '<' || c == '>') {
                        break
                    }
                    i++
                }
                end = i
            }
        }

        val payloadLen = end - payloadStart
        if (payloadLen < MIN_SVG_TEXT_PAYLOAD_CHARS) return null

        return MatchedDataUri(
            start = start,
            end = end,
            mimeType = mimeType,
            approxBytes = payloadLen,
            context = context
        )
    }

    private fun startsWithIgnoreCase(text: String, offset: Int, prefix: String): Boolean {
        if (offset + prefix.length > text.length) return false
        return text.regionMatches(offset, prefix, 0, prefix.length, ignoreCase = true)
    }

    private fun findClosingSvgTagEnd(text: String, fromIndex: Int): Int {
        val closeTag = "</svg>"
        val idx = text.indexOf(closeTag, fromIndex, ignoreCase = true)
        return if (idx >= 0) idx + closeTag.length else -1
    }

    private fun isBase64PayloadChar(c: Char): Boolean {
        return (c in 'A'..'Z') ||
            (c in 'a'..'z') ||
            (c in '0'..'9') ||
            c == '+' ||
            c == '/' ||
            c == '=' ||
            c == '-' ||
            c == '_' ||
            c == '%'
    }

    private fun extractAltHint(
        text: String,
        uriStart: Int,
        uriEnd: Int,
        context: EnclosingContext
    ): String {
        // Case 1: Markdown image syntax ![alt](data:...) or ![alt](<data:...>)
        var before = uriStart - 1
        while (before >= 0 && (text[before] == ' ' || text[before] == '\t')) before--
        if (before >= 0 && text[before] == '<') {
            before--
            while (before >= 0 && (text[before] == ' ' || text[before] == '\t')) before--
        }
        if (before >= 1 && text[before] == '(' && text[before - 1] == ']') {
            val searchLimit = (before - 200).coerceAtLeast(0)
            var scan = before - 2
            while (scan >= searchLimit) {
                val c = text[scan]
                if (c == '\n' || c == '\r') break
                if (c == '[' && scan > 0 && text[scan - 1] == '!') {
                    return sanitizeAltHint(text.substring(scan + 1, before - 1))
                }
                scan--
            }
        }

        // Case 2: HTML <img ... alt="..." ... src="data:..." ...>
        if (context == EnclosingContext.DOUBLE_QUOTE || context == EnclosingContext.SINGLE_QUOTE) {
            val tagOpen = findEnclosingImgTagStart(text, uriStart)
            if (tagOpen >= 0) {
                val altBefore = extractHtmlAltAttribute(text, tagOpen, uriStart)
                if (altBefore.isNotEmpty()) return altBefore
                val tagClose = text.indexOf('>', uriEnd).let { idx ->
                    if (idx < 0 || idx - uriEnd > 400) minOf(text.length, uriEnd + 400) else idx
                }
                val altAfter = extractHtmlAltAttribute(text, uriEnd, tagClose)
                if (altAfter.isNotEmpty()) return altAfter
            }
        }

        return ""
    }

    private fun findEnclosingImgTagStart(text: String, beforePos: Int): Int {
        val searchStart = (beforePos - 400).coerceAtLeast(0)
        var i = beforePos - 1
        while (i >= searchStart) {
            val c = text[i]
            if (c == '>') return -1
            if (c == '<') {
                return if (startsWithIgnoreCase(text, i, "<img")) i else -1
            }
            i--
        }
        return -1
    }

    private fun extractHtmlAltAttribute(text: String, fromIndex: Int, toIndex: Int): String {
        if (toIndex - fromIndex < 6) return ""
        var i = fromIndex
        while (i + 4 < toIndex) {
            val c = text[i]
            if (
                (c == 'a' || c == 'A') &&
                (text[i + 1] == 'l' || text[i + 1] == 'L') &&
                (text[i + 2] == 't' || text[i + 2] == 'T') &&
                (i == fromIndex || text[i - 1].isWhitespace() || text[i - 1] == '"' || text[i - 1] == '\'')
            ) {
                var eq = i + 3
                while (eq < toIndex && text[eq].isWhitespace()) eq++
                if (eq < toIndex && text[eq] == '=') {
                    var q = eq + 1
                    while (q < toIndex && text[q].isWhitespace()) q++
                    if (q < toIndex && (text[q] == '"' || text[q] == '\'')) {
                        val quote = text[q]
                        val valStart = q + 1
                        val valEnd = text.indexOf(quote, valStart)
                        if (valEnd in valStart until toIndex) {
                            return sanitizeAltHint(text.substring(valStart, valEnd))
                        }
                    }
                }
            }
            i++
        }
        return ""
    }

    private fun sanitizeAltHint(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(minOf(trimmed.length, MAX_ALT_HINT_CHARS))
        var prevWasSpace = false
        for (i in 0 until trimmed.length) {
            val c = trimmed[i]
            if (c.isWhitespace()) {
                if (!prevWasSpace && sb.isNotEmpty()) {
                    sb.append(' ')
                    prevWasSpace = true
                }
            } else {
                sb.append(c)
                prevWasSpace = false
            }
            if (sb.length >= MAX_ALT_HINT_CHARS) break
        }
        return sb.toString().trim()
    }
}

/**
 * 3-tier seamless Markdown editor mode chosen automatically on the CLEAN folded text.
 */
enum class MarkdownEditorTier {
    COMPOSE_FIELD,
    NATIVE_CONTINUOUS,
    NATIVE_PAGINATED
}

object MarkdownEditorTierSelector {
    const val TIER1_MAX_CHARS = 25_000
    const val TIER1_MAX_LINES = 500
    const val TIER1_MAX_LINE_CHARS = 3_000
    const val TIER2_MAX_CHARS = 350_000

    fun selectTier(foldedText: String): MarkdownEditorTier {
        if (foldedText.length > TIER2_MAX_CHARS) return MarkdownEditorTier.NATIVE_PAGINATED
        if (foldedText.length > TIER1_MAX_CHARS) return MarkdownEditorTier.NATIVE_CONTINUOUS
        var lineCount = 1
        var currentLineLen = 0
        for (i in 0 until foldedText.length) {
            if (foldedText[i] == '\n') {
                lineCount++
                if (lineCount > TIER1_MAX_LINES) return MarkdownEditorTier.NATIVE_CONTINUOUS
                currentLineLen = 0
            } else {
                currentLineLen++
                if (currentLineLen > TIER1_MAX_LINE_CHARS) return MarkdownEditorTier.NATIVE_CONTINUOUS
            }
        }
        return MarkdownEditorTier.COMPOSE_FIELD
    }
}

/**
 * A single large continuous chapter used ONLY for Tier 3 extreme outliers (> 350,000 chars of pure prose
 * even after folding embedded Base64 assets).
 */
data class MarkdownChapter(
    val index: Int,
    val startLine: Int,
    val endLine: Int,
    val text: String
)

/**
 * Lossless large-chapter paginator (`120,000` chars per chapter on `\n` boundaries).
 * Guarantees UTF-16 surrogate pair safety, CRLF preservation, and 100% exact round-trip reassembly.
 */
object MarkdownChapterPaginator {
    const val CHAPTER_MAX_CHARS = 120_000

    fun paginate(
        text: String,
        maxCharsPerChapter: Int = CHAPTER_MAX_CHARS
    ): List<MarkdownChapter> {
        require(maxCharsPerChapter >= 16) { "maxCharsPerChapter must be >= 16" }
        if (text.isEmpty()) {
            return listOf(MarkdownChapter(index = 0, startLine = 1, endLine = 1, text = ""))
        }

        val len = text.length
        val result = ArrayList<MarkdownChapter>(maxOf(1, len / maxCharsPerChapter + 1))
        var pos = 0
        var lineNumber = 1

        while (pos < len) {
            val remaining = len - pos
            var cutEnd = if (remaining <= maxCharsPerChapter) {
                len
            } else {
                val windowEnd = pos + maxCharsPerChapter
                val lastNl = text.lastIndexOf('\n', windowEnd - 1)
                if (lastNl >= pos) {
                    lastNl + 1
                } else {
                    var hardCut = windowEnd
                    if (
                        hardCut < len &&
                        hardCut - 1 > pos &&
                        Character.isHighSurrogate(text[hardCut - 1]) &&
                        Character.isLowSurrogate(text[hardCut])
                    ) {
                        hardCut--
                    } else if (
                        hardCut < len &&
                        hardCut - 1 > pos &&
                        text[hardCut - 1] == '\r' &&
                        text[hardCut] == '\n'
                    ) {
                        hardCut--
                    }
                    hardCut
                }
            }

            if (cutEnd <= pos) {
                cutEnd = minOf(pos + 1, len)
            }

            var nlCount = 0
            for (i in pos until cutEnd) {
                if (text[i] == '\n') nlCount++
            }
            val startLine = lineNumber
            val endsWithNl = text[cutEnd - 1] == '\n'
            val endLine = if (nlCount > 0 && endsWithNl) {
                startLine + nlCount - 1
            } else {
                startLine + nlCount
            }
            lineNumber = if (nlCount > 0 && endsWithNl) {
                startLine + nlCount
            } else {
                endLine
            }

            result.add(
                MarkdownChapter(
                    index = result.size,
                    startLine = startLine,
                    endLine = endLine,
                    text = text.substring(pos, cutEnd)
                )
            )
            pos = cutEnd
        }

        return result
    }

    fun reassemble(chapters: List<MarkdownChapter>): String {
        if (chapters.isEmpty()) return ""
        var total = 0
        for (chapter in chapters) {
            total += chapter.text.length
        }
        val sb = StringBuilder(total)
        for (chapter in chapters) {
            sb.append(chapter.text)
        }
        return sb.toString()
    }

    fun recalculateLineNumbers(chapters: List<MarkdownChapter>): List<MarkdownChapter> {
        var currentLine = 1
        return chapters.mapIndexed { idx, chapter ->
            val startLine = currentLine
            val t = chapter.text
            var nlCount = 0
            for (i in 0 until t.length) {
                if (t[i] == '\n') nlCount++
            }
            val endLine: Int
            if (nlCount > 0 && t.endsWith('\n')) {
                endLine = startLine + nlCount - 1
                currentLine = startLine + nlCount
            } else if (nlCount > 0) {
                endLine = startLine + nlCount
                currentLine = endLine
            } else {
                endLine = startLine
            }
            chapter.copy(index = idx, startLine = startLine, endLine = endLine)
        }
    }
}

/**
 * Two-finger-only pinch-to-zoom modifier running in [PointerEventPass.Initial] so single-finger
 * scrolling, tapping, and text selection inside child scrollables / text fields stay 100% untouched.
 */
internal fun Modifier.sourcePinchToZoom(
    currentFontSizeSp: () -> Float,
    minFontSizeSp: Float = 10f,
    maxFontSizeSp: Float = 24f,
    onFontSizeChange: (Float) -> Unit
): Modifier = pointerInput(minFontSizeSp, maxFontSizeSp) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var previousDistance = 0f
        var pinching = false
        do {
            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size == 2) {
                val dist = (pressed[0].position - pressed[1].position).getDistance()
                if (!pinching) {
                    if (dist > 8f) {
                        pinching = true
                        previousDistance = dist
                    }
                } else if (previousDistance > 8f && dist > 8f) {
                    val ratio = dist / previousDistance
                    if (abs(ratio - 1f) > 0.002f) {
                        val next = (currentFontSizeSp() * ratio).coerceIn(minFontSizeSp, maxFontSizeSp)
                        onFontSizeChange(next)
                        previousDistance = dist
                    }
                }
                if (pinching) {
                    pressed.forEach { it.consume() }
                }
            } else if (pinching && pressed.size < 2) {
                pinching = false
                previousDistance = 0f
            }
        } while (pressed.isNotEmpty())
    }
}

/**
 * Subtle floating zoom indicator & one-tap reset pill shown when Source mode monospace size is scaled.
 */
@Composable
internal fun SourceZoomFloatingPill(
    fontSizeSp: Float,
    defaultFontSizeSp: Float = 14f,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val isScaled = abs(fontSizeSp - defaultFontSizeSp) >= 0.4f
    val percent = ((fontSizeSp / defaultFontSizeSp) * 100f).roundToInt()

    AnimatedVisibility(
        visible = isScaled,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            onClick = onReset,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = s.tr("重置字号", "Reset font size"),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Controller bridging Compose actions (Quick Symbol Bar, chapter switch, flush-on-save)
 * with the native Android [AppCompatEditText] without per-keystroke String allocations.
 */
private class NativeMarkdownEditController {
    var editText: AppCompatEditText? = null
    var suppressWatcher: Boolean = false
    var lastSyncKey: String = ""

    fun syncTextIfKeyChanged(syncKey: String, text: String) {
        val et = editText ?: return
        if (lastSyncKey == syncKey) return
        lastSyncKey = syncKey
        suppressWatcher = true
        try {
            et.setText(text)
            et.setSelection(0)
            et.scrollTo(0, 0)
        } finally {
            suppressWatcher = false
        }
    }

    fun getCurrentText(): String? = editText?.text?.toString()

    fun insertMarkdownToken(token: String, isEn: Boolean): Boolean {
        val et = editText ?: return false
        val editable = et.text ?: return false
        val rawStart = et.selectionStart.coerceAtLeast(0)
        val rawEnd = et.selectionEnd.coerceAtLeast(0)
        val start = minOf(rawStart, rawEnd).coerceIn(0, editable.length)
        val end = maxOf(rawStart, rawEnd).coerceIn(0, editable.length)
        val selected = editable.subSequence(start, end).toString()
        val (inserted, cursorOffset) = buildMarkdownTokenInsertion(selected, token, isEn)
        editable.replace(start, end, inserted)
        val newCursor = (start + cursorOffset).coerceIn(0, editable.length)
        et.setSelection(newCursor)
        et.requestFocus()
        return true
    }
}

/**
 * Unified, clean, continuous Markdown Source Editor for AI chat records of ANY size.
 *
 * - Folds inline Base64 image/data URIs losslessly into `creamini-img://N` tokens so prose stays readable
 * - Shows a compact folded-image chip bar (when embedded images exist) wired directly to the Lightbox
 * - Automatically picks the seamless editor tier on the clean folded text:
 *   - Tier 1 (`<= 25k` chars, `<= 500` lines, max line `<= 3k`): Compose `OutlinedTextField`
 *   - Tier 2 (`<= 350k` chars): Single continuous native `AppCompatEditText`
 *   - Tier 3 (`> 350k` chars pure prose): Large 120k-char continuous chapters inside `AppCompatEditText`
 */
@Composable
fun AiMarkdownSourceEditor(
    noteId: String,
    title: String,
    onTitleChange: (String) -> Unit,
    rawMarkdown: String,
    isEnglish: Boolean,
    sourceFontSizeSp: Float,
    onSourceFontSizeChange: (Float) -> Unit,
    onPreviewFoldedImages: (images: List<FoldedInlineAsset>, initialIndex: Int) -> Unit,
    onSave: (title: String, fullMarkdown: String) -> Unit,
    registerFlushCallback: ((() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val context = LocalContext.current

    var isPreparing by remember(noteId) { mutableStateOf(true) }
    var foldedAssets by remember(noteId) { mutableStateOf<List<FoldedInlineAsset>>(emptyList()) }
    var editorTier by remember(noteId) { mutableStateOf(MarkdownEditorTier.COMPOSE_FIELD) }

    // Tier 1 state
    var composeTextFieldValue by remember(noteId) { mutableStateOf(TextFieldValue("")) }

    // Tier 2 & 3 state
    var nativeContinuousText by remember(noteId) { mutableStateOf("") }
    var chapters by remember(noteId) { mutableStateOf<List<MarkdownChapter>>(emptyList()) }
    var activeChapterIndex by remember(noteId) { mutableIntStateOf(0) }
    val nativeController = remember(noteId) { NativeMarkdownEditController() }

    // Tier 3 chapter jump dialog
    var showJumpChapterDialog by remember(noteId) { mutableStateOf(false) }
    var jumpChapterInput by remember(noteId) { mutableStateOf("") }

    // Dirty tracking (NEVER saves or restores unless explicitly modified)
    var isTitleDirty by remember(noteId) { mutableStateOf(false) }
    var isContentDirty by remember(noteId) { mutableStateOf(false) }
    var editVersion by remember(noteId) { mutableIntStateOf(0) }

    val latestTitle by rememberUpdatedState(title)
    val latestOnSave by rememberUpdatedState(onSave)
    val latestFontSizeSp by rememberUpdatedState(sourceFontSizeSp)
    val latestOnFontSizeChange by rememberUpdatedState(onSourceFontSizeChange)

    // Fold Base64 assets & select seamless tier asynchronously on Dispatchers.Default (typically < 15ms)
    LaunchedEffect(noteId) {
        isPreparing = true
        val initialRaw = rawMarkdown
        val prepared = withContext(Dispatchers.Default) {
            val folded = MarkdownInlineAssetFolder.fold(initialRaw)
            val tier = MarkdownEditorTierSelector.selectTier(folded.editableMarkdown)
            val paged = if (tier == MarkdownEditorTier.NATIVE_PAGINATED) {
                MarkdownChapterPaginator.paginate(folded.editableMarkdown)
            } else {
                emptyList()
            }
            Triple(folded, tier, paged)
        }
        val (folded, tier, paged) = prepared
        foldedAssets = folded.assets
        editorTier = tier
        nativeController.lastSyncKey = ""
        when (tier) {
            MarkdownEditorTier.COMPOSE_FIELD -> {
                composeTextFieldValue = TextFieldValue(folded.editableMarkdown)
            }
            MarkdownEditorTier.NATIVE_CONTINUOUS -> {
                nativeContinuousText = folded.editableMarkdown
            }
            MarkdownEditorTier.NATIVE_PAGINATED -> {
                chapters = paged
                activeChapterIndex = 0
            }
        }
        isTitleDirty = false
        isContentDirty = false
        editVersion = 0
        isPreparing = false
    }

    fun snapshotEditedFoldedMarkdown(): String {
        return when (editorTier) {
            MarkdownEditorTier.COMPOSE_FIELD -> composeTextFieldValue.text
            MarkdownEditorTier.NATIVE_CONTINUOUS -> {
                val current = nativeController.getCurrentText()
                if (current != null) {
                    nativeContinuousText = current
                    current
                } else {
                    nativeContinuousText
                }
            }
            MarkdownEditorTier.NATIVE_PAGINATED -> {
                val current = nativeController.getCurrentText()
                val updatedList = if (
                    current != null &&
                    activeChapterIndex in chapters.indices &&
                    current != chapters[activeChapterIndex].text
                ) {
                    chapters.toMutableList().also {
                        it[activeChapterIndex] = it[activeChapterIndex].copy(text = current)
                    }.also { chapters = it }
                } else {
                    chapters
                }
                MarkdownChapterPaginator.reassemble(updatedList)
            }
        }
    }

    fun switchToChapter(targetIdx: Int) {
        if (editorTier != MarkdownEditorTier.NATIVE_PAGINATED) return
        if (targetIdx !in chapters.indices || targetIdx == activeChapterIndex) return
        val current = nativeController.getCurrentText()
        if (current != null && activeChapterIndex in chapters.indices && current != chapters[activeChapterIndex].text) {
            val updated = chapters.toMutableList()
            updated[activeChapterIndex] = updated[activeChapterIndex].copy(text = current)
            chapters = MarkdownChapterPaginator.recalculateLineNumbers(updated)
            isContentDirty = true
            editVersion++
        }
        activeChapterIndex = targetIdx
    }

    fun flushDirtyIfNeeded() {
        if (isPreparing) return
        if (!isTitleDirty && !isContentDirty) return
        val snapshotTitle = latestTitle
        val snapshotFolded = snapshotEditedFoldedMarkdown()
        val snapshotAssets = foldedAssets
        isTitleDirty = false
        isContentDirty = false
        val fullRestored = MarkdownInlineAssetFolder.restore(snapshotFolded, snapshotAssets)
        latestOnSave(snapshotTitle, fullRestored)
    }

    val latestFlush by rememberUpdatedState { flushDirtyIfNeeded() }
    DisposableEffect(noteId) {
        registerFlushCallback { latestFlush() }
        onDispose {
            latestFlush()
            registerFlushCallback(null)
        }
    }

    // Dirty-guarded debounced auto-save restoring folded assets on Dispatchers.Default
    LaunchedEffect(editVersion) {
        if (editVersion == 0 || isPreparing) return@LaunchedEffect
        if (!isTitleDirty && !isContentDirty) return@LaunchedEffect
        val capturedVersion = editVersion
        delay(650L)
        val snapshotTitle = latestTitle
        val snapshotFolded = snapshotEditedFoldedMarkdown()
        val snapshotAssets = foldedAssets
        val fullRestored = withContext(Dispatchers.Default) {
            MarkdownInlineAssetFolder.restore(snapshotFolded, snapshotAssets)
        }
        latestOnSave(snapshotTitle, fullRestored)
        if (editVersion == capturedVersion) {
            isTitleDirty = false
            isContentDirty = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Title editor
        OutlinedTextField(
            value = title,
            onValueChange = {
                isTitleDirty = true
                editVersion++
                onTitleChange(it)
            },
            label = { Text(s.tr("标题", "Title")) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )

        // Compact Folded-Image Pill Strip (ONLY shown when inline Base64 assets were folded)
        if (!isPreparing && foldedAssets.isNotEmpty()) {
            FoldedInlineAssetsBar(
                assets = foldedAssets,
                isEnglish = isEnglish,
                onImageChipClick = { imageAssets, clickedIdx ->
                    onPreviewFoldedImages(imageAssets, clickedIdx)
                },
                onDataChipClick = { asset ->
                    Toast.makeText(
                        context,
                        s.tr(
                            "${asset.token} · ${asset.mimeType}（保存时自动还原）",
                            "${asset.token} · ${asset.mimeType} (auto-restored on save)"
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            )
        }

        // Sleek Single-Row Chapter Switcher (ONLY shown for Tier 3 extreme > 350k pure-prose docs)
        if (!isPreparing && editorTier == MarkdownEditorTier.NATIVE_PAGINATED && chapters.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { switchToChapter(activeChapterIndex - 1) },
                    enabled = activeChapterIndex > 0,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = s.tr("上一页", "Previous page"),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = s.tr("上一页", "Prev"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    onClick = {
                        jumpChapterInput = (activeChapterIndex + 1).toString()
                        showJumpChapterDialog = true
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = s.tr(
                            "第 ${activeChapterIndex + 1} / ${chapters.size} 页",
                            "Page ${activeChapterIndex + 1} / ${chapters.size}"
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    onClick = { switchToChapter(activeChapterIndex + 1) },
                    enabled = activeChapterIndex < chapters.lastIndex,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = s.tr("下一页", "Next"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = s.tr("下一页", "Next page"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Main Continuous Markdown Editor Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (isPreparing) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                }
            } else {
                when (editorTier) {
                    MarkdownEditorTier.COMPOSE_FIELD -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .sourcePinchToZoom(
                                    currentFontSizeSp = { latestFontSizeSp },
                                    minFontSizeSp = 10f,
                                    maxFontSizeSp = 24f,
                                    onFontSizeChange = { latestOnFontSizeChange(it) }
                                )
                        ) {
                            OutlinedTextField(
                                value = composeTextFieldValue,
                                onValueChange = { nextVal ->
                                    composeTextFieldValue = nextVal
                                    isContentDirty = true
                                    editVersion++
                                    // Safeguard: seamlessly promote to native continuous EditText on massive paste
                                    if (nextVal.text.length > 40_000) {
                                        nativeContinuousText = nextVal.text
                                        nativeController.lastSyncKey = ""
                                        editorTier = MarkdownEditorTier.NATIVE_CONTINUOUS
                                    }
                                },
                                label = {
                                    Text(s.tr("Markdown 编辑（自动保存）", "Markdown Editor (auto-saved)"))
                                },
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = sourceFontSizeSp.sp,
                                    lineHeight = (sourceFontSizeSp * 1.55f).sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp, vertical = 2.dp)
                            )
                        }
                    }

                    MarkdownEditorTier.NATIVE_CONTINUOUS,
                    MarkdownEditorTier.NATIVE_PAGINATED -> {
                        val activeText = if (editorTier == MarkdownEditorTier.NATIVE_PAGINATED) {
                            chapters.getOrNull(activeChapterIndex)?.text.orEmpty()
                        } else {
                            nativeContinuousText
                        }
                        val syncKey = if (editorTier == MarkdownEditorTier.NATIVE_PAGINATED) {
                            "$noteId:chapter:$activeChapterIndex"
                        } else {
                            "$noteId:continuous"
                        }
                        NativeContinuousMarkdownEditText(
                            controller = nativeController,
                            syncKey = syncKey,
                            initialText = activeText,
                            placeholder = s.tr("Markdown 编辑（自动保存）", "Markdown Editor (auto-saved)"),
                            fontSizeSp = sourceFontSizeSp,
                            onFontSizeChange = { latestOnFontSizeChange(it) },
                            onTextMutated = {
                                isContentDirty = true
                                editVersion++
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }

                // Floating zoom indicator + one-tap reset pill
                SourceZoomFloatingPill(
                    fontSizeSp = sourceFontSizeSp,
                    defaultFontSizeSp = 14f,
                    onReset = { onSourceFontSizeChange(14f) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 24.dp, bottom = 12.dp)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Bottom Markdown Quick Symbol Bar (always visible right above the keyboard across all 3 tiers)
        MarkdownQuickSymbolBar(
            onInsert = { token ->
                if (isPreparing) return@MarkdownQuickSymbolBar
                when (editorTier) {
                    MarkdownEditorTier.COMPOSE_FIELD -> {
                        composeTextFieldValue = insertMarkdownToken(composeTextFieldValue, token, isEnglish)
                        isContentDirty = true
                        editVersion++
                    }
                    MarkdownEditorTier.NATIVE_CONTINUOUS,
                    MarkdownEditorTier.NATIVE_PAGINATED -> {
                        nativeController.insertMarkdownToken(token, isEnglish)
                    }
                }
            }
        )
    }

    // Tier 3 jump-to-page dialog
    if (showJumpChapterDialog && chapters.size > 1) {
        AlertDialog(
            onDismissRequest = { showJumpChapterDialog = false },
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    s.tr("跳转到指定页 (1–${chapters.size})", "Jump to Page (1–${chapters.size})"),
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                OutlinedTextField(
                    value = jumpChapterInput,
                    onValueChange = { input ->
                        jumpChapterInput = input.filter { it.isDigit() }.take(5)
                    },
                    label = { Text(s.tr("页码", "Page number")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val page = jumpChapterInput.toIntOrNull()
                        if (page != null && page in 1..chapters.size) {
                            showJumpChapterDialog = false
                            switchToChapter(page - 1)
                        }
                    }
                ) {
                    Text(s.tr("跳转", "Go"), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpChapterDialog = false }) {
                    Text(s.cancel)
                }
            }
        )
    }
}

@Composable
private fun FoldedInlineAssetsBar(
    assets: List<FoldedInlineAsset>,
    isEnglish: Boolean,
    onImageChipClick: (images: List<FoldedInlineAsset>, clickedIndex: Int) -> Unit,
    onDataChipClick: (FoldedInlineAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val imageAssets = remember(assets) { assets.filter { it.isImage } }
    val otherAssets = remember(assets) { assets.filterNot { it.isImage } }
    val totalBytes = remember(assets) { assets.sumOf { it.approxBytes.toLong() } }
    val totalSizeLabel = remember(totalBytes) { formatFoldedByteSize(totalBytes) }

    val summaryLine = when {
        otherAssets.isEmpty() -> {
            if (isEnglish) {
                val noun = if (imageAssets.size == 1) "image" else "images"
                "${imageAssets.size} embedded $noun folded (~$totalSizeLabel) · auto-restored on save"
            } else {
                "已折叠 ${imageAssets.size} 张内嵌图片编码（约 $totalSizeLabel）· 编辑正文无干扰，保存自动还原"
            }
        }
        imageAssets.isEmpty() -> {
            if (isEnglish) {
                val noun = if (otherAssets.size == 1) "blob" else "blobs"
                "${otherAssets.size} embedded data $noun folded (~$totalSizeLabel) · auto-restored on save"
            } else {
                "已折叠 ${otherAssets.size} 处内嵌数据编码（约 $totalSizeLabel）· 编辑正文无干扰，保存自动还原"
            }
        }
        else -> {
            if (isEnglish) {
                "${imageAssets.size} images & ${otherAssets.size} data blobs folded (~$totalSizeLabel) · auto-restored on save"
            } else {
                "已折叠 ${imageAssets.size} 张图片与 ${otherAssets.size} 处数据编码（约 $totalSizeLabel）· 保存自动还原"
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (imageAssets.isNotEmpty()) Icons.Default.Image else Icons.Default.AttachFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = summaryLine,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 2.dp)
            ) {
                itemsIndexed(
                    items = imageAssets,
                    key = { _, asset -> asset.token }
                ) { idx, asset ->
                    val sizeText = formatFoldedByteSize(asset.approxBytes.toLong())
                    val label = if (asset.altHint.isNotBlank()) {
                        if (isEnglish) "Img ${asset.index} · ${asset.altHint} · $sizeText"
                        else "图 ${asset.index} · ${asset.altHint} · $sizeText"
                    } else {
                        if (isEnglish) "Img ${asset.index} · $sizeText"
                        else "图 ${asset.index} · $sizeText"
                    }
                    Surface(
                        onClick = { onImageChipClick(imageAssets, idx) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .widthIn(max = 220.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = s.tr("预览图片", "Preview image"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = otherAssets,
                    key = { _, asset -> asset.token }
                ) { _, asset ->
                    val sizeText = formatFoldedByteSize(asset.approxBytes.toLong())
                    val label = if (isEnglish) "Data ${asset.index} · $sizeText" else "数据 ${asset.index} · $sizeText"
                    Surface(
                        onClick = { onDataChipClick(asset) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Single continuous native Android [AppCompatEditText] styled cleanly to match Creamini Material 3,
 * avoiding Jetpack Compose's 262,142 px constraint ceiling on long Markdown documents (25k–350k chars)
 * while preserving native IME composition, smooth vertical scrolling, and two-finger pinch-to-zoom.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
private fun NativeContinuousMarkdownEditText(
    controller: NativeMarkdownEditController,
    syncKey: String,
    initialText: String,
    placeholder: String,
    fontSizeSp: Float,
    onFontSizeChange: (Float) -> Unit,
    onTextMutated: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val textColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColorArgb = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f).toArgb()
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryColorArgb = primaryColor.toArgb()
    val highlightColorArgb = primaryColor.copy(alpha = 0.28f).toArgb()
    val borderColor = if (isFocused) primaryColor else MaterialTheme.colorScheme.outline

    val latestFontSizeSp by rememberUpdatedState(fontSizeSp)
    val latestOnFontSizeChange by rememberUpdatedState(onFontSizeChange)
    val latestOnTextMutated by rememberUpdatedState(onTextMutated)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isFocused) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
    ) {
        AndroidView(
            factory = { ctx ->
                val density = ctx.resources.displayMetrics.density
                val padH = (14f * density).roundToInt()
                val padV = (12f * density).roundToInt()

                AppCompatEditText(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    background = null
                    gravity = Gravity.TOP or Gravity.START
                    typeface = Typeface.MONOSPACE
                    isSingleLine = false
                    maxLines = Int.MAX_VALUE
                    setHorizontallyScrolling(false)
                    isVerticalScrollBarEnabled = true
                    scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
                    isScrollbarFadingEnabled = true
                    overScrollMode = View.OVER_SCROLL_ALWAYS
                    inputType = InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
                    breakStrategy = Layout.BREAK_STRATEGY_SIMPLE
                    hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
                    setPadding(padH, padV, padH, padV)
                    setLineSpacing(0f, 1.48f)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, latestFontSizeSp)
                    setTextColor(textColorArgb)
                    setHintTextColor(hintColorArgb)
                    highlightColor = highlightColorArgb
                    hint = placeholder
                    applyNativeCursorTint(primaryColorArgb)

                    setOnFocusChangeListener { _, hasFocus ->
                        isFocused = hasFocus
                    }

                    // Two-finger pinch-to-zoom without interfering with single-finger scroll, cursor, or selection
                    var isPinching = false
                    var prevDistance = 0f
                    setOnTouchListener { view, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_POINTER_DOWN -> {
                                if (event.pointerCount == 2) {
                                    val dist = pointerDistance(event)
                                    if (dist > 8f) {
                                        isPinching = true
                                        prevDistance = dist
                                        view.cancelLongPress()
                                        return@setOnTouchListener true
                                    }
                                }
                            }

                            MotionEvent.ACTION_MOVE -> {
                                if (event.pointerCount == 2) {
                                    val dist = pointerDistance(event)
                                    if (!isPinching) {
                                        if (dist > 8f) {
                                            isPinching = true
                                            prevDistance = dist
                                            view.cancelLongPress()
                                        }
                                    } else if (prevDistance > 8f && dist > 8f) {
                                        val ratio = dist / prevDistance
                                        if (abs(ratio - 1f) > 0.002f) {
                                            val next = (latestFontSizeSp * ratio).coerceIn(10f, 24f)
                                            latestOnFontSizeChange(next)
                                            prevDistance = dist
                                        }
                                    }
                                    if (isPinching) return@setOnTouchListener true
                                } else if (isPinching) {
                                    isPinching = false
                                    prevDistance = 0f
                                }
                            }

                            MotionEvent.ACTION_POINTER_UP -> {
                                if (isPinching && event.pointerCount <= 2) {
                                    isPinching = false
                                    prevDistance = 0f
                                    return@setOnTouchListener true
                                }
                            }

                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                if (isPinching) {
                                    isPinching = false
                                    prevDistance = 0f
                                    return@setOnTouchListener true
                                }
                            }
                        }
                        false
                    }

                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                        override fun afterTextChanged(s: Editable?) {
                            if (!controller.suppressWatcher) {
                                latestOnTextMutated()
                            }
                        }
                    })

                    controller.editText = this
                    controller.syncTextIfKeyChanged(syncKey, initialText)
                }
            },
            update = { editText ->
                controller.editText = editText
                controller.syncTextIfKeyChanged(syncKey, initialText)
                val targetPx = TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP,
                    fontSizeSp,
                    editText.resources.displayMetrics
                )
                if (abs(editText.textSize - targetPx) > 0.5f) {
                    editText.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
                }
                if (editText.currentTextColor != textColorArgb) {
                    editText.setTextColor(textColorArgb)
                }
                if (editText.currentHintTextColor != hintColorArgb) {
                    editText.setHintTextColor(hintColorArgb)
                }
                if (editText.hint?.toString() != placeholder) {
                    editText.hint = placeholder
                }
                editText.highlightColor = highlightColorArgb
                editText.applyNativeCursorTint(primaryColorArgb)
            },
            onRelease = { editText ->
                if (controller.editText === editText) {
                    controller.editText = null
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun pointerDistance(event: MotionEvent): Float {
    if (event.pointerCount < 2) return 0f
    return hypot(
        (event.getX(1) - event.getX(0)).toDouble(),
        (event.getY(1) - event.getY(0)).toDouble()
    ).toFloat()
}

private fun AppCompatEditText.applyNativeCursorTint(colorArgb: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            textCursorDrawable?.mutate()?.setTint(colorArgb)
            textSelectHandle?.mutate()?.setTint(colorArgb)
            textSelectHandleLeft?.mutate()?.setTint(colorArgb)
            textSelectHandleRight?.mutate()?.setTint(colorArgb)
        }
    }
}

private fun formatFoldedByteSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        safe >= 1024L -> "${(safe / 1024.0).roundToInt().coerceAtLeast(1)} KB"
        else -> "$safe B"
    }
}
