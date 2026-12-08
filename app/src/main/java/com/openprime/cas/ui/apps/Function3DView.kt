package com.openprime.cas.ui.apps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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

private data class Quad3D(
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val p4: Offset,
    val depth: Float,
    val zNorm: Float
)

@Composable
fun Function3DView(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    when (state.appView) {
        AppView.SYMB -> Function3DSymbView(state, vm, modifier)
        AppView.PLOT -> Function3DPlotView(state, vm, modifier)
        AppView.NUM -> Function3DNumView(state, modifier)
    }
}

@Composable
private fun Function3DSymbView(state: PrimeUiState, vm: PrimeViewModel, modifier: Modifier) {
    val colors = LocalPrimeColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .padding(8.dp)
    ) {
        Text("Superfícies 3D — Z(X, Y)", color = colors.shiftCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(state.functions3D) { idx, slot ->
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
                        onCheckedChange = { vm.updateFunction3D(idx, enabled = it) }
                    )
                    Text(
                        slot.label,
                        color = slot.color,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.width(62.dp)
                    )
                    OutlinedTextField(
                        value = slot.expression,
                        onValueChange = { vm.updateFunction3D(idx, expr = it, enabled = it.isNotBlank()) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = colors.keyTextPrimary
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun Function3DPlotView(state: PrimeUiState, vm: PrimeViewModel, modifier: Modifier) {
    val colors = LocalPrimeColors.current
    val vp = state.viewport3D

    val activeSlot = state.functions3D.firstOrNull { it.enabled && it.expression.isNotBlank() }
    val compiled = remember(activeSlot?.expression) {
        activeSlot?.expression?.let { FastMathEvaluator.compile(it) }
    }

    val grid = remember(compiled, vp.xMin, vp.xMax, vp.yMin, vp.yMax, vp.gridResolution, state.angleUnit) {
        val n = vp.gridResolution
        val arr = Array(n + 1) { DoubleArray(n + 1) }
        var zMin = Double.POSITIVE_INFINITY
        var zMax = Double.NEGATIVE_INFINITY
        if (compiled != null) {
            for (ix in 0..n) {
                val x = vp.xMin + (vp.xMax - vp.xMin) * ix / n
                for (iy in 0..n) {
                    val y = vp.yMin + (vp.yMax - vp.yMin) * iy / n
                    val z = compiled.evalXY(x, y, state.angleUnit).coerceIn(-20.0, 20.0)
                    arr[ix][iy] = z
                    if (z.isFinite()) {
                        if (z < zMin) zMin = z
                        if (z > zMax) zMax = z
                    }
                }
            }
        }
        if (!zMin.isFinite() || abs(zMax - zMin) < 1e-6) {
            zMin = -1.0; zMax = 1.0
        }
        Triple(arr, zMin, zMax)
    }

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
                        vm.updateViewport3D { cur ->
                            cur.copy(
                                yawDeg = cur.yawDeg + pan.x * 0.45f,
                                pitchDeg = (cur.pitchDeg + pan.y * 0.45f).coerceIn(-85f, 85f),
                                zoom = (cur.zoom * zoom).coerceIn(0.45f, 2.8f)
                            )
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val scale = min(w, h) * 0.28f * vp.zoom

            val yaw = Math.toRadians(vp.yawDeg.toDouble())
            val pitch = Math.toRadians(vp.pitchDeg.toDouble())
            val cosY = cos(yaw); val sinY = sin(yaw)
            val cosP = cos(pitch); val sinP = sin(pitch)

            fun project(xNorm: Double, yNorm: Double, zNorm: Double): Pair<Offset, Float> {
                val rx = xNorm * cosY - yNorm * sinY
                val ry = xNorm * sinY + yNorm * cosY
                val ry2 = ry * cosP - zNorm * sinP
                val rz2 = ry * sinP + zNorm * cosP
                val persp = 4.2 / (4.2 - ry2 * 0.55)
                val sx = cx + (rx * scale * persp).toFloat()
                val sy = cy - (rz2 * scale * persp).toFloat()
                return Offset(sx, sy) to ry2.toFloat()
            }

            val origin = project(0.0, 0.0, 0.0).first
            val xAxis = project(1.25, 0.0, 0.0).first
            val yAxis = project(0.0, 1.25, 0.0).first
            val zAxis = project(0.0, 0.0, 1.25).first
            drawLine(Color(0xFFF87171), origin, xAxis, strokeWidth = 2.5f)
            drawLine(Color(0xFF4ADE80), origin, yAxis, strokeWidth = 2.5f)
            drawLine(Color(0xFF38BDF8), origin, zAxis, strokeWidth = 2.5f)

            val (zGrid, zMin, zMax) = grid
            val n = vp.gridResolution
            val projectedPts = Array(n + 1) { Array(n + 1) { Offset.Zero to 0f } }

            for (ix in 0..n) {
                val xn = -1.0 + 2.0 * ix / n
                for (iy in 0..n) {
                    val yn = -1.0 + 2.0 * iy / n
                    val z = zGrid[ix][iy]
                    val zn = if (z.isFinite()) ((z - zMin) / (zMax - zMin) * 1.4 - 0.7) else 0.0
                    projectedPts[ix][iy] = project(xn, yn, zn)
                }
            }

            val quads = ArrayList<Quad3D>(n * n)
            for (ix in 0 until n) {
                for (iy in 0 until n) {
                    val z00 = zGrid[ix][iy]
                    val z10 = zGrid[ix + 1][iy]
                    val z11 = zGrid[ix + 1][iy + 1]
                    val z01 = zGrid[ix][iy + 1]
                    if (!z00.isFinite() || !z10.isFinite() || !z11.isFinite() || !z01.isFinite()) continue
                    val p00 = projectedPts[ix][iy]
                    val p10 = projectedPts[ix + 1][iy]
                    val p11 = projectedPts[ix + 1][iy + 1]
                    val p01 = projectedPts[ix][iy + 1]
                    val avgDepth = (p00.second + p10.second + p11.second + p01.second) * 0.25f
                    val avgZ = ((z00 + z10 + z11 + z01) * 0.25 - zMin) / (zMax - zMin)
                    quads.add(Quad3D(p00.first, p10.first, p11.first, p01.first, avgDepth, avgZ.toFloat()))
                }
            }
            quads.sortBy { it.depth }

            quads.forEach { q ->
                val path = Path().apply {
                    moveTo(q.p1.x, q.p1.y)
                    lineTo(q.p2.x, q.p2.y)
                    lineTo(q.p3.x, q.p3.y)
                    lineTo(q.p4.x, q.p4.y)
                    close()
                }
                val faceColor = heightColorMap(q.zNorm)
                if (!vp.wireframeOnly) {
                    drawPath(path, color = faceColor.copy(alpha = 0.86f))
                }
                drawPath(
                    path,
                    color = if (vp.wireframeOnly) faceColor else Color(0xFF0A0E14).copy(alpha = 0.35f),
                    style = Stroke(width = if (vp.wireframeOnly) 1.5f else 0.8f)
                )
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
            Text(
                text = "${activeSlot?.label ?: "Z1"} = ${activeSlot?.expression ?: ""}",
                color = colors.shiftCyan,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Arraste para girar • Pinça para zoom • Yaw ${vp.yawDeg.toInt()}° Pitch ${vp.pitchDeg.toInt()}°",
                color = colors.keyTextSecondary,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun Function3DNumView(state: PrimeUiState, modifier: Modifier) {
    val colors = LocalPrimeColors.current
    val activeSlot = state.functions3D.firstOrNull { it.enabled && it.expression.isNotBlank() }
    val compiled = remember(activeSlot?.expression) {
        activeSlot?.expression?.let { FastMathEvaluator.compile(it) }
    }
    val coords = listOf(-3.0, -2.0, -1.0, 0.0, 1.0, 2.0, 3.0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .padding(8.dp)
    ) {
        Text("Tabela 3D — ${activeSlot?.label}: ${activeSlot?.expression}", color = colors.shiftCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().background(colors.keySystem).padding(4.dp)) {
            Text("Y \\ X", color = colors.alphaAmber, fontSize = 10.sp, modifier = Modifier.weight(1f))
            coords.forEach { x ->
                Text(x.toInt().toString(), color = colors.shiftCyan, fontSize = 10.sp, modifier = Modifier.weight(1f))
            }
        }
        LazyColumn {
            items(coords.size) { rowIdx ->
                val y = coords[rowIdx]
                Row(Modifier.fillMaxWidth().padding(4.dp)) {
                    Text(y.toInt().toString(), color = colors.shiftCyan, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    coords.forEach { x ->
                        val z = compiled?.evalXY(x, y, state.angleUnit) ?: Double.NaN
                        Text(
                            FastMathEvaluator.formatDouble(z, 2),
                            color = colors.keyTextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private fun heightColorMap(tRaw: Float): Color {
    val t = tRaw.coerceIn(0f, 1f)
    return when {
        t < 0.25f -> lerpColor(Color(0xFF1D3557), Color(0xFF00B4D8), t / 0.25f)
        t < 0.50f -> lerpColor(Color(0xFF00B4D8), Color(0xFF2EC4B6), (t - 0.25f) / 0.25f)
        t < 0.75f -> lerpColor(Color(0xFF2EC4B6), Color(0xFFF59E0B), (t - 0.50f) / 0.25f)
        else -> lerpColor(Color(0xFFF59E0B), Color(0xFFF43F5E), (t - 0.75f) / 0.25f)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f
)
