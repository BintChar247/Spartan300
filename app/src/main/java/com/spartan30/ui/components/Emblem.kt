package com.spartan30.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.spartan30.ui.theme.Spartan
import kotlin.math.cos
import kotlin.math.sin

enum class EmblemStyle { SHIELD, HELMET, BADGE }

/**
 * Hand-drawn Canvas emblems: a round hoplite shield with a lambda, a Corinthian helmet
 * with a transverse crest, and a radiant completion badge.
 */
@Composable
fun SpartanEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    style: EmblemStyle = EmblemStyle.SHIELD,
    reveal: Float = 1f,
) {
    Canvas(modifier.size(size)) {
        when (style) {
            EmblemStyle.SHIELD -> drawShield(reveal)
            EmblemStyle.HELMET -> drawHelmet(reveal)
            EmblemStyle.BADGE -> {
                drawRays(reveal)
                val inset = this.size.minDimension * 0.14f
                inset(inset) { drawShield(reveal) }
            }
        }
    }
}

private fun DrawScope.u(x: Float, y: Float) = Offset(x * size.width, y * size.height)

private fun DrawScope.drawShield(reveal: Float) {
    val r = size.minDimension / 2f
    val c = center
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Spartan.BattleRed, Spartan.Crimson, Spartan.Ember),
            center = c - Offset(r * 0.25f, r * 0.3f),
            radius = r * 1.4f,
        ),
        radius = r * 0.97f,
        center = c,
    )
    drawCircle(Spartan.Bone, radius = r * 0.9f, center = c, style = Stroke(width = r * 0.05f))
    drawCircle(Spartan.Obsidian.copy(alpha = 0.55f), radius = r * 0.97f, center = c, style = Stroke(width = r * 0.05f))
    drawCircle(Spartan.Ember, radius = r * 0.8f, center = c, style = Stroke(width = r * 0.015f))
    // Lambda
    val lambda = Path().apply {
        moveTo(u(0.5f, 0.2f).x, u(0.5f, 0.2f).y)
        lineTo(u(0.76f, 0.77f).x, u(0.76f, 0.77f).y)
        lineTo(u(0.64f, 0.77f).x, u(0.64f, 0.77f).y)
        lineTo(u(0.5f, 0.44f).x, u(0.5f, 0.44f).y)
        lineTo(u(0.36f, 0.77f).x, u(0.36f, 0.77f).y)
        lineTo(u(0.24f, 0.77f).x, u(0.24f, 0.77f).y)
        close()
    }
    drawPath(lambda, Spartan.Bone.copy(alpha = reveal.coerceIn(0f, 1f)))
}

private fun DrawScope.drawHelmet(reveal: Float) {
    val w = size.width
    val h = size.height
    // Transverse crest (fan of horsehair).
    val crest = Path().apply {
        moveTo(0.1f * w, 0.42f * h)
        cubicTo(0.12f * w, -0.02f * h, 0.88f * w, -0.02f * h, 0.9f * w, 0.42f * h)
        lineTo(0.76f * w, 0.36f * h)
        cubicTo(0.7f * w, 0.18f * h, 0.3f * w, 0.18f * h, 0.24f * w, 0.36f * h)
        close()
    }
    drawPath(crest, Brush.verticalGradient(listOf(Spartan.BattleRed, Spartan.Crimson), startY = 0f, endY = 0.42f * h))
    val hairs = 14
    for (i in 1 until hairs) {
        val f = i / hairs.toFloat()
        val a = Math.PI * (1 - f)
        val cx = 0.5f * w
        val cy = 0.4f * h
        val outer = Offset(cx + cos(a).toFloat() * 0.38f * w, cy - sin(a).toFloat() * 0.34f * h)
        val inner = Offset(cx + cos(a).toFloat() * 0.27f * w, cy - sin(a).toFloat() * 0.2f * h)
        drawLine(Spartan.Ember, inner, outer, strokeWidth = w * 0.008f, cap = StrokeCap.Round)
    }
    // Helmet shell: dome flowing into long cheek guards.
    val shell = Path().apply {
        moveTo(0.5f * w, 0.24f * h)
        cubicTo(0.74f * w, 0.24f * h, 0.8f * w, 0.4f * h, 0.79f * w, 0.56f * h)
        lineTo(0.77f * w, 0.8f * h)
        lineTo(0.66f * w, 0.97f * h)
        lineTo(0.56f * w, 0.97f * h)
        lineTo(0.57f * w, 0.66f * h)
        lineTo(0.43f * w, 0.66f * h)
        lineTo(0.44f * w, 0.97f * h)
        lineTo(0.34f * w, 0.97f * h)
        lineTo(0.23f * w, 0.8f * h)
        lineTo(0.21f * w, 0.56f * h)
        cubicTo(0.2f * w, 0.4f * h, 0.26f * w, 0.24f * h, 0.5f * w, 0.24f * h)
        close()
    }
    drawPath(
        shell,
        Brush.linearGradient(
            listOf(Spartan.BattleRed, Spartan.Crimson, Spartan.Ember),
            start = Offset(0.2f * w, 0.2f * h),
            end = Offset(0.8f * w, h),
        ),
    )
    drawPath(shell, Spartan.Bone.copy(alpha = 0.85f), style = Stroke(width = w * 0.018f))
    // Eye slits (the T opening) and nose guard.
    val eyes = Path().apply {
        moveTo(0.27f * w, 0.5f * h)
        lineTo(0.47f * w, 0.53f * h)
        lineTo(0.47f * w, 0.6f * h)
        lineTo(0.29f * w, 0.58f * h)
        close()
        moveTo(0.73f * w, 0.5f * h)
        lineTo(0.53f * w, 0.53f * h)
        lineTo(0.53f * w, 0.6f * h)
        lineTo(0.71f * w, 0.58f * h)
        close()
    }
    drawPath(eyes, Spartan.Obsidian)
    drawRect(Spartan.Obsidian, topLeft = Offset(0.455f * w, 0.66f * h), size = Size(0.09f * w, 0.32f * h))
    // Brow ridge highlight
    drawLine(
        Spartan.Bone.copy(alpha = 0.6f * reveal.coerceIn(0f, 1f)),
        Offset(0.3f * w, 0.46f * h), Offset(0.7f * w, 0.46f * h), strokeWidth = w * 0.012f, cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawRays(reveal: Float) {
    val rays = 24
    val r = size.minDimension / 2f
    for (i in 0 until rays) {
        rotate(degrees = i * 360f / rays + reveal * 15f, pivot = center) {
            val path = Path().apply {
                moveTo(center.x - r * 0.04f, center.y - r * 0.7f)
                lineTo(center.x, center.y - r * (0.8f + 0.18f * reveal))
                lineTo(center.x + r * 0.04f, center.y - r * 0.7f)
                close()
            }
            drawPath(path, if (i % 2 == 0) Spartan.BattleRed else Spartan.Ember)
        }
    }
}

/** Fine horizontal spear-line divider with a spearhead on the right. */
@Composable
fun SpearDivider(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val y = size.height / 2f
        val headW = 14.dp.toPx()
        drawLine(Spartan.Ember, Offset(0f, y), Offset(size.width - headW, y), strokeWidth = 1.dp.toPx())
        drawLine(Spartan.Crimson, Offset(0f, y), Offset(size.width * 0.18f, y), strokeWidth = 1.dp.toPx())
        val tip = Path().apply {
            moveTo(size.width, y)
            lineTo(size.width - headW, y - 3.5.dp.toPx())
            lineTo(size.width - headW * 0.7f, y)
            lineTo(size.width - headW, y + 3.5.dp.toPx())
            close()
        }
        drawPath(tip, Spartan.Crimson)
        drawLine(Spartan.Crimson, Offset(0f, y - 3.dp.toPx()), Offset(0f, y + 3.dp.toPx()), strokeWidth = 2.dp.toPx())
    }
}
