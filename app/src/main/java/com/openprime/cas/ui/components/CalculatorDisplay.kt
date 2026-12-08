package com.openprime.cas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.model.EntryMode
import com.openprime.cas.model.PrimeUiState
import com.openprime.cas.ui.theme.LocalPrimeColors

@Composable
fun CalculatorDisplay(
    state: PrimeUiState,
    onReuseExpression: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current
    val listState = rememberLazyListState()

    val itemCount = if (state.entryMode == EntryMode.RPN) state.rpnStack.size else state.history.size
    LaunchedEffect(itemCount) {
        if (itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.displayBg)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        if (state.isComputing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = colors.shiftCyan
            )
            Spacer(Modifier.height(4.dp))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.entryMode == EntryMode.RPN) {
                if (state.rpnStack.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Pilha RPN vazia\nDigite um valor e pressione ENTER",
                            color = colors.keyTextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        itemsIndexed(state.rpnStack) { idx, value ->
                            val level = state.rpnStack.size - idx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onReuseExpression(value) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$level:",
                                    color = if (level == 1) colors.alphaAmber else colors.keyTextSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = value,
                                    color = if (level == 1) colors.shiftCyan else colors.keyTextPrimary,
                                    fontSize = if (level == 1) 19.sp else 16.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End
                                )
                            }
                            HorizontalDivider(color = colors.displayBorder.copy(alpha = 0.4f))
                        }
                    }
                }
            } else {
                if (state.history.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "OpenPrime CAS pronto\nExperimente: int(x^2*exp(x), x) ou laplace(sin(3*t), t, s)",
                            color = colors.keyTextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.history, key = { it.id }) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.background.copy(alpha = 0.45f))
                                    .clickable { onReuseExpression(item.input) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.input,
                                        color = colors.keyTextSecondary,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = if (item.isCas) "CAS" else "NUM",
                                        color = if (item.isCas) colors.casAccent else colors.homeAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.result,
                                    color = if (item.isError) colors.errorRed else colors.keyTextPrimary,
                                    fontSize = 16.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!item.isError) onReuseExpression(item.result)
                                        }
                                )
                                if (item.numericApprox != null) {
                                    Text(
                                        text = "≈ ${item.numericApprox}",
                                        color = colors.shiftCyan.copy(alpha = 0.85f),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.statusToast != null) {
            Text(
                text = state.statusToast,
                color = colors.alphaAmber,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        val cursor = state.cursorPos.coerceIn(0, state.inputText.length)
        val displayLine = state.inputText.substring(0, cursor) + "│" + state.inputText.substring(cursor)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.background)
                .border(1.dp, colors.shiftCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = if (state.inputText.isEmpty()) "› │" else "› $displayLine",
                color = colors.keyTextPrimary,
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
