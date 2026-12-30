package com.creamini.app.export

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import androidx.webkit.WebViewAssetLoader
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import org.json.JSONObject
import java.io.File

object NoteExporter {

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
     * Generates a crisp, selectable vector PDF via Android PrintManager using the offline Markdown WebView renderer.
     * Supports pure white / cream / dark paper presets without massive Bitmap OOM.
     */
    fun printOrExportPdf(
        context: Context,
        note: Note,
        paperThemeCssVars: Map<String, Any>
    ) {
        val markdown = toStandardMarkdown(note)
        val webView = WebView(context)
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
        }

        val jobName = note.title.ifBlank { "Creamini_Note" }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                val cssJson = JSONObject(paperThemeCssVars).toString()
                val mdJson = JSONObject.quote(markdown)
                val js = """
                    window.CreaminiRenderer.applyTheme($cssJson);
                    window.CreaminiRenderer.render($mdJson, "[]", 0);
                """.trimIndent()
                view.evaluateJavascript(js) {
                    view.postDelayed({
                        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                        val adapter = view.createPrintDocumentAdapter(jobName)
                        printManager.print(
                            jobName,
                            adapter,
                            PrintAttributes.Builder()
                                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                                .build()
                        )
                    }, 350L)
                }
            }
        }
        webView.loadUrl("https://appassets.androidplatform.net/assets/md_renderer/index.html")
    }
}
