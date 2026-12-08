package com.openprime.cas.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.engine.FastMathEvaluator
import com.openprime.cas.model.AngleUnit
import com.openprime.cas.ui.theme.LocalPrimeColors

@Composable
fun SpreadsheetAppView(modifier: Modifier = Modifier) {
    val colors = LocalPrimeColors.current
    val cols = listOf("A", "B", "C", "D")
    val rows = 12

    val cells = remember {
        mutableStateMapOf(
            "A1" to "10", "B1" to "25", "C1" to "=A1+B1", "D1" to "=C1*2",
            "A2" to "15", "B2" to "30", "C2" to "=A2+B2", "D2" to "=C2*2",
            "A3" to "=SUM(A1:A2)", "B3" to "=AVG(B1:B2)"
        )
    }
    var selectedCell by remember { mutableStateOf("C1") }
    var editorText by remember(selectedCell) { mutableStateOf(cells[selectedCell].orEmpty()) }

    fun evalCell(ref: String, visited: MutableSet<String> = mutableSetOf()): Double {
        if (!visited.add(ref)) return Double.NaN
        val raw = cells[ref]?.trim() ?: return 0.0
        if (raw.isEmpty()) return 0.0
        if (!raw.startsWith("=")) return raw.toDoubleOrNull() ?: Double.NaN

        var formula = raw.drop(1).uppercase().trim()

        val rangeRegex = Regex("(SUM|AVG|MIN|MAX)\\(([A-D])(\\d+):([A-D])(\\d+)\\)")
        formula = rangeRegex.replace(formula) { m ->
            val fn = m.groupValues[1]
            val c1 = cols.indexOf(m.groupValues[2])
            val r1 = m.groupValues[3].toInt()
            val c2 = cols.indexOf(m.groupValues[4])
            val r2 = m.groupValues[5].toInt()
            val vals = mutableListOf<Double>()
            for (c in minOf(c1, c2)..maxOf(c1, c2)) {
                for (r in minOf(r1, r2)..maxOf(r1, r2)) {
                    val v = evalCell("${cols[c]}$r", visited.toMutableSet())
                    if (v.isFinite()) vals.add(v)
                }
            }
            val res = when (fn) {
                "SUM" -> vals.sum()
                "AVG" -> if (vals.isEmpty()) 0.0 else vals.average()
                "MIN" -> vals.minOrNull() ?: 0.0
                "MAX" -> vals.maxOrNull() ?: 0.0
                else -> 0.0
            }
            res.toString()
        }

        val cellRegex = Regex("\\b([A-D])(\\d+)\\b")
        formula = cellRegex.replace(formula) { m ->
            val v = evalCell(m.value, visited.toMutableSet())
            "($v)"
        }

        return FastMathEvaluator.compile(formula)?.eval(emptyMap(), AngleUnit.RAD) ?: Double.NaN
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .padding(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(selectedCell, color = colors.shiftCyan, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            OutlinedTextField(
                value = editorText,
                onValueChange = {
                    editorText = it
                    cells[selectedCell] = it
                },
                placeholder = { Text("Valor ou =A1+B1, =SUM(A1:A5)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().background(colors.keySystem)) {
            Box(Modifier.width(26.dp).padding(4.dp))
            cols.forEach { c ->
                Box(Modifier.weight(1f).padding(4.dp), contentAlignment = Alignment.Center) {
                    Text(c, color = colors.shiftCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(rows) { rIdx ->
                val r = rIdx + 1
                Row(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.width(26.dp).background(colors.keySystem).padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$r", color = colors.keyTextSecondary, fontSize = 10.sp)
                    }
                    cols.forEach { c ->
                        val ref = "$c$r"
                        val raw = cells[ref].orEmpty()
                        val display = if (raw.startsWith("=")) {
                            FastMathEvaluator.formatDouble(evalCell(ref), 3)
                        } else raw
                        val isSel = ref == selectedCell
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (isSel) 1.5.dp else 0.5.dp,
                                    color = if (isSel) colors.shiftCyan else colors.displayBorder
                                )
                                .background(if (isSel) colors.shiftCyan.copy(alpha = 0.14f) else colors.displayBg)
                                .clickable { selectedCell = ref }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = display,
                                color = colors.keyTextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
