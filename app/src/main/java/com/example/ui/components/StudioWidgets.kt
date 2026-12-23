package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.BrushEngine
import com.example.engine.EraserEngine
import com.example.model.BrushPreset
import com.example.model.EraserMode
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun StudioSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ),
            modifier = Modifier.height(34.dp)
        )
    }
}

@Composable
fun BrushStrokePreview(
    brush: BrushPreset,
    colorArgb: Long = 0xFFF2F3F7L,
    backgroundColor: Color = Color(0xFF14161D),
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(54.dp)
) {
    val bmp = remember(brush, colorArgb) {
        val w = 360
        val h = 110
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            val c = android.graphics.Canvas(it)
            BrushEngine.renderPreviewStroke(c, w.toFloat(), h.toFloat(), brush, colorArgb)
        }
    }
    DisposableEffect(bmp) {
        onDispose { if (!bmp.isRecycled) bmp.recycle() }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(backgroundColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "${brush.name} stroke preview",
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EraserPreviewChip(
    mode: EraserMode,
    activeBrush: BrushPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bmp = remember(mode, activeBrush.id) {
        Bitmap.createBitmap(160, 56, Bitmap.Config.ARGB_8888).also {
            EraserEngine.renderPreview(android.graphics.Canvas(it), 160f, 56f, mode, activeBrush)
        }
    }
    DisposableEffect(bmp) {
        onDispose { if (!bmp.isRecycled) bmp.recycle() }
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1F222C))
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "${mode.label} preview",
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            text = mode.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = mode.summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeader(title: String, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        action?.invoke()
    }
}

/**
 * Interactive HSV Colour Wheel with inner Saturation-Value Square.
 */
@Composable
fun HsvColorWheel(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueChange: (Float) -> Unit,
    onSvChange: (Float, Float) -> Unit,
    size: Dp = 196.dp
) {
    val hueColors = remember {
        List(13) { i -> Color.hsv((i * 30f) % 360f, 1f, 1f) }
    }
    Box(
        modifier = Modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val r = minOf(cx, cy)
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    val dist = hypot(dx, dy)
                    val sqHalf = r * 0.50f
                    if (dist >= r * 0.72f) {
                        var ang = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        if (ang < 0f) ang += 360f
                        onHueChange(ang)
                    } else if (dx in -sqHalf..sqHalf && dy in -sqHalf..sqHalf) {
                        val s = ((dx + sqHalf) / (2f * sqHalf)).coerceIn(0f, 1f)
                        val v = (1f - (dy + sqHalf) / (2f * sqHalf)).coerceIn(0f, 1f)
                        onSvChange(s, v)
                    }
                }
            }
            .pointerInput(Unit) {
                var draggingRing = false
                detectDragGestures(
                    onDragStart = { offset ->
                        val cx = this.size.width / 2f
                        val cy = this.size.height / 2f
                        val r = minOf(cx, cy)
                        draggingRing = hypot(offset.x - cx, offset.y - cy) >= r * 0.70f
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val cx = this.size.width / 2f
                        val cy = this.size.height / 2f
                        val r = minOf(cx, cy)
                        val dx = change.position.x - cx
                        val dy = change.position.y - cy
                        if (draggingRing) {
                            var ang = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                            if (ang < 0f) ang += 360f
                            onHueChange(ang)
                        } else {
                            val sqHalf = r * 0.50f
                            val s = ((dx + sqHalf) / (2f * sqHalf)).coerceIn(0f, 1f)
                            val v = (1f - (dy + sqHalf) / (2f * sqHalf)).coerceIn(0f, 1f)
                            onSvChange(s, v)
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val outerR = minOf(cx, cy) - 6f
            val ringW = outerR * 0.22f
            val ringR = outerR - ringW / 2f

            // Sweep hue ring
            drawCircle(
                brush = Brush.sweepGradient(hueColors, Offset(cx, cy)),
                radius = ringR,
                center = Offset(cx, cy),
                style = Stroke(width = ringW)
            )

            // Hue indicator knob
            val hRad = Math.toRadians(hue.toDouble())
            val hPos = Offset(cx + cos(hRad).toFloat() * ringR, cy + sin(hRad).toFloat() * ringR)
            drawCircle(Color.White, radius = ringW * 0.52f, center = hPos, style = Stroke(width = 4f))

            // Inner SV Square
            val sqHalf = outerR * 0.50f
            val left = cx - sqHalf
            val top = cy - sqHalf
            val sqSize = androidx.compose.ui.geometry.Size(sqHalf * 2f, sqHalf * 2f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, Color.hsv(hue, 1f, 1f)),
                    startX = left,
                    endX = left + sqSize.width
                ),
                topLeft = Offset(left, top),
                size = sqSize
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = top,
                    endY = top + sqSize.height
                ),
                topLeft = Offset(left, top),
                size = sqSize
            )
            drawRect(
                color = Color.White.copy(alpha = 0.25f),
                topLeft = Offset(left, top),
                size = sqSize,
                style = Stroke(width = 2f)
            )

            // SV indicator knob
            val svPos = Offset(left + saturation * sqSize.width, top + (1f - value) * sqSize.height)
            drawCircle(Color.Black, radius = 10f, center = svPos, style = Stroke(width = 3f))
            drawCircle(Color.White, radius = 8f, center = svPos, style = Stroke(width = 2.5f))
        }
    }
}

@Composable
fun CheckerSwatch(colorArgb: Long, size: Dp = 28.dp, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(colorArgb))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.28f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}

@Composable
fun ColorLabelDot(colorArgb: Long, size: Dp = 10.dp) {
    if (colorArgb == 0L) return
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(colorArgb))
    )
}

@Composable
fun MiniCanvasPreviewBox(
    bitmap: Bitmap?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1F222C))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Preview",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { c ->
                    val p = android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#2A2E3B") }
                    c.nativeCanvas.drawRect(0f, 0f, size.width, size.height, p)
                }
            }
        }
    }
}
