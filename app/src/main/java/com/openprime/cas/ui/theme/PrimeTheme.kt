package com.openprime.cas.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class PrimeColors(
    val background: Color,
    val displayBg: Color,
    val displayBorder: Color,
    val statusBg: Color,
    val keySystem: Color,
    val keyFunction: Color,
    val keyNumber: Color,
    val keyOperator: Color,
    val keyEnter: Color,
    val keyTextPrimary: Color,
    val keyTextSecondary: Color,
    val shiftCyan: Color,
    val alphaAmber: Color,
    val casAccent: Color,
    val homeAccent: Color,
    val errorRed: Color,
    val successGreen: Color,
    val gridLine: Color,
    val axisLine: Color,
    val dpadBg: Color,
    val dpadRing: Color
)

val DarkPrimeColors = PrimeColors(
    background = Color(0xFF0D1014),
    displayBg = Color(0xFF131820),
    displayBorder = Color(0xFF253041),
    statusBg = Color(0xFF0A0D11),
    keySystem = Color(0xFF1A212C),
    keyFunction = Color(0xFF1E2633),
    keyNumber = Color(0xFF263040),
    keyOperator = Color(0xFF1E2D3D),
    keyEnter = Color(0xFF0077B6),
    keyTextPrimary = Color(0xFFF1F5F9),
    keyTextSecondary = Color(0xFF94A3B8),
    shiftCyan = Color(0xFF22D3EE),
    alphaAmber = Color(0xFFF59E0B),
    casAccent = Color(0xFF38BDF8),
    homeAccent = Color(0xFF34D399),
    errorRed = Color(0xFFF87171),
    successGreen = Color(0xFF4ADE80),
    gridLine = Color(0xFF233042),
    axisLine = Color(0xFF64748B),
    dpadBg = Color(0xFF1A222E),
    dpadRing = Color(0xFF334155)
)

val LightPrimeColors = PrimeColors(
    background = Color(0xFFE9EEF5),
    displayBg = Color(0xFFFFFFFF),
    displayBorder = Color(0xFFCBD5E1),
    statusBg = Color(0xFFDFE7F1),
    keySystem = Color(0xFFD8E1EC),
    keyFunction = Color(0xFFE2E8F0),
    keyNumber = Color(0xFFFFFFFF),
    keyOperator = Color(0xFFDBEAFE),
    keyEnter = Color(0xFF0284C7),
    keyTextPrimary = Color(0xFF0F172A),
    keyTextSecondary = Color(0xFF475569),
    shiftCyan = Color(0xFF0284C7),
    alphaAmber = Color(0xFFD97706),
    casAccent = Color(0xFF0284C7),
    homeAccent = Color(0xFF059669),
    errorRed = Color(0xFFDC2626),
    successGreen = Color(0xFF16A34A),
    gridLine = Color(0xFFE2E8F0),
    axisLine = Color(0xFF475569),
    dpadBg = Color(0xFFE2E8F0),
    dpadRing = Color(0xFF94A3B8)
)

val LocalPrimeColors = staticCompositionLocalOf { DarkPrimeColors }

private val DarkMaterialScheme = darkColorScheme(
    primary = Color(0xFF22D3EE),
    secondary = Color(0xFFF59E0B),
    background = Color(0xFF0D1014),
    surface = Color(0xFF131820),
    onPrimary = Color(0xFF04131C),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9)
)

private val LightMaterialScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    secondary = Color(0xFFD97706),
    background = Color(0xFFE9EEF5),
    surface = Color(0xFFFFFFFF),
    onPrimary = Color.White,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A)
)

@Composable
fun PrimeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val primeColors = if (darkTheme) DarkPrimeColors else LightPrimeColors
    val colorScheme = if (darkTheme) DarkMaterialScheme else LightMaterialScheme

    CompositionLocalProvider(LocalPrimeColors provides primeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
