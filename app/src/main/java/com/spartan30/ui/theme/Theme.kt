package com.spartan30.ui.theme

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SpartanColors = darkColorScheme(
    primary = Spartan.Crimson,
    onPrimary = Spartan.Bone,
    primaryContainer = Spartan.Ember,
    onPrimaryContainer = Spartan.Bone,
    inversePrimary = Spartan.BattleRed,
    secondary = Spartan.BattleRed,
    onSecondary = Spartan.Bone,
    secondaryContainer = Spartan.Ember,
    onSecondaryContainer = Spartan.Bone,
    tertiary = Spartan.BattleRed,
    onTertiary = Spartan.Bone,
    tertiaryContainer = Spartan.Ember,
    onTertiaryContainer = Spartan.Bone,
    background = Spartan.Obsidian,
    onBackground = Spartan.Bone,
    surface = Spartan.Obsidian,
    onSurface = Spartan.Bone,
    surfaceVariant = Spartan.Charcoal,
    onSurfaceVariant = Spartan.Ash,
    surfaceTint = Spartan.Crimson,
    inverseSurface = Spartan.Bone,
    inverseOnSurface = Spartan.Obsidian,
    error = Spartan.BattleRed,
    onError = Spartan.Bone,
    errorContainer = Spartan.Ember,
    onErrorContainer = Spartan.Bone,
    outline = Spartan.BorderIdle,
    outlineVariant = Spartan.BorderIdle,
    scrim = Spartan.Obsidian,
    surfaceBright = Spartan.Charcoal,
    surfaceDim = Spartan.Obsidian,
    surfaceContainer = Spartan.Charcoal,
    surfaceContainerHigh = Spartan.Charcoal,
    surfaceContainerHighest = Spartan.Charcoal,
    surfaceContainerLow = Spartan.Charcoal,
    surfaceContainerLowest = Spartan.Obsidian,
)

/** Angular, battle-forged geometry. */
val SpartanCorner = RoundedCornerShape(4.dp)
val Chamfer = CutCornerShape(CornerSize(10.dp))
val ChamferSmall = CutCornerShape(CornerSize(6.dp))

private val SpartanShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = SpartanCorner,
    medium = SpartanCorner,
    large = SpartanCorner,
    extraLarge = SpartanCorner,
)

@Composable
fun SpartanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SpartanColors,
        typography = SpartanTypography,
        shapes = SpartanShapes,
        content = content,
    )
}
