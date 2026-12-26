package com.example.engine

import com.example.model.CanvasPoint
import com.example.model.GuideConfig
import com.example.model.PerspectiveMode
import com.example.model.RulerType
import com.example.model.SymmetryMode
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Handles magnetic ruler snapping, 1/2/3-point perspective snapping,
 * and real-time symmetry stroke mirroring (vertical, horizontal, 4-way, radial).
 */
object GuideEngine {

    /**
     * Snap a single point to active Ruler or Perspective guides.
     */
    fun snapPoint(
        point: CanvasPoint,
        anchor: CanvasPoint?,
        guides: GuideConfig,
        canvasW: Float,
        canvasH: Float
    ): CanvasPoint {
        if (guides.rulerSnapEnabled && guides.rulerType != RulerType.NONE) {
            return when (guides.rulerType) {
                RulerType.HORIZONTAL -> point.copy(y = guides.rulerY * canvasH)
                RulerType.VERTICAL -> point.copy(x = guides.rulerX * canvasW)
                RulerType.STRAIGHT -> {
                    val cx = guides.rulerX * canvasW
                    val cy = guides.rulerY * canvasH
                    val rad = Math.toRadians(guides.rulerAngleDeg.toDouble())
                    val ux = cos(rad).toFloat()
                    val uy = sin(rad).toFloat()
                    val proj = (point.x - cx) * ux + (point.y - cy) * uy
                    point.copy(x = cx + ux * proj, y = cy + uy * proj)
                }
                RulerType.PARALLEL -> {
                    val cx = anchor?.x ?: (guides.rulerX * canvasW)
                    val cy = anchor?.y ?: (guides.rulerY * canvasH)
                    val rad = Math.toRadians(guides.rulerAngleDeg.toDouble())
                    val ux = cos(rad).toFloat()
                    val uy = sin(rad).toFloat()
                    val proj = (point.x - cx) * ux + (point.y - cy) * uy
                    point.copy(x = cx + ux * proj, y = cy + uy * proj)
                }
                RulerType.CIRCLE -> {
                    val cx = guides.rulerX * canvasW
                    val cy = guides.rulerY * canvasH
                    val r = guides.rulerRadius * min(canvasW, canvasH)
                    val ang = atan2(point.y - cy, point.x - cx)
                    point.copy(x = cx + cos(ang) * r, y = cy + sin(ang) * r)
                }
                RulerType.ELLIPSE -> {
                    val cx = guides.rulerX * canvasW
                    val cy = guides.rulerY * canvasH
                    val rx = guides.rulerRadius * min(canvasW, canvasH)
                    val ry = rx * guides.rulerEllipseRatio.coerceIn(0.2f, 1.5f)
                    val ang = atan2((point.y - cy) / max(1f, ry), (point.x - cx) / max(1f, rx))
                    point.copy(x = cx + cos(ang) * rx, y = cy + sin(ang) * ry)
                }
                RulerType.CURVE -> {
                    val cx = guides.rulerX * canvasW
                    val cy = guides.rulerY * canvasH
                    val r = guides.rulerRadius * min(canvasW, canvasH) * 1.4f
                    val ang = atan2(point.y - cy, point.x - cx)
                    point.copy(x = cx + cos(ang) * r, y = cy + sin(ang) * r)
                }
                RulerType.NONE -> point
            }
        }

        if (guides.perspectiveSnap && guides.perspectiveMode != PerspectiveMode.NONE && anchor != null) {
            val vps = mutableListOf(guides.vp1X * canvasW to guides.horizonY * canvasH)
            if (guides.perspectiveMode == PerspectiveMode.TWO_POINT || guides.perspectiveMode == PerspectiveMode.THREE_POINT) {
                vps.add(guides.vp2X * canvasW to guides.horizonY * canvasH)
            }
            if (guides.perspectiveMode == PerspectiveMode.THREE_POINT) {
                vps.add(guides.vp3X * canvasW to guides.vp3Y * canvasH)
            }
            val dx = point.x - anchor.x
            val dy = point.y - anchor.y
            val strokeLen = hypot(dx, dy)
            if (strokeLen > 4f) {
                // Pick VP whose ray from anchor best aligns with user's gesture vector
                val bestVp = vps.maxByOrNull { (vx, vy) ->
                    val rdx = vx - anchor.x
                    val rdy = vy - anchor.y
                    val rl = max(1f, hypot(rdx, rdy))
                    kotlin.math.abs((dx / strokeLen) * (rdx / rl) + (dy / strokeLen) * (rdy / rl))
                }
                if (bestVp != null) {
                    val rdx = bestVp.first - anchor.x
                    val rdy = bestVp.second - anchor.y
                    val rl = max(1f, hypot(rdx, rdy))
                    val ux = rdx / rl
                    val uy = rdy / rl
                    val proj = dx * ux + dy * uy
                    return point.copy(x = anchor.x + ux * proj, y = anchor.y + uy * proj)
                }
            }
        }

        return point
    }

    /**
     * Expand a stroke into mirrored copies for active Symmetry mode.
     */
    fun expandSymmetry(
        points: List<CanvasPoint>,
        guides: GuideConfig,
        canvasW: Float,
        canvasH: Float
    ): List<List<CanvasPoint>> {
        val mode = guides.symmetryMode
        if (mode == SymmetryMode.NONE || points.isEmpty()) return listOf(points)
        val cx = guides.symmetryCenterX * canvasW
        val cy = guides.symmetryCenterY * canvasH
        return when (mode) {
            SymmetryMode.VERTICAL -> listOf(
                points,
                points.map { it.copy(x = 2f * cx - it.x) }
            )
            SymmetryMode.HORIZONTAL -> listOf(
                points,
                points.map { it.copy(y = 2f * cy - it.y) }
            )
            SymmetryMode.FOUR_WAY -> listOf(
                points,
                points.map { it.copy(x = 2f * cx - it.x) },
                points.map { it.copy(y = 2f * cy - it.y) },
                points.map { it.copy(x = 2f * cx - it.x, y = 2f * cy - it.y) }
            )
            SymmetryMode.RADIAL -> {
                val segs = guides.radialSegments.coerceIn(3, 12)
                List(segs) { k ->
                    val angle = (2.0 * PI * k) / segs
                    val ca = cos(angle).toFloat()
                    val sa = sin(angle).toFloat()
                    points.map { pt ->
                        val dx = pt.x - cx
                        val dy = pt.y - cy
                        pt.copy(x = cx + dx * ca - dy * sa, y = cy + dx * sa + dy * ca)
                    }
                }
            }
            SymmetryMode.NONE -> listOf(points)
        }
    }
}
