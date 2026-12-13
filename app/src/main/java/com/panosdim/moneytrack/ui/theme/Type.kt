package com.panosdim.moneytrack.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Default = Typography()

// Tabular numbers ("tnum") keep amounts vertically aligned in lists and cards.
private fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    headlineLarge = Default.headlineLarge.tabular(),
    headlineMedium = Default.headlineMedium.tabular(),
    headlineSmall = Default.headlineSmall.tabular(),
    titleLarge = Default.titleLarge.tabular(),
    titleMedium = Default.titleMedium.tabular(),
    titleSmall = Default.titleSmall.tabular(),
)
