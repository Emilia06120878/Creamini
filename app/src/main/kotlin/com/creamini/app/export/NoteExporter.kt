package com.creamini.app.export

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.webkit.WebViewAssetLoader
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.model.AiAnnotation
import com.creamini.core.model.MarkdownRenderSettings
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object NoteExporter {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val exportJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * Strong main-thread reference keeping the offscreen print WebView alive until
     * Android's PrintManager finishes consuming its PrintDocumentAdapter.
     */
    @SuppressLint("StaticFieldLeak")
    private var activePrintWebView: WebView? = null
    private var pendingPrintRunnable: Runnable? = null
    private var printGeneration: Long = 0L

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext?.findActivity()
        else -> null
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun buildPrintRenderOptionsJson(settings: MarkdownRenderSettings, isEnglish: Boolean): String {
        return JSONObject(
            mapOf(
                "highlightQuotedText" to settings.highlightQuotedText,
                "codeWrapLines" to true,
                "showCodeLineNumbers" to settings.showCodeLineNumbers,
                "enableLatex" to settings.enableLatex,
                "enableMermaid" to settings.enableMermaid,
                "defaultFoldThinking" to settings.defaultFoldThinking,
                "treatBlockquoteAsThinking" to settings.treatBlockquoteAsThinking,
                "codeFontScale" to settings.codeFontScale,
                "lang" to if (isEnglish) "en" else "zh"
            )
        ).toString()
    }

    private fun sanitizeJobName(rawTitle: String): String {
        return rawTitle.trim()
            .ifBlank { "Creamini_Note" }
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), "_")
            .take(80)
    }

    fun toStandardMarkdown(note: Note): String {
        return when (note.type) {
            NoteType.MEMO_RICH -> RichDocConverter.toMarkdown(note.title, RichDocConverter.decode(note.contentRaw))
            NoteType.MEMO_MD, NoteType.AI_CHAT -> note.contentRaw
        }
    }

    fun copyPlainText(context: Context, note: Note) {
        val text = buildString {
            if (note.title.isNotBlank()) append(note.title).append("\n\n")
            append(note.plainText.ifBlank { RichDocConverter.extractPlainText(note.type, note.contentRaw) })
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(note.title.ifBlank { "Creamini" }, text))
    }

    fun sharePlainText(context: Context, note: Note) {
        val text = buildString {
            if (note.title.isNotBlank()) append(note.title).append("\n\n")
            append(note.plainText.ifBlank { RichDocConverter.extractPlainText(note.type, note.contentRaw) })
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "分享文本 / Share Text"))
    }

    fun shareMarkdownFile(context: Context, note: Note) {
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val safeName = note.title.ifBlank { "creamini_note" }
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .take(64)
        val outFile = File(shareDir, "$safeName.md")
        outFile.writeText(toStandardMarkdown(note), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$safeName.md")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "导出 Markdown / Share .md"))
    }

    /**
     * Launches Android's system Print / Save-as-PDF dialog directly from an already rendered [WebView].
     */
    fun printExistingWebView(
        context: Context,
        webView: WebView,
        jobName: String,
        isEnglish: Boolean = false,
        onStatus: ((String) -> Unit)? = null
    ) {
        runOnMainThread {
            val activity = context.findActivity()
            if (activity != null && (activity.isFinishing || activity.isDestroyed)) {
                return@runOnMainThread
            }
            val printContext = activity ?: context
            val printManager = printContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                val msg = if (isEnglish) "Printing / PDF export is unavailable on this device" else "当前设备不支持打印或 PDF 导出"
                Toast.makeText(printContext, msg, Toast.LENGTH_SHORT).show()
                onStatus?.invoke(msg)
                return@runOnMainThread
            }
            val cleanJob = sanitizeJobName(jobName)
            runCatching {
                val adapter = webView.createPrintDocumentAdapter(cleanJob)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                    .build()
                printManager.print(cleanJob, adapter, attributes)
            }.onFailure { err ->
                val detail = err.localizedMessage?.take(80).orEmpty()
                val msg = if (isEnglish) {
                    "PDF export failed${if (detail.isNotBlank()) ": $detail" else ""}"
                } else {
                    "PDF 导出失败${if (detail.isNotBlank()) "：$detail" else ""}"
                }
                Toast.makeText(printContext, msg, Toast.LENGTH_LONG).show()
                onStatus?.invoke(msg)
            }
        }
    }

    /**
     * Generates a crisp, selectable vector PDF via Android PrintManager using the offline Markdown WebView renderer.
     * Supports pure white / cream / dark paper presets without massive Bitmap OOM.
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun printOrExportPdf(
        context: Context,
        note: Note,
        paperThemeCssVars: Map<String, Any>,
        markdownSettings: MarkdownRenderSettings = MarkdownRenderSettings(),
        annotations: List<AiAnnotation> = emptyList(),
        isEnglish: Boolean = false,
        onStatus: ((String) -> Unit)? = null
    ) {
        val markdown = toStandardMarkdown(note)
        val jobName = sanitizeJobName(note.title)

        runOnMainThread {
            val activity = context.findActivity()
            if (activity != null && (activity.isFinishing || activity.isDestroyed)) {
                return@runOnMainThread
            }
            val printContext = activity ?: context
            val printManager = printContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                val msg = if (isEnglish) "Printing / PDF export is unavailable on this device" else "当前设备不支持打印或 PDF 导出"
                Toast.makeText(printContext, msg, Toast.LENGTH_SHORT).show()
                onStatus?.invoke(msg)
                return@runOnMainThread
            }

            val preparingMsg = if (isEnglish) "Preparing PDF…" else "正在准备 PDF…"
            Toast.makeText(printContext, preparingMsg, Toast.LENGTH_SHORT).show()
            onStatus?.invoke(preparingMsg)

            // Cancel any pending previous export and release stale offscreen WebView cleanly
            pendingPrintRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingPrintRunnable = null
            activePrintWebView?.let { stale ->
                runCatching {
                    stale.stopLoading()
                    stale.destroy()
                }
            }
            activePrintWebView = null

            val currentGen = ++printGeneration
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(printContext.applicationContext))
                .build()

            val webView = runCatching { WebView(printContext) }.getOrElse { err ->
                val msg = if (isEnglish) {
                    "Unable to initialize PDF renderer: ${err.localizedMessage ?: "WebView unavailable"}"
                } else {
                    "无法初始化 PDF 渲染器：${err.localizedMessage ?: "WebView 不可用"}"
                }
                Toast.makeText(printContext, msg, Toast.LENGTH_LONG).show()
                onStatus?.invoke(msg)
                return@runOnMainThread
            }
            activePrintWebView = webView

            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = true
                useWideViewPort = true
                loadWithOverviewMode = true
            }

            // Explicit offscreen layout bounds so Chromium computes layout even when detached
            val widthPx = 1080
            val heightPx = 1920
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
            )
            webView.layout(0, 0, widthPx, heightPx)

            val handledPageFinish = AtomicBoolean(false)
            val optionsJson = buildPrintRenderOptionsJson(markdownSettings, isEnglish)
            val cssJson = JSONObject(paperThemeCssVars).toString()
            val mdQuoted = JSONObject.quote(markdown)
            val annJsonQuoted = JSONObject.quote(exportJson.encodeToString(annotations))

            fun triggerSystemPrint(view: WebView) {
                if (currentGen != printGeneration) return
                if (activity != null && (activity.isFinishing || activity.isDestroyed)) return
                runCatching {
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }.onFailure { err ->
                    val detail = err.localizedMessage?.take(80).orEmpty()
                    val msg = if (isEnglish) {
                        "PDF export failed${if (detail.isNotBlank()) ": $detail" else ""}"
                    } else {
                        "PDF 导出失败${if (detail.isNotBlank()) "：$detail" else ""}"
                    }
                    Toast.makeText(printContext, msg, Toast.LENGTH_LONG).show()
                    onStatus?.invoke(msg)
                }
            }

            fun waitForReadyThenPrint(view: WebView, remainingChecks: Int) {
                if (currentGen != printGeneration) return
                val runnable = Runnable {
                    if (currentGen != printGeneration) return@Runnable
                    if (remainingChecks <= 0) {
                        triggerSystemPrint(view)
                        return@Runnable
                    }
                    view.evaluateJavascript("window.__creaminiRenderReady === true") { result ->
                        if (currentGen != printGeneration) return@evaluateJavascript
                        if (result == "true") {
                            triggerSystemPrint(view)
                        } else {
                            waitForReadyThenPrint(view, remainingChecks - 1)
                        }
                    }
                }
                pendingPrintRunnable = runnable
                mainHandler.postDelayed(runnable, if (remainingChecks == 3) 450L else 300L)
            }

            webView.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    return assetLoader.shouldInterceptRequest(request.url)
                }

                override fun onPageFinished(view: WebView, url: String) {
                    if (currentGen != printGeneration) return
                    if (!handledPageFinish.compareAndSet(false, true)) return
                    val js =
                        "window.CreaminiRenderer.applyOptions($optionsJson);" +
                            "window.CreaminiRenderer.applyTheme($cssJson);" +
                            "window.CreaminiRenderer.render($mdQuoted, $annJsonQuoted, 0);"
                    view.evaluateJavascript(js) {
                        waitForReadyThenPrint(view, remainingChecks = 3)
                    }
                }
            }

            webView.loadUrl("https://appassets.androidplatform.net/assets/md_renderer/index.html")
        }
    }
}
