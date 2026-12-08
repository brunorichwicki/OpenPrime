package com.openprime.cas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.model.*
import com.openprime.cas.ui.theme.LocalPrimeColors

@Composable
fun StatusBar(
    state: PrimeUiState,
    onToggleMode: () -> Unit,
    onCycleAngle: () -> Unit,
    onToggleEntry: () -> Unit,
    onToggleExact: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenSetup: () -> Unit
) {
    val colors = LocalPrimeColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.statusBg)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val modeText = if (state.activeApp == ActiveApp.CALCULATOR) {
                state.calcMode.name
            } else {
                state.activeApp.title.uppercase()
            }
            val modeColor = if (state.calcMode == CalcMode.CAS && state.activeApp == ActiveApp.CALCULATOR) {
                colors.casAccent
            } else {
                colors.homeAccent
            }
            StatusChip(
                text = modeText,
                bg = modeColor.copy(alpha = 0.20f),
                fg = modeColor,
                onClick = onToggleMode
            )

            StatusChip(
                text = state.angleUnit.label,
                bg = colors.keySystem,
                fg = colors.keyTextPrimary,
                onClick = onCycleAngle
            )

            StatusChip(
                text = if (state.entryMode == EntryMode.RPN) "RPN" else "ALG",
                bg = if (state.entryMode == EntryMode.RPN) colors.alphaAmber.copy(alpha = 0.22f) else colors.keySystem,
                fg = if (state.entryMode == EntryMode.RPN) colors.alphaAmber else colors.keyTextSecondary,
                onClick = onToggleEntry
            )

            StatusChip(
                text = if (state.exactMode) "EXATO" else "APROX",
                bg = colors.keySystem,
                fg = if (state.exactMode) colors.shiftCyan else colors.keyTextSecondary,
                onClick = onToggleExact
            )

            if (state.shiftActive) {
                StatusChip(text = "SHIFT", bg = colors.shiftCyan, fg = Color(0xFF04131C), onClick = {})
            }
            if (state.alphaActive) {
                StatusChip(
                    text = if (state.alphaLock) "A-LOCK" else "ALPHA",
                    bg = colors.alphaAmber,
                    fg = Color(0xFF1A1000),
                    onClick = {}
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusChip(
                text = if (state.fullscreenDisplay) "⌨" else "⛶",
                bg = colors.keySystem,
                fg = colors.keyTextPrimary,
                onClick = onToggleFullscreen
            )
            StatusChip(
                text = "⚙",
                bg = colors.keySystem,
                fg = colors.keyTextPrimary,
                onClick = onOpenSetup
            )
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
