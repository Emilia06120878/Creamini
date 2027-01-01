package com.creamini.app.feature.aichat

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.creamini.core.model.AiAnnotation
import com.creamini.core.model.MarkdownRenderSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject

@Serializable
data class TocHeading(
    val id: String,
    val level: Int,
    val title: String,
    val role: String = ""
)

data class TextSelectionPayload(
    val text: String,
    val prefix: String,
    val suffix: String,
    val startOffset: Int
)

class MarkdownWebController {
    internal var webView: WebView? = null

    fun scrollToHeading(secId: String) {
        webView?.evaluateJavascript("window.CreaminiRenderer.scrollToHeading(${JSONObject.quote(secId)});", null)
    }

    fun setRoleFilter(mode: String) {
        webView?.evaluateJavascript("window.CreaminiRenderer.setRoleFilter(${JSONObject.quote(mode)});", null)
    }

    fun findInPage(query: String) {
        webView?.evaluateJavascript("window.CreaminiRenderer.findInPage(${JSONObject.quote(query)});", null)
    }

    fun nextMatch() {
        webView?.evaluateJavascript("window.CreaminiRenderer.nextMatch();", null)
    }

    fun prevMatch() {
        webView?.evaluateJavascript("window.CreaminiRenderer.prevMatch();", null)
    }

    fun clearFind() {
        webView?.evaluateJavascript("window.CreaminiRenderer.clearFind();", null)
    }

    fun clearSelection() {
        webView?.evaluateJavascript("window.CreaminiRenderer.clearSelection();", null)
    }

    fun scrollToAnnotation(annId: String) {
        webView?.evaluateJavascript("window.CreaminiRenderer.scrollToAnnotation(${JSONObject.quote(annId)});", null)
    }
}

private fun buildRenderOptionsJson(settings: MarkdownRenderSettings, isEnglish: Boolean): String {
    return JSONObject(
        mapOf(
            "highlightQuotedText" to settings.highlightQuotedText,
            "codeWrapLines" to settings.codeWrapLines,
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfflineMarkdownReaderWebView(
    markdown: String,
    annotations: List<AiAnnotation>,
    themeCssVars: Map<String, Any>,
    initialScrollProgress: Float,
    controller: MarkdownWebController,
    modifier: Modifier = Modifier,
    markdownSettings: MarkdownRenderSettings = MarkdownRenderSettings(),
    isEnglish: Boolean = false,
    onTocReady: (List<TocHeading>, Boolean) -> Unit,
    onScrollProgress: (Float, String?) -> Unit,
    onFindResult: (Int, Int) -> Unit,
    onSelectionChanged: (TextSelectionPayload?) -> Unit,
    onAnnotationClicked: (String) -> Unit,
    onMermaidZoom: (String) -> Unit,
    onCodeFontScaleChanged: (Float) -> Unit = {}
) {
    val context = LocalContext.current
    val json = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    var pageLoaded by remember { mutableStateOf(false) }
    var hasRenderedOnce by remember { mutableStateOf(false) }
    var lastSyncedAnnotations by remember { mutableStateOf<List<AiAnnotation>?>(null) }
    var currentScrollProgress by remember { mutableFloatStateOf(initialScrollProgress) }

    val latestTocReady by rememberUpdatedState(onTocReady)
    val latestScroll by rememberUpdatedState(onScrollProgress)
    val latestFind by rememberUpdatedState(onFindResult)
    val latestSel by rememberUpdatedState(onSelectionChanged)
    val latestAnnClick by rememberUpdatedState(onAnnotationClicked)
    val latestMermaid by rememberUpdatedState(onMermaidZoom)
    val latestCodeFontScaleChanged by rememberUpdatedState(onCodeFontScaleChanged)
    val latestIsEnglish by rememberUpdatedState(isEnglish)
    val latestAnnotations by rememberUpdatedState(annotations)
    val latestThemeCssVars by rememberUpdatedState(themeCssVars)
    val latestMarkdownSettings by rememberUpdatedState(markdownSettings)

    val assetLoader = remember(context) {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    val webView = remember(context) {
        WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = true
                builtInZoomControls = false
                displayZoomControls = false
            }
            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun copyCode(code: String) {
                        post {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Code", code))
                            Toast.makeText(
                                context,
                                if (latestIsEnglish) "Code copied" else "代码已复制",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    @JavascriptInterface
                    fun onTocReady(tocJson: String, hasRoles: Boolean) {
                        val items = runCatching { json.decodeFromString<List<TocHeading>>(tocJson) }.getOrDefault(emptyList())
                        post { latestTocReady(items, hasRoles) }
                    }

                    @JavascriptInterface
                    fun onScrollProgress(progress: Float, activeHeadingId: String) {
                        post {
                            currentScrollProgress = progress
                            latestScroll(progress, activeHeadingId.ifBlank { null })
                        }
                    }

                    @JavascriptInterface
                    fun onFindResult(current: Int, total: Int) {
                        post { latestFind(current, total) }
                    }

                    @JavascriptInterface
                    fun onSelectionChanged(text: String, prefix: String, suffix: String, startOffset: Int) {
                        post {
                            if (text.isBlank()) latestSel(null)
                            else latestSel(TextSelectionPayload(text, prefix, suffix, startOffset))
                        }
                    }

                    @JavascriptInterface
                    fun onAnnotationClicked(annId: String) {
                        post { latestAnnClick(annId) }
                    }

                    @JavascriptInterface
                    fun openMermaidZoom(svgHtml: String) {
                        post { latestMermaid(svgHtml) }
                    }

                    @JavascriptInterface
                    fun onCodeFontScaleChanged(scale: Float) {
                        post { latestCodeFontScaleChanged(scale) }
                    }
                },
                "AndroidBridge"
            )
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    return assetLoader.shouldInterceptRequest(request.url)
                }

                override fun onPageFinished(view: WebView, url: String) {
                    pageLoaded = true
                }
            }
            loadUrl("https://appassets.androidplatform.net/assets/md_renderer/index.html")
        }
    }

    DisposableEffect(webView) {
        controller.webView = webView
        onDispose {
            controller.webView = null
            webView.destroy()
        }
    }

    val renderRelevantSettings = remember(
        markdownSettings.highlightQuotedText,
        markdownSettings.codeWrapLines,
        markdownSettings.showCodeLineNumbers,
        markdownSettings.enableLatex,
        markdownSettings.enableMermaid,
        markdownSettings.defaultFoldThinking,
        markdownSettings.treatBlockquoteAsThinking
    ) {
        markdownSettings.copy(
            codeFontScale = 1.0f,
            coloredHeadings = true,
            headingColors = emptyMap()
        )
    }

    LaunchedEffect(pageLoaded, markdownSettings, isEnglish, themeCssVars) {
        if (!pageLoaded) return@LaunchedEffect
        val optionsJson = buildRenderOptionsJson(markdownSettings, isEnglish)
        val varsJson = JSONObject(themeCssVars).toString()
        webView.evaluateJavascript(
            "window.CreaminiRenderer.applyOptions($optionsJson); window.CreaminiRenderer.applyTheme($varsJson);",
            null
        )
    }

    LaunchedEffect(pageLoaded, markdown, renderRelevantSettings, isEnglish) {
        if (!pageLoaded) return@LaunchedEffect
        val optionsJson = buildRenderOptionsJson(latestMarkdownSettings, isEnglish)
        val varsJson = JSONObject(latestThemeCssVars).toString()
        val mdQuoted = JSONObject.quote(markdown)
        val currentAnns = latestAnnotations
        val annJsonQuoted = JSONObject.quote(json.encodeToString(currentAnns))
        val targetProgress = if (hasRenderedOnce) currentScrollProgress else initialScrollProgress
        webView.evaluateJavascript(
            "window.CreaminiRenderer.applyOptions($optionsJson);" +
                "window.CreaminiRenderer.applyTheme($varsJson);" +
                "window.CreaminiRenderer.render($mdQuoted, $annJsonQuoted, $targetProgress);",
            null
        )
        lastSyncedAnnotations = currentAnns
        hasRenderedOnce = true
    }

    LaunchedEffect(pageLoaded, hasRenderedOnce, annotations) {
        if (!pageLoaded || !hasRenderedOnce) return@LaunchedEffect
        if (annotations == lastSyncedAnnotations) return@LaunchedEffect
        val annJsonQuoted = JSONObject.quote(json.encodeToString(annotations))
        webView.evaluateJavascript(
            "window.CreaminiRenderer.setAnnotations($annJsonQuoted);",
            null
        )
        lastSyncedAnnotations = annotations
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )
}
