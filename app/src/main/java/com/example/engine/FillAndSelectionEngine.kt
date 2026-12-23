package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.GradientSettings
import com.example.model.GradientType
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Fast scanline flood-fill bucket, area flood-eraser, magic-wand bounds selector,
 * and non-destructive gradient tool renderer.
 */
object FillAndSelectionEngine {

    /**
     * Flood fill [target] at (startX, startY) using [sampleBitmap] (e.g. merged layers or active layer).
     */
    fun floodFill(
        target: Bitmap,
        sampleBitmap: Bitmap,
        startX: Int,
        startY: Int,
        fillColorArgb: Int,
        tolerance: Int = 34,
        expandPx: Int = 1,
        clipPath: Path? = null
    ) {
        val w = target.width
        val h = target.height
        if (startX !in 0 until w || startY !in 0 until h) return

        val samplePixels = IntArray(w * h)
        sampleBitmap.getPixels(samplePixels, 0, w, 0, 0, w, h)
        val targetPixels = IntArray(w * h)
        target.getPixels(targetPixels, 0, w, 0, 0, w, h)

        val seedColor = samplePixels[startY * w + startX]
        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()
        queue.add(startY * w + startX)
        visited[startY * w + startX] = true

        val tolSq = tolerance * tolerance * 4
        val mask = BooleanArray(w * h)
        var filledCount = 0

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val y = idx / w
            val x = idx % w
            var lx = x
            while (lx >= 0 && colorClose(samplePixels[y * w + lx], seedColor, tolSq)) {
                mask[y * w + lx] = true
                lx--
            }
            lx++
            var rx = x
            while (rx < w && colorClose(samplePixels[y * w + rx], seedColor, tolSq)) {
                mask[y * w + rx] = true
                rx++
            }
            rx--
            filledCount += (rx - lx + 1)
            for (nx in lx..rx) {
                if (y > 0) {
                    val up = (y - 1) * w + nx
                    if (!visited[up] && colorClose(samplePixels[up], seedColor, tolSq)) {
                        visited[up] = true
                        queue.add(up)
                    }
                }
                if (y < h - 1) {
                    val dn = (y + 1) * w + nx
                    if (!visited[dn] && colorClose(samplePixels[dn], seedColor, tolSq)) {
                        visited[dn] = true
                        queue.add(dn)
                    }
                }
            }
        }
        if (filledCount == 0) return

        // Simple 1px gap-close dilation
        val drawMask = if (expandPx > 0) {
            val expanded = mask.copyOf()
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    if (mask[row + x]) {
                        expanded[row + x - 1] = true
                        expanded[row + x + 1] = true
                        expanded[row - w + x] = true
                        expanded[row + w + x] = true
                    }
                }
            }
            expanded
        } else mask

        if (clipPath == null) {
            for (i in targetPixels.indices) {
                if (drawMask[i]) targetPixels[i] = fillColorArgb
            }
            target.setPixels(targetPixels, 0, w, 0, 0, w, h)
        } else {
            val temp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val tempPixels = IntArray(w * h)
            for (i in tempPixels.indices) {
                if (drawMask[i]) tempPixels[i] = fillColorArgb
            }
            temp.setPixels(tempPixels, 0, w, 0, 0, w, h)
            val c = Canvas(target)
            c.save()
            c.clipPath(clipPath)
            c.drawBitmap(temp, 0f, 0f, null)
            c.restore()
            temp.recycle()
        }
    }

    /**
     * Flood erase an enclosed area of similar colour on [target] (Area Eraser mode).
     */
    fun floodEraseArea(target: Bitmap, startX: Int, startY: Int, tolerance: Int = 32) {
        floodFill(
            target = target,
            sampleBitmap = target,
            startX = startX,
            startY = startY,
            fillColorArgb = Color.TRANSPARENT,
            tolerance = tolerance,
            expandPx = 0
        )
    }

    /**
     * Magic Wand: computes tight bounding rect of contiguous color region for quick selection.
     */
    fun magicWandBounds(sample: Bitmap, startX: Int, startY: Int, tolerance: Int = 30): RectF? {
        val w = sample.width
        val h = sample.height
        if (startX !in 0 until w || startY !in 0 until h) return null
        val pixels = IntArray(w * h)
        sample.getPixels(pixels, 0, w, 0, 0, w, h)
        val seed = pixels[startY * w + startX]
        val visited = BooleanArray(w * h)
        val q = ArrayDeque<Int>()
        q.add(startY * w + startX)
        visited[startY * w + startX] = true
        val tolSq = tolerance * tolerance * 4

        var minX = startX
        var maxX = startX
        var minY = startY
        var maxY = startY
        var count = 0
        while (q.isNotEmpty() && count < w * h / 2) {
            val idx = q.removeFirst()
            val y = idx / w
            val x = idx % w
            minX = min(minX, x); maxX = max(maxX, x)
            minY = min(minY, y); maxY = max(maxY, y)
            count++
            val neighbors = intArrayOf(
                if (x > 0) idx - 1 else -1,
                if (x < w - 1) idx + 1 else -1,
                if (y > 0) idx - w else -1,
                if (y < h - 1) idx + w else -1
            )
            for (n in neighbors) {
                if (n >= 0 && !visited[n] && colorClose(pixels[n], seed, tolSq)) {
                    visited[n] = true
                    q.add(n)
                }
            }
        }
        return if (count > 2) RectF(minX.toFloat(), minY.toFloat(), (maxX + 1).toFloat(), (maxY + 1).toFloat()) else null
    }

    /**
     * Render a gradient directly onto [target] clipped by optional selection or panel path.
     */
    fun applyGradient(
        target: Bitmap,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        primaryColorArgb: Long,
        settings: GradientSettings,
        clipPath: Path? = null
    ) {
        val c = Canvas(target)
        val save = if (clipPath != null) c.save().also { c.clipPath(clipPath) } else -1
        val p1 = primaryColorArgb.toInt()
        val p2 = when (settings.type) {
            GradientType.FG_TRANSPARENT -> Color.argb(0, Color.red(p1), Color.green(p1), Color.blue(p1))
            else -> settings.secondaryColorArgb.toInt()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (settings.opacity * 255f).toInt().coerceIn(1, 255)
            shader = when (settings.type) {
                GradientType.RADIAL -> {
                    val rad = max(12f, hypot(endX - startX, endY - startY))
                    RadialGradient(startX, startY, rad, p1, p2, Shader.TileMode.CLAMP)
                }
                GradientType.MULTI_STOP -> {
                    val mid = Color.argb(
                        255,
                        ((Color.red(p1) + Color.red(p2)) / 2 + 30).coerceAtMost(255),
                        ((Color.green(p1) + Color.green(p2)) / 2 + 12).coerceAtMost(255),
                        ((Color.blue(p1) + Color.blue(p2)) / 2 + 28).coerceAtMost(255)
                    )
                    LinearGradient(
                        startX, startY, endX, endY,
                        intArrayOf(p1, mid, p2),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                else -> LinearGradient(startX, startY, endX, endY, p1, p2, Shader.TileMode.CLAMP)
            }
        }
        c.drawRect(0f, 0f, target.width.toFloat(), target.height.toFloat(), paint)
        if (save >= 0) c.restoreToCount(save)
    }

    fun clearSelection(target: Bitmap, selectionPath: Path) {
        val c = Canvas(target)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        c.drawPath(selectionPath, p)
    }

    fun copySelectionBitmap(source: Bitmap, selectionPath: Path): Bitmap? {
        val bounds = RectF()
        selectionPath.computeBounds(bounds, true)
        if (bounds.width() < 2f || bounds.height() < 2f) return null
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.clipPath(selectionPath)
        c.drawBitmap(source, 0f, 0f, null)
        return out
    }

    private fun colorClose(a: Int, b: Int, tolSq: Int): Boolean {
        val da = abs(Color.alpha(a) - Color.alpha(b))
        val dr = Color.red(a) - Color.red(b)
        val dg = Color.green(a) - Color.green(b)
        val db = Color.blue(a) - Color.blue(b)
        return (da * da + dr * dr + dg * dg + db * db) <= tolSq
    }
}
