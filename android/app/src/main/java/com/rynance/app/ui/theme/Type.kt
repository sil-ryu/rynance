package com.rynance.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Heraldic = FontFamily.Serif
private val Terminal = FontFamily.Monospace
private val Body = FontFamily.SansSerif

/** Headings: serif, wide tracking (render them uppercase via [com.rynance.app.ui.components.RuneTitle]). */
val RynanceTypography = Typography(
    displayLarge = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, letterSpacing = 4.sp),
    displayMedium = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, letterSpacing = 3.sp),
    displaySmall = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = 3.sp),
    headlineLarge = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = 4.sp),
    headlineMedium = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = 3.5.sp),
    headlineSmall = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = 3.sp),
    titleLarge = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = 2.5.sp),
    titleMedium = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 2.sp),
    titleSmall = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 1.8.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Heraldic, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 2.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 1.sp),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.6.sp),
)

/** Monospace styles for money / numbers (terminal feel). */
object NumberStyles {
    val Hero = TextStyle(fontFamily = Terminal, fontWeight = FontWeight.Bold, fontSize = 38.sp, letterSpacing = (-0.5).sp)
    val Large = TextStyle(fontFamily = Terminal, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
    val Medium = TextStyle(fontFamily = Terminal, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    val Body = TextStyle(fontFamily = Terminal, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    val Small = TextStyle(fontFamily = Terminal, fontWeight = FontWeight.Medium, fontSize = 12.sp)
}
