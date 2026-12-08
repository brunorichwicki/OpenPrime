package com.openprime.cas.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.engine.CasEngine
import com.openprime.cas.model.CalcMode
import com.openprime.cas.model.PrimeUiState
import com.openprime.cas.ui.theme.LocalPrimeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SolverAppView(state: PrimeUiState, modifier: Modifier = Modifier) {
    val colors = LocalPrimeColors.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableIntStateOf(0) }
    var equation by remember { mutableStateOf("x^3 - 6*x^2 + 11*x - 6 = 0") }
    var variable by remember { mutableStateOf("x") }
    var eq1 by remember { mutableStateOf("2*x + y = 7") }
    var eq2 by remember { mutableStateOf("x - 3*y = -7") }
    var resultText by remember { mutableStateOf("Toque em Resolver para obter raízes exatas e complexas.") }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Solucionador Simbólico & Numérico", color = colors.shiftCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Equação / Polinômio", fontSize = 11.sp) })
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Sistema Linear", fontSize = 11.sp) })
        }

        if (mode == 0) {
            OutlinedTextField(
                value = equation,
                onValueChange = { equation = it },
                label = { Text("Equação (ex: x^2 - 5x + 6 = 0)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = variable,
                onValueChange = { variable = it.ifBlank { "x" } },
                label = { Text("Incógnita") },
                singleLine = true,
                modifier = Modifier.width(120.dp)
            )
        } else {
            OutlinedTextField(value = eq1, onValueChange = { eq1 = it }, label = { Text("Equação 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = eq2, onValueChange = { eq2 = it }, label = { Text("Equação 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        val query = if (mode == 0) {
                            val eqNorm = if (equation.contains("=")) equation else "$equation = 0"
                            "solve($eqNorm, $variable)"
                        } else {
                            "solve({$eq1, $eq2}, {x, y})"
                        }
                        val out = withContext(Dispatchers.Default) {
                            CasEngine.evaluate(query, CalcMode.CAS, state.angleUnit, true, state.variables)
                        }
                        resultText = out.result + (out.approx?.let { "\n≈ $it" } ?: "")
                        busy = false
                    }
                }
            ) {
                Text(if (busy) "Resolvendo..." else "Resolver Exato (CAS)")
            }
            if (mode == 0) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            val eqNorm = if (equation.contains("=")) equation else "$equation = 0"
                            val out = withContext(Dispatchers.Default) {
                                CasEngine.evaluate("nsolve($eqNorm, $variable)", CalcMode.CAS, state.angleUnit, false, state.variables)
                            }
                            resultText = out.result
                            busy = false
                        }
                    }
                ) {
                    Text("Numérico")
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.keySystem)
                .padding(10.dp)
        ) {
            Text(
                text = resultText,
                color = colors.keyTextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            )
        }
    }
}
