package com.spartan30.anim

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.spartan30.ui.theme.Spartan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** true: cartoon Spartan warrior; false: classic stick figure. */
val LocalSpartanFigure = staticCompositionLocalOf { true }

private fun Offset.norm(): Offset {
    val l = hypot(x, y)
    return if (l < 1e-5f) Offset(0f, 1f) else Offset(x / l, y / l)
}

/** Perpendicular, rotated 90 degrees counter-clockwise on screen. */
private fun Offset.perp() = Offset(y, -x)

private val Outline = Spartan.Obsidian
private val Skin = Spartan.Bone
private val FarSkin = Color(0xFFBDBDBD)
private val Bronze = Spartan.Crimson
private val BronzeLight = Spartan.BattleRed

/**
 * Cartoon Spartan: Corinthian helmet with a horsehair crest, crimson cape that trails with
 * the motion, tapered limbs, pteruges skirt, bracers and greaves. Same skeleton as the stick
 * figure, so every keyframe animation works unchanged.
 *
 * [capeLag] is how far the shoulders moved over the last ~90 ms (screen px); the cape
 * swings opposite to it.
 */
internal fun DrawScope.drawSpartanFigure(
    view: FigureView,
    px: (Int) -> Offset,
    unit: Float,
    capeLag: Offset,
) {
    val outlineW = 1.6.dp.toPx()
    if (view != FigureView.TOP) drawCape(view, px, unit, capeLag)

    // Far limbs, slightly darker so the body reads in depth.
    drawArm(px(Joint.SHOULDER2), px(Joint.ELBOW2), px(Joint.HAND2), unit, FarSkin, outlineW)
    drawLeg(view, px(Joint.HIP2), px(Joint.KNEE2), px(Joint.FOOT2), unit, FarSkin, outlineW)

    drawTorso(view, px, unit, outlineW)

    drawLeg(view, px(Joint.HIP1), px(Joint.KNEE1), px(Joint.FOOT1), unit, Skin, outlineW)
    drawArm(px(Joint.SHOULDER1), px(Joint.ELBOW1), px(Joint.HAND1), unit, Skin, outlineW)

    drawHelmet(view, px(Joint.NECK), px(Joint.HEAD), unit, outlineW)

    // Small joint nodes keep the motion readable.
    val nodeR = unit * 0.011f
    for (j in intArrayOf(Joint.ELBOW1, Joint.KNEE1, Joint.ELBOW2, Joint.KNEE2)) {
        drawCircle(Spartan.BattleRed, nodeR, px(j))
    }
}

private fun DrawScope.limb(a: Offset, b: Offset, w: Float, color: Color, outlineW: Float) {
    drawLine(Outline, a, b, strokeWidth = w + outlineW * 2, cap = StrokeCap.Round)
    drawLine(color, a, b, strokeWidth = w, cap = StrokeCap.Round)
}

private fun DrawScope.drawArm(sh: Offset, el: Offset, ha: Offset, unit: Float, color: Color, outlineW: Float) {
    limb(sh, el, unit * 0.055f, color, outlineW)
    limb(el, ha, unit * 0.045f, color, outlineW)
    // Bronze bracer on the forearm.
    val a = el + (ha - el) * 0.45f
    val b = el + (ha - el) * 0.85f
    drawLine(Bronze, a, b, strokeWidth = unit * 0.05f, cap = StrokeCap.Butt)
    drawCircle(Outline, unit * 0.032f, ha)
    drawCircle(color, unit * 0.026f, ha)
}

private fun DrawScope.drawLeg(view: FigureView, hip: Offset, knee: Offset, foot: Offset, unit: Float, color: Color, outlineW: Float) {
    limb(hip, knee, unit * 0.07f, color, outlineW)
    limb(knee, foot, unit * 0.055f, color, outlineW)
    // Greave over the shin.
    val a = knee + (foot - knee) * 0.12f
    val b = knee + (foot - knee) * 0.82f
    drawLine(Outline, a, b, strokeWidth = unit * 0.064f + outlineW, cap = StrokeCap.Round)
    drawLine(
        Brush.linearGradient(listOf(BronzeLight, Bronze), a, b),
        a, b, strokeWidth = unit * 0.06f, cap = StrokeCap.Round,
    )
    // Sandal: points forward in side view.
    if (view == FigureView.SIDE) {
        val shin = (foot - knee).norm()
        var fwd = shin.perp()
        if (fwd.x < 0) fwd = fwd * -1f
        drawLine(Outline, foot, foot + fwd * (unit * 0.075f), strokeWidth = unit * 0.05f, cap = StrokeCap.Round)
        drawLine(Spartan.Ember, foot, foot + fwd * (unit * 0.07f), strokeWidth = unit * 0.034f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawTorso(view: FigureView, px: (Int) -> Offset, unit: Float, outlineW: Float) {
    val sh = px(Joint.SHOULDER_CENTER)
    val hip = px(Joint.HIP_CENTER)
    val axis = (sh - hip).norm()
    val n = axis.perp()
    val wide = view != FigureView.SIDE
    val shW = unit * if (wide) 0.12f else 0.07f
    val waistW = unit * if (wide) 0.075f else 0.05f
    val path = Path().apply {
        val p1 = sh + n * shW
        val p2 = sh - n * shW
        val p3 = hip - n * waistW
        val p4 = hip + n * waistW
        moveTo(p1.x, p1.y)
        quadraticBezierTo((sh - n * (shW * 1.15f)).x, (sh - n * (shW * 1.15f)).y - 0f, p2.x, p2.y)
        lineTo(p3.x, p3.y)
        lineTo(p4.x, p4.y)
        close()
    }
    drawPath(path, Outline, style = Stroke(outlineW * 2, join = StrokeJoin.Round))
    drawPath(path, Skin)
    // Chest and abs definition.
    val chest = sh - axis * (unit * 0.09f)
    drawLine(Spartan.Ash, chest + n * (shW * 0.7f), chest - n * (shW * 0.5f), strokeWidth = 1.2.dp.toPx())
    if (wide) {
        drawLine(Spartan.Ash, chest, hip + axis * (unit * 0.05f), strokeWidth = 1.dp.toPx())
    }
    // Crimson belt.
    val belt = hip + axis * (unit * 0.035f)
    drawLine(Outline, belt + n * (waistW * 1.15f), belt - n * (waistW * 1.15f), strokeWidth = unit * 0.042f)
    drawLine(Bronze, belt + n * (waistW * 1.1f), belt - n * (waistW * 1.1f), strokeWidth = unit * 0.032f)
    // Pteruges: leather strips hanging toward the thighs.
    val k1 = px(Joint.KNEE1)
    val k2 = px(Joint.KNEE2)
    val thighs = (((k1 - hip).norm() + (k2 - hip).norm()) * 0.5f).norm()
    val strips = if (wide) 5 else 3
    for (i in 0 until strips) {
        val f = if (strips == 1) 0f else i / (strips - 1f) * 2f - 1f
        val top = hip + n * (waistW * 0.9f * f)
        val bottom = top + thighs * (unit * 0.085f)
        drawLine(Outline, top, bottom, strokeWidth = unit * 0.034f, cap = StrokeCap.Butt)
        drawLine(if (i % 2 == 0) Bronze else Spartan.Ember, top, bottom, strokeWidth = unit * 0.026f, cap = StrokeCap.Butt)
    }
}

private fun DrawScope.drawCape(view: FigureView, px: (Int) -> Offset, unit: Float, capeLag: Offset) {
    val sh = px(Joint.SHOULDER_CENTER)
    val hip = px(Joint.HIP_CENTER)
    val down = Offset(0f, 1f)
    if (view == FigureView.FRONT) {
        // Seen from the front, the cape shows as a crimson backdrop behind the body.
        val s1 = px(Joint.SHOULDER1)
        val s2 = px(Joint.SHOULDER2)
        val sway = capeLag.x * -0.6f
        val path = Path().apply {
            moveTo(s1.x + unit * 0.02f, s1.y)
            lineTo(s2.x - unit * 0.02f, s2.y)
            lineTo(hip.x - unit * 0.17f + sway, hip.y + unit * 0.14f)
            quadraticBezierTo(hip.x + sway, hip.y + unit * 0.2f, hip.x + unit * 0.17f + sway, hip.y + unit * 0.14f)
            close()
        }
        drawPath(path, Brush.verticalGradient(listOf(Bronze, Spartan.Ember), sh.y, hip.y + unit * 0.2f))
        return
    }
    val axisDown = (hip - sh).norm()
    val lag = Offset(-capeLag.x, -capeLag.y) * (1f / unit) // figure units per ~90 ms
    val back = Offset(-1f, 0f)
    val dir = (axisDown * 0.5f + down * 0.55f + back * 0.25f + lag * 2.2f).norm()
    val len = unit * 0.38f
    val anchor = sh + back * (unit * 0.02f)
    val end = anchor + dir * len
    val side = dir.perp()
    val topW = unit * 0.03f
    val botW = unit * 0.1f
    val mid = anchor + dir * (len * 0.55f) + side * (unit * 0.03f)
    val path = Path().apply {
        moveTo((anchor + side * topW).x, (anchor + side * topW).y)
        quadraticBezierTo(
            (mid + side * (botW * 0.8f)).x, (mid + side * (botW * 0.8f)).y,
            (end + side * botW).x, (end + side * botW).y,
        )
        quadraticBezierTo((end + dir * (unit * 0.03f)).x, (end + dir * (unit * 0.03f)).y, (end - side * botW).x, (end - side * botW).y)
        quadraticBezierTo(
            (mid - side * (botW * 0.6f)).x, (mid - side * (botW * 0.6f)).y,
            (anchor - side * topW).x, (anchor - side * topW).y,
        )
        close()
    }
    drawPath(path, Brush.linearGradient(listOf(BronzeLight, Bronze, Spartan.Ember), anchor, end))
    drawPath(path, Outline, style = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round))
    // Fold lines.
    for (f in listOf(-0.4f, 0.35f)) {
        drawLine(Spartan.Ember, anchor + dir * (len * 0.3f) + side * (botW * f * 0.5f), end + side * (botW * f), strokeWidth = 1.dp.toPx())
    }
}

private fun DrawScope.drawHelmet(view: FigureView, neck: Offset, head: Offset, unit: Float, outlineW: Float) {
    val r = PoseMath.HEAD_R * unit * 1.12f
    val up = (head - neck).norm()
    var fwd = Offset(-up.y, up.x) // rotate "up" 90 degrees clockwise -> facing direction
    if (view == FigureView.SIDE && fwd.x < 0f && kotlin.math.abs(up.y) > 0.5f) fwd = fwd * -1f
    fun l(a: Float, b: Float) = head + fwd * (a * r) + up * (b * r) // a: forward, b: up

    val front = view != FigureView.SIDE

    // Crest (horsehair), drawn first so the shell overlaps its base.
    if (front) {
        val crest = Path().apply {
            moveTo(l(-0.22f, 0.7f).x, l(-0.22f, 0.7f).y)
            quadraticBezierTo(l(-0.3f, 1.9f).x, l(-0.3f, 1.9f).y, l(0f, 1.95f).x, l(0f, 1.95f).y)
            quadraticBezierTo(l(0.3f, 1.9f).x, l(0.3f, 1.9f).y, l(0.22f, 0.7f).x, l(0.22f, 0.7f).y)
            close()
        }
        drawPath(crest, Outline, style = Stroke(outlineW * 2))
        drawPath(crest, BronzeLight)
    } else {
        val crest = Path()
        val steps = 14
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val ang = (0.35f - 1.75f * t) * PI.toFloat() * 0.5f // from slightly forward to well behind
            val rr = 1.05f + 0.75f * sin(t * PI.toFloat()).coerceAtLeast(0.25f)
            val p = l(sin(ang) * rr, cos(ang) * rr)
            if (i == 0) crest.moveTo(p.x, p.y) else crest.lineTo(p.x, p.y)
        }
        for (i in steps downTo 0) {
            val t = i / steps.toFloat()
            val ang = (0.35f - 1.75f * t) * PI.toFloat() * 0.5f
            val p = l(sin(ang) * 0.85f, cos(ang) * 0.85f)
            crest.lineTo(p.x, p.y)
        }
        crest.close()
        drawPath(crest, Outline, style = Stroke(outlineW * 2, join = StrokeJoin.Round))
        drawPath(crest, Brush.linearGradient(listOf(BronzeLight, Bronze), l(0.4f, 1.6f), l(-1.4f, 0.4f)))
        for (i in 1 until steps step 2) {
            val t = i / steps.toFloat()
            val ang = (0.35f - 1.75f * t) * PI.toFloat() * 0.5f
            val rr = 1.05f + 0.75f * sin(t * PI.toFloat()).coerceAtLeast(0.25f)
            drawLine(
                Spartan.Ember,
                l(sin(ang) * 1.0f, cos(ang) * 1.0f), l(sin(ang) * (rr - 0.1f), cos(ang) * (rr - 0.1f)),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }

    // Shell with cheek guards flowing down toward the jaw.
    val shell = Path().apply {
        if (front) {
            moveTo(l(-1f, 0.1f).x, l(-1f, 0.1f).y)
            quadraticBezierTo(l(-1.05f, 1.15f).x, l(-1.05f, 1.15f).y, l(0f, 1.1f).x, l(0f, 1.1f).y)
            quadraticBezierTo(l(1.05f, 1.15f).x, l(1.05f, 1.15f).y, l(1f, 0.1f).x, l(1f, 0.1f).y)
            lineTo(l(0.8f, -1.15f).x, l(0.8f, -1.15f).y)
            lineTo(l(0.25f, -1.25f).x, l(0.25f, -1.25f).y)
            lineTo(l(-0.25f, -1.25f).x, l(-0.25f, -1.25f).y)
            lineTo(l(-0.8f, -1.15f).x, l(-0.8f, -1.15f).y)
            close()
        } else {
            moveTo(l(-1f, 0.05f).x, l(-1f, 0.05f).y)
            quadraticBezierTo(l(-1.05f, 1.12f).x, l(-1.05f, 1.12f).y, l(0.05f, 1.08f).x, l(0.05f, 1.08f).y)
            quadraticBezierTo(l(1.05f, 1.0f).x, l(1.05f, 1.0f).y, l(1.05f, 0.05f).x, l(1.05f, 0.05f).y)
            lineTo(l(0.95f, -0.85f).x, l(0.95f, -0.85f).y) // cheek guard, front edge
            lineTo(l(0.55f, -1.2f).x, l(0.55f, -1.2f).y)
            lineTo(l(-0.35f, -1.05f).x, l(-0.35f, -1.05f).y)
            lineTo(l(-1.05f, -0.75f).x, l(-1.05f, -0.75f).y) // neck guard flare
            close()
        }
    }
    drawPath(shell, Outline, style = Stroke(outlineW * 2.2f, join = StrokeJoin.Round))
    drawPath(shell, Brush.linearGradient(listOf(BronzeLight, Bronze, Spartan.Ember), l(-0.6f, 1.1f), l(0.7f, -1.2f)))
    drawPath(shell, Spartan.Bone.copy(alpha = 0.85f), style = Stroke(outlineW * 0.8f, join = StrokeJoin.Round))

    // The T-shaped face opening.
    val slit = Path().apply {
        if (front) {
            moveTo(l(-0.75f, 0.2f).x, l(-0.75f, 0.2f).y)
            lineTo(l(-0.12f, 0.02f).x, l(-0.12f, 0.02f).y)
            lineTo(l(-0.12f, -1.2f).x, l(-0.12f, -1.2f).y)
            lineTo(l(0.12f, -1.2f).x, l(0.12f, -1.2f).y)
            lineTo(l(0.12f, 0.02f).x, l(0.12f, 0.02f).y)
            lineTo(l(0.75f, 0.2f).x, l(0.75f, 0.2f).y)
            lineTo(l(0.7f, -0.12f).x, l(0.7f, -0.12f).y)
            lineTo(l(0.3f, -0.18f).x, l(0.3f, -0.18f).y)
            lineTo(l(-0.3f, -0.18f).x, l(-0.3f, -0.18f).y)
            lineTo(l(-0.7f, -0.12f).x, l(-0.7f, -0.12f).y)
            close()
        } else {
            moveTo(l(0.15f, 0.15f).x, l(0.15f, 0.15f).y)
            lineTo(l(1.08f, 0.12f).x, l(1.08f, 0.12f).y)
            lineTo(l(1.04f, -0.2f).x, l(1.04f, -0.2f).y)
            lineTo(l(0.8f, -0.22f).x, l(0.8f, -0.22f).y)
            lineTo(l(0.78f, -0.95f).x, l(0.78f, -0.95f).y)
            lineTo(l(0.62f, -1.1f).x, l(0.62f, -1.1f).y)
            lineTo(l(0.55f, -0.2f).x, l(0.55f, -0.2f).y)
            lineTo(l(0.2f, -0.15f).x, l(0.2f, -0.15f).y)
            close()
        }
    }
    drawPath(slit, Spartan.Obsidian)
    // Brow highlight.
    drawLine(
        Spartan.Bone.copy(alpha = 0.7f),
        if (front) l(-0.6f, 0.45f) else l(0.1f, 0.42f),
        if (front) l(0.6f, 0.45f) else l(0.9f, 0.4f),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round,
    )
}
