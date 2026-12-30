package com.creamini.app.feature.memo

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.SketchBrushType
import com.creamini.core.model.SketchDocument
import com.creamini.core.model.SketchPoint
import com.creamini.core.model.SketchStroke

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SketchpadDialog(
    initialDocument: SketchDocument = SketchDocument(),
    onDismiss: () -> Unit,
    onSave: (SketchDocument, Bitmap) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val strokes = remember(initialDocument) {
        mutableStateListOf<SketchStroke>().apply { addAll(initialDocument.strokes) }
    }
    val redoStack = remember { mutableStateListOf<SketchStroke>() }
    var currentStroke by remember { mutableStateOf<SketchStroke?>(null) }
    var activeBrush by remember { mutableStateOf(SketchBrushType.PEN) }
    var activeColor by remember { mutableStateOf(Color(0xFF3A2E21)) }
    var strokeWidth by remember { mutableFloatStateOf(7f) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1080)) }

    val inkColors = remember {
        listOf(
            Color(0xFF3A2E21),
            Color(0xFFB8791E),
            Color(0xFFC44536),
            Color(0xFF4F8A5B),
            Color(0xFF4A6FA5),
            Color(0xFF8D73A8),
            Color(0xFF181C24),
            Color(0xFFF59E0B)
        )
    }

    val canvasBg = MaterialTheme.colorScheme.surface

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(s.tr("手写涂鸦", "Sketchpad")) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = s.close)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (strokes.isNotEmpty()) {
                                    redoStack.add(strokes.removeAt(strokes.lastIndex))
                                }
                            },
                            enabled = strokes.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = s.tr("撤销", "Undo"))
                        }
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    strokes.add(redoStack.removeAt(redoStack.lastIndex))
                                }
                            },
                            enabled = redoStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = s.tr("重做", "Redo"))
                        }
                        IconButton(
                            onClick = {
                                strokes.clear()
                                redoStack.clear()
                            }
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = s.tr("清空画布", "Clear"))
                        }
                        IconButton(
                            onClick = {
                                val doc = SketchDocument(
                                    width = canvasSize.width.coerceAtLeast(720),
                                    height = canvasSize.height.coerceAtLeast(720),
                                    strokes = strokes.toList()
                                )
                                val bmp = renderSketchToBitmap(doc, canvasBg.toArgb())
                                onSave(doc, bmp)
                            }
                        ) {
                            Icon(Icons.Default.Check, contentDescription = s.save)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(canvasBg)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(activeBrush, activeColor, strokeWidth) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    redoStack.clear()
                                    val alpha = when (activeBrush) {
                                        SketchBrushType.HIGHLIGHTER -> 0.35f
                                        SketchBrushType.PENCIL -> 0.72f
                                        else -> 1f
                                    }
                                    val width = when (activeBrush) {
                                        SketchBrushType.HIGHLIGHTER -> strokeWidth * 2.6f
                                        SketchBrushType.ERASER -> strokeWidth * 3.0f
                                        else -> strokeWidth
                                    }
                                    currentStroke = SketchStroke(
                                        brushType = activeBrush,
                                        colorArgb = if (activeBrush == SketchBrushType.ERASER) canvasBg.toArgb().toLong() else activeColor.toArgb().toLong(),
                                        strokeWidth = width,
                                        alpha = alpha,
                                        points = listOf(SketchPoint(offset.x, offset.y))
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke?.let { stroke ->
                                        stroke.copy(points = stroke.points + SketchPoint(change.position.x, change.position.y))
                                    }
                                },
                                onDragEnd = {
                                    currentStroke?.let { strokes.add(it) }
                                    currentStroke = null
                                },
                                onDragCancel = {
                                    currentStroke = null
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val allStrokes = if (currentStroke != null) strokes + currentStroke!! else strokes
                        for (stroke in allStrokes) {
                            if (stroke.points.isEmpty()) continue
                            val path = Path().apply {
                                moveTo(stroke.points.first().x, stroke.points.first().y)
                                for (i in 1 until stroke.points.size) {
                                    val prev = stroke.points[i - 1]
                                    val cur = stroke.points[i]
                                    quadraticTo(prev.x, prev.y, (prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
                                }
                            }
                            val drawColor = if (stroke.brushType == SketchBrushType.ERASER) {
                                canvasBg
                            } else {
                                Color(stroke.colorArgb.toInt()).copy(alpha = stroke.alpha)
                            }
                            drawPath(
                                path = path,
                                color = drawColor,
                                style = Stroke(
                                    width = stroke.strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                ),
                                blendMode = BlendMode.SrcOver
                            )
                        }
                    }
                }

                // Bottom Brush & Color Controls
                Surface(
                    tonalElevation = 2.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(
                                SketchBrushType.PEN to s.tr("钢笔", "Pen"),
                                SketchBrushType.HIGHLIGHTER to s.tr("荧光", "Marker"),
                                SketchBrushType.PENCIL to s.tr("铅笔", "Pencil"),
                                SketchBrushType.ERASER to s.tr("橡皮", "Eraser")
                            ).forEach { (brush, label) ->
                                FilterChip(
                                    selected = activeBrush == brush,
                                    onClick = { activeBrush = brush },
                                    label = { Text(label) },
                                    leadingIcon = {
                                        val icon = when (brush) {
                                            SketchBrushType.PEN -> Icons.Default.Create
                                            SketchBrushType.HIGHLIGHTER -> Icons.Default.Brush
                                            SketchBrushType.PENCIL -> Icons.Default.Edit
                                            SketchBrushType.ERASER -> Icons.Default.DeleteSweep
                                        }
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            inkColors.forEach { c ->
                                val selected = activeColor == c && activeBrush != SketchBrushType.ERASER
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            activeColor = c
                                            if (activeBrush == SketchBrushType.ERASER) activeBrush = SketchBrushType.PEN
                                        }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.tr("粗细", "Size"), style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = strokeWidth,
                                onValueChange = { strokeWidth = it },
                                valueRange = 2f..24f,
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                            )
                            Text("${strokeWidth.toInt()}px", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

fun renderSketchToBitmap(doc: SketchDocument, bgArgb: Int): Bitmap {
    val w = doc.width.coerceIn(512, 2048)
    val h = doc.height.coerceIn(512, 2048)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(bgArgb)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    for (s in doc.strokes) {
        if (s.points.isEmpty()) continue
        paint.color = if (s.brushType == SketchBrushType.ERASER) bgArgb else s.colorArgb.toInt()
        paint.alpha = (s.alpha * 255).toInt().coerceIn(0, 255)
        paint.strokeWidth = s.strokeWidth
        paint.xfermode = if (s.brushType == SketchBrushType.ERASER) {
            PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
        } else null

        val path = AndroidPath().apply {
            moveTo(s.points.first().x, s.points.first().y)
            for (i in 1 until s.points.size) {
                val prev = s.points[i - 1]
                val cur = s.points[i]
                quadTo(prev.x, prev.y, (prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
            }
        }
        canvas.drawPath(path, paint)
    }
    return bmp
}
