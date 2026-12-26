package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.AnatomyCatalog
import com.example.model.BodyGender
import com.example.model.BodyJoints
import com.example.model.CharacterGuideConfig
import com.example.model.EyeGuideStyle
import com.example.model.FaceGuideStyle
import com.example.model.HairGuideStyle
import com.example.model.JointPt
import com.example.model.TutorialCategory
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * SFW Artist-Mannequin & Loomis-method Tutorial Renderer.
 * Draws clean step-by-step (1..4) construction guides for:
 * - 20 Boy & Girl full-body mannequin poses
 * - 6 Face structure angles
 * - 8 Anime/manga eye styles
 * - 6 Nose constructions
 * - 8 Mouth expressions
 * - 7 Hair flow styles
 */
object AnatomyTutorialEngine {

    data class AutoAlignTransform(
        val offsetXNorm: Float,
        val offsetYNorm: Float,
        val scale: Float
    )

    fun drawTutorialGuide(
        canvas: Canvas,
        width: Float,
        height: Float,
        category: TutorialCategory,
        presetIndex: Int,
        gender: BodyGender,
        step: Int, // 1..4
        opacity: Float = 0.85f,
        offsetXNorm: Float = 0f,
        offsetYNorm: Float = 0f,
        scale: Float = 1f,
        flipH: Boolean = false,
        colorArgb: Int = Color.parseColor("#2589D8")
    ) {
        val clampedStep = step.coerceIn(1, 4)
        val alphaMain = (opacity.coerceIn(0.08f, 1f) * 255f).toInt()
        val alphaSoft = (opacity.coerceIn(0.08f, 1f) * 140f).toInt()
        val baseStroke = max(2.2f, min(width, height) * 0.0046f)

        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = alphaMain
            style = Paint.Style.STROKE
            strokeWidth = baseStroke * 1.15f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val thickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = alphaMain
            style = Paint.Style.STROKE
            strokeWidth = baseStroke * 1.85f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = alphaSoft
            style = Paint.Style.STROKE
            strokeWidth = baseStroke * 0.85f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7C6AF6")
            alpha = alphaSoft
            style = Paint.Style.STROKE
            strokeWidth = baseStroke * 0.8f
            pathEffect = DashPathEffect(floatArrayOf(baseStroke * 4f, baseStroke * 3f), 0f)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E85670")
            alpha = (alphaMain * 0.9f).toInt()
            style = Paint.Style.STROKE
            strokeWidth = baseStroke * 1.05f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillTintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = (opacity.coerceIn(0.08f, 1f) * 26f).toInt()
            style = Paint.Style.FILL
        }

        canvas.save()
        canvas.translate(width * (0.5f + offsetXNorm), height * (0.5f + offsetYNorm))
        canvas.scale(if (flipH) -scale else scale, scale)
        canvas.translate(-width * 0.5f, -height * 0.5f)

        when (category) {
            TutorialCategory.BODY -> drawBodyTutorial(
                canvas, width, height, presetIndex, gender, clampedStep,
                mainPaint, thickPaint, softPaint, dashPaint, accentPaint, fillTintPaint
            )
            TutorialCategory.FACE -> drawFaceTutorial(
                canvas, width, height, presetIndex, clampedStep,
                mainPaint, softPaint, dashPaint, accentPaint
            )
            TutorialCategory.EYES -> drawEyeTutorial(
                canvas, width, height, presetIndex, clampedStep,
                mainPaint, thickPaint, softPaint, dashPaint, accentPaint, fillTintPaint
            )
            TutorialCategory.NOSE -> drawNoseTutorial(
                canvas, width, height, presetIndex, clampedStep,
                mainPaint, thickPaint, softPaint, dashPaint, accentPaint, fillTintPaint
            )
            TutorialCategory.MOUTH -> drawMouthTutorial(
                canvas, width, height, presetIndex, clampedStep,
                mainPaint, thickPaint, softPaint, dashPaint, accentPaint, fillTintPaint
            )
            TutorialCategory.HAIR -> drawHairTutorial(
                canvas, width, height, presetIndex, clampedStep,
                mainPaint, thickPaint, softPaint, dashPaint, accentPaint
            )
        }

        canvas.restore()
    }

    // ─── 1. BODY MANNEQUIN (20 POSES × GIRL / BOY PROPORTIONS) ───
    private fun drawBodyTutorial(
        canvas: Canvas,
        w: Float,
        h: Float,
        poseIndex: Int,
        gender: BodyGender,
        step: Int,
        main: Paint,
        thick: Paint,
        soft: Paint,
        dash: Paint,
        accent: Paint,
        fillTint: Paint
    ) {
        val pose = AnatomyCatalog.bodyPoses[poseIndex.coerceIn(0, AnatomyCatalog.bodyPoses.lastIndex)]
        val j = pose.joints
        val unit = min(w, h)
        val isBoy = gender == BodyGender.BOY

        // Scale joints centered neatly inside the sheet (keeps full body comfortably padded)
        val scaleY = h * 0.90f
        val scaleX = min(w * 0.88f, scaleY * 0.78f)
        val offX = (w - scaleX) * 0.5f
        val offY = (h - scaleY) * 0.5f
        fun px(pt: JointPt) = offX + pt.x * scaleX
        fun py(pt: JointPt) = offY + pt.y * scaleY

        // Gender-aware shoulder/hip adjustment while preserving pose mechanics
        val shoulderMidX = (px(j.lShoulder) + px(j.rShoulder)) * 0.5f
        val shoulderSpread = if (isBoy) 1.12f else 0.92f
        val hipMidX = (px(j.lHip) + px(j.rHip)) * 0.5f
        val hipSpread = if (isBoy) 0.94f else 1.10f

        val lSx = shoulderMidX + (px(j.lShoulder) - shoulderMidX) * shoulderSpread
        val lSy = py(j.lShoulder)
        val rSx = shoulderMidX + (px(j.rShoulder) - shoulderMidX) * shoulderSpread
        val rSy = py(j.rShoulder)

        val lHx = hipMidX + (px(j.lHip) - hipMidX) * hipSpread
        val lHy = py(j.lHip)
        val rHx = hipMidX + (px(j.rHip) - hipMidX) * hipSpread
        val rHy = py(j.rHip)

        val headX = px(j.head)
        val headY = py(j.head)
        val neckX = px(j.neck)
        val neckY = py(j.neck)
        val chestX = px(j.chest)
        val chestY = py(j.chest)
        val waistX = px(j.waist)
        val waistY = py(j.waist)
        val lEx = px(j.lElbow); val lEy = py(j.lElbow)
        val rEx = px(j.rElbow); val rEy = py(j.rElbow)
        val lHdx = px(j.lHand); val lHdy = py(j.lHand)
        val rHdx = px(j.rHand); val rHdy = py(j.rHand)
        val lKx = px(j.lKnee); val lKy = py(j.lKnee)
        val rKx = px(j.rKnee); val rKy = py(j.rKnee)
        val lFx = px(j.lFoot); val lFy = py(j.lFoot)
        val rFx = px(j.rFoot); val rFy = py(j.rFoot)

        val headR = unit * (if (isBoy) 0.068f else 0.065f)
        val neckW = headR * (if (isBoy) 0.34f else 0.27f)
        val waistHalfW = headR * (if (isBoy) 0.88f else 0.68f)
        val jointR = headR * 0.22f

        // Subtle head-proportion ruler ticks along left margin
        if (step >= 1) {
            val rx = offX + scaleX * 0.04f
            canvas.drawLine(rx, offY + scaleY * 0.06f, rx, offY + scaleY * 0.92f, dash)
            for (k in 0..7) {
                val ty = offY + scaleY * (0.06f + k * 0.122f)
                canvas.drawLine(rx - 6f, ty, rx + 6f, ty, soft)
            }
        }

        // Line of action curve (spine flow)
        val actionLine = Path().apply {
            moveTo(headX, headY - headR * 1.1f)
            quadTo(chestX, chestY, (lHx + rHx) * 0.5f, (lHy + rHy) * 0.5f + headR * 0.25f)
        }
        canvas.drawPath(actionLine, dash)

        // STEP 1: Head oval + facial cross + stick skeleton
        val headPaint = if (step == 1) main else if (step == 4) thick else soft
        canvas.save()
        canvas.translate(headX, headY)
        canvas.rotate(j.headTiltDeg)
        val headOval = RectF(-headR * 0.82f, -headR * 1.05f, headR * 0.82f, headR * 1.05f)
        if (step >= 2) canvas.drawOval(headOval, fillTint)
        canvas.drawOval(headOval, headPaint)
        canvas.drawLine(0f, -headR * 1.0f, 0f, headR * 1.02f, dash)
        canvas.drawLine(-headR * 0.78f, headR * 0.08f, headR * 0.78f, headR * 0.08f, dash)
        canvas.restore()

        if (step == 1) {
            // Clean stick figure + shoulder/hip bars
            canvas.drawLine(neckX, neckY, chestX, chestY, main)
            canvas.drawLine(chestX, chestY, waistX, waistY, main)
            canvas.drawLine(waistX, waistY, hipMidX, (lHy + rHy) * 0.5f, main)
            canvas.drawLine(lSx, lSy, rSx, rSy, accent)
            canvas.drawLine(lHx, lHy, rHx, rHy, accent)
            // Arms & legs
            canvas.drawLine(lSx, lSy, lEx, lEy, main)
            canvas.drawLine(lEx, lEy, lHdx, lHdy, main)
            canvas.drawLine(rSx, rSy, rEx, rEy, main)
            canvas.drawLine(rEx, rEy, rHdx, rHdy, main)
            canvas.drawLine(lHx, lHy, lKx, lKy, main)
            canvas.drawLine(lKx, lKy, lFx, lFy, main)
            canvas.drawLine(rHx, rHy, rKx, rKy, main)
            canvas.drawLine(rKx, rKy, rFx, rFy, main)
            listOf(
                lSx to lSy, rSx to rSy, lEx to lEy, rEx to rEy,
                lHx to lHy, rHx to rHy, lKx to lKy, rKx to rKy
            ).forEach { (x, y) -> canvas.drawCircle(x, y, jointR * 0.85f, accent) }
            return
        }

        // STEP 2+: Ribcage wedge + Pelvis block + Centerline + Joint spheres
        val torsoFill = Path().apply {
            val lW = waistX - waistHalfW
            val rW = waistX + waistHalfW
            moveTo(lSx, lSy)
            lineTo(rSx, rSy)
            quadTo(rW + headR * 0.12f, chestY + (waistY - chestY) * 0.45f, rW, waistY)
            quadTo(rHx + headR * 0.14f, (waistY + rHy) * 0.5f, rHx, rHy + headR * 0.12f)
            quadTo(hipMidX, (lHy + rHy) * 0.5f + headR * 0.36f, lHx, lHy + headR * 0.12f)
            quadTo(lHx - headR * 0.14f, (waistY + lHy) * 0.5f, lW, waistY)
            quadTo(lW - headR * 0.12f, chestY + (waistY - chestY) * 0.45f, lSx, lSy)
            close()
        }
        canvas.drawPath(torsoFill, fillTint)
        canvas.drawPath(torsoFill, if (step == 4) thick else main)

        // Ribcage & pelvis internal construction ovals for Steps 2 & 3
        if (step in 2..3) {
            val ribR = hypot(rSx - lSx, rSy - lSy) * 0.44f
            canvas.drawOval(RectF(chestX - ribR, chestY - ribR * 0.72f, chestX + ribR, chestY + ribR * 0.88f), soft)
            val pelW = hypot(rHx - lHx, rHy - lHy) * 0.58f
            canvas.drawOval(RectF(hipMidX - pelW, (lHy + rHy) * 0.5f - pelW * 0.45f, hipMidX + pelW, (lHy + rHy) * 0.5f + pelW * 0.55f), soft)
            // Subtle collarbone & waist curve
            canvas.drawLine(lSx, lSy, neckX, neckY + headR * 0.25f, soft)
            canvas.drawLine(rSx, rSy, neckX, neckY + headR * 0.25f, soft)
            canvas.drawLine(waistX - waistHalfW, waistY, waistX + waistHalfW, waistY, dash)
        }

        // Neck cylinder
        canvas.drawLine(neckX - neckW, headY + headR * 0.85f, neckX - neckW * 1.1f, (lSy + rSy) * 0.5f, if (step == 4) thick else main)
        canvas.drawLine(neckX + neckW, headY + headR * 0.85f, neckX + neckW * 1.1f, (lSy + rSy) * 0.5f, if (step == 4) thick else main)

        // Arms (tapered capsules!)
        val upperArmW1 = headR * (if (isBoy) 0.36f else 0.28f)
        val upperArmW2 = headR * (if (isBoy) 0.28f else 0.22f)
        val foreArmW2 = headR * (if (isBoy) 0.22f else 0.17f)
        val thighW1 = headR * (if (isBoy) 0.46f else 0.45f)
        val kneeW = headR * (if (isBoy) 0.34f else 0.30f)
        val ankleW = headR * (if (isBoy) 0.22f else 0.18f)

        val limbPaint = if (step == 4) thick else main
        if (step == 2) {
            // Simple bone lines + large spheres at joints
            canvas.drawLine(lSx, lSy, lEx, lEy, main)
            canvas.drawLine(lEx, lEy, lHdx, lHdy, main)
            canvas.drawLine(rSx, rSy, rEx, rEy, main)
            canvas.drawLine(rEx, rEy, rHdx, rHdy, main)
            canvas.drawLine(lHx, lHy, lKx, lKy, main)
            canvas.drawLine(lKx, lKy, lFx, lFy, main)
            canvas.drawLine(rHx, rHy, rKx, rKy, main)
            canvas.drawLine(rKx, rKy, rFx, rFy, main)
        } else {
            // Tapered mannequin limb capsules
            drawLimbCapsule(canvas, lSx, lSy, lEx, lEy, upperArmW1, upperArmW2, limbPaint, fillTint)
            drawLimbCapsule(canvas, lEx, lEy, lHdx, lHdy, upperArmW2, foreArmW2, limbPaint, fillTint)
            drawLimbCapsule(canvas, rSx, rSy, rEx, rEy, upperArmW1, upperArmW2, limbPaint, fillTint)
            drawLimbCapsule(canvas, rEx, rEy, rHdx, rHdy, upperArmW2, foreArmW2, limbPaint, fillTint)

            drawLimbCapsule(canvas, lHx, lHy, lKx, lKy, thighW1, kneeW, limbPaint, fillTint)
            drawLimbCapsule(canvas, lKx, lKy, lFx, lFy, kneeW * 0.96f, ankleW, limbPaint, fillTint)
            drawLimbCapsule(canvas, rHx, rHy, rKx, rKy, thighW1, kneeW, limbPaint, fillTint)
            drawLimbCapsule(canvas, rKx, rKy, rFx, rFy, kneeW * 0.96f, ankleW, limbPaint, fillTint)
        }

        // Joint markers (subtle in Step 4 so artist can trace cleanly)
        val jp = if (step == 4) soft else accent
        listOf(
            lSx to lSy, rSx to rSy, lEx to lEy, rEx to rEy,
            lHx to lHy, rHx to rHy, lKx to lKy, rKx to rKy
        ).forEach { (x, y) ->
            canvas.drawCircle(x, y, jointR * (if (step == 4) 0.55f else 0.95f), jp)
        }

        // Hand mittens & feet wedges
        val handR = headR * (if (isBoy) 0.30f else 0.24f)
        canvas.drawOval(RectF(lHdx - handR * 0.8f, lHdy - handR, lHdx + handR * 0.8f, lHdy + handR), limbPaint)
        canvas.drawOval(RectF(rHdx - handR * 0.8f, rHdy - handR, rHdx + handR * 0.8f, rHdy + handR), limbPaint)
        val footW = headR * (if (isBoy) 0.44f else 0.36f)
        val footH = headR * 0.24f
        canvas.drawOval(RectF(lFx - footW, lFy - footH * 0.4f, lFx + footW * 0.65f, lFy + footH), limbPaint)
        canvas.drawOval(RectF(rFx - footW * 0.65f, rFy - footH * 0.4f, rFx + footW, rFy + footH), limbPaint)
    }

    private fun drawLimbCapsule(
        canvas: Canvas,
        x0: Float, y0: Float,
        x1: Float, y1: Float,
        w0: Float, w1: Float,
        stroke: Paint,
        fill: Paint
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        val p = Path().apply {
            moveTo(x0 + nx * w0, y0 + ny * w0)
            lineTo(x1 + nx * w1, y1 + ny * w1)
            lineTo(x1 - nx * w1, y1 - ny * w1)
            lineTo(x0 - nx * w0, y0 - ny * w0)
            close()
        }
        canvas.drawPath(p, fill)
        canvas.drawLine(x0 + nx * w0, y0 + ny * w0, x1 + nx * w1, y1 + ny * w1, stroke)
        canvas.drawLine(x0 - nx * w0, y0 - ny * w0, x1 - nx * w1, y1 - ny * w1, stroke)
    }

    // ─── 2. FACE STRUCTURE TUTORIAL (reuses CharacterGuideEngine!) ───
    private fun drawFaceTutorial(
        canvas: Canvas,
        w: Float,
        h: Float,
        presetIndex: Int,
        step: Int,
        main: Paint,
        soft: Paint,
        dash: Paint,
        accent: Paint
    ) {
        val style = FaceGuideStyle.entries[presetIndex.coerceIn(0, FaceGuideStyle.entries.lastIndex)]
        val cfg = CharacterGuideConfig(
            enabled = true,
            faceStyle = style,
            eyeStyle = if (step >= 3) {
                if (style == FaceGuideStyle.SHOJO) EyeGuideStyle.SHOJO else EyeGuideStyle.SHONEN
            } else EyeGuideStyle.NONE,
            hairStyle = HairGuideStyle.NONE,
            showFaceOutline = step >= 2,
            showConstructionLines = true,
            centerX = 0.5f,
            centerY = 0.48f,
            scale = 0.62f,
            opacity = (main.alpha / 255f).coerceIn(0.15f, 1f),
            colorArgb = main.color.toLong() and 0xFFFFFFFFL
        )
        if (step == 1) {
            val r = CharacterGuideEngine.headRadiusPx(cfg, w, h)
            val cx = w * 0.5f
            val cy = h * 0.48f
            canvas.drawCircle(cx, cy - r * 0.14f, r * 0.88f, main)
            canvas.drawLine(cx, cy - r * 1.1f, cx, cy + r * 1.15f, accent)
            canvas.drawLine(cx - r * 0.95f, cy + r * 0.16f, cx + r * 0.95f, cy + r * 0.16f, dash)
            canvas.drawLine(cx - r * 0.88f, cy - r * 0.08f, cx + r * 0.88f, cy - r * 0.08f, soft)
        } else {
            CharacterGuideEngine.drawCharacterGuide(canvas, w, h, cfg, showEditHandles = false)
            if (step >= 4) {
                val cx = w * 0.5f
                val cy = h * 0.48f
                val r = CharacterGuideEngine.headRadiusPx(cfg, w, h)
                // Clean nose tick & mouth line completion hints
                val nxOff = when (style) {
                    FaceGuideStyle.THREE_QUARTER_L -> -r * 0.22f
                    FaceGuideStyle.THREE_QUARTER_R -> r * 0.22f
                    FaceGuideStyle.SIDE_PROFILE -> r * 0.85f
                    else -> 0f
                }
                if (style != FaceGuideStyle.SIDE_PROFILE) {
                    canvas.drawLine(cx + nxOff, cy + r * 0.46f, cx + nxOff * 0.6f, cy + r * 0.56f, main)
                    val mw = r * 0.18f
                    canvas.drawLine(cx + nxOff - mw, cy + r * 0.76f, cx + nxOff + mw, cy + r * 0.76f, main)
                }
            }
        }
    }

    // ─── 3. EYES TUTORIAL (8 ZOOMED ANIME/MANGA STYLES) ───
    private fun drawEyeTutorial(
        canvas: Canvas,
        w: Float,
        h: Float,
        presetIndex: Int,
        step: Int,
        main: Paint,
        thick: Paint,
        soft: Paint,
        dash: Paint,
        accent: Paint,
        fillTint: Paint
    ) {
        val cx = w * 0.5f
        val cy = h * 0.52f
        val ew = min(w, h) * 0.58f
        val eh = ew * when (presetIndex) {
            1 -> 0.72f // Shojo large
            2 -> 0.42f // Calm narrow
            3 -> 0.76f // Cute round
            4 -> 0.48f // Fierce
            5, 6 -> 0.45f // Wink / Happy
            7 -> 0.64f // Side profile
            else -> 0.56f // Shonen sharp
        }
        val hw = ew * 0.5f
        val hh = eh * 0.5f

        canvas.save()
        canvas.translate(cx, cy)

        // Step 1: Eye socket box + center axis
        val box = RectF(-hw * 1.12f, -hh * 1.15f, hw * 1.12f, hh * 1.15f)
        canvas.drawRect(box, if (step == 1) main else dash)
        canvas.drawLine(-hw * 1.25f, 0f, hw * 1.25f, 0f, dash)
        canvas.drawLine(0f, -hh * 1.35f, 0f, hh * 1.35f, dash)
        if (step == 1) {
            canvas.drawOval(RectF(-hw * 0.42f, -hh * 0.85f, hw * 0.42f, hh * 0.85f), accent)
            canvas.restore()
            return
        }

        // Eyebrow
        val brow = Path().apply {
            val by = -hh * 1.48f
            when (presetIndex) {
                4 -> { moveTo(-hw * 1.1f, by - hh * 0.35f); quadTo(0f, by + hh * 0.12f, hw * 1.05f, by + hh * 0.45f) }
                6 -> { moveTo(-hw * 1.0f, by + hh * 0.08f); quadTo(0f, by - hh * 0.38f, hw * 1.0f, by + hh * 0.08f) }
                else -> { moveTo(-hw * 1.08f, by + hh * 0.06f); quadTo(0f, by - hh * 0.25f, hw * 1.08f, by + hh * 0.04f) }
            }
        }
        canvas.drawPath(brow, if (step >= 3) main else soft)

        // Wink or Happy closed arc
        if (presetIndex == 5 || presetIndex == 6) {
            val arc = Path().apply {
                if (presetIndex == 5) {
                    moveTo(-hw * 0.92f, hh * 0.08f)
                    quadTo(0f, hh * 0.58f, hw * 0.96f, -hh * 0.18f)
                } else {
                    moveTo(-hw * 0.92f, hh * 0.30f)
                    quadTo(0f, -hh * 0.72f, hw * 0.92f, hh * 0.30f)
                }
            }
            canvas.drawPath(arc, thick)
            if (step >= 3) {
                canvas.drawLine(-hw * 0.7f, hh * 0.22f, -hw * 0.9f, hh * 0.02f, main)
                canvas.drawLine(hw * 0.7f, hh * 0.22f, hw * 0.94f, 0f, main)
            }
            canvas.restore()
            return
        }

        // Step 2+: Bold upper lash curve
        val upper = Path().apply {
            when (presetIndex) {
                7 -> { // Side profile triangle wedge
                    moveTo(-hw * 0.45f, -hh * 0.92f)
                    quadTo(hw * 0.45f, -hh * 0.55f, hw * 0.85f, hh * 0.05f)
                    quadTo(hw * 0.45f, hh * 0.82f, -hw * 0.30f, hh * 0.88f)
                }
                4 -> {
                    moveTo(-hw * 1.04f, -hh * 0.10f)
                    cubicTo(-hw * 0.4f, -hh * 1.06f, hw * 0.55f, -hh * 0.82f, hw * 1.04f, hh * 0.22f)
                }
                2 -> {
                    moveTo(-hw * 0.96f, hh * 0.06f)
                    cubicTo(-hw * 0.4f, -hh * 0.68f, hw * 0.45f, -hh * 0.68f, hw * 0.96f, hh * 0.08f)
                }
                else -> {
                    moveTo(-hw * 1.02f, hh * 0.10f)
                    cubicTo(-hw * 0.45f, -hh * 1.18f, hw * 0.50f, -hh * 1.14f, hw * 1.02f, hh * 0.06f)
                }
            }
        }
        canvas.drawPath(upper, thick)

        // Step 3+: Iris, pupil & highlight spots
        if (step >= 3) {
            val irX = if (presetIndex == 7) hw * 0.25f else 0f
            val irW = if (presetIndex == 7) hw * 0.26f else hw * 0.44f
            val irH = hh * (if (presetIndex == 1 || presetIndex == 3) 0.90f else 0.78f)
            val iris = RectF(irX - irW, -irH, irX + irW, irH)
            canvas.drawOval(iris, fillTint)
            canvas.drawOval(iris, main)
            canvas.drawCircle(irX, 0f, irW * 0.36f, accent)
            // Primary & secondary anime shine highlights
            canvas.drawCircle(irX - irW * 0.36f, -irH * 0.34f, irW * 0.25f, main)
            canvas.drawCircle(irX + irW * 0.32f, irH * 0.32f, irW * 0.12f, soft)
        }

        // Step 4: Crease, lower lash & outer eyelash flicks
        if (step >= 4) {
            val lower = Path().apply {
                moveTo(-hw * 0.68f, hh * 0.78f)
                quadTo(0f, hh * 1.08f, hw * 0.72f, hh * 0.72f)
            }
            canvas.drawPath(lower, main)
            val crease = Path().apply {
                moveTo(-hw * 0.62f, -hh * 0.96f)
                quadTo(0f, -hh * 1.24f, hw * 0.68f, -hh * 0.90f)
            }
            canvas.drawPath(crease, soft)
            canvas.drawLine(-hw * 0.92f, hh * 0.02f, -hw * 1.18f, -hh * 0.28f, thick)
        }
        canvas.restore()
    }

    // ─── 4. NOSE TUTORIAL (6 MANGA STYLES) ───
    private fun drawNoseTutorial(
        canvas: Canvas,
        w: Float,
        h: Float,
        presetIndex: Int,
        step: Int,
        main: Paint,
        thick: Paint,
        soft: Paint,
        dash: Paint,
        accent: Paint,
        fillTint: Paint
    ) {
        val cx = w * 0.5f
        val cy = h * 0.52f
        val s = min(w, h) * 0.28f
        canvas.save()
        canvas.translate(cx, cy)

        // Step 1: Centerline + wedge prism guide
        canvas.drawLine(0f, -s * 1.35f, 0f, s * 1.15f, dash)
        canvas.drawLine(-s * 0.85f, s * 0.55f, s * 0.85f, s * 0.55f, dash)
        val wedge = Path().apply {
            moveTo(0f, -s * 1.1f)
            lineTo(s * 0.45f, s * 0.55f)
            lineTo(-s * 0.32f, s * 0.55f)
            close()
        }
        canvas.drawPath(wedge, if (step == 1) main else soft)
        if (step == 1) { canvas.restore(); return }

        // Step 2..4 shapes
        val p = Path()
        when (presetIndex) {
            0 -> { // Minimal front dot & subtle shadow tick
                canvas.drawLine(0f, -s * 0.25f, -s * 0.08f, s * 0.48f, if (step >= 3) soft else main)
                canvas.drawCircle(s * 0.02f, s * 0.55f, max(3f, s * 0.06f), thick)
                if (step >= 4) canvas.drawLine(-s * 0.20f, s * 0.62f, s * 0.08f, s * 0.72f, main)
            }
            1 -> { // 3/4 wedge
                p.moveTo(-s * 0.14f, -s * 0.95f)
                p.lineTo(s * 0.48f, s * 0.35f)
                p.quadTo(s * 0.34f, s * 0.58f, 0f, s * 0.62f)
                canvas.drawPath(p, if (step == 4) thick else main)
                if (step >= 3) {
                    val sh = Path().apply {
                        moveTo(0f, s * 0.62f)
                        lineTo(-s * 0.30f, s * 0.48f)
                        lineTo(s * 0.15f, s * 0.15f)
                        close()
                    }
                    canvas.drawPath(sh, fillTint)
                }
            }
            2 -> { // Sharp profile ridge
                p.moveTo(-s * 0.32f, -s * 1.1f)
                p.lineTo(s * 0.72f, s * 0.38f)
                p.quadTo(s * 0.52f, s * 0.64f, -s * 0.10f, s * 0.62f)
                canvas.drawPath(p, if (step == 4) thick else main)
                if (step >= 3) {
                    canvas.drawLine(s * 0.06f, s * 0.52f, s * 0.24f, s * 0.46f, accent)
                }
            }
            3 -> { // Soft button nose
                p.moveTo(-s * 0.05f, -s * 0.35f)
                p.quadTo(s * 0.32f, s * 0.32f, 0f, s * 0.58f)
                canvas.drawPath(p, if (step == 4) thick else main)
                if (step >= 3) canvas.drawOval(RectF(-s * 0.24f, s * 0.45f, s * 0.22f, s * 0.68f), fillTint)
            }
            4 -> { // Shadow triangle
                val sh = Path().apply {
                    moveTo(-s * 0.05f, -s * 0.85f)
                    lineTo(s * 0.28f, s * 0.52f)
                    lineTo(-s * 0.42f, s * 0.56f)
                    close()
                }
                canvas.drawPath(sh, fillTint)
                canvas.drawPath(sh, if (step == 4) thick else main)
            }
            else -> { // Semi-real anime
                p.moveTo(-s * 0.26f, -s * 0.95f)
                p.quadTo(-s * 0.18f, -s * 0.1f, -s * 0.34f, s * 0.45f)
                p.moveTo(s * 0.26f, -s * 0.95f)
                p.quadTo(s * 0.18f, -s * 0.1f, s * 0.34f, s * 0.45f)
                canvas.drawPath(p, soft)
                if (step >= 3) {
                    val base = Path().apply {
                        moveTo(-s * 0.55f, s * 0.56f)
                        quadTo(-s * 0.38f, s * 0.38f, -s * 0.22f, s * 0.58f)
                        quadTo(0f, s * 0.72f, s * 0.22f, s * 0.58f)
                        quadTo(s * 0.38f, s * 0.38f, s * 0.55f, s * 0.56f)
                    }
                    canvas.drawPath(base, if (step == 4) thick else main)
                }
            }
        }
        canvas.restore()
    }

    // ─── 5. MOUTH TUTORIAL (8 EXPRESSIONS) ───
    private fun drawMouthTutorial(
        canvas: Canvas,
        w: Float,
        h: Float,
        presetIndex: Int,
        step: Int,
        main: Paint,
        thick: Paint,
        soft: Paint,
        dash: Paint,
        accent: Paint,
        fillTint: Paint
    ) {
        val cx = w * 0.5f
        val cy = h * 0.52f
        val mw = min(w, h) * 0.28f
        canvas.save()
        canvas.translate(cx, cy)

        // Step 1: Mouth centerline & corner width ticks
        canvas.drawLine(-mw * 1.25f, 0f, mw * 1.25f, 0f, dash)
        canvas.drawLine(-mw, -mw * 0.28f, -mw, mw * 0.28f, accent)
        canvas.drawLine(mw, -mw * 0.28f, mw, mw * 0.28f, accent)
        if (step == 1) { canvas.restore(); return }

        val p = Path()
        when (presetIndex) {
            0 -> { // Neutral
                canvas.drawLine(-mw, 0f, mw, 0f, if (step == 4) thick else main)
            }
            1 -> { // Gentle smile
                p.moveTo(-mw, -mw * 0.08f)
                p.quadTo(0f, mw * 0.42f, mw, -mw * 0.08f)
                canvas.drawPath(p, if (step == 4) thick else main)
            }
            2 -> { // Open laugh
                p.moveTo(-mw, -mw * 0.16f)
                p.quadTo(0f, -mw * 0.02f, mw, -mw * 0.16f)
                p.cubicTo(mw * 0.85f, mw * 0.78f, -mw * 0.85f, mw * 0.78f, -mw, -mw * 0.16f)
                p.close()
                canvas.drawPath(p, fillTint)
                canvas.drawPath(p, if (step == 4) thick else main)
                if (step >= 3) {
                    canvas.drawLine(-mw * 0.82f, mw * 0.02f, mw * 0.82f, mw * 0.02f, soft)
                    val tongue = Path().apply {
                        moveTo(-mw * 0.48f, mw * 0.48f)
                        quadTo(0f, mw * 0.22f, mw * 0.48f, mw * 0.48f)
                    }
                    canvas.drawPath(tongue, accent)
                }
            }
            3 -> { // Smirk
                p.moveTo(-mw * 0.85f, mw * 0.10f)
                p.quadTo(mw * 0.20f, mw * 0.16f, mw * 1.02f, -mw * 0.28f)
                canvas.drawPath(p, if (step == 4) thick else main)
            }
            4 -> { // Angry shout
                p.moveTo(-mw, mw * 0.18f)
                p.quadTo(0f, -mw * 0.42f, mw, mw * 0.18f)
                p.lineTo(mw * 0.82f, mw * 0.62f)
                p.quadTo(0f, mw * 0.36f, -mw * 0.82f, mw * 0.62f)
                p.close()
                canvas.drawPath(p, fillTint)
                canvas.drawPath(p, if (step == 4) thick else main)
            }
            5 -> { // Surprised O
                val oval = RectF(-mw * 0.42f, -mw * 0.48f, mw * 0.42f, mw * 0.56f)
                canvas.drawOval(oval, fillTint)
                canvas.drawOval(oval, if (step == 4) thick else main)
            }
            6 -> { // Sad frown
                p.moveTo(-mw * 0.92f, mw * 0.22f)
                p.quadTo(0f, -mw * 0.28f, mw * 0.92f, mw * 0.22f)
                canvas.drawPath(p, if (step == 4) thick else main)
            }
            else -> { // Side profile lip notch
                p.moveTo(mw * 0.35f, -mw * 0.45f)
                p.quadTo(mw * 0.72f, -mw * 0.15f, mw * 0.42f, -mw * 0.02f)
                p.quadTo(mw * 0.68f, mw * 0.18f, mw * 0.30f, mw * 0.35f)
                p.quadTo(mw * 0.52f, mw * 0.65f, mw * 0.10f, mw * 0.78f)
                canvas.drawLine(-mw * 0.2f, -mw * 0.02f, mw * 0.42f, -mw * 0.02f, soft)
                canvas.drawPath(p, if (step == 4) thick else main)
            }
        }
        // Step 4: lower lip shadow dash
        if (step >= 4 && presetIndex != 7) {
            canvas.drawLine(-mw * 0.26f, mw * (if (presetIndex == 2 || presetIndex == 4) 0.78f else 0.42f), mw * 0.26f, mw * (if (presetIndex == 2 || presetIndex == 4) 0.78f else 0.42f), soft)
        }
        canvas.restore()
    }

    // ─── 6. HAIR FLOW TUTORIAL (7 STYLES) ───
    private fun drawHairTutorial(
        canvas: Canvas,
        w: Float,
        h: Float,
        presetIndex: Int,
        step: Int,
        main: Paint,
        thick: Paint,
        soft: Paint,
        dash: Paint,
        accent: Paint
    ) {
        val style = HairGuideStyle.entries[(presetIndex + 1).coerceIn(1, HairGuideStyle.entries.lastIndex)]
        val cx = w * 0.5f
        val cy = h * 0.50f
        val r = min(w, h) * 0.28f

        // Base head cranium + jaw faint guide
        val headCfg = CharacterGuideConfig(
            enabled = true,
            faceStyle = FaceGuideStyle.SHOJO,
            eyeStyle = EyeGuideStyle.NONE,
            hairStyle = if (step >= 3) style else HairGuideStyle.NONE,
            showFaceOutline = true,
            showConstructionLines = step <= 2,
            centerX = 0.5f,
            centerY = 0.50f,
            scale = 0.56f,
            opacity = ((if (step >= 3) main.alpha else soft.alpha) / 255f).coerceIn(0.15f, 1f),
            colorArgb = main.color.toLong() and 0xFFFFFFFFL
        )
        CharacterGuideEngine.drawCharacterGuide(canvas, w, h, headCfg, showEditHandles = false)

        // Step 1: Crown whorl origin dot
        val whorlX = cx
        val whorlY = cy - r * 0.76f
        if (step <= 2) {
            canvas.drawCircle(whorlX, whorlY, max(7f, r * 0.09f), accent)
            canvas.drawCircle(whorlX, whorlY, max(16f, r * 0.18f), dash)
        }
        // Step 2: Sweeping flow arrows radiating from crown
        if (step == 2) {
            listOf(-0.85f, -0.45f, 0f, 0.45f, 0.85f).forEach { dir ->
                val arrow = Path().apply {
                    moveTo(whorlX, whorlY)
                    quadTo(cx + dir * r * 0.9f, cy - r * 0.15f, cx + dir * r * 1.15f, cy + r * 0.65f)
                }
                canvas.drawPath(arrow, thick)
            }
        }
    }

    /**
     * Local pixel scanner to auto-fit any anatomy/face/feature guide directly onto the user's sketch!
     */
    fun autoDetectSketchTransform(bitmap: Bitmap): AutoAlignTransform? {
        if (bitmap.isRecycled || bitmap.width < 32 || bitmap.height < 32) return null
        val step = max(2, max(bitmap.width, bitmap.height) / 200)
        val w = bitmap.width
        val h = bitmap.height
        val rowBuf = IntArray(w)
        var minX = w; var maxX = -1
        var minY = h; var maxY = -1
        var count = 0
        var y = 0
        while (y < h) {
            bitmap.getPixels(rowBuf, 0, w, 0, y, w, 1)
            var x = 0
            while (x < w) {
                if (Color.alpha(rowBuf[x]) >= 22) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    count++
                }
                x += step
            }
            y += step
        }
        if (count < 16 || maxX <= minX || maxY <= minY) return null
        val cx = (minX + maxX) * 0.5f / w.toFloat()
        val cy = (minY + maxY) * 0.5f / h.toFloat()
        val span = max((maxX - minX) / w.toFloat(), (maxY - minY) / h.toFloat())
        val targetScale = (span / 0.72f).coerceIn(0.45f, 1.85f)
        return AutoAlignTransform(
            offsetXNorm = (cx - 0.5f).coerceIn(-0.35f, 0.35f),
            offsetYNorm = (cy - 0.5f).coerceIn(-0.35f, 0.35f),
            scale = targetScale
        )
    }

    /** Renders a crisp preview thumbnail for Home UI H-Section cards. */
    fun renderThumbnail(
        category: TutorialCategory,
        presetIndex: Int,
        gender: BodyGender,
        widthPx: Int = 180,
        heightPx: Int = 220,
        accentColor: Int = Color.parseColor("#2EC5E6")
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#181B25"))
        drawTutorialGuide(
            canvas = c,
            width = widthPx.toFloat(),
            height = heightPx.toFloat(),
            category = category,
            presetIndex = presetIndex,
            gender = gender,
            step = 4,
            opacity = 0.95f,
            colorArgb = accentColor
        )
        return bmp
    }
}
