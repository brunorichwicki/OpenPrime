package com.openprime.cas.ui.apps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.engine.FastMathEvaluator
import com.openprime.cas.model.ActiveApp
import com.openprime.cas.model.AppView
import com.openprime.cas.model.PrimeUiState
import com.openprime.cas.ui.theme.LocalPrimeColors
import com.openprime.cas.viewmodel.PrimeViewModel
import kotlin.math.*

@Composable
fun PolarParametricView(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    val isPolar = state.activeApp == ActiveApp.POLAR
    val colors = LocalPrimeColors.current

    when (state.appView) {
        AppView.SYMB -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(colors.displayBg)
                    .padding(8.dp)
            ) {
                Text(
                    if (isPolar) "Curvas Polares — R(θ) (use t ou θ)" else "Curvas Paramétricas — X(T), Y(T)",
                    color = colors.shiftCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                if (isPolar) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(state.functionsPolar) { idx, slot ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.keySystem)
                                    .padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = slot.enabled, onCheckedChange = { vm.updateFunctionPolar(idx, enabled = it) })
                                Text(slot.label, color = slot.color, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(48.dp))
                                OutlinedTextField(
                                    value = slot.expression,
                                    onValueChange = { vm.updateFunctionPolar(idx, expr = it, enabled = it.isNotBlank()) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(state.functionsParametric) { idx, slot ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.keySystem)
                                    .padding(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = slot.enabled, onCheckedChange = { vm.updateFunctionParametric(idx, enabled = it) })
                                    Text(slot.label, color = slot.color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                OutlinedTextField(
                                    value = slot.exprX,
                                    onValueChange = { vm.updateFunctionParametric(idx, exprX = it) },
                                    label = { Text("X(t)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = slot.exprY,
                                    onValueChange = { vm.updateFunctionParametric(idx, exprY = it) },
                                    label = { Text("Y(t)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        AppView.PLOT -> {
            var scale by remember { mutableFloatStateOf(42f) }
            var panOffset by remember { mutableStateOf(Offset.Zero) }

            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(colors.displayBg)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(10f, 300f)
                                panOffset += pan
                            }
                        }
                ) {
                    val cx = size.width / 2f + panOffset.x
                    val cy = size.height / 2f + panOffset.y

                    if (isPolar) {
                        for (r in 1..6) {
                            drawCircle(colors.gridLine, radius = r * scale, center = Offset(cx, cy), style = Stroke(1f))
                        }
                        for (deg in 0 until 360 step 30) {
                            val rad = Math.toRadians(deg.toDouble())
                            drawLine(
                                colors.gridLine,
                                Offset(cx, cy),
                                Offset(cx + (cos(rad) * 6 * scale).toFloat(), cy - (sin(rad) * 6 * scale).toFloat()),
                                strokeWidth = 1f
                            )
                        }
                    }
                    drawLine(colors.axisLine, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.8f)
                    drawLine(colors.axisLine, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.8f)

                    val steps = 600
                    val tMax = 2.0 * PI
                    if (isPolar) {
                        state.functionsPolar.filter { it.enabled && it.expression.isNotBlank() }.forEach { slot ->
                            val compiled = FastMathEvaluator.compile(slot.expression) ?: return@forEach
                            val path = Path()
                            var started = false
                            for (i in 0..steps) {
                                val t = tMax * i / steps
                                val r = compiled.evalX(t, state.angleUnit)
                                if (!r.isFinite()) { started = false; continue }
                                val sx = cx + (r * cos(t) * scale).toFloat()
                                val sy = cy - (r * sin(t) * scale).toFloat()
                                if (!started) { path.moveTo(sx, sy); started = true } else path.lineTo(sx, sy)
                            }
                            drawPath(path, color = slot.color, style = Stroke(3f))
                        }
                    } else {
                        state.functionsParametric.filter { it.enabled && it.exprX.isNotBlank() && it.exprY.isNotBlank() }.forEach { slot ->
                            val cxExpr = FastMathEvaluator.compile(slot.exprX) ?: return@forEach
                            val cyExpr = FastMathEvaluator.compile(slot.exprY) ?: return@forEach
                            val path = Path()
                            var started = false
                            for (i in 0..steps) {
                                val t = tMax * i / steps
                                val x = cxExpr.evalX(t, state.angleUnit)
                                val y = cyExpr.evalX(t, state.angleUnit)
                                if (!x.isFinite() || !y.isFinite()) { started = false; continue }
                                val sx = cx + (x * scale).toFloat()
                                val sy = cy - (y * scale).toFloat()
                                if (!started) { path.moveTo(sx, sy); started = true } else path.lineTo(sx, sy)
                            }
                            drawPath(path, color = slot.color, style = Stroke(3f))
                        }
                    }
                }

                Text(
                    text = if (isPolar) "Polar R(θ) • θ ∈ [0, 2π]" else "Paramétrico (X(t), Y(t)) • t ∈ [0, 2π]",
                    color = colors.shiftCyan,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.statusBg.copy(alpha = 0.8f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        AppView.NUM -> {
            val steps = 24
            Column(modifier = modifier.fillMaxSize().background(colors.displayBg).padding(8.dp)) {
                Text(if (isPolar) "Tabela Polar (θ em rad)" else "Tabela Paramétrica (t em rad)", color = colors.shiftCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                LazyColumn {
                    items(steps + 1) { i ->
                        val t = (2.0 * PI) * i / steps
                        val text = if (isPolar) {
                            val slot = state.functionsPolar.firstOrNull { it.enabled }
                            val r = slot?.let { FastMathEvaluator.compile(it.expression)?.evalX(t, state.angleUnit) } ?: Double.NaN
                            "θ=${FastMathEvaluator.formatDouble(t, 3)}  →  R=${FastMathEvaluator.formatDouble(r, 4)}"
                        } else {
                            val slot = state.functionsParametric.firstOrNull { it.enabled }
                            val x = slot?.let { FastMathEvaluator.compile(it.exprX)?.evalX(t, state.angleUnit) } ?: Double.NaN
                            val y = slot?.let { FastMathEvaluator.compile(it.exprY)?.evalX(t, state.angleUnit) } ?: Double.NaN
                            "t=${FastMathEvaluator.formatDouble(t, 3)}  →  (${FastMathEvaluator.formatDouble(x, 3)}, ${FastMathEvaluator.formatDouble(y, 3)})"
                        }
                        Text(text, color = colors.keyTextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(vertical = 3.dp))
                    }
                }
            }
        }
    }
}
