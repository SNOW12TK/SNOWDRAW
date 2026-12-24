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

    sealed class InstantEraseResult {
        data object NoInkHit : InstantEraseResult()
        data object TooLargeSafetyAbort : InstantEraseResult()
        data class Erased(
            val offsetX: Int,
            val offsetY: Int,
            val beforePatch: Bitmap,
            val afterPatch: Bitmap,
            val erasedPixels: Int
        ) : InstantEraseResult()
    }

    /**
     * Smart one-tap eraser: locates the nearest inked pixel around (tapX, tapY),
     * flood-selects ONLY that 8-connected stroke/circle (plus anti-aliased halo),
     * respects optional panel/selection clip paths, aborts safely if the region
     * exceeds 35% of the canvas (e.g. solid background fills), and returns a
     * tight dirty-rect before/after patch for fast Undo/Redo.
     */
    fun instantEraseStroke(
        target: Bitmap,
        tapX: Int,
        tapY: Int,
        tapRadiusPx: Int = 18,
        tolerance: Int = 56,
        clipPath: Path? = null
    ): InstantEraseResult {
        val w = target.width
        val h = target.height
        if (w <= 0 || h <= 0) return InstantEraseResult.NoInkHit
        val clampedTapX = tapX.coerceIn(0, w - 1)
        val clampedTapY = tapY.coerceIn(0, h - 1)

        // Optional clip mask check so we never erase outside active panel/selection
        val pixels = IntArray(w * h)
        target.getPixels(pixels, 0, w, 0, 0, w, h)

        val minInkAlpha = 20
        val searchR = tapRadiusPx.coerceIn(4, 36)
        var seedX = -1
        var seedY = -1
        var bestDistSq = Int.MAX_VALUE
        val y0 = (clampedTapY - searchR).coerceAtLeast(0)
        val y1 = (clampedTapY + searchR).coerceAtMost(h - 1)
        val x0 = (clampedTapX - searchR).coerceAtLeast(0)
        val x1 = (clampedTapX + searchR).coerceAtMost(w - 1)
        for (y in y0..y1) {
            val dy = y - clampedTapY
            val row = y * w
            for (x in x0..x1) {
                val dx = x - clampedTapX
                val dSq = dx * dx + dy * dy
                if (dSq <= searchR * searchR && dSq < bestDistSq) {
                    val c = pixels[row + x]
                    if (Color.alpha(c) >= minInkAlpha) {
                        bestDistSq = dSq
                        seedX = x
                        seedY = y
                    }
                }
            }
        }
        if (seedX < 0 || seedY < 0) return InstantEraseResult.NoInkHit

        val seedColor = pixels[seedY * w + seedX]
        val seedR = Color.red(seedColor)
        val seedG = Color.green(seedColor)
        val seedB = Color.blue(seedColor)
        val rgbTolSq = (tolerance.coerceIn(12, 160)).let { it * it * 3 }
        val maxErasedPixels = ((w.toLong() * h.toLong()) * 35L / 100L).toInt().coerceAtLeast(64)

        val visited = BooleanArray(w * h)
        val eraseMask = BooleanArray(w * h)
        val queue = ArrayDeque<Int>(1024)
        val seedIdx = seedY * w + seedX
        visited[seedIdx] = true
        queue.add(seedIdx)

        var minX = seedX
        var maxX = seedX
        var minY = seedY
        var maxY = seedY
        var count = 0

        // 8-connected flood across contiguous inked pixels of similar colour
        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            eraseMask[idx] = true
            count++
            if (count > maxErasedPixels) {
                return InstantEraseResult.TooLargeSafetyAbort
            }
            val y = idx / w
            val x = idx % w
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y

            for (nyOff in -1..1) {
                val ny = y + nyOff
                if (ny < 0 || ny >= h) continue
                val nRow = ny * w
                for (nxOff in -1..1) {
                    if (nxOff == 0 && nyOff == 0) continue
                    val nx = x + nxOff
                    if (nx < 0 || nx >= w) continue
                    val nIdx = nRow + nx
                    if (visited[nIdx]) continue
                    val c = pixels[nIdx]
                    val a = Color.alpha(c)
                    if (a >= 10) {
                        val dr = Color.red(c) - seedR
                        val dg = Color.green(c) - seedG
                        val db = Color.blue(c) - seedB
                        val distSq = dr * dr + dg * dg + db * db
                        // Include anti-aliased fringe pixels cleanly without crossing into unrelated strokes
                        if (distSq <= rgbTolSq || (a <= 140 && distSq <= rgbTolSq * 2)) {
                            visited[nIdx] = true
                            queue.add(nIdx)
                        }
                    }
                }
            }
        }

        if (count == 0) return InstantEraseResult.NoInkHit

        // Soft 1px fringe cleanup for any remaining faint anti-aliased edge touching the erased stroke
        val padMinX = (minX - 1).coerceAtLeast(0)
        val padMaxX = (maxX + 1).coerceAtMost(w - 1)
        val padMinY = (minY - 1).coerceAtLeast(0)
        val padMaxY = (maxY + 1).coerceAtMost(h - 1)
        val finalMask = eraseMask.copyOf()
        for (y in padMinY..padMaxY) {
            val row = y * w
            for (x in padMinX..padMaxX) {
                val idx = row + x
                if (eraseMask[idx]) continue
                val c = pixels[idx]
                val a = Color.alpha(c)
                if (a in 1..150) {
                    val dr = Color.red(c) - seedR
                    val dg = Color.green(c) - seedG
                    val db = Color.blue(c) - seedB
                    if (dr * dr + dg * dg + db * db <= rgbTolSq * 2) {
                        val touchesErased =
                            (x > 0 && eraseMask[idx - 1]) ||
                            (x < w - 1 && eraseMask[idx + 1]) ||
                            (y > 0 && eraseMask[idx - w]) ||
                            (y < h - 1 && eraseMask[idx + w])
                        if (touchesErased) finalMask[idx] = true
                    }
                }
            }
        }

        val rw = (padMaxX - padMinX + 1).coerceAtLeast(1)
        val rh = (padMaxY - padMinY + 1).coerceAtLeast(1)
        val beforePatch = Bitmap.createBitmap(target, padMinX, padMinY, rw, rh)

        if (clipPath == null) {
            var actuallyErased = 0
            val patchPixels = IntArray(rw * rh)
            for (py in 0 until rh) {
                val srcRow = (padMinY + py) * w + padMinX
                val dstRow = py * rw
                for (px in 0 until rw) {
                    val srcIdx = srcRow + px
                    if (finalMask[srcIdx]) {
                        patchPixels[dstRow + px] = Color.TRANSPARENT
                        actuallyErased++
                    } else {
                        patchPixels[dstRow + px] = pixels[srcIdx]
                    }
                }
            }
            if (actuallyErased == 0) {
                beforePatch.recycle()
                return InstantEraseResult.NoInkHit
            }
            val afterPatch = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
            afterPatch.setPixels(patchPixels, 0, rw, 0, 0, rw, rh)
            val c = Canvas(target)
            val srcPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
            c.drawBitmap(afterPatch, padMinX.toFloat(), padMinY.toFloat(), srcPaint)
            return InstantEraseResult.Erased(padMinX, padMinY, beforePatch, afterPatch, actuallyErased)
        } else {
            val maskPatch = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
            val maskPixels = IntArray(rw * rh)
            var candidates = 0
            for (py in 0 until rh) {
                val srcRow = (padMinY + py) * w + padMinX
                val dstRow = py * rw
                for (px in 0 until rw) {
                    if (finalMask[srcRow + px]) {
                        maskPixels[dstRow + px] = Color.BLACK
                        candidates++
                    }
                }
            }
            if (candidates == 0) {
                maskPatch.recycle()
                beforePatch.recycle()
                return InstantEraseResult.NoInkHit
            }
            maskPatch.setPixels(maskPixels, 0, rw, 0, 0, rw, rh)
            val c = Canvas(target)
            val save = c.save()
            c.clipPath(clipPath)
            val outPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            c.drawBitmap(maskPatch, padMinX.toFloat(), padMinY.toFloat(), outPaint)
            c.restoreToCount(save)
            maskPatch.recycle()
            val afterPatch = Bitmap.createBitmap(target, padMinX, padMinY, rw, rh)
            return InstantEraseResult.Erased(padMinX, padMinY, beforePatch, afterPatch, candidates)
        }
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
