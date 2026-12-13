package com.panosdim.moneytrack.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand palette (teal / green)
val Teal80 = Color(0xFF7FD9CB)
val TealGrey80 = Color(0xFFB1CCC6)
val Mint80 = Color(0xFFA8CBE8)

val Teal40 = Color(0xFF006B5F)
val TealGrey40 = Color(0xFF4A635F)
val Mint40 = Color(0xFF446179)

@Immutable
data class MoneyColors(
    val income: Color,
    val expense: Color,
    val category: Color,
)

val LightMoneyColors = MoneyColors(
    income = Color(0xFF1B7F3B),
    expense = Color(0xFFB3261E),
    category = Color(0xFF7A6A00),
)

val DarkMoneyColors = MoneyColors(
    income = Color(0xFF6EDC8C),
    expense = Color(0xFFFFB4AB),
    category = Color(0xFFE3D25C),
)

val LocalMoneyColors = staticCompositionLocalOf { LightMoneyColors }

val moneyColors: MoneyColors
    @Composable
    @ReadOnlyComposable
    get() = LocalMoneyColors.current
