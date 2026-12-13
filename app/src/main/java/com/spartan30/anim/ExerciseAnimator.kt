package com.spartan30.anim

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spartan30.ui.theme.Spartan
import com.spartan30.ui.theme.TimerStyle
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Offline, Canvas-drawn articulated figure that loops an exercise.
 *
 * Time is driven entirely by [elapsedMs] (the interval clock), so pausing the timer freezes
 * the animation on the exact frame and resuming continues seamlessly. [mirrored] flips the
 * figure for the second side of unilateral moves.
 */
@Composable
fun ExerciseAnimator(
    kind: AnimKind,
    elapsedMs: Long,
    modifier: Modifier = Modifier,
    mirrored: Boolean = false,
    alpha: Float = 1f,
    spartan: Boolean = LocalSpartanFigure.current,
) {
    if (kind == AnimKind.BOX_BREATHING) {
        BoxBreathingGuide(elapsedMs, modifier, alpha)
        return
    }
    val spec = AnimationLibrary.all.getValue(kind)
    val buffers = remember(kind) { FigureBuffers() }
    Canvas(modifier.graphicsLayer { this.alpha = alpha }) {
        drawGridFloor(spec.view)
        val frac = PoseMath.loopFraction(spec, elapsedMs)
        PoseMath.sample(spec, frac, buffers.pose)
        PoseMath.joints(buffers.pose, spec.grounded, buffers.joints)

        // Fits a standing figure with arms overhead (~1.1 units tall) above the floor line.
        val unit = min(size.width / 1.25f, size.height / 1.3f)
        val floorY = size.height * 0.88f
        val originX = size.width / 2f

        fun px(j: Int) = Offset(originX + buffers.joints[j * 2] * unit, floorY + buffers.joints[j * 2 + 1] * unit)

        val flip = if (mirrored) -1f else 1f
        scale(scaleX = flip, scaleY = 1f, pivot = Offset(originX, floorY)) {
            drawProp(spec, buffers, unit, floorY, originX)
            drawMotionTrail(spec, elapsedMs, buffers, unit, floorY, originX)
            if (spartan) {
                // Where the shoulders were ~90 ms ago drives the cape swing.
                PoseMath.sample(spec, PoseMath.loopFraction(spec, elapsedMs - 90), buffers.tmpPose)
                PoseMath.joints(buffers.tmpPose, spec.grounded, buffers.tmpJoints)
                val j = Joint.SHOULDER_CENTER
                val lag = Offset(
                    (buffers.joints[j * 2] - buffers.tmpJoints[j * 2]) * unit,
                    (buffers.joints[j * 2 + 1] - buffers.tmpJoints[j * 2 + 1]) * unit,
                )
                drawSpartanFigure(spec.view, ::px, unit, lag)
            } else {
                drawFigure(spec, ::px, unit)
            }
        }
    }
}

private class FigureBuffers {
    val pose = FloatArray(Param.COUNT)
    val joints = FloatArray(Joint.COUNT * 2)
    val tmpPose = FloatArray(Param.COUNT)
    val tmpJoints = FloatArray(Joint.COUNT * 2)
}

private fun DrawScope.drawGridFloor(view: FigureView) {
    val floorY = size.height * 0.88f
    val grid = Spartan.GridLine
    // Perspective floor grid.
    val vanishX = size.width / 2f
    val vanishY = size.height * 0.55f
    val lines = 12
    for (i in -lines..lines) {
        val x = vanishX + i * size.width / 9f
        drawLine(grid, Offset(vanishX + (x - vanishX) * 0.25f, floorY), Offset(x, size.height), strokeWidth = 1f)
    }
    var y = floorY
    var step = 4f
    while (y < size.height) {
        drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
        step *= 1.6f
    }
    // Back wall grid, fading upward.
    val cell = size.width / 14f
    var gx = 0f
    while (gx <= size.width) {
        drawLine(grid.copy(alpha = 0.5f), Offset(gx, vanishY * 0.2f), Offset(gx, floorY), strokeWidth = 1f)
        gx += cell
    }
    var gy = floorY
    while (gy > vanishY * 0.2f) {
        drawLine(grid.copy(alpha = 0.5f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
        gy -= cell
    }
    if (view != FigureView.TOP) {
        drawLine(Spartan.Ember, Offset(size.width * 0.06f, floorY), Offset(size.width * 0.94f, floorY), strokeWidth = 2.dp.toPx())
    }
}

private fun DrawScope.drawProp(spec: AnimSpec, b: FigureBuffers, unit: Float, floorY: Float, originX: Float) {
    when (spec.prop) {
        Prop.NONE -> Unit
        Prop.BOX -> {
            val fx = originX + (b.joints[Joint.FOOT1 * 2] + b.joints[Joint.FOOT2 * 2]) / 2f * unit
            val fy = floorY + min(b.joints[Joint.FOOT1 * 2 + 1], b.joints[Joint.FOOT2 * 2 + 1]) * unit
            val top = fy + 0.015f * unit
            if (top < floorY) {
                val left = fx - 0.11f * unit
                val boxSize = Size(0.2f * unit, floorY - top)
                drawRect(Spartan.Charcoal, Offset(left, top), boxSize)
                drawRect(Spartan.Crimson, Offset(left, top), boxSize, style = Stroke(1.5.dp.toPx()))
            }
        }
        Prop.WALL -> {
            val wx = originX + (b.joints[Joint.HIP_CENTER * 2] - 0.05f) * unit
            drawRect(Spartan.Charcoal, Offset(wx - 0.06f * unit, size.height * 0.08f), Size(0.06f * unit, floorY - size.height * 0.08f))
            drawLine(Spartan.Crimson, Offset(wx, size.height * 0.08f), Offset(wx, floorY), strokeWidth = 1.5.dp.toPx())
        }
    }
}

private fun DrawScope.drawMotionTrail(
    spec: AnimSpec,
    elapsedMs: Long,
    b: FigureBuffers,
    unit: Float,
    floorY: Float,
    originX: Float,
) {
    val j = spec.keyJoint
    fun jointAt(ms: Long): Offset {
        PoseMath.sample(spec, PoseMath.loopFraction(spec, ms), b.tmpPose)
        PoseMath.joints(b.tmpPose, spec.grounded, b.tmpJoints)
        return Offset(originX + b.tmpJoints[j * 2] * unit, floorY + b.tmpJoints[j * 2 + 1] * unit)
    }
    val step = (spec.periodMs / 40L).coerceAtLeast(12L)
    // Fading trail behind the key joint.
    var prev = jointAt(elapsedMs - step * 8)
    for (i in 7 downTo 0) {
        val p = jointAt(elapsedMs - step * i)
        val a = (8 - i) / 8f
        drawLine(Spartan.BattleRed.copy(alpha = 0.45f * a), prev, p, strokeWidth = 3.dp.toPx() * a, cap = StrokeCap.Round)
        prev = p
    }
    // Directional arrow along the current velocity.
    val now = jointAt(elapsedMs)
    val ahead = jointAt(elapsedMs + step * 3)
    val dx = ahead.x - now.x
    val dy = ahead.y - now.y
    val len = hypot(dx, dy)
    if (len > unit * 0.012f) {
        val ux = dx / len
        val uy = dy / len
        val start = Offset(now.x + ux * unit * 0.05f, now.y + uy * unit * 0.05f)
        val end = Offset(start.x + ux * unit * 0.11f, start.y + uy * unit * 0.11f)
        drawLine(Spartan.BattleRed, start, end, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        val ang = atan2(uy, ux)
        val head = unit * 0.045f
        val path = Path().apply {
            moveTo(end.x + ux * head * 0.6f, end.y + uy * head * 0.6f)
            lineTo(end.x + cos(ang + 2.5f) * head, end.y + sin(ang + 2.5f) * head)
            lineTo(end.x + cos(ang - 2.5f) * head, end.y + sin(ang - 2.5f) * head)
            close()
        }
        drawPath(path, Spartan.BattleRed)
    }
}

private fun DrawScope.drawFigure(spec: AnimSpec, px: (Int) -> Offset, unit: Float) {
    val limbW = unit * 0.036f
    val torsoW = unit * 0.05f
    val far = Spartan.Ash.copy(alpha = 0.75f)
    val near = Spartan.Bone

    fun seg(a: Int, b: Int, color: Color, w: Float) =
        drawLine(color, px(a), px(b), strokeWidth = w, cap = StrokeCap.Round)

    // Far limbs first (behind the body).
    seg(Joint.SHOULDER2, Joint.ELBOW2, far, limbW)
    seg(Joint.ELBOW2, Joint.HAND2, far, limbW)
    seg(Joint.HIP2, Joint.KNEE2, far, limbW)
    seg(Joint.KNEE2, Joint.FOOT2, far, limbW)

    // Torso, shoulders and hips.
    seg(Joint.HIP_CENTER, Joint.SHOULDER_CENTER, near, torsoW)
    seg(Joint.SHOULDER_CENTER, Joint.NECK, near, limbW * 0.8f)
    if (spec.view != FigureView.SIDE) {
        seg(Joint.SHOULDER1, Joint.SHOULDER2, near, limbW)
        seg(Joint.HIP1, Joint.HIP2, near, limbW)
    }

    // Near limbs.
    seg(Joint.SHOULDER1, Joint.ELBOW1, near, limbW)
    seg(Joint.ELBOW1, Joint.HAND1, near, limbW)
    seg(Joint.HIP1, Joint.KNEE1, near, limbW)
    seg(Joint.KNEE1, Joint.FOOT1, near, limbW)

    // Head.
    val headR = PoseMath.HEAD_R * unit
    drawCircle(Spartan.Obsidian, headR, px(Joint.HEAD))
    drawCircle(near, headR, px(Joint.HEAD), style = Stroke(limbW * 0.7f))

    // Joint nodes.
    val nodeR = unit * 0.017f
    for (j in intArrayOf(
        Joint.SHOULDER1, Joint.ELBOW1, Joint.HAND1, Joint.SHOULDER2, Joint.ELBOW2, Joint.HAND2,
        Joint.HIP1, Joint.KNEE1, Joint.FOOT1, Joint.HIP2, Joint.KNEE2, Joint.FOOT2,
    )) {
        drawCircle(Spartan.Obsidian, nodeR * 1.5f, px(j))
        drawCircle(Spartan.BattleRed, nodeR, px(j))
    }
    drawCircle(Spartan.Crimson, nodeR * 1.3f, px(Joint.HIP_CENTER))
}

/** Box breathing (4s in / 4s hold / 4s out / 4s hold) pacing guide. */
@Composable
fun BoxBreathingGuide(elapsedMs: Long, modifier: Modifier = Modifier, alpha: Float = 1f) {
    val cycle = 16_000L
    val t = ((elapsedMs % cycle) + cycle) % cycle
    val phase = (t / 4_000L).toInt()
    val within = (t % 4_000L) / 4_000f
    val label = when (phase) {
        0 -> "INHALE"
        1 -> "HOLD"
        2 -> "EXHALE"
        else -> "HOLD"
    }
    val count = 4 - (t % 4_000L) / 1_000L
    val eased = within * within * (3 - 2 * within)
    val scale = when (phase) {
        0 -> 0.45f + 0.55f * eased
        1 -> 1f
        2 -> 1f - 0.55f * eased
        else -> 0.45f
    }
    Box(modifier.graphicsLayer { this.alpha = alpha }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawGridFloor(FigureView.TOP)
            val maxSide = min(size.width, size.height) * 0.72f
            val tl = Offset(center.x - maxSide / 2f, center.y - maxSide / 2f)
            // Outer guide track.
            drawRect(Spartan.Ember, tl, Size(maxSide, maxSide), style = Stroke(2.dp.toPx()))
            val side = maxSide * scale
            val inner = Offset(center.x - side / 2f, center.y - side / 2f)
            drawRect(Spartan.Crimson.copy(alpha = if (phase % 2 == 1) 0.5f else 0.35f), inner, Size(side, side))
            drawRect(Spartan.BattleRed, inner, Size(side, side), style = Stroke(3.dp.toPx()))
            // Pacer dot travelling the perimeter: one side per 4-second phase.
            val p = phase + within
            val dot = when (phase) {
                0 -> Offset(tl.x + maxSide * (p - 0f), tl.y)
                1 -> Offset(tl.x + maxSide, tl.y + maxSide * (p - 1f))
                2 -> Offset(tl.x + maxSide * (1f - (p - 2f)), tl.y + maxSide)
                else -> Offset(tl.x, tl.y + maxSide * (1f - (p - 3f)))
            }
            drawCircle(Spartan.Obsidian, 9.dp.toPx(), dot)
            drawCircle(Spartan.Bone, 6.dp.toPx(), dot)
        }
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.headlineMedium, color = Spartan.Bone, textAlign = TextAlign.Center)
            Text("$count", style = TimerStyle.copy(fontSize = MaterialTheme.typography.displayMedium.fontSize), color = Spartan.Bone)
        }
    }
}
