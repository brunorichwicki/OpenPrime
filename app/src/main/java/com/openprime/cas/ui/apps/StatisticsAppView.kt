package com.openprime.cas.ui.apps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.engine.FastMathEvaluator
import com.openprime.cas.ui.theme.LocalPrimeColors
import kotlin.math.sqrt

@Composable
fun StatisticsAppView(modifier: Modifier = Modifier) {
    val colors = LocalPrimeColors.current
    var xDataText by remember { mutableStateOf("1, 2, 3, 4, 5, 6") }
    var yDataText by remember { mutableStateOf("2.1, 3.9, 6.2, 8.1, 9.8, 12.2") }

    val xs = xDataText.split(",", ";", " ").mapNotNull { it.trim().toDoubleOrNull() }
    val ys = yDataText.split(",", ";", " ").mapNotNull { it.trim().toDoubleOrNull() }
    val n = minOf(xs.size, ys.size)

    val statsText = remember(xs, ys) {
        if (xs.isEmpty()) "Insira números separados por vírgula."
        else {
            val meanX = xs.average()
            val sortedX = xs.sorted()
            val medianX = if (sortedX.size % 2 == 1) sortedX[sortedX.size / 2]
            else (sortedX[sortedX.size / 2 - 1] + sortedX[sortedX.size / 2]) / 2.0
            val varX = if (xs.size > 1) xs.sumOf { (it - meanX) * (it - meanX) } / (xs.size - 1) else 0.0
            val sdX = sqrt(varX)

            val sb = StringBuilder()
            sb.appendLine("1-Var (X): n=${xs.size} | Média=${FastMathEvaluator.formatDouble(meanX, 4)} | Med=${FastMathEvaluator.formatDouble(medianX, 4)}")
            sb.appendLine("Desvio Padrão (s)=${FastMathEvaluator.formatDouble(sdX, 4)} | Var=${FastMathEvaluator.formatDouble(varX, 4)}")

            if (n >= 2) {
                val mx = xs.take(n).average()
                val my = ys.take(n).average()
                var sxy = 0.0; var sxx = 0.0; var syy = 0.0
                for (i in 0 until n) {
                    val dx = xs[i] - mx; val dy = ys[i] - my
                    sxy += dx * dy; sxx += dx * dx; syy += dy * dy
                }
                val slope = if (sxx > 1e-12) sxy / sxx else 0.0
                val intercept = my - slope * mx
                val r = if (sxx * syy > 1e-12) sxy / sqrt(sxx * syy) else 0.0
                sb.appendLine("Regressão Linear: y = ${FastMathEvaluator.formatDouble(slope, 4)}·x + ${FastMathEvaluator.formatDouble(intercept, 4)}")
                sb.append("Correlação r=${FastMathEvaluator.formatDouble(r, 4)} | R²=${FastMathEvaluator.formatDouble(r * r, 4)}")
            }
            sb.toString()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Estatística 1-Var / 2-Var & Regressão", color = colors.shiftCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = xDataText, onValueChange = { xDataText = it }, label = { Text("Coluna X (C1)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = yDataText, onValueChange = { yDataText = it }, label = { Text("Coluna Y (C2)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.keySystem)
                .padding(8.dp)
        ) {
            Text(statsText, color = colors.keyTextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }

        if (n >= 2) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.background)
            ) {
                val pad = 18f
                val xMin = xs.take(n).minOrNull()!!; val xMax = xs.take(n).maxOrNull()!!
                val yMin = ys.take(n).minOrNull()!!; val yMax = ys.take(n).maxOrNull()!!
                val spanX = (xMax - xMin).coerceAtLeast(1e-6)
                val spanY = (yMax - yMin).coerceAtLeast(1e-6)
                fun sx(x: Double) = pad + ((x - xMin) / spanX * (size.width - 2 * pad)).toFloat()
                fun sy(y: Double) = size.height - pad - ((y - yMin) / spanY * (size.height - 2 * pad)).toFloat()

                val mx = xs.take(n).average(); val my = ys.take(n).average()
                var sxy = 0.0; var sxx = 0.0
                for (i in 0 until n) { sxy += (xs[i] - mx) * (ys[i] - my); sxx += (xs[i] - mx) * (xs[i] - mx) }
                val a = if (sxx > 1e-12) sxy / sxx else 0.0
                val b = my - a * mx

                drawLine(
                    color = Color(0xFFF59E0B),
                    start = Offset(sx(xMin), sy(a * xMin + b)),
                    end = Offset(sx(xMax), sy(a * xMax + b)),
                    strokeWidth = 3f
                )
                for (i in 0 until n) {
                    drawCircle(color = Color(0xFF22D3EE), radius = 6f, center = Offset(sx(xs[i]), sy(ys[i])))
                }
            }
        }
    }
}
