package com.honeysgambit.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.sin

/**
 * Procedural 2D vector character rig used as the offline-safe fallback renderer.
 * Each drawing group corresponds to a named rig layer/bone group. Motion is deliberately
 * restrained: the character silhouettes remain dignified and the face covering never opens.
 */
internal fun DrawScope.drawStoryCharacterRigs(background: StoryBackground, phase: Float) {
    val w = size.width
    val h = size.height
    val t = phase * (2f * Math.PI.toFloat())
    if (background == StoryBackground.HONEYCOMB) {
        drawTitleSilhouettes(w, h, t)
        return
    }
    val gentlemanDrift = if (background == StoryBackground.HOSTEL_CHESS) sin(t * .45f) * w * .012f else 0f
    val herDrift = if (background == StoryBackground.RAIN_CORRIDOR || background == StoryBackground.CALENDAR_COURTYARD)
        sin(t * .42f) * w * .035f else 0f
    drawGentleman(w * .34f + gentlemanDrift, h * .82f, h * .52f, background, t)
    drawHer(w * .69f + herDrift, h * .82f, h * .52f, background, t)
}

private fun DrawScope.drawTitleSilhouettes(w: Float, h: Float, phase: Float) {
    val glow = .42f + .12f * sin(phase)
    val gold = Color(0xFFF2A93B).copy(alpha = glow)
    val base = h * .82f
    val scale = h * .52f
    val gx = w * .37f
    val hx = w * .66f
    drawCircle(gold, scale * .075f, Offset(gx, base - scale * .83f))
    val gentleman = Path().apply {
        moveTo(gx - scale * .12f, base - scale * .68f)
        lineTo(gx + scale * .12f, base - scale * .68f)
        lineTo(gx + scale * .09f, base - scale * .34f)
        lineTo(gx - scale * .09f, base - scale * .34f)
        close()
    }
    drawPath(gentleman, gold)
    drawLine(gold, Offset(gx - scale * .055f, base - scale * .34f), Offset(gx - scale * .06f, base), scale * .055f, cap = StrokeCap.Round)
    drawLine(gold, Offset(gx + scale * .055f, base - scale * .34f), Offset(gx + scale * .06f, base), scale * .055f, cap = StrokeCap.Round)
    drawCircle(gold, scale * .078f, Offset(hx, base - scale * .84f))
    val abaya = Path().apply {
        moveTo(hx - scale * .08f, base - scale * .69f)
        cubicTo(hx - scale * .22f, base - scale * .48f, hx - scale * .22f, base - scale * .12f, hx - scale * .26f, base)
        cubicTo(hx - scale * .08f, base + scale * .015f, hx + scale * .16f, base + scale * .01f, hx + scale * .24f, base)
        cubicTo(hx + scale * .20f, base - scale * .18f, hx + scale * .17f, base - scale * .50f, hx + scale * .08f, base - scale * .69f)
        close()
    }
    drawPath(abaya, gold)
}

private fun DrawScope.drawGentleman(cx: Float, floor: Float, height: Float, scene: StoryBackground, phase: Float) {
    val suit = Color(0xFF2E2A28)
    val suitShade = Color(0xFF211E1D)
    val skin = Color(0xFF925D3D)
    val hair = Color(0xFF1C1410)
    val cream = Color(0xFFFFF6E5)
    val honey = Color(0xFFE08E1B)
    val gold = Color(0xFFD7A64D).copy(alpha = .62f + .38f * kotlin.math.abs(sin(phase * .7f)))
    val headR = height * .075f
    val head = Offset(cx, floor - height * .83f)
    val shoulderY = floor - height * .68f
    val waistY = floor - height * .36f
    val armReach = when (scene) {
        StoryBackground.CHALLENGE -> -.10f
        StoryBackground.GAMBIT_BOARD -> 0f
        StoryBackground.CALENDAR_COURTYARD -> -.035f
        else -> 0f
    }
    val rightHandX = cx + height * (.18f + armReach)
    val halfWave = if (scene == StoryBackground.CALENDAR_COURTYARD) maxOf(0f, sin(phase * 6.28318f)) * height * .075f else 0f
    val rightHandY = if (scene == StoryBackground.GAMBIT_BOARD) floor - height * .42f else shoulderY + height * .19f - halfWave
    val tieSway = if (scene == StoryBackground.RAIN_CORRIDOR || scene == StoryBackground.CALENDAR_COURTYARD) 0f else sin(phase) * height * .006f

    // Legs: crisp tailored trousers, never rumpled.
    drawLine(suitShade, Offset(cx - height * .035f, waistY), Offset(cx - height * .045f, floor - height * .035f), height * .075f, cap = StrokeCap.Round)
    drawLine(suit, Offset(cx + height * .035f, waistY), Offset(cx + height * .052f, floor - height * .035f), height * .075f, cap = StrokeCap.Round)
    drawRoundRect(Color(0xFF171514), Offset(cx - height * .095f, floor - height * .045f),
        Size(height * .105f, height * .035f), androidx.compose.ui.geometry.CornerRadius(height * .014f))
    drawRoundRect(Color(0xFF171514), Offset(cx + height * .005f, floor - height * .045f),
        Size(height * .105f, height * .035f), androidx.compose.ui.geometry.CornerRadius(height * .014f))

    // Jacket silhouette and waistcoat.
    val jacket = Path().apply {
        moveTo(cx - height * .12f, shoulderY)
        cubicTo(cx - height * .09f, shoulderY - height * .045f, cx - height * .045f, shoulderY - height * .05f, cx, shoulderY - height * .045f)
        cubicTo(cx + height * .055f, shoulderY - height * .05f, cx + height * .10f, shoulderY - height * .035f, cx + height * .12f, shoulderY)
        lineTo(cx + height * .095f, waistY)
        lineTo(cx + height * .08f, waistY + height * .025f)
        lineTo(cx - height * .08f, waistY + height * .025f)
        lineTo(cx - height * .095f, waistY)
        close()
    }
    drawPath(jacket, suit)
    val waistcoat = Path().apply {
        moveTo(cx - height * .058f, shoulderY + height * .012f)
        lineTo(cx + height * .058f, shoulderY + height * .012f)
        lineTo(cx + height * .046f, waistY)
        lineTo(cx - height * .046f, waistY)
        close()
    }
    drawPath(waistcoat, suitShade)

    // Cream shirt, clean collar and honey tie.
    val shirt = Path().apply {
        moveTo(cx - height * .045f, shoulderY + height * .006f)
        lineTo(cx + height * .045f, shoulderY + height * .006f)
        lineTo(cx + height * .018f, waistY - height * .01f)
        lineTo(cx - height * .018f, waistY - height * .01f)
        close()
    }
    drawPath(shirt, cream)
    val leftLapel = Path().apply {
        moveTo(cx - height * .105f, shoulderY + height * .005f)
        lineTo(cx - height * .045f, shoulderY + height * .015f)
        lineTo(cx - height * .012f, waistY - height * .01f)
        lineTo(cx - height * .075f, shoulderY + height * .13f)
        close()
    }
    val rightLapel = Path().apply {
        moveTo(cx + height * .105f, shoulderY + height * .005f)
        lineTo(cx + height * .045f, shoulderY + height * .015f)
        lineTo(cx + height * .012f, waistY - height * .01f)
        lineTo(cx + height * .075f, shoulderY + height * .13f)
        close()
    }
    drawPath(leftLapel, suitShade)
    drawPath(rightLapel, suitShade)
    drawLine(honey, Offset(cx, shoulderY + height * .045f), Offset(cx + tieSway, waistY - height * .015f), height * .018f, cap = StrokeCap.Round)
    drawCircle(gold, height * .014f, Offset(cx, shoulderY + height * .025f))
    drawCircle(gold, height * .006f, Offset(cx - height * .055f, waistY - height * .045f))
    val chain = Path().apply {
        moveTo(cx - height * .052f, waistY - height * .04f)
        cubicTo(cx - height * .025f, waistY + height * .015f, cx + height * .025f, waistY + height * .015f, cx + height * .04f, waistY - height * .035f)
    }
    drawPath(chain, gold, style = Stroke(width = height * .005f))

    // Articulated arm chains: shoulder → elbow → wrist → hand.
    val leftShoulder = Offset(cx - height * .105f, shoulderY + height * .025f)
    val leftElbow = Offset(cx - height * .145f, shoulderY + height * .12f)
    val leftWrist = Offset(cx - height * .13f, shoulderY + height * .20f)
    drawLine(suit, leftShoulder, leftElbow, height * .055f, cap = StrokeCap.Round)
    drawLine(suit, leftElbow, leftWrist, height * .052f, cap = StrokeCap.Round)
    drawCircle(suitShade, height * .027f, leftElbow)
    drawCircle(skin, height * .026f, Offset(leftWrist.x, leftWrist.y + height * .015f))

    val rightShoulder = Offset(cx + height * .105f, shoulderY + height * .025f)
    val rightElbow = when (scene) {
        StoryBackground.GAMBIT_BOARD -> Offset(cx + height * .12f, shoulderY + height * .13f)
        StoryBackground.CHALLENGE -> Offset(cx + height * .15f, shoulderY + height * .11f)
        else -> Offset(cx + height * .14f, shoulderY + height * .12f)
    }
    drawLine(suit, rightShoulder, rightElbow, height * .055f, cap = StrokeCap.Round)
    drawLine(suit, rightElbow, Offset(rightHandX, rightHandY), height * .052f, cap = StrokeCap.Round)
    drawCircle(suitShade, height * .027f, rightElbow)
    drawCircle(skin, height * .026f, Offset(rightHandX, rightHandY))
    drawCircle(gold, height * .009f, Offset(rightHandX - height * .028f, rightHandY - height * .018f))
    drawCircle(gold, height * .006f, Offset(leftWrist.x, leftWrist.y - height * .018f))

    // Head, tight army cut and composed expression.
    drawRoundRect(skin, Offset(cx - height * .025f, head.y + headR * .72f),
        Size(height * .05f, height * .07f), androidx.compose.ui.geometry.CornerRadius(height * .012f))
    drawCircle(skin, headR, head)
    drawOval(hair, Offset(head.x - headR * 1.02f, head.y - headR * .92f),
        Size(headR * 2.04f, headR * .84f))
    drawLine(Color(0xFF2C1D17), Offset(head.x - headR * .68f, head.y - headR * .48f),
        Offset(head.x + headR * .68f, head.y - headR * .48f), height * .006f)
    drawCircle(Color(0xFF2B1B14), height * .006f, Offset(head.x + headR * .32f, head.y + headR * .08f))

    if (scene == StoryBackground.RAIN_CORRIDOR) {
        drawOval(Color(0x553B4655), Offset(cx - height * .12f, shoulderY - height * .015f),
            Size(height * .24f, height * .075f))
    }
}

private fun DrawScope.drawHer(cx: Float, floor: Float, height: Float, scene: StoryBackground, phase: Float) {
    val abaya = Color(0xFF0E0C0B)
    val sheen = Color(0xFF2A2422)
    val skin = Color(0xFF8C5A3B)
    val iris = Color(0xFF6B4A2E)
    val gold = Color(0xFFD7A64D)
    val headR = height * .078f
    val head = Offset(cx, floor - height * .84f)
    val shoulderY = floor - height * .69f
    val hemY = floor - height * .015f
    val seated = scene == StoryBackground.HOSTEL_CHESS
    val clothMotion = if (scene == StoryBackground.RAIN_CORRIDOR || scene == StoryBackground.CALENDAR_COURTYARD) .7f else 1f
    val clothSettle = if (scene == StoryBackground.CHECKMATE) .22f else 1f
    val flowBack = sin(phase * clothMotion) * height * .018f * clothSettle
    val flowFront = sin(phase * clothMotion - .38f) * height * .013f * clothSettle
    val flowFold = sin(phase * clothMotion - .72f) * height * .008f * clothSettle
    val tilt = if (scene == StoryBackground.CHALLENGE) -3f else if (scene == StoryBackground.CHECKMATE) 2f else 0f

    // Head covering and niqab: only the eye window is visible.
    rotate(tilt, pivot = head) {
        drawCircle(abaya, headR * 1.13f, head)
        drawOval(Color(0xFF151211), Offset(head.x - headR * .96f, head.y - headR * .98f),
            Size(headR * 1.92f, headR * 1.88f))
        val eyeY = head.y + headR * .10f
        val eyeWidth = headR * .58f
        val expressionOpen = when (scene) {
            StoryBackground.GAMBIT_BOARD -> 1.18f
            StoryBackground.HOSTEL_CHESS -> 1.10f
            StoryBackground.CHALLENGE -> .88f
            StoryBackground.CHECKMATE, StoryBackground.HONEYCOMB -> .92f
            else -> 1f
        }
        val blinkScale = if (sin(phase * .25f) > .96f) .08f else 1f
        val eyeOpen = expressionOpen * blinkScale
        for (side in listOf(-1f, 1f)) {
            val ex = head.x + side * headR * .43f
            val eye = Path().apply {
                moveTo(ex - eyeWidth * .52f, eyeY)
                quadraticTo(ex, eyeY - headR * .19f * eyeOpen, ex + eyeWidth * .52f, eyeY)
                quadraticTo(ex, eyeY + headR * .10f, ex - eyeWidth * .52f, eyeY)
                close()
            }
            drawPath(eye, Color(0xFFFFE9D1))
            drawCircle(iris, headR * .095f, Offset(ex, eyeY - headR * .005f))
            drawCircle(Color(0xFF20150F), headR * .047f, Offset(ex, eyeY))
            drawCircle(Color(0xFFFFF8E8), headR * .025f, Offset(ex - headR * .025f, eyeY - headR * .035f))
            drawLine(Color(0xFF211A17), Offset(ex - eyeWidth * .55f, eyeY - headR * .045f),
                Offset(ex + eyeWidth * .55f, eyeY - headR * .045f), height * .004f)
        }
    }
    // The niqab remains opaque below the eye line. No mouth is ever drawn.

    // Three overlapping abaya cloth panels with offset hems and independent folds.
    if (seated) {
        val pooled = Path().apply {
            moveTo(cx - height * .08f, shoulderY)
            cubicTo(cx - height * .18f, floor - height * .30f, cx - height * .34f, floor - height * .12f, cx - height * .36f, hemY)
            cubicTo(cx - height * .12f, hemY + height * .025f, cx + height * .18f, hemY + height * .02f, cx + height * .34f, hemY)
            cubicTo(cx + height * .31f, floor - height * .15f, cx + height * .15f, floor - height * .28f, cx + height * .08f, shoulderY)
            close()
        }
        drawPath(pooled, abaya)
        val seatedFront = Path().apply {
            moveTo(cx - height * .06f, shoulderY + height * .03f)
            cubicTo(cx - height * .16f, floor - height * .22f, cx - height * .17f, floor - height * .08f, cx - height * .20f, hemY)
            cubicTo(cx - height * .03f, hemY + height * .012f, cx + height * .12f, hemY + height * .01f, cx + height * .21f, hemY)
            cubicTo(cx + height * .16f, floor - height * .10f, cx + height * .13f, floor - height * .23f, cx + height * .06f, shoulderY + height * .03f)
            close()
        }
        drawPath(seatedFront, Color(0xFF141110))
        drawPath(seatedFront, sheen.copy(alpha = .42f), style = Stroke(width = height * .006f))
    } else {
        val backLayer = Path().apply {
            moveTo(cx - height * .075f, shoulderY)
            cubicTo(cx - height * .22f, shoulderY + height * .13f, cx - height * .19f + flowBack, floor - height * .12f, cx - height * .22f + flowBack, hemY)
            cubicTo(cx - height * .06f, hemY + height * .012f, cx + height * .15f, hemY + height * .01f, cx + height * .23f + flowBack, hemY)
            cubicTo(cx + height * .19f + flowBack, floor - height * .13f, cx + height * .18f, shoulderY + height * .12f, cx + height * .075f, shoulderY)
            close()
        }
        val frontLayer = Path().apply {
            moveTo(cx - height * .065f, shoulderY + height * .01f)
            cubicTo(cx - height * .14f, shoulderY + height * .17f, cx - height * .12f - flowFront, floor - height * .10f, cx - height * .14f - flowFront, hemY)
            cubicTo(cx - height * .025f, hemY + height * .02f, cx + height * .09f, hemY + height * .015f, cx + height * .14f - flowFront, hemY)
            cubicTo(cx + height * .11f - flowFront, floor - height * .11f, cx + height * .14f, shoulderY + height * .17f, cx + height * .065f, shoulderY + height * .01f)
            close()
        }
        drawPath(backLayer, abaya)
        drawPath(frontLayer, Color(0xFF141110))
        drawPath(frontLayer, sheen.copy(alpha = .55f), style = Stroke(width = height * .006f))
        val fold = Path().apply {
            moveTo(cx + height * .045f, shoulderY + height * .09f)
            cubicTo(cx + height * .11f, floor - height * .33f, cx + height * .02f + flowFold, floor - height * .16f, cx + height * .055f + flowFold, hemY - height * .01f)
        }
        drawPath(fold, sheen, style = Stroke(width = height * .008f))
    }

    // Abaya sleeves follow the shoulder → elbow → wrist rig; hands emerge only at the cuffs.
    val leftShoulder = Offset(cx - height * .075f, shoulderY + height * .035f)
    val rightShoulder = Offset(cx + height * .075f, shoulderY + height * .035f)
    val leftElbow = Offset(cx - height * .12f, shoulderY + height * .14f)
    val rightElbow = when (scene) {
        StoryBackground.HOSTEL_CHESS -> Offset(cx - height * .025f, shoulderY + height * .14f)
        StoryBackground.GAMBIT_BOARD -> Offset(cx - height * .04f, shoulderY + height * .14f)
        else -> Offset(cx + height * .12f, shoulderY + height * .14f)
    }
    val leftWrist = Offset(cx - height * .13f, shoulderY + height * .24f)
    val rightWrist = when (scene) {
        StoryBackground.HOSTEL_CHESS -> Offset(cx - height * .10f, shoulderY + height * .23f)
        StoryBackground.GAMBIT_BOARD -> Offset(cx - height * .14f, shoulderY + height * .21f)
        else -> Offset(cx + height * .13f, shoulderY + height * .24f)
    }
    drawLine(abaya, leftShoulder, leftElbow, height * .065f, cap = StrokeCap.Round)
    drawLine(abaya, leftElbow, leftWrist, height * .062f, cap = StrokeCap.Round)
    drawLine(abaya, rightShoulder, rightElbow, height * .065f, cap = StrokeCap.Round)
    drawLine(abaya, rightElbow, rightWrist, height * .062f, cap = StrokeCap.Round)
    drawCircle(sheen, height * .032f, leftElbow)
    drawCircle(sheen, height * .032f, rightElbow)
    drawCircle(skin, height * .021f, Offset(leftWrist.x, leftWrist.y + height * .015f))
    drawCircle(skin, height * .021f, Offset(rightWrist.x, rightWrist.y + height * .015f))

    // Optional quiet honey-gold embroidery at cuffs and hem.
    drawLine(gold.copy(alpha = .72f), Offset(cx - height * .15f, shoulderY + height * .22f),
        Offset(cx - height * .11f, shoulderY + height * .25f), height * .003f)
    drawLine(gold.copy(alpha = .72f), Offset(cx + height * .11f, shoulderY + height * .25f),
        Offset(cx + height * .15f, shoulderY + height * .22f), height * .003f)
    if (scene == StoryBackground.RAIN_CORRIDOR) {
        drawLine(Color(0x99D7B77A), Offset(cx - height * .18f + flowFront, hemY - height * .008f),
            Offset(cx + height * .18f + flowFront, hemY - height * .008f), height * .004f)
    }
    // All expressions remain in the eyes; the lower face stays covered.
}
