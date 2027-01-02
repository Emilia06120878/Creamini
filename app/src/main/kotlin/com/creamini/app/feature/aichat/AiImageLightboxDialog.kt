package com.creamini.app.feature.aichat

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private const val LIGHTBOX_MIN_SCALE = 1f
private const val LIGHTBOX_MAX_SCALE = 6f
private const val LIGHTBOX_DOUBLE_TAP_SCALE = 2.5f
private const val MAX_DECODE_DIMENSION_PX = 2560

private sealed interface DecodedDataImageState {
    data object Loading : DecodedDataImageState
    data class RasterBitmap(val bitmap: ImageBitmap) : DecodedDataImageState
    data class SvgMarkup(val svgHtml: String) : DecodedDataImageState
    data object Error : DecodedDataImageState
}

/**
 * Fullscreen dark immersive image viewer for images tapped inside an AI Markdown record.
 * Supports:
 * - Two-finger pinch-to-zoom (`1x`–`6x`) with focal centroid anchoring
 * - Smooth bounded panning when zoomed
 * - Spring-animated double-tap zoom (`1x` <-> `2.5x`) and single-tap HUD toggle
 * - All image sources: `data:image/svg+xml`, `data:image/...;base64,...` (two-pass OOM-safe BitmapFactory),
 *   `https://`, `http://`, `content://`, `file://`, app internal `/files/`, and local paths via Coil 3
 * - Prev / Next gallery navigation across all images in the document
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun AiImageLightboxDialog(
    image: AiMarkdownImagePayload,
    onNavigateToIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var scale by remember { mutableFloatStateOf(LIGHTBOX_MIN_SCALE) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var showHud by remember { mutableStateOf(true) }
    var animJob by remember { mutableStateOf<Job?>(null) }

    // Reset zoom & pan cleanly whenever switching images
    LaunchedEffect(image.index, image.src) {
        animJob?.cancel()
        animJob = null
        scale = LIGHTBOX_MIN_SCALE
        offset = Offset.Zero
    }

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= LIGHTBOX_MIN_SCALE || containerSize.width <= 0 || containerSize.height <= 0) {
            return Offset.Zero
        }
        val maxX = (containerSize.width * (targetScale - 1f)) / 2f
        val maxY = (containerSize.height * (targetScale - 1f)) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    fun animateZoomTo(targetScale: Float, targetOffset: Offset) {
        animJob?.cancel()
        val startScale = scale
        val startOffset = offset
        val safeScale = targetScale.coerceIn(LIGHTBOX_MIN_SCALE, LIGHTBOX_MAX_SCALE)
        val safeOffset = clampOffset(targetOffset, safeScale)
        animJob = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { fraction, _ ->
                scale = startScale + (safeScale - startScale) * fraction
                offset = Offset(
                    x = startOffset.x + (safeOffset.x - startOffset.x) * fraction,
                    y = startOffset.y + (safeOffset.y - startOffset.y) * fraction
                )
            }
        }
    }

    val isDataUri = remember(image.src) {
        image.src.trimStart().startsWith("data:", ignoreCase = true)
    }

    var dataImageState by remember(image.src) {
        mutableStateOf<DecodedDataImageState>(DecodedDataImageState.Loading)
    }

    LaunchedEffect(image.src, isDataUri) {
        if (!isDataUri) return@LaunchedEffect
        dataImageState = DecodedDataImageState.Loading
        dataImageState = withContext(Dispatchers.IO) {
            decodeDataUriSafely(image.src)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0D))
                .onSizeChanged { containerSize = it }
        ) {
            // Interactive pinch-to-zoom, focal pan, double-tap & single-tap canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(image.index, image.src) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            if (zoom == 1f && scale <= LIGHTBOX_MIN_SCALE + 0.01f) {
                                return@detectTransformGestures
                            }
                            animJob?.cancel()
                            animJob = null
                            val oldScale = scale
                            val nextScale = (oldScale * zoom).coerceIn(LIGHTBOX_MIN_SCALE, LIGHTBOX_MAX_SCALE)
                            val zoomFactor = if (oldScale > 0f) nextScale / oldScale else 1f
                            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                            val relCentroid = centroid - center
                            val nextOffsetRaw = Offset(
                                x = offset.x * zoomFactor + pan.x + relCentroid.x * (1f - zoomFactor),
                                y = offset.y * zoomFactor + pan.y + relCentroid.y * (1f - zoomFactor)
                            )
                            scale = nextScale
                            offset = clampOffset(nextOffsetRaw, nextScale)
                        }
                    }
                    .pointerInput(image.index, image.src) {
                        detectTapGestures(
                            onTap = { showHud = !showHud },
                            onDoubleTap = { tapOffset ->
                                if (scale > 1.15f) {
                                    animateZoomTo(LIGHTBOX_MIN_SCALE, Offset.Zero)
                                } else {
                                    val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                    val rel = tapOffset - center
                                    val targetOffset = Offset(
                                        x = rel.x * (1f - LIGHTBOX_DOUBLE_TAP_SCALE),
                                        y = rel.y * (1f - LIGHTBOX_DOUBLE_TAP_SCALE)
                                    )
                                    animateZoomTo(LIGHTBOX_DOUBLE_TAP_SCALE, targetOffset)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val transformModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }

                if (isDataUri) {
                    when (val state = dataImageState) {
                        DecodedDataImageState.Loading -> {
                            CircularProgressIndicator(color = Color(0xFFF6EFE6))
                        }

                        is DecodedDataImageState.RasterBitmap -> {
                            Image(
                                bitmap = state.bitmap,
                                contentDescription = image.alt.ifBlank { s.tr("图片预览", "Image preview") },
                                contentScale = ContentScale.Fit,
                                modifier = transformModifier
                            )
                        }

                        is DecodedDataImageState.SvgMarkup -> {
                            SandboxedSvgImageCanvas(
                                svgHtml = state.svgHtml,
                                modifier = transformModifier
                            )
                        }

                        DecodedDataImageState.Error -> {
                            LightboxErrorCard(
                                src = image.src,
                                isDataUri = true,
                                onCopyUrl = { copyImageSourceToClipboard(context, image.src, s.isEn) }
                            )
                        }
                    }
                } else {
                    val coilModel = remember(image.src, context) {
                        resolveCoilImageModel(context, image.src)
                    }
                    val request = remember(coilModel, context) {
                        ImageRequest.Builder(context)
                            .data(coilModel)
                            .crossfade(true)
                            .size(MAX_DECODE_DIMENSION_PX)
                            .build()
                    }
                    SubcomposeAsyncImage(
                        model = request,
                        contentDescription = image.alt.ifBlank { s.tr("图片预览", "Image preview") },
                        contentScale = ContentScale.Fit,
                        modifier = transformModifier,
                        loading = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color(0xFFF6EFE6))
                            }
                        },
                        error = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                LightboxErrorCard(
                                    src = image.src,
                                    isDataUri = false,
                                    onCopyUrl = { copyImageSourceToClipboard(context, image.src, s.isEn) }
                                )
                            }
                        }
                    )
                }
            }

            // Top HUD Bar
            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (image.totalCount > 1) {
                                "${image.index + 1} / ${image.totalCount}"
                            } else {
                                s.tr("图片预览", "Image Preview")
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = if (image.totalCount > 1) FontFamily.Monospace else FontFamily.Default
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = { animateZoomTo(LIGHTBOX_MIN_SCALE, Offset.Zero) },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = s.tr("重置缩放", "Reset zoom"),
                            tint = Color.White
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = s.close,
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom HUD Bar (caption + prev/next + zoom pill)
            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.78f)
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (image.alt.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = image.alt,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (image.totalCount > 1) {
                            val canPrev = image.index > 0
                            IconButton(
                                onClick = { if (canPrev) onNavigateToIndex(image.index - 1) },
                                enabled = canPrev,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (canPrev) 0.18f else 0.06f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = s.tr("上一张", "Previous image"),
                                    tint = Color.White.copy(alpha = if (canPrev) 1f else 0.35f)
                                )
                            }
                        }

                        // Zoom Controls Pill: - / 100% / +
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val next = (scale - 0.5f).coerceAtLeast(LIGHTBOX_MIN_SCALE)
                                        animateZoomTo(next, if (next <= 1.01f) Offset.Zero else offset)
                                    },
                                    enabled = scale > LIGHTBOX_MIN_SCALE + 0.01f,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomOut,
                                        contentDescription = s.tr("缩小", "Zoom out"),
                                        tint = Color.White.copy(alpha = if (scale > LIGHTBOX_MIN_SCALE + 0.01f) 1f else 0.4f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                Text(
                                    text = "${(scale * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { animateZoomTo(LIGHTBOX_MIN_SCALE, Offset.Zero) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )

                                IconButton(
                                    onClick = {
                                        val next = (scale + 0.5f).coerceAtMost(LIGHTBOX_MAX_SCALE)
                                        animateZoomTo(next, offset)
                                    },
                                    enabled = scale < LIGHTBOX_MAX_SCALE - 0.01f,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = s.tr("放大", "Zoom in"),
                                        tint = Color.White.copy(alpha = if (scale < LIGHTBOX_MAX_SCALE - 0.01f) 1f else 0.4f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        if (image.totalCount > 1) {
                            val canNext = image.index < image.totalCount - 1
                            IconButton(
                                onClick = { if (canNext) onNavigateToIndex(image.index + 1) },
                                enabled = canNext,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (canNext) 0.18f else 0.06f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = s.tr("下一张", "Next image"),
                                    tint = Color.White.copy(alpha = if (canNext) 1f else 0.35f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun SandboxedSvgImageCanvas(
    svgHtml: String,
    modifier: Modifier = Modifier
) {
    val wrappedHtml = remember(svgHtml) {
        """
        <!doctype html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
        <style>
          html, body {
            margin: 0; padding: 16px; width: 100%; height: 100%;
            box-sizing: border-box;
            background: transparent;
            display: flex; align-items: center; justify-content: center;
            overflow: hidden;
          }
          svg {
            max-width: 100%;
            max-height: 100%;
            height: auto;
          }
        </style>
        </head>
        <body>$svgHtml</body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = false
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    blockNetworkLoads = true
                }
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setOnTouchListener { _, _ -> true }
                loadDataWithBaseURL(null, wrappedHtml, "text/html", "utf-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != wrappedHtml) {
                webView.tag = wrappedHtml
                webView.loadDataWithBaseURL(null, wrappedHtml, "text/html", "utf-8", null)
            }
        },
        onRelease = { webView ->
            webView.destroy()
        },
        modifier = modifier
    )
}

@Composable
private fun LightboxErrorCard(
    src: String,
    isDataUri: Boolean,
    onCopyUrl: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1A1A20),
        modifier = Modifier
            .padding(horizontal = 28.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.BrokenImage,
                contentDescription = null,
                tint = Color(0xFFD8B899),
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = s.tr("无法加载这张图片", "Unable to load image"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Text(
                text = if (isDataUri) {
                    s.tr("内嵌图片数据格式损坏或不受支持", "Embedded image data is malformed or unsupported.")
                } else {
                    s.tr("当前可能处于离线状态，或图片链接已失效", "You may be offline or the image link is no longer reachable.")
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
            if (!isDataUri && src.isNotBlank()) {
                Text(
                    text = src.take(180),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color.White.copy(alpha = 0.56f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(2.dp))
                FilledTonalButton(
                    onClick = onCopyUrl,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(s.tr("复制图片链接", "Copy Image URL"))
                }
            }
        }
    }
}

private fun decodeDataUriSafely(dataUri: String): DecodedDataImageState {
    return runCatching {
        val trimmed = dataUri.trim()
        val commaIdx = trimmed.indexOf(',')
        if (commaIdx <= 5) return DecodedDataImageState.Error

        val header = trimmed.substring(5, commaIdx).lowercase()
        val payload = trimmed.substring(commaIdx + 1)

        if (header.startsWith("image/svg+xml")) {
            val svgText = if (header.contains(";base64")) {
                val bytes = Base64.decode(payload, Base64.DEFAULT)
                String(bytes, Charsets.UTF_8)
            } else {
                Uri.decode(payload)
            }
            return if (svgText.isNotBlank()) {
                DecodedDataImageState.SvgMarkup(svgText)
            } else {
                DecodedDataImageState.Error
            }
        }

        if (!header.contains(";base64")) {
            return DecodedDataImageState.Error
        }

        val bytes = Base64.decode(payload, Base64.DEFAULT)
        if (bytes.isEmpty()) return DecodedDataImageState.Error

        // Pass 1: inspect dimensions without allocating pixel buffer
        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return DecodedDataImageState.Error
        }

        // Compute power-of-2 inSampleSize so max dimension <= MAX_DECODE_DIMENSION_PX (2560px)
        var sampleSize = 1
        var w = boundsOpts.outWidth
        var h = boundsOpts.outHeight
        while (w > MAX_DECODE_DIMENSION_PX || h > MAX_DECODE_DIMENSION_PX) {
            w /= 2
            h /= 2
            sampleSize *= 2
        }

        // Pass 2: decode safely bounded bitmap
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return DecodedDataImageState.Error

        DecodedDataImageState.RasterBitmap(bitmap.asImageBitmap())
    }.getOrElse {
        DecodedDataImageState.Error
    }
}

private fun resolveCoilImageModel(context: Context, rawSrc: String): Any {
    val trimmed = rawSrc.trim()
    val filesPrefix = "https://appassets.androidplatform.net/files/"
    val assetsPrefix = "https://appassets.androidplatform.net/assets/"
    return when {
        trimmed.startsWith(filesPrefix, ignoreCase = true) -> {
            val rel = Uri.decode(trimmed.substring(filesPrefix.length)).trimStart('/')
            runCatching {
                val base = context.filesDir.canonicalFile
                val target = File(base, rel).canonicalFile
                if (target.path.startsWith(base.path + File.separator) || target == base) {
                    target
                } else {
                    trimmed
                }
            }.getOrDefault(trimmed)
        }
        trimmed.startsWith(assetsPrefix, ignoreCase = true) -> {
            val rel = trimmed.substring(assetsPrefix.length).trimStart('/')
            "file:///android_asset/$rel"
        }
        trimmed.startsWith("/") -> File(trimmed)
        else -> trimmed
    }
}

private fun copyImageSourceToClipboard(context: Context, src: String, isEn: Boolean) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Image URL", src))
    Toast.makeText(
        context,
        if (isEn) "Image URL copied" else "已复制图片链接",
        Toast.LENGTH_SHORT
    ).show()
}
