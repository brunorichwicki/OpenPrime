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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.engine.FastMathEvaluator
import com.openprime.cas.ui.theme.LocalPrimeColors
import kotlin.math.*

@Composable
fun EngineeringAppView(modifier: Modifier = Modifier) {
    val colors = LocalPrimeColors.current
    var tab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Bode G(s)", fontSize = 11.sp) })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Unidades", fontSize = 11.sp) })
            FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Constantes", fontSize = 11.sp) })
        }

        when (tab) {
            0 -> BodePlotSection()
            1 -> UnitConverterSection()
            2 -> ConstantsSection()
        }
    }
}

@Composable
private fun BodePlotSection() {
    val colors = LocalPrimeColors.current
    var numStr by remember { mutableStateOf("10") }
    var denStr by remember { mutableStateOf("1, 1.4, 10") }

    val num = numStr.split(",").mapNotNull { it.trim().toDoubleOrNull() }.ifEmpty { listOf(1.0) }
    val den = denStr.split(",").mapNotNull { it.trim().toDoubleOrNull() }.ifEmpty { listOf(1.0, 1.0) }

    fun evalPolyJw(coeffs: List<Double>, w: Double): Pair<Double, Double> {
        var re = 0.0; var im = 0.0
        val deg = coeffs.size - 1
        for (i in coeffs.indices) {
            val p = deg - i
            val c = coeffs[i]
            val mag = w.pow(p)
            when (p % 4) {
                0 -> re += c * mag
                1 -> im += c * mag
                2 -> re -= c * mag
                3 -> im -= c * mag
            }
        }
        return re to im
    }

    Text("Diagrama de Bode — G(s) = Num(s) / Den(s)", color = colors.shiftCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(value = numStr, onValueChange = { numStr = it }, label = { Text("Num (sⁿ..s⁰)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = denStr, onValueChange = { denStr = it }, label = { Text("Den (sⁿ..s⁰)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.background)
    ) {
        val w = size.width; val h = size.height
        val midY = h * 0.5f
        drawLine(colors.axisLine, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.5f)
        for (d in 1..4) {
            val gx = w * d / 5f
            drawLine(colors.gridLine, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
        }

        val magPath = Path()
        val phasePath = Path()
        val samples = 180
        for (i in 0..samples) {
            val logW = -2.0 + 5.0 * i / samples
            val omega = 10.0.pow(logW)
            val (nr, ni) = evalPolyJw(num, omega)
            val (dr, di) = evalPolyJw(den, omega)
            val mag = hypot(nr, ni) / hypot(dr, di).coerceAtLeast(1e-12)
            val db = 20.0 * log10(mag.coerceAtLeast(1e-6))
            var phase = Math.toDegrees(atan2(ni, nr) - atan2(di, dr))
            while (phase > 180.0) phase -= 360.0
            while (phase < -180.0) phase += 360.0

            val sx = w * i / samples
            val syMag = (midY - ((db + 60.0) / 100.0) * (midY - 8f)).toFloat().coerceIn(4f, midY - 4f)
            val syPhase = (h - ((phase + 180.0) / 360.0) * (midY - 8f)).toFloat().coerceIn(midY + 4f, h - 4f)

            if (i == 0) {
                magPath.moveTo(sx, syMag)
                phasePath.moveTo(sx, syPhase)
            } else {
                magPath.lineTo(sx, syMag)
                phasePath.lineTo(sx, syPhase)
            }
        }
        drawPath(magPath, color = Color(0xFF22D3EE), style = Stroke(2.8f))
        drawPath(phasePath, color = Color(0xFFF59E0B), style = Stroke(2.5f))
    }
    Text("Ciano: Magnitude (dB, -60 a +40) | Âmbar: Fase (-180° a +180°) | ω: 10⁻² a 10³ rad/s", color = colors.keyTextSecondary, fontSize = 10.sp)
}

@Composable
private fun UnitConverterSection() {
    val colors = LocalPrimeColors.current
    var category by remember { mutableIntStateOf(0) }
    var inputVal by remember { mutableStateOf("1") }
    val value = inputVal.toDoubleOrNull() ?: 0.0

    val categories = listOf("Pressão", "Comprimento", "Temperatura", "Potência")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        categories.forEachIndexed { idx, name ->
            FilterChip(selected = category == idx, onClick = { category = idx }, label = { Text(name, fontSize = 10.sp) })
        }
    }
    OutlinedTextField(value = inputVal, onValueChange = { inputVal = it }, label = { Text("Valor base") }, singleLine = true, modifier = Modifier.fillMaxWidth())

    val lines = when (category) {
        0 -> listOf(
            "bar → psi" to value * 14.50377,
            "bar → kPa" to value * 100.0,
            "bar → atm" to value * 0.986923,
            "psi → bar" to value / 14.50377
        )
        1 -> listOf(
            "m → pol (in)" to value * 39.37008,
            "m → pés (ft)" to value * 3.28084,
            "pol (in) → mm" to value * 25.4,
            "km → milhas" to value * 0.621371
        )
        2 -> listOf(
            "°C → °F" to value * 9.0 / 5.0 + 32.0,
            "°C → K" to value + 273.15,
            "°F → °C" to (value - 32.0) * 5.0 / 9.0
        )
        else -> listOf(
            "kW → CV (hp métrico)" to value * 1.35962,
            "kW → HP mecânico" to value * 1.34102,
            "HP → Watts" to value * 745.7
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { (label, res) ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(colors.keySystem).padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, color = colors.keyTextSecondary, fontSize = 12.sp)
                Text(FastMathEvaluator.formatDouble(res, 5), color = colors.shiftCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ConstantsSection() {
    val colors = LocalPrimeColors.current
    val constants = listOf(
        "Velocidade da luz (c)" to "2.99792458 × 10⁸ m/s",
        "Gravidade padrão (g)" to "9.80665 m/s²",
        "Constante de Planck (h)" to "6.62607015 × 10⁻³⁴ J·s",
        "Constante de Boltzmann (kB)" to "1.380649 × 10⁻²³ J/K",
        "Constante dos gases (R)" to "8.3144626 J/(mol·K)",
        "Número de Avogadro (NA)" to "6.02214076 × 10²³ mol⁻¹",
        "Carga elementar (e)" to "1.60217663 × 10⁻¹⁹ C",
        "Permissividade vácuo (ε₀)" to "8.8541878 × 10⁻¹² F/m"
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        constants.forEach { (k, v) ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(colors.keySystem).padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(k, color = colors.keyTextPrimary, fontSize = 11.sp)
                Text(v, color = colors.shiftCyan, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }
    }
}
