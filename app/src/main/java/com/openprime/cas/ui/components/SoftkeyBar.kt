package com.openprime.cas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.ui.theme.LocalPrimeColors

data class SoftkeyAction(
    val label: String,
    val highlighted: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun SoftkeyBar(
    actions: List<SoftkeyAction>,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.displayBg)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        actions.take(6).forEach { act ->
            val bg = if (act.highlighted) colors.shiftCyan.copy(alpha = 0.22f) else colors.keySystem
            val borderCol = if (act.highlighted) colors.shiftCyan else colors.displayBorder
            val txtCol = if (act.highlighted) colors.shiftCyan else colors.keyTextPrimary

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(bg)
                    .border(1.dp, borderCol, RoundedCornerShape(7.dp))
                    .clickable(onClick = act.onClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = act.label,
                    color = txtCol,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}
