package com.openprime.cas.ui.apps

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.engine.FastMathEvaluator
import com.openprime.cas.model.AppView
import com.openprime.cas.model.PrimeUiState
import com.openprime.cas.ui.theme.LocalPrimeColors
import com.openprime.cas.viewmodel.PrimeViewModel
import kotlin.math.*

@Composable
fun Function2DView(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    when (state.appView) {
        AppView.SYMB -> Function2DSymbView(state, vm, modifier)
        AppView.PLOT -> Function2DPlotView(state, vm, modifier)
        AppView.NUM -> Function2DNumView(state, vm, modifier)
    }
}

@Composable
private fun Function2DSymbView(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .padding(8.dp)
    ) {
        Text(
            "Função 2D — Definição Simbólica (Symb)",
            color = colors.shiftCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(state.functions2D) { idx, slot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.keySystem)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = slot.enabled,
                        onCheckedChange = { vm.updateFunction2D(idx, enabled = it) }
                    )
                    Text(
                        text = slot.label,
                        color = slot.color,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.width(50.dp)
                    )
                    OutlinedTextField(
                        value = slot.expression,
                        onValueChange = { vm.updateFunction2D(idx, expr = it, enabled = it.isNotBlank()) },
                        placeholder = { Text("ex: sin(x)*x", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = colors.keyTextPrimary
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun Function2DPlotView(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current
    val vp = state.viewport2D

    val compiledFunctions = remember(state.functions2D) {
        state.functions2D.mapIndexedNotNull { idx, slot ->
            if (slot.enabled && slot.expression.isNotBlank()) {
                FastMathEvaluator.compile(slot.expression)?.let { Triple(idx, slot, it) }
            } else null
        }
    }

    val activeTraceFunc = compiledFunctions.firstOrNull { it.first == vp.traceSlotIndex }
        ?: compiledFunctions.firstOrNull()

    val traceInfo = remember(vp.traceX, vp.traceEnabled, activeTraceFunc, state.angleUnit) {
        if (!vp.traceEnabled || activeTraceFunc == null) null
        else {
            val y = activeTraceFunc.third.evalX(vp.traceX, state.angleUnit)
            val dy = FastMathEvaluator.derivative(activeTraceFunc.third, vp.traceX, state.angleUnit)
            Triple(activeTraceFunc.second.label, y, dy)
        }
    }

    val integralValue = remember(vp.integralFrom, vp.integralTo, activeTraceFunc, state.angleUnit) {
        if (vp.integralFrom != null && vp.integralTo != null && activeTraceFunc != null) {
            FastMathEvaluator.integrateSimpson(
                activeTraceFunc.third,
                vp.integralFrom,
                vp.integralTo,
                state.angleUnit
            )
        } else null
    }

    val rootsList = remember(vp.showRoots, vp.xMin, vp.xMax, activeTraceFunc, state.angleUnit) {
        if (vp.showRoots && activeTraceFunc != null) {
            FastMathEvaluator.findRoots(activeTraceFunc.third, vp.xMin, vp.xMax, state.angleUnit)
        } else emptyList()
    }

    val extremaList = remember(vp.showExtrema, vp.xMin, vp.xMax, activeTraceFunc, state.angleUnit) {
        if (vp.showExtrema && activeTraceFunc != null) {
            FastMathEvaluator.findExtrema(activeTraceFunc.third, vp.xMin, vp.xMax, state.angleUnit)
        } else emptyList()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
    ) {
        val labelPaint = remember(colors.keyTextSecondary) {
            Paint().apply {
                color = colors.keyTextSecondary.toArgb()
                textSize = 24f
                isAntiAlias = true
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(vp.traceEnabled, vp.xMin, vp.xMax, vp.yMin, vp.yMax) {
                    if (vp.traceEnabled) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val normX = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val worldX = vp.xMin + normX * (vp.xMax - vp.xMin)
                            vm.updateViewport2D { it.copy(traceX = worldX) }
                        }
                    } else {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val w = size.width.coerceAtLeast(1).toDouble()
                            val h = size.height.coerceAtLeast(1).toDouble()
                            val spanX = vp.xMax - vp.xMin
                            val spanY = vp.yMax - vp.yMin
                            val dxWorld = -pan.x / w * spanX
                            val dyWorld = pan.y / h * spanY
                            val z = if (zoom > 0.01f) 1.0 / zoom.toDouble() else 1.0
                            val cx = (vp.xMin + vp.xMax) / 2.0 + dxWorld
                            val cy = (vp.yMin + vp.yMax) / 2.0 + dyWorld
                            val newHalfW = (spanX * 0.5 * z).coerceIn(1e-4, 1e6)
                            val newHalfH = (spanY * 0.5 * z).coerceIn(1e-4, 1e6)
                            vm.updateViewport2D {
                                it.copy(
                                    xMin = cx - newHalfW,
                                    xMax = cx + newHalfW,
                                    yMin = cy - newHalfH,
                                    yMax = cy + newHalfH
                                )
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            fun toScreenX(x: Double): Float = ((x - vp.xMin) / (vp.xMax - vp.xMin) * w).toFloat()
            fun toScreenY(y: Double): Float = ((vp.yMax - y) / (vp.yMax - vp.yMin) * h).toFloat()

            if (vp.showGrid) {
                val stepX = niceStep((vp.xMax - vp.xMin) / 6.0)
                val stepY = niceStep((vp.yMax - vp.yMin) / 5.0)
                var gx = ceil(vp.xMin / stepX) * stepX
                while (gx <= vp.xMax) {
                    val sx = toScreenX(gx)
                    drawLine(colors.gridLine, Offset(sx, 0f), Offset(sx, h), strokeWidth = 1f)
                    if (abs(gx) > stepX * 0.01) {
                        val axisY = toScreenY(0.0).coerceIn(26f, h - 10f)
                        drawContext.canvas.nativeCanvas.drawText(
                            FastMathEvaluator.formatDouble(gx, 2), sx + 3f, axisY - 4f, labelPaint
                        )
                    }
                    gx += stepX
                }
                var gy = ceil(vp.yMin / stepY) * stepY
                while (gy <= vp.yMax) {
                    val sy = toScreenY(gy)
                    drawLine(colors.gridLine, Offset(0f, sy), Offset(w, sy), strokeWidth = 1f)
                    if (abs(gy) > stepY * 0.01) {
                        val axisX = toScreenX(0.0).coerceIn(6f, w - 50f)
                        drawContext.canvas.nativeCanvas.drawText(
                            FastMathEvaluator.formatDouble(gy, 2), axisX + 5f, sy - 3f, labelPaint
                        )
                    }
                    gy += stepY
                }
            }

            val zeroX = toScreenX(0.0)
            val zeroY = toScreenY(0.0)
            if (zeroX in 0f..w) {
                drawLine(colors.axisLine, Offset(zeroX, 0f), Offset(zeroX, h), strokeWidth = 2f)
            }
            if (zeroY in 0f..h) {
                drawLine(colors.axisLine, Offset(0f, zeroY), Offset(w, zeroY), strokeWidth = 2f)
            }

            if (vp.integralFrom != null && vp.integralTo != null && activeTraceFunc != null) {
                val a = min(vp.integralFrom, vp.integralTo)
                val b = max(vp.integralFrom, vp.integralTo)
                val areaPath = Path()
                val nSteps = 90
                areaPath.moveTo(toScreenX(a), toScreenY(0.0))
                for (i in 0..nSteps) {
                    val x = a + (b - a) * i / nSteps
                    val y = activeTraceFunc.third.evalX(x, state.angleUnit)
                    if (y.isFinite()) {
                        areaPath.lineTo(toScreenX(x), toScreenY(y).coerceIn(-h, 2 * h))
                    }
                }
                areaPath.lineTo(toScreenX(b), toScreenY(0.0))
                areaPath.close()
                drawPath(areaPath, color = activeTraceFunc.second.color.copy(alpha = 0.28f))
            }

            val samples = (w / 2f).toInt().coerceIn(220, 600)
            compiledFunctions.forEach { (_, slot, expr) ->
                val path = Path()
                var penDown = false
                var prevScreenY = 0f
                for (i in 0..samples) {
                    val sx = w * i / samples
                    val wx = vp.xMin + (vp.xMax - vp.xMin) * i / samples
                    val wy = expr.evalX(wx, state.angleUnit)
                    if (!wy.isFinite()) {
                        penDown = false
                        continue
                    }
                    val sy = toScreenY(wy)
                    if (sy < -h * 1.5f || sy > h * 2.5f) {
                        penDown = false
                        continue
                    }
                    if (!penDown || abs(sy - prevScreenY) > h * 0.85f) {
                        path.moveTo(sx, sy)
                        penDown = true
                    } else {
                        path.lineTo(sx, sy)
                    }
                    prevScreenY = sy
                }
                drawPath(path, color = slot.color, style = Stroke(width = 3.2f))
            }

            rootsList.forEach { (rx, ry) ->
                val p = Offset(toScreenX(rx), toScreenY(ry))
                drawCircle(Color(0xFF4ADE80), radius = 7f, center = p)
                drawCircle(Color.Black, radius = 3f, center = p)
            }

            extremaList.forEach { (ex, ey) ->
                val p = Offset(toScreenX(ex), toScreenY(ey))
                drawCircle(Color(0xFFF59E0B), radius = 7f, center = p)
                drawCircle(Color.Black, radius = 3f, center = p)
            }

            if (vp.traceEnabled && traceInfo != null && traceInfo.second.isFinite()) {
                val tx = toScreenX(vp.traceX)
                val ty = toScreenY(traceInfo.second)
                drawLine(colors.shiftCyan.copy(alpha = 0.5f), Offset(tx, 0f), Offset(tx, h), strokeWidth = 1.5f)
                drawLine(colors.shiftCyan.copy(alpha = 0.5f), Offset(0f, ty), Offset(w, ty), strokeWidth = 1.5f)
                drawCircle(colors.shiftCyan, radius = 8f, center = Offset(tx, ty))
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.statusBg.copy(alpha = 0.82f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            if (traceInfo != null) {
                Text(
                    text = "${traceInfo.first}: x=${FastMathEvaluator.formatDouble(vp.traceX, 3)}  y=${FastMathEvaluator.formatDouble(traceInfo.second, 4)}  dy/dx=${FastMathEvaluator.formatDouble(traceInfo.third, 3)}",
                    color = colors.shiftCyan,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = "X:[${FastMathEvaluator.formatDouble(vp.xMin, 2)}, ${FastMathEvaluator.formatDouble(vp.xMax, 2)}]  Y:[${FastMathEvaluator.formatDouble(vp.yMin, 2)}, ${FastMathEvaluator.formatDouble(vp.yMax, 2)}]",
                    color = colors.keyTextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (rootsList.isNotEmpty()) {
                val rootsTxt = rootsList.take(4).joinToString(", ") { FastMathEvaluator.formatDouble(it.first, 3) }
                Text("Raízes: $rootsTxt", color = Color(0xFF4ADE80), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            if (extremaList.isNotEmpty()) {
                val extTxt = extremaList.take(3).joinToString(" | ") {
                    "(${FastMathEvaluator.formatDouble(it.first, 2)}, ${FastMathEvaluator.formatDouble(it.second, 2)})"
                }
                Text("Extremos: $extTxt", color = Color(0xFFF59E0B), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            if (integralValue != null) {
                Text(
                    text = "∫[${FastMathEvaluator.formatDouble(vp.integralFrom!!, 1)}, ${FastMathEvaluator.formatDouble(vp.integralTo!!, 1)}] = ${FastMathEvaluator.formatDouble(integralValue, 5)}",
                    color = colors.shiftCyan,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun Function2DNumView(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current
    val cfg = state.numTableConfig
    var startText by remember(cfg.start) { mutableStateOf(FastMathEvaluator.formatDouble(cfg.start, 2)) }
    var stepText by remember(cfg.step) { mutableStateOf(FastMathEvaluator.formatDouble(cfg.step, 2)) }

    val activeFuncs = remember(state.functions2D) {
        state.functions2D.filter { it.enabled && it.expression.isNotBlank() }
            .mapNotNull { slot -> FastMathEvaluator.compile(slot.expression)?.let { slot to it } }
            .take(3)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .padding(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = startText,
                onValueChange = {
                    startText = it
                    it.toDoubleOrNull()?.let { s -> vm.updateNumTableConfig(s, cfg.step) }
                },
                label = { Text("Início X", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = stepText,
                onValueChange = {
                    stepText = it
                    it.toDoubleOrNull()?.let { st -> if (st > 0) vm.updateNumTableConfig(cfg.start, st) }
                },
                label = { Text("Passo ΔX", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.keySystem)
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text("X", color = colors.shiftCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(0.9f))
            activeFuncs.forEach { (slot, _) ->
                Text(slot.label, color = slot.color, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1f))
            }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(cfg.rows) { row ->
                val x = cfg.start + row * cfg.step
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (row % 2 == 0) colors.displayBg else colors.background.copy(alpha = 0.4f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        FastMathEvaluator.formatDouble(x, 3),
                        color = colors.keyTextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(0.9f)
                    )
                    activeFuncs.forEach { (_, compiled) ->
                        val y = compiled.evalX(x, state.angleUnit)
                        Text(
                            FastMathEvaluator.formatDouble(y, 4),
                            color = colors.keyTextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private fun niceStep(rough: Double): Double {
    if (!rough.isFinite() || rough <= 0) return 1.0
    val exp = floor(log10(rough))
    val frac = rough / 10.0.pow(exp)
    val nice = when {
        frac < 1.5 -> 1.0
        frac < 3.5 -> 2.0
        frac < 7.5 -> 5.0
        else -> 10.0
    }
    return nice * 10.0.pow(exp)
}
