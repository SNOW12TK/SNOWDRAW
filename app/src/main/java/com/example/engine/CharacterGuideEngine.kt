package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.CharacterGuideConfig
import com.example.model.EyeGuideStyle
import com.example.model.FaceGuideStyle
import com.example.model.HairGuideStyle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Anime / Loomis character construction guide engine.
 * Renders clean non-destructive tutorial outlines ONLY (circle cranium, tapered jawline,
 * Loomis side planes, eye/nose/mouth guideline axes, auto-fitted eye outlines, and hair outlines).
 * Also provides local pixel-based head/face detection to snap eyes onto an artist's own sketch.
 */
object CharacterGuideEngine {

    data class DetectedFace(
        val centerXNorm: Float,
        val centerYNorm: Float,
        val headScaleNorm: Float,
        val suggestedEyeOffsetY: Float = 0.08f
    )

    fun headRadiusPx(cfg: CharacterGuideConfig, canvasW: Float, canvasH: Float): Float =
        (min(canvasW, canvasH) * cfg.scale.coerceIn(0.12f, 1.3f)) * 0.5f

    /**
     * Compute canvas-space position of the bottom-right resize/rotate handle when in Edit Mode.
     */
    fun resizeHandlePoint(cfg: CharacterGuideConfig, canvasW: Float, canvasH: Float): Pair<Float, Float> {
        val cx = cfg.centerX * canvasW
        val cy = cfg.centerY * canvasH
        val r = headRadiusPx(cfg, canvasW, canvasH)
        val localX = r * 1.18f
        val localY = r * 1.25f
        val rad = Math.toRadians(cfg.rotationDeg.toDouble())
        val ca = cos(rad).toFloat()
        val sa = sin(rad).toFloat()
        return (cx + localX * ca - localY * sa) to (cy + localX * sa + localY * ca)
    }

    /**
     * Renders the complete character construction guide onto [canvas].
     * When [showEditHandles] is true (live canvas edit mode), draws subtle drag & resize handles.
     */
    fun drawCharacterGuide(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        cfg: CharacterGuideConfig,
        showEditHandles: Boolean = false
    ) {
        if (!cfg.enabled) return
        val cx = cfg.centerX * canvasW
        val cy = cfg.centerY * canvasH
        val r = headRadiusPx(cfg, canvasW, canvasH)
        val baseColor = cfg.colorArgb.toInt()
        val alphaMain = (cfg.opacity.coerceIn(0.1f, 1f) * 255f).toInt()
        val alphaGuide = (cfg.opacity.coerceIn(0.1f, 1f) * 165f).toInt()
        val strokeBase = max(2.0f, r * 0.017f)

        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = alphaMain
            style = Paint.Style.STROKE
            strokeWidth = strokeBase * 1.15f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = alphaGuide
            style = Paint.Style.STROKE
            strokeWidth = strokeBase * 0.72f
            pathEffect = DashPathEffect(floatArrayOf(r * 0.06f, r * 0.045f), 0f)
        }
        val solidThinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = alphaGuide
            style = Paint.Style.STROKE
            strokeWidth = strokeBase * 0.78f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = (alphaMain * 1.05f).toInt().coerceAtMost(255)
            style = Paint.Style.STROKE
            strokeWidth = strokeBase * 1.1f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = alphaMain
            style = Paint.Style.STROKE
            strokeWidth = strokeBase * 1.05f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // 1. Face Circle + Jaw + Construction Guide Lines
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(cfg.rotationDeg)

        if (cfg.showFaceOutline) {
            drawFaceOutline(canvas, r, cfg.faceStyle, outlinePaint, solidThinPaint)
        }
        if (cfg.showConstructionLines) {
            drawConstructionLines(canvas, r, cfg.faceStyle, guidePaint, solidThinPaint)
        }
        // Hair automatically frames the cranium & follows face transforms
        if (cfg.hairStyle != HairGuideStyle.NONE) {
            canvas.save()
            canvas.translate(0f, cfg.hairOffsetY * r)
            canvas.scale(cfg.hairScale, cfg.hairScale)
            drawHairOutline(canvas, r, cfg.faceStyle, cfg.hairStyle, hairPaint)
            canvas.restore()
        }
        canvas.restore()

        // 2. Eye Guide Outlines (locked to face OR positioned independently after auto-detect)
        if (cfg.eyeStyle != EyeGuideStyle.NONE) {
            val eCx = if (cfg.eyesLockedToFace) cx else cfg.eyeCenterX * canvasW
            val eCy = if (cfg.eyesLockedToFace) cy else cfg.eyeCenterY * canvasH
            val eR = if (cfg.eyesLockedToFace) r else (min(canvasW, canvasH) * cfg.eyeBaseScale.coerceIn(0.12f, 1.3f)) * 0.5f
            val eRot = if (cfg.eyesLockedToFace) cfg.rotationDeg else cfg.eyeBaseRotDeg

            canvas.save()
            canvas.translate(eCx, eCy)
            canvas.rotate(eRot)
            drawEyesGuide(canvas, eR, cfg, eyePaint, solidThinPaint)
            canvas.restore()
        }

        // 3. Interactive drag / resize handles (only on live canvas when edit mode active)
        if (showEditHandles && cfg.editModeOnCanvas && !cfg.locked) {
            val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2EC5E6")
                style = Paint.Style.STROKE
                strokeWidth = max(2.2f, strokeBase)
                pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            }
            val knobFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2EC5E6")
                style = Paint.Style.FILL
            }
            val knobStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = max(2.5f, strokeBase)
            }
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(cfg.rotationDeg)
            val box = RectF(-r * 1.18f, -r * 1.18f, r * 1.18f, r * 1.25f)
            canvas.drawRoundRect(box, 16f, 16f, handlePaint)
            // Center move crosshair knob
            canvas.drawCircle(0f, 0f, max(12f, r * 0.06f), knobFill)
            canvas.drawCircle(0f, 0f, max(12f, r * 0.06f), knobStroke)
            // Bottom-right resize/rotate knob
            val hx = r * 1.18f
            val hy = r * 1.25f
            canvas.drawCircle(hx, hy, max(18f, r * 0.09f), knobFill)
            canvas.drawCircle(hx, hy, max(18f, r * 0.09f), knobStroke)
            canvas.restore()
        }
    }

    private fun drawFaceOutline(
        canvas: Canvas,
        r: Float,
        style: FaceGuideStyle,
        outline: Paint,
        thin: Paint
    ) {
        // Cranium construction circle (classic Loomis tutorial ball)
        canvas.drawCircle(0f, -r * 0.14f, r * 0.88f, thin)

        val jaw = Path()
        when (style) {
            FaceGuideStyle.SHONEN -> {
                val topY = -r * 0.12f
                val cheekY = r * 0.36f
                val jawCornerY = r * 0.72f
                val chinY = r * 1.06f
                jaw.moveTo(-r * 0.82f, topY)
                jaw.cubicTo(-r * 0.82f, cheekY, -r * 0.72f, jawCornerY, -r * 0.56f, jawCornerY + r * 0.06f)
                jaw.quadTo(-r * 0.24f, r * 0.99f, 0f, chinY)
                jaw.quadTo(r * 0.24f, r * 0.99f, r * 0.56f, jawCornerY + r * 0.06f)
                jaw.cubicTo(r * 0.72f, jawCornerY, r * 0.82f, cheekY, r * 0.82f, topY)
            }
            FaceGuideStyle.SHOJO -> {
                val topY = -r * 0.10f
                val chinY = r * 1.02f
                jaw.moveTo(-r * 0.79f, topY)
                jaw.cubicTo(-r * 0.79f, r * 0.42f, -r * 0.64f, r * 0.70f, -r * 0.44f, r * 0.82f)
                jaw.quadTo(-r * 0.16f, r * 0.99f, 0f, chinY)
                jaw.quadTo(r * 0.16f, r * 0.99f, r * 0.44f, r * 0.82f)
                jaw.cubicTo(r * 0.64f, r * 0.70f, r * 0.79f, r * 0.42f, r * 0.79f, topY)
            }
            FaceGuideStyle.CHIBI -> {
                val topY = -r * 0.08f
                val chinY = r * 0.78f
                jaw.moveTo(-r * 0.88f, topY)
                jaw.cubicTo(-r * 0.94f, r * 0.46f, -r * 0.68f, r * 0.75f, 0f, chinY)
                jaw.cubicTo(r * 0.68f, r * 0.75f, r * 0.94f, r * 0.46f, r * 0.88f, topY)
            }
            FaceGuideStyle.THREE_QUARTER_L, FaceGuideStyle.THREE_QUARTER_R -> {
                val dir = if (style == FaceGuideStyle.THREE_QUARTER_R) 1f else -1f
                canvas.save()
                canvas.scale(dir, 1f)
                // Loomis side temple oval
                canvas.drawOval(RectF(-r * 0.82f, -r * 0.66f, -r * 0.24f, r * 0.38f), thin)
                jaw.moveTo(-r * 0.76f, r * 0.10f)
                jaw.cubicTo(-r * 0.78f, r * 0.48f, -r * 0.62f, r * 0.72f, -r * 0.42f, r * 0.84f)
                jaw.quadTo(-r * 0.08f, r * 0.98f, r * 0.20f, r * 1.04f) // chin shifted toward turn
                jaw.quadTo(r * 0.48f, r * 0.86f, r * 0.62f, r * 0.60f) // far cheek contour
                jaw.cubicTo(r * 0.70f, r * 0.38f, r * 0.72f, r * 0.16f, r * 0.64f, -r * 0.12f)
                canvas.drawPath(jaw, outline)
                // Subtle neck guide stub
                canvas.drawLine(-r * 0.48f, r * 0.82f, -r * 0.56f, r * 1.24f, thin)
                canvas.drawLine(r * 0.05f, r * 1.02f, r * 0.02f, r * 1.24f, thin)
                canvas.restore()
                return
            }
            FaceGuideStyle.SIDE_PROFILE -> {
                // Classic side temple oval
                canvas.drawOval(RectF(-r * 0.44f, -r * 0.68f, r * 0.36f, r * 0.34f), thin)
                // Profile facing right: forehead -> brow -> nose -> upper lip -> chin -> jaw
                jaw.moveTo(r * 0.56f, -r * 0.68f)
                jaw.cubicTo(r * 0.78f, -r * 0.35f, r * 0.80f, -r * 0.06f, r * 0.75f, r * 0.08f) // brow
                jaw.quadTo(r * 0.73f, r * 0.22f, r * 0.94f, r * 0.46f) // nose tip
                jaw.quadTo(r * 0.80f, r * 0.54f, r * 0.75f, r * 0.58f) // under nose
                jaw.quadTo(r * 0.82f, r * 0.66f, r * 0.73f, r * 0.72f) // upper lip
                jaw.quadTo(r * 0.78f, r * 0.79f, r * 0.70f, r * 0.85f) // lower lip
                jaw.quadTo(r * 0.74f, r * 0.98f, r * 0.60f, r * 1.02f) // chin
                jaw.cubicTo(r * 0.28f, r * 1.00f, -r * 0.08f, r * 0.84f, -r * 0.28f, r * 0.62f) // jawline
                jaw.lineTo(-r * 0.30f, r * 0.24f)
                canvas.drawPath(jaw, outline)
                // Ear outline
                val ear = RectF(-r * 0.42f, r * 0.06f, -r * 0.14f, r * 0.48f)
                canvas.drawArc(ear, 110f, 220f, false, thin)
                // Neck stubs
                canvas.drawLine(-r * 0.28f, r * 0.62f, -r * 0.46f, r * 1.24f, thin)
                canvas.drawLine(r * 0.42f, r * 0.98f, r * 0.34f, r * 1.24f, thin)
                return
            }
        }
        canvas.drawPath(jaw, outline)
        // Subtle neck stubs for front views
        val neckTopY = if (style == FaceGuideStyle.CHIBI) r * 0.72f else r * 0.90f
        val neckW = if (style == FaceGuideStyle.CHIBI) r * 0.22f else r * 0.28f
        canvas.drawLine(-neckW, neckTopY, -neckW * 1.06f, neckTopY + r * 0.34f, thin)
        canvas.drawLine(neckW, neckTopY, neckW * 1.06f, neckTopY + r * 0.34f, thin)
        // Front ear markers
        if (style != FaceGuideStyle.CHIBI) {
            val earLeft = RectF(-r * 0.92f, r * 0.04f, -r * 0.76f, r * 0.46f)
            val earRight = RectF(r * 0.76f, r * 0.04f, r * 0.92f, r * 0.46f)
            canvas.drawArc(earLeft, 100f, 165f, false, thin)
            canvas.drawArc(earRight, -85f, 165f, false, thin)
        }
    }

    private fun drawConstructionLines(
        canvas: Canvas,
        r: Float,
        style: FaceGuideStyle,
        dash: Paint,
        thin: Paint
    ) {
        when (style) {
            FaceGuideStyle.THREE_QUARTER_L, FaceGuideStyle.THREE_QUARTER_R -> {
                val dir = if (style == FaceGuideStyle.THREE_QUARTER_R) 1f else -1f
                canvas.save()
                canvas.scale(dir, 1f)
                // Curved vertical centerline along sphere surface
                val centerLine = Path().apply {
                    moveTo(r * 0.02f, -r * 1.02f)
                    quadTo(r * 0.42f, -r * 0.14f, r * 0.20f, r * 1.06f)
                }
                canvas.drawPath(centerLine, dash)
                // Curved brow, eye, nose, mouth horizontal guides
                drawCurvedLine(canvas, -r * 0.80f, -r * 0.06f, r * 0.72f, -r * 0.04f, r * 0.08f, dash)
                drawCurvedLine(canvas, -r * 0.78f, r * 0.16f, r * 0.72f, r * 0.17f, r * 0.09f, dash)
                drawCurvedLine(canvas, -r * 0.30f, r * 0.56f, r * 0.52f, r * 0.55f, r * 0.05f, thin)
                drawCurvedLine(canvas, -r * 0.14f, r * 0.78f, r * 0.42f, r * 0.77f, r * 0.03f, thin)
                canvas.restore()
            }
            FaceGuideStyle.SIDE_PROFILE -> {
                canvas.drawLine(-r * 0.90f, -r * 0.08f, r * 0.92f, -r * 0.08f, dash) // brow
                canvas.drawLine(-r * 0.90f, r * 0.15f, r * 0.92f, r * 0.15f, dash) // eye
                canvas.drawLine(-r * 0.04f, -r * 1.02f, -r * 0.04f, r * 0.84f, dash) // center ear axis
                canvas.drawLine(r * 0.48f, r * 0.56f, r * 0.92f, r * 0.56f, thin) // nose base
                canvas.drawLine(r * 0.54f, r * 0.76f, r * 0.82f, r * 0.76f, thin) // mouth line
            }
            else -> {
                val chinY = if (style == FaceGuideStyle.CHIBI) r * 0.80f else r * 1.08f
                val eyeY = if (style == FaceGuideStyle.CHIBI) r * 0.24f else r * 0.16f
                val browY = if (style == FaceGuideStyle.CHIBI) r * 0.00f else -r * 0.08f
                val noseY = if (style == FaceGuideStyle.CHIBI) r * 0.46f else r * 0.56f
                val mouthY = if (style == FaceGuideStyle.CHIBI) r * 0.60f else r * 0.76f
                // Vertical center axis
                canvas.drawLine(0f, -r * 1.04f, 0f, chinY, dash)
                // Horizontal tutorial proportions
                canvas.drawLine(-r * 0.92f, browY, r * 0.92f, browY, dash)
                canvas.drawLine(-r * 0.92f, eyeY, r * 0.92f, eyeY, dash)
                canvas.drawLine(-r * 0.92f, eyeY + r * 0.21f, r * 0.92f, eyeY + r * 0.21f, thin)
                // Nose & Mouth tick lines
                canvas.drawLine(-r * 0.14f, noseY, r * 0.14f, noseY, thin)
                canvas.drawLine(-r * 0.22f, mouthY, r * 0.22f, mouthY, thin)
                // Ear alignment hairline ticks
                if (style != FaceGuideStyle.CHIBI) {
                    canvas.drawLine(-r * 0.86f, r * 0.06f, -r * 0.78f, r * 0.06f, thin)
                    canvas.drawLine(r * 0.78f, r * 0.06f, r * 0.86f, r * 0.06f, thin)
                }
            }
        }
    }

    private fun drawCurvedLine(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, bendY: Float, paint: Paint) {
        val p = Path().apply {
            moveTo(x0, y0)
            quadTo((x0 + x1) * 0.5f, (y0 + y1) * 0.5f + bendY, x1, y1)
        }
        canvas.drawPath(p, paint)
    }

    private fun drawEyesGuide(
        canvas: Canvas,
        r: Float,
        cfg: CharacterGuideConfig,
        eyePaint: Paint,
        thin: Paint
    ) {
        val baseEyeY = when (cfg.faceStyle) {
            FaceGuideStyle.CHIBI -> r * 0.30f
            FaceGuideStyle.SIDE_PROFILE -> r * 0.22f
            else -> r * 0.24f
        } + cfg.eyeOffsetY * r

        val baseSpacing = r * 0.36f * cfg.eyeSpacing.coerceIn(0.6f, 1.6f)
        val eyeW = r * 0.30f * cfg.eyeScale.coerceIn(0.45f, 1.8f)
        val eyeH = eyeW * when (cfg.eyeStyle) {
            EyeGuideStyle.SHOJO -> 0.88f
            EyeGuideStyle.CUTE -> 0.92f
            EyeGuideStyle.CALM -> 0.44f
            EyeGuideStyle.DETERMINED -> 0.52f
            EyeGuideStyle.CLOSED -> 0.35f
            else -> 0.62f
        }

        when (cfg.faceStyle) {
            FaceGuideStyle.SIDE_PROFILE -> {
                canvas.save()
                canvas.translate(r * 0.48f, baseEyeY)
                canvas.rotate(cfg.eyeTiltDeg)
                drawSingleEye(canvas, eyeW * 0.72f, eyeH, cfg.eyeStyle, isRight = true, isProfile = true, eyePaint, thin)
                canvas.restore()
            }
            FaceGuideStyle.THREE_QUARTER_L, FaceGuideStyle.THREE_QUARTER_R -> {
                val dir = if (cfg.faceStyle == FaceGuideStyle.THREE_QUARTER_R) 1f else -1f
                canvas.save()
                canvas.scale(dir, 1f)
                // Near eye (full width)
                canvas.save()
                canvas.translate(-r * 0.08f - baseSpacing * 0.22f, baseEyeY + r * 0.01f)
                canvas.rotate(cfg.eyeTiltDeg)
                drawSingleEye(canvas, eyeW * 0.95f, eyeH, cfg.eyeStyle, isRight = false, isProfile = false, eyePaint, thin)
                canvas.restore()
                // Far eye (foreshortened narrower)
                canvas.save()
                canvas.translate(r * 0.22f + baseSpacing * 0.72f, baseEyeY)
                canvas.rotate(-cfg.eyeTiltDeg * 0.8f)
                drawSingleEye(canvas, eyeW * 0.66f, eyeH * 0.96f, cfg.eyeStyle, isRight = true, isProfile = false, eyePaint, thin)
                canvas.restore()
                canvas.restore()
            }
            else -> {
                // Left eye
                canvas.save()
                canvas.translate(-baseSpacing, baseEyeY)
                canvas.rotate(cfg.eyeTiltDeg)
                drawSingleEye(canvas, eyeW, eyeH, cfg.eyeStyle, isRight = false, isProfile = false, eyePaint, thin)
                canvas.restore()
                // Right eye (mirrored symmetrically)
                canvas.save()
                canvas.translate(baseSpacing, baseEyeY)
                canvas.rotate(-cfg.eyeTiltDeg)
                drawSingleEye(canvas, eyeW, eyeH, cfg.eyeStyle, isRight = true, isProfile = false, eyePaint, thin)
                canvas.restore()
            }
        }
    }

    private fun drawSingleEye(
        canvas: Canvas,
        w: Float,
        h: Float,
        style: EyeGuideStyle,
        isRight: Boolean,
        isProfile: Boolean,
        paint: Paint,
        thin: Paint
    ) {
        val hw = w * 0.5f
        val hh = h * 0.5f
        canvas.save()
        if (!isRight && !isProfile) canvas.scale(-1f, 1f) // author shapes for right eye, flip for left

        // Eyebrow guide arc
        val browY = -hh - h * 0.62f
        val brow = Path().apply {
            if (style == EyeGuideStyle.DETERMINED) {
                moveTo(-hw * 1.15f, browY + h * 0.28f)
                quadTo(-hw * 0.1f, browY - h * 0.08f, hw * 1.05f, browY - h * 0.26f)
            } else {
                moveTo(-hw * 1.08f, browY + h * 0.08f)
                quadTo(0f, browY - h * 0.22f, hw * 1.08f, browY + h * 0.04f)
            }
        }
        canvas.drawPath(brow, thin)

        if (style == EyeGuideStyle.CLOSED) {
            val closed = Path().apply {
                moveTo(-hw, 0f)
                quadTo(0f, h * 0.55f, hw, -h * 0.08f)
            }
            canvas.drawPath(closed, paint)
            canvas.restore()
            return
        }

        // Upper lash line (thicker focal arc)
        val upper = Path().apply {
            when (style) {
                EyeGuideStyle.DETERMINED -> {
                    moveTo(-hw, hh * 0.22f)
                    cubicTo(-hw * 0.4f, -hh * 1.02f, hw * 0.62f, -hh * 0.92f, hw * 1.08f, -hh * 0.24f)
                }
                EyeGuideStyle.CALM -> {
                    moveTo(-hw, hh * 0.12f)
                    cubicTo(-hw * 0.3f, -hh * 0.72f, hw * 0.5f, -hh * 0.62f, hw * 1.02f, -hh * 0.06f)
                }
                else -> {
                    moveTo(-hw, hh * 0.08f)
                    cubicTo(-hw * 0.45f, -hh * 1.18f, hw * 0.55f, -hh * 1.12f, hw * 1.04f, hh * 0.04f)
                }
            }
        }
        val thick = Paint(paint).apply { strokeWidth = paint.strokeWidth * 1.55f }
        canvas.drawPath(upper, thick)

        // Crease line guide
        val crease = Path().apply {
            moveTo(-hw * 0.65f, -hh * 0.92f)
            quadTo(0f, -hh * 1.24f, hw * 0.7f, -hh * 0.88f)
        }
        canvas.drawPath(crease, thin)

        // Lower lid guide
        val lower = Path().apply {
            moveTo(-hw * 0.72f, hh * 0.72f)
            quadTo(0f, hh * 1.05f, hw * 0.82f, hh * 0.62f)
        }
        canvas.drawPath(lower, paint)

        // Iris + pupil + highlight construction circles
        val irisR = if (style == EyeGuideStyle.SHOJO || style == EyeGuideStyle.CUTE) hh * 0.84f else hh * 0.72f
        val irisCx = if (isProfile) hw * 0.35f else -hw * 0.02f
        val irisRect = RectF(irisCx - irisR * 0.82f, -irisR * 0.96f, irisCx + irisR * 0.82f, irisR * 0.94f)
        canvas.drawOval(irisRect, paint)
        canvas.drawCircle(irisCx, 0f, irisR * 0.34f, thin)
        canvas.drawCircle(irisCx - irisR * 0.34f, -irisR * 0.36f, irisR * 0.22f, thin)
        canvas.restore()
    }

    private fun drawHairOutline(
        canvas: Canvas,
        r: Float,
        faceStyle: FaceGuideStyle,
        hairStyle: HairGuideStyle,
        paint: Paint
    ) {
        val dir = if (faceStyle == FaceGuideStyle.THREE_QUARTER_L) -1f else 1f
        canvas.save()
        if (faceStyle == FaceGuideStyle.THREE_QUARTER_L) canvas.scale(dir, 1f)

        val p = Path()
        when (hairStyle) {
            HairGuideStyle.SPIKY -> {
                // Crown + dynamic anime spikes + side locks
                p.moveTo(-r * 0.92f, r * 0.28f)
                p.quadTo(-r * 1.24f, -r * 0.08f, -r * 0.98f, -r * 0.42f)
                p.lineTo(-r * 1.26f, -r * 0.72f)
                p.quadTo(-r * 0.88f, -r * 0.84f, -r * 0.76f, -r * 1.06f)
                p.quadTo(-r * 0.34f, -r * 1.38f, -r * 0.02f, -r * 1.20f)
                p.lineTo(r * 0.22f, -r * 1.44f)
                p.quadTo(r * 0.56f, -r * 1.18f, r * 0.92f, -r * 1.04f)
                p.quadTo(r * 0.86f, -r * 0.76f, r * 1.22f, -r * 0.60f)
                p.quadTo(r * 1.08f, -r * 0.24f, r * 0.96f, r * 0.24f)
                // Bangs sweeping across forehead
                p.moveTo(-r * 0.82f, -r * 0.28f)
                p.quadTo(-r * 0.56f, r * 0.06f, -r * 0.40f, r * 0.16f)
                p.quadTo(-r * 0.36f, -r * 0.10f, -r * 0.18f, -r * 0.22f)
                p.quadTo(-r * 0.10f, r * 0.06f, 0f, r * 0.22f)
                p.quadTo(r * 0.14f, -r * 0.06f, r * 0.26f, -r * 0.22f)
                p.quadTo(r * 0.44f, r * 0.02f, r * 0.52f, r * 0.18f)
                p.quadTo(r * 0.64f, -r * 0.08f, r * 0.82f, -r * 0.28f)
            }
            HairGuideStyle.BOB -> {
                p.moveTo(-r * 1.06f, r * 0.98f)
                p.cubicTo(-r * 1.22f, r * 0.10f, -r * 1.04f, -r * 1.14f, 0f, -r * 1.16f)
                p.cubicTo(r * 1.04f, -r * 1.14f, r * 1.22f, r * 0.10f, r * 1.06f, r * 0.98f)
                p.quadTo(r * 0.82f, r * 1.08f, r * 0.68f, r * 0.92f)
                p.quadTo(r * 0.92f, r * 0.46f, r * 0.82f, -r * 0.16f)
                p.moveTo(-r * 1.06f, r * 0.98f)
                p.quadTo(-r * 0.82f, r * 1.08f, -r * 0.68f, r * 0.92f)
                p.quadTo(-r * 0.92f, r * 0.46f, -r * 0.82f, -r * 0.16f)
                // Clean straight-curved bangs
                p.moveTo(-r * 0.80f, -r * 0.08f)
                p.quadTo(-r * 0.42f, r * 0.08f, -r * 0.28f, -r * 0.04f)
                p.quadTo(0f, r * 0.10f, r * 0.28f, -r * 0.04f)
                p.quadTo(r * 0.46f, r * 0.08f, r * 0.80f, -r * 0.08f)
            }
            HairGuideStyle.LONG_FLOW -> {
                p.moveTo(-r * 1.18f, r * 1.62f)
                p.cubicTo(-r * 1.28f, r * 0.36f, -r * 1.14f, -r * 1.18f, 0f, -r * 1.20f)
                p.cubicTo(r * 1.14f, -r * 1.18f, r * 1.28f, r * 0.36f, r * 1.18f, r * 1.62f)
                // Flowing cheek side locks
                p.moveTo(-r * 0.86f, -r * 0.22f)
                p.cubicTo(-r * 0.94f, r * 0.46f, -r * 0.78f, r * 1.05f, -r * 0.56f, r * 1.48f)
                p.moveTo(r * 0.86f, -r * 0.22f)
                p.cubicTo(r * 0.94f, r * 0.46f, r * 0.78f, r * 1.05f, r * 0.56f, r * 1.48f)
                // Center-parted bangs
                p.moveTo(0f, -r * 0.72f)
                p.quadTo(-r * 0.42f, -r * 0.14f, -r * 0.62f, r * 0.14f)
                p.moveTo(0f, -r * 0.72f)
                p.quadTo(r * 0.42f, -r * 0.14f, r * 0.62f, r * 0.14f)
            }
            HairGuideStyle.SIDE_BANGS -> {
                p.moveTo(-r * 0.96f, r * 0.70f)
                p.cubicTo(-r * 1.18f, -r * 0.12f, -r * 1.02f, -r * 1.14f, 0f, -r * 1.16f)
                p.cubicTo(r * 1.02f, -r * 1.14f, r * 1.18f, -r * 0.12f, r * 0.96f, r * 0.70f)
                // Dramatic sweeping diagonal fringe
                p.moveTo(-r * 0.74f, -r * 0.56f)
                p.quadTo(-r * 0.10f, -r * 0.08f, r * 0.56f, r * 0.18f)
                p.quadTo(r * 0.22f, -r * 0.26f, -r * 0.10f, -r * 0.58f)
                p.moveTo(-r * 0.78f, -r * 0.20f)
                p.quadTo(-r * 0.86f, r * 0.28f, -r * 0.66f, r * 0.66f)
            }
            HairGuideStyle.PONYTAIL -> {
                p.moveTo(-r * 0.92f, r * 0.28f)
                p.cubicTo(-r * 1.12f, -r * 0.48f, -r * 0.82f, -r * 1.18f, 0f, -r * 1.16f)
                p.cubicTo(r * 0.82f, -r * 1.18f, r * 1.12f, -r * 0.48f, r * 0.92f, r * 0.28f)
                // Ponytail hair tie & arc
                val tie = RectF(-r * 0.18f, -r * 1.32f, r * 0.18f, -r * 1.04f)
                p.addOval(tie, Path.Direction.CW)
                p.moveTo(-r * 0.16f, -r * 1.24f)
                p.cubicTo(-r * 1.10f, -r * 1.48f, -r * 1.48f, -r * 0.42f, -r * 1.28f, r * 0.62f)
                p.cubicTo(-r * 1.06f, r * 0.06f, -r * 0.94f, -r * 0.84f, r * 0.12f, -r * 1.18f)
                // Soft wispy bangs
                p.moveTo(-r * 0.56f, -r * 0.34f)
                p.quadTo(-r * 0.26f, r * 0.02f, -r * 0.08f, r * 0.12f)
                p.moveTo(r * 0.56f, -r * 0.34f)
                p.quadTo(r * 0.26f, r * 0.02f, r * 0.08f, r * 0.12f)
            }
            HairGuideStyle.WAVY -> {
                p.moveTo(-r * 1.12f, r * 1.34f)
                p.cubicTo(-r * 1.34f, r * 0.72f, -r * 0.96f, r * 0.12f, -r * 1.14f, -r * 0.44f)
                p.cubicTo(-r * 1.08f, -r * 1.18f, r * 1.08f, -r * 1.18f, r * 1.14f, -r * 0.44f)
                p.cubicTo(r * 0.96f, r * 0.12f, r * 1.34f, r * 0.72f, r * 1.12f, r * 1.34f)
                // Layered inner wave locks
                p.moveTo(-r * 0.84f, -r * 0.26f)
                p.cubicTo(-r * 1.02f, r * 0.24f, -r * 0.68f, r * 0.62f, -r * 0.82f, r * 1.06f)
                p.moveTo(r * 0.84f, -r * 0.26f)
                p.cubicTo(r * 1.02f, r * 0.24f, r * 0.68f, r * 0.62f, r * 0.82f, r * 1.06f)
                p.moveTo(-r * 0.54f, -r * 0.30f)
                p.quadTo(-r * 0.18f, r * 0.08f, r * 0.04f, r * 0.02f)
                p.quadTo(r * 0.32f, r * 0.12f, r * 0.58f, -r * 0.22f)
            }
            HairGuideStyle.TWIN_TAILS -> {
                p.moveTo(-r * 0.96f, r * 0.46f)
                p.cubicTo(-r * 1.10f, -r * 0.46f, -r * 0.88f, -r * 1.16f, 0f, -r * 1.16f)
                p.cubicTo(r * 0.88f, -r * 1.16f, r * 1.10f, -r * 0.46f, r * 0.96f, r * 0.46f)
                // Left twin tail
                p.addCircle(-r * 0.96f, -r * 0.58f, r * 0.16f, Path.Direction.CW)
                p.moveTo(-r * 1.06f, -r * 0.66f)
                p.cubicTo(-r * 1.56f, -r * 0.48f, -r * 1.52f, r * 0.72f, -r * 1.24f, r * 1.48f)
                p.cubicTo(-r * 1.02f, r * 0.84f, -r * 1.08f, r * 0.10f, -r * 0.98f, -r * 0.42f)
                // Right twin tail
                p.addCircle(r * 0.96f, -r * 0.58f, r * 0.16f, Path.Direction.CW)
                p.moveTo(r * 1.06f, -r * 0.66f)
                p.cubicTo(r * 1.56f, -r * 0.48f, r * 1.52f, r * 0.72f, r * 1.24f, r * 1.48f)
                p.cubicTo(r * 1.02f, r * 0.84f, r * 1.08f, r * 0.10f, r * 0.98f, -r * 0.42f)
                // Straight bangs
                p.moveTo(-r * 0.78f, -r * 0.08f)
                p.quadTo(0f, r * 0.12f, r * 0.78f, -r * 0.08f)
            }
            HairGuideStyle.NONE -> Unit
        }
        canvas.drawPath(p, paint)
        canvas.restore()
    }

    /**
     * Genuine local bitmap face/head detector:
     * Scans inked pixels on the artist's active sketch layer to find the head/face bounding region
     * and infer optimal center + diameter for auto-placing eyes and hair guides.
     */
    fun autoDetectFaceOnBitmap(bitmap: Bitmap): DetectedFace? {
        if (bitmap.isRecycled || bitmap.width < 32 || bitmap.height < 32) return null
        val step = max(2, max(bitmap.width, bitmap.height) / 240)
        val w = bitmap.width
        val h = bitmap.height
        val rowBuf = IntArray(w)

        var minX = w
        var maxX = -1
        var minY = h
        var maxY = -1
        var sumX = 0.0
        var sumY = 0.0
        var count = 0

        var y = 0
        while (y < h) {
            bitmap.getPixels(rowBuf, 0, w, 0, y, w, 1)
            var x = 0
            while (x < w) {
                if (Color.alpha(rowBuf[x]) >= 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    sumX += x
                    sumY += y
                    count++
                }
                x += step
            }
            y += step
        }

        if (count < 12 || maxX <= minX || maxY <= minY) return null

        val boxW = (maxX - minX).toFloat()
        val boxH = (maxY - minY).toFloat()
        // Focus on the upper head portion if a torso/full body is also sketched
        val effectiveH = if (boxH > boxW * 1.65f) boxW * 1.25f else boxH
        val cx = ((minX + maxX) * 0.5f * 0.65f + (sumX / count).toFloat() * 0.35f).coerceIn(w * 0.1f, w * 0.9f)
        val cy = (minY + effectiveH * 0.48f).coerceIn(h * 0.1f, h * 0.9f)
        val headDiameter = (min(boxW, effectiveH) * 0.96f).coerceIn(min(w, h) * 0.16f, min(w, h) * 1.05f)
        val scaleNorm = headDiameter / min(w, h).toFloat()

        return DetectedFace(
            centerXNorm = cx / w.toFloat(),
            centerYNorm = cy / h.toFloat(),
            headScaleNorm = scaleNorm,
            suggestedEyeOffsetY = 0.02f
        )
    }

    /**
     * Stamps the current character construction guide cleanly onto a raster bitmap layer.
     */
    fun stampToBitmap(target: Bitmap, cfg: CharacterGuideConfig) {
        if (!cfg.enabled || target.isRecycled) return
        val c = Canvas(target)
        drawCharacterGuide(c, target.width.toFloat(), target.height.toFloat(), cfg, showEditHandles = false)
    }

    fun isPointNearResizeHandle(
        canvasX: Float,
        canvasY: Float,
        cfg: CharacterGuideConfig,
        canvasW: Float,
        canvasH: Float,
        hitRadius: Float
    ): Boolean {
        if (!cfg.enabled || !cfg.editModeOnCanvas || cfg.locked) return false
        val (hx, hy) = resizeHandlePoint(cfg, canvasW, canvasH)
        return hypot(canvasX - hx, canvasY - hy) <= hitRadius
    }
}
