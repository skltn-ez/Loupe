package com.sira.loupe.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sira.loupe.R

val AlbertSans = FontFamily(
    Font(R.font.albert_sans_regular, FontWeight.Normal),
    Font(R.font.albert_sans_medium, FontWeight.Medium),
    Font(R.font.albert_sans_semibold, FontWeight.SemiBold),
    Font(R.font.albert_sans_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = AlbertSans,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.sp,
    // Digits of one width, so counters and times don't wobble.
    fontFeatureSettings = "tnum",
)

object LoupeType {
    val tabTitle = style(32, 38, FontWeight.Bold, -0.6)
    val albumTitle = style(26, 30, FontWeight.Bold, -0.5)
    val pageTitle = style(28, 44, FontWeight.Bold, -0.5)
    val sheetTitle = style(20, 26, FontWeight.Bold)
    val row = style(16, 21, FontWeight.SemiBold)
    val rowNote = style(14, 19, FontWeight.Normal)
    val group = style(14, 20, FontWeight.SemiBold)
    val count = style(14, 20, FontWeight.Normal)
    val day = style(15, 20, FontWeight.SemiBold)
    val button = style(15, 20, FontWeight.SemiBold)
    val pill = style(13, 18, FontWeight.SemiBold)
    val plate = style(13, 18, FontWeight.Medium)
    val tile = style(12, 16, FontWeight.SemiBold)
}

private val base = Typography()

val LoupeTypography = Typography(
    bodyLarge = LoupeType.rowNote.copy(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = LoupeType.rowNote,
    labelLarge = LoupeType.button,
    titleSmall = base.titleSmall.copy(fontFamily = AlbertSans),
)
