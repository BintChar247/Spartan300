package com.spartan30.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.spartan30.R

/** Bebas Neue: heavy condensed display face (SIL OFL). */
val Bebas = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))

/** Oswald variable font (SIL OFL); the weight axis is driven by FontWeight. */
val Oswald = FontFamily(
    Font(R.font.oswald, FontWeight.Light),
    Font(R.font.oswald, FontWeight.Normal),
    Font(R.font.oswald, FontWeight.Medium),
    Font(R.font.oswald, FontWeight.SemiBold),
    Font(R.font.oswald, FontWeight.Bold),
)

/** Tabular numerals for every timer readout. */
val TimerStyle = TextStyle(
    fontFamily = Bebas,
    fontFeatureSettings = "tnum",
    letterSpacing = 0.02.em,
    color = Spartan.Bone,
)

val SpartanTypography = Typography(
    displayLarge = TextStyle(fontFamily = Bebas, fontSize = 64.sp, letterSpacing = 0.12.em, lineHeight = 64.sp),
    displayMedium = TextStyle(fontFamily = Bebas, fontSize = 48.sp, letterSpacing = 0.10.em, lineHeight = 50.sp),
    displaySmall = TextStyle(fontFamily = Bebas, fontSize = 38.sp, letterSpacing = 0.08.em, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontFamily = Bebas, fontSize = 34.sp, letterSpacing = 0.08.em),
    headlineMedium = TextStyle(fontFamily = Bebas, fontSize = 28.sp, letterSpacing = 0.08.em),
    headlineSmall = TextStyle(fontFamily = Bebas, fontSize = 24.sp, letterSpacing = 0.08.em),
    titleLarge = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 0.14.em),
    titleMedium = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.14.em),
    titleSmall = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.14.em),
    bodyLarge = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Normal, fontSize = 16.sp, letterSpacing = 0.02.em),
    bodyMedium = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Light, fontSize = 14.sp, letterSpacing = 0.03.em),
    bodySmall = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Light, fontSize = 12.sp, letterSpacing = 0.04.em),
    labelLarge = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 0.22.em),
    labelMedium = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.2.em),
    labelSmall = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.2.em),
)
