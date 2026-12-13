package com.spartan30.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spartan30.data.Phase
import com.spartan30.ui.theme.Chamfer
import com.spartan30.ui.theme.ChamferSmall
import com.spartan30.ui.theme.Spartan
import com.spartan30.ui.theme.SpartanCorner
import com.spartan30.ui.theme.TimerStyle

/** Matte charcoal card with a crisp 1dp hairline border. */
@Composable
fun SpartanCard(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    shape: Shape = SpartanCorner,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(shape)
            .background(Spartan.Charcoal)
            .border(1.dp, if (active) Spartan.Crimson else Spartan.BorderIdle, shape)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 64.dp,
    textStyle: TextStyle = MaterialTheme.typography.headlineMedium,
) {
    Box(
        modifier
            .heightIn(min = height)
            .clip(Chamfer)
            .background(
                if (enabled) {
                    Brush.verticalGradient(listOf(Spartan.BattleRed, Spartan.Crimson))
                } else {
                    Brush.verticalGradient(listOf(Spartan.Ember, Spartan.Ember))
                },
            )
            .border(1.dp, if (enabled) Spartan.BattleRed else Spartan.BorderIdle, Chamfer)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = textStyle, color = Spartan.Bone, textAlign = TextAlign.Center)
    }
}

@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 52.dp,
) {
    Box(
        modifier
            .heightIn(min = height)
            .clip(ChamferSmall)
            .background(Spartan.Charcoal)
            .border(1.dp, if (enabled) Spartan.Crimson else Spartan.BorderIdle, ChamferSmall)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) Spartan.Bone else Spartan.Ash.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun PhaseBadge(phase: Phase, modifier: Modifier = Modifier) {
    val filled = phase == Phase.WORK || phase == Phase.WARM_UP
    Box(
        modifier
            .clip(ChamferSmall)
            .background(if (filled) Spartan.BattleRed else Spartan.Charcoal)
            .border(1.dp, if (phase == Phase.COOLDOWN) Spartan.Ember else Spartan.Crimson, ChamferSmall)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Text(phase.label, style = MaterialTheme.typography.labelLarge, color = Spartan.Bone)
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title.uppercase(), style = MaterialTheme.typography.titleSmall, color = Spartan.Bone)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Spartan.Ash)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Spartan.Bone,
                checkedTrackColor = Spartan.Crimson,
                checkedBorderColor = Spartan.BattleRed,
                uncheckedThumbColor = Spartan.Ash,
                uncheckedTrackColor = Spartan.Obsidian,
                uncheckedBorderColor = Spartan.BorderIdle,
            ),
        )
    }
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    SpartanCard(modifier, contentPadding = 12.dp) {
        Text(value, style = TimerStyle.copy(fontSize = 34.sp), color = Spartan.Bone)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Spartan.Ash)
    }
}

/**
 * Large circular countdown ring with a smooth swept crimson arc and a radial crimson
 * vignette behind it. [progress] is the fraction of the interval remaining (1f..0f).
 */
@Composable
fun TimerRing(
    progress: Float,
    modifier: Modifier = Modifier,
    trackWidth: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = trackWidth.toPx()
            val d = size.minDimension
            val r = d / 2f
            drawCircle(
                Brush.radialGradient(
                    listOf(Spartan.Crimson.copy(alpha = 0.34f), Spartan.Crimson.copy(alpha = 0.08f), Color.Transparent),
                    center = center,
                    radius = r * 1.15f,
                ),
                radius = r * 1.15f,
            )
            val arcSize = Size(d - stroke * 2, d - stroke * 2)
            val topLeft = Offset(center.x - arcSize.width / 2f, center.y - arcSize.height / 2f)
            drawArc(Spartan.Ember, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            // Tick marks every 6 degrees, like a battle clock.
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0 - 90.0)
                val inner = r - stroke * 2.1f
                val outer = r - stroke * (if (i % 5 == 0) 2.9f else 2.5f)
                drawLine(
                    if (i % 5 == 0) Spartan.Ember else Spartan.BorderIdle,
                    Offset(center.x + (inner * kotlin.math.cos(a)).toFloat(), center.y + (inner * kotlin.math.sin(a)).toFloat()),
                    Offset(center.x + (outer * kotlin.math.cos(a)).toFloat(), center.y + (outer * kotlin.math.sin(a)).toFloat()),
                    strokeWidth = 1.5f,
                )
            }
            val sweep = 360f * progress.coerceIn(0f, 1f)
            drawArc(
                Spartan.BattleRed.copy(alpha = 0.25f), -90f, sweep, false, topLeft, arcSize,
                style = Stroke(stroke * 2.2f, cap = StrokeCap.Butt),
            )
            drawArc(
                Brush.sweepGradient(listOf(Spartan.Crimson, Spartan.BattleRed, Spartan.Crimson), center),
                -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt),
            )
            if (sweep > 0.5f) {
                val a = Math.toRadians((-90f + sweep).toDouble())
                val rr = arcSize.width / 2f
                drawCircle(
                    Spartan.Bone,
                    radius = stroke * 0.42f,
                    center = Offset(center.x + (rr * kotlin.math.cos(a)).toFloat(), center.y + (rr * kotlin.math.sin(a)).toFloat()),
                )
            }
        }
        content()
    }
}

/** Overall session progress bar with spear segments. */
@Composable
fun SessionBar(progress: Float, modifier: Modifier = Modifier, segments: List<Float> = emptyList()) {
    Canvas(modifier.height(8.dp)) {
        val h = size.height
        drawRect(Spartan.Ember, size = Size(size.width, h))
        drawRect(
            Brush.horizontalGradient(listOf(Spartan.Crimson, Spartan.BattleRed)),
            size = Size(size.width * progress.coerceIn(0f, 1f), h),
        )
        segments.forEach { f ->
            drawLine(Spartan.Obsidian, Offset(size.width * f, 0f), Offset(size.width * f, h), strokeWidth = 2.dp.toPx())
        }
    }
}

enum class ControlIcon { PLAY, PAUSE, NEXT, PREVIOUS, CLOSE, PLUS, MINUS, BACK }

@Composable
fun ControlGlyph(icon: ControlIcon, modifier: Modifier = Modifier, color: Color = Spartan.Bone) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun tri(x0: Float, x1: Float, pointRight: Boolean) = Path().apply {
            if (pointRight) {
                moveTo(x0, h * 0.2f); lineTo(x1, h * 0.5f); lineTo(x0, h * 0.8f)
            } else {
                moveTo(x1, h * 0.2f); lineTo(x0, h * 0.5f); lineTo(x1, h * 0.8f)
            }
            close()
        }
        val sw = w * 0.11f
        when (icon) {
            ControlIcon.PLAY -> drawPath(tri(w * 0.28f, w * 0.8f, true), color)
            ControlIcon.PAUSE -> {
                drawRect(color, Offset(w * 0.26f, h * 0.2f), Size(w * 0.16f, h * 0.6f))
                drawRect(color, Offset(w * 0.58f, h * 0.2f), Size(w * 0.16f, h * 0.6f))
            }
            ControlIcon.NEXT -> {
                drawPath(tri(w * 0.2f, w * 0.66f, true), color)
                drawRect(color, Offset(w * 0.68f, h * 0.2f), Size(w * 0.11f, h * 0.6f))
            }
            ControlIcon.PREVIOUS -> {
                drawPath(tri(w * 0.34f, w * 0.8f, false), color)
                drawRect(color, Offset(w * 0.21f, h * 0.2f), Size(w * 0.11f, h * 0.6f))
            }
            ControlIcon.CLOSE -> {
                drawLine(color, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), sw, StrokeCap.Square)
                drawLine(color, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), sw, StrokeCap.Square)
            }
            ControlIcon.PLUS -> {
                drawLine(color, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), sw, StrokeCap.Square)
                drawLine(color, Offset(w * 0.5f, h * 0.2f), Offset(w * 0.5f, h * 0.8f), sw, StrokeCap.Square)
            }
            ControlIcon.MINUS ->
                drawLine(color, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), sw, StrokeCap.Square)
            ControlIcon.BACK -> {
                drawLine(color, Offset(w * 0.62f, h * 0.2f), Offset(w * 0.3f, h * 0.5f), sw, StrokeCap.Square)
                drawLine(color, Offset(w * 0.3f, h * 0.5f), Offset(w * 0.62f, h * 0.8f), sw, StrokeCap.Square)
            }
        }
    }
}

/** Round control button; [primary] renders the big crimson pause/resume button. */
@Composable
fun ControlButton(
    icon: ControlIcon?,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    primary: Boolean = false,
    enabled: Boolean = true,
    label: String? = null,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(
                when {
                    primary -> Brush.verticalGradient(listOf(Spartan.BattleRed, Spartan.Crimson))
                    else -> Brush.verticalGradient(listOf(Spartan.Charcoal, Spartan.Charcoal))
                },
            )
            .border(1.dp, if (primary) Spartan.BattleRed else if (enabled) Spartan.Crimson else Spartan.BorderIdle, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (enabled) Spartan.Bone else Spartan.Ash.copy(alpha = 0.4f)
        if (icon != null) {
            ControlGlyph(icon, Modifier.size(size * 0.42f), tint)
        } else if (label != null) {
            Text(label, style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.04.sp), color = tint)
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Text(text.uppercase(), style = MaterialTheme.typography.titleMedium, color = Spartan.Ash)
        Spacer(Modifier.height(6.dp))
        SpearDivider(Modifier.fillMaxWidth().height(8.dp))
    }
}

@Composable
fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    SpartanCard(modifier.fillMaxWidth(), contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label.uppercase(), style = MaterialTheme.typography.titleSmall, color = Spartan.Ash, modifier = Modifier.weight(1f))
            ControlButton(ControlIcon.MINUS, "Decrease $label", onMinus, size = 40.dp, enabled = enabled)
            Text(
                value,
                style = TimerStyle.copy(fontSize = 30.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(92.dp),
            )
            ControlButton(ControlIcon.PLUS, "Increase $label", onPlus, size = 40.dp, enabled = enabled)
        }
    }
}
