package com.openprime.cas.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.model.PrimeUiState
import com.openprime.cas.ui.theme.LocalPrimeColors
import com.openprime.cas.viewmodel.PrimeViewModel

@Composable
fun FinanceAppView(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current
    val f = state.financeState

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBg)
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Finanças TVM (Valor do Dinheiro no Tempo)", color = colors.shiftCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(f.status, color = colors.alphaAmber, fontSize = 11.sp)

        FinanceRow("N (Parcelas)", f.n, { v -> vm.updateFinanceField { it.copy(n = v) } }) { vm.solveFinance("N") }
        FinanceRow("I%YR (Taxa Anual)", f.iYr, { v -> vm.updateFinanceField { it.copy(iYr = v) } }) { vm.solveFinance("IYR") }
        FinanceRow("PV (Valor Presente)", f.pv, { v -> vm.updateFinanceField { it.copy(pv = v) } }) { vm.solveFinance("PV") }
        FinanceRow("PMT (Pagamento)", f.pmt, { v -> vm.updateFinanceField { it.copy(pmt = v) } }) { vm.solveFinance("PMT") }
        FinanceRow("FV (Valor Futuro)", f.fv, { v -> vm.updateFinanceField { it.copy(fv = v) } }) { vm.solveFinance("FV") }

        OutlinedTextField(
            value = f.pYr,
            onValueChange = { v -> vm.updateFinanceField { it.copy(pYr = v) } },
            label = { Text("P/YR (Períodos por Ano)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FinanceRow(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    onSolve: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label, fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        )
        Button(onClick = onSolve, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
            Text("Resolver", fontSize = 11.sp)
        }
    }
}
