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
fun MatrixAppView(state: PrimeUiState, modifier: Modifier = Modifier) {
    val colors = LocalPrimeColors.current
    val scope = rememberCoroutineScope()

    var dim by remember { mutableIntStateOf(2) }
    var cells by remember {
        mutableStateOf(
            listOf(
                listOf("4", "2", "1"),
                listOf("1", "3", "0"),
                listOf("2", "1", "5")
            )
        )
    }
    var result by remember { mutableStateOf("Edite a matriz M1 e escolha uma operação de álgebra linear.") }

    fun toMatrixString(): String {
        val rows = (0 until dim).map { r ->
            val cols = (0 until dim).map { c -> cells[r][c].ifBlank { "0" } }
            "{${cols.joinToString(",")}}"
        }
        return "{${rows.joinToString(",")}}"
    }

    fun runOp(label: String, fn: String) {
        scope.launch {
            val mat = toMatrixString()
            val out = withContext(Dispatchers.Default) {
                CasEngine.evaluate("$fn($mat)", CalcMode.CAS, state.angleUnit, state.exactMode, state.variables)
            }
            result = "$label:\n${out.result}"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Editor de Matrizes (M1)", color = colors.shiftCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = dim == 2, onClick = { dim = 2 }, label = { Text("2×2", fontSize = 11.sp) })
                FilterChip(selected = dim == 3, onClick = { dim = 3 }, label = { Text("3×3", fontSize = 11.sp) })
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0 until dim) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until dim) {
                        OutlinedTextField(
                            value = cells[r][c],
                            onValueChange = { v ->
                                cells = cells.mapIndexed { ri, row ->
                                    if (ri == r) row.mapIndexed { ci, old -> if (ci == c) v else old } else row
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { runOp("Determinante", "det") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) {
                Text("Det", fontSize = 11.sp)
            }
            Button(onClick = { runOp("Inversa M1⁻¹", "inv") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) {
                Text("Inv", fontSize = 11.sp)
            }
            Button(onClick = { runOp("Transposta", "transpose") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) {
                Text("Trn", fontSize = 11.sp)
            }
            Button(onClick = { runOp("Escalonada (RREF)", "rref") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) {
                Text("RREF", fontSize = 11.sp)
            }
            Button(onClick = { runOp("Autovalores", "eigenvalues") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) {
                Text("λ Eig", fontSize = 11.sp)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.keySystem)
                .padding(10.dp)
        ) {
            Text(result, color = colors.keyTextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}
