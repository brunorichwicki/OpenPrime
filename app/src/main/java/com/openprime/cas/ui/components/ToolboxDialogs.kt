package com.openprime.cas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.model.ActiveApp
import com.openprime.cas.model.ActiveDialog
import com.openprime.cas.model.EntryMode
import com.openprime.cas.model.PrimeUiState
import com.openprime.cas.ui.theme.LocalPrimeColors
import com.openprime.cas.viewmodel.PrimeViewModel

@Composable
fun ToolboxDialogHost(state: PrimeUiState, vm: PrimeViewModel) {
    when (state.activeDialog) {
        ActiveDialog.NONE -> Unit
        ActiveDialog.APPS -> AppsLauncherDialog(state, vm)
        ActiveDialog.TOOLBOX -> MathToolboxDialog(vm)
        ActiveDialog.TEMPLATE -> TemplatePickerDialog(vm)
        ActiveDialog.VARS -> VarsManagerDialog(state, vm)
        ActiveDialog.HELP -> HelpGuideDialog(vm)
        ActiveDialog.SETUP -> SetupDialog(state, vm)
    }
}

@Composable
private fun AppsLauncherDialog(state: PrimeUiState, vm: PrimeViewModel) {
    val colors = LocalPrimeColors.current
    AlertDialog(
        onDismissRequest = { vm.closeDialog() },
        containerColor = colors.displayBg,
        title = {
            Text("Aplicativos OpenPrime", color = colors.keyTextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.height(370.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ActiveApp.entries) { app ->
                    val selected = state.activeApp == app
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.shiftCyan.copy(alpha = 0.2f) else colors.keySystem)
                            .border(
                                1.dp,
                                if (selected) colors.shiftCyan else colors.displayBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { vm.selectApp(app) }
                            .padding(10.dp)
                    ) {
                        Text(
                            text = app.title,
                            color = if (selected) colors.shiftCyan else colors.keyTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = app.subtitle,
                            color = colors.keyTextSecondary,
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.closeDialog() }) {
                Text("Fechar", color = colors.shiftCyan)
            }
        }
    )
}

@Composable
private fun MathToolboxDialog(vm: PrimeViewModel) {
    val colors = LocalPrimeColors.current
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("CAS", "Cálculo", "Álgebra", "Controle")

    val itemsByTab = listOf(
        listOf(
            "Simplify(expr)" to ("simplify()" to 1),
            "Factor(expr)" to ("factor()" to 1),
            "Expand(expr)" to ("expand()" to 1),
            "Apart (Frações Parciais)" to ("apart()" to 1),
            "Solve(eq, x)" to ("solve(=0, x)" to 5),
            "NSolve(eq, x)" to ("nsolve(=0, x)" to 5),
            "N(expr, 12)" to ("N(, 12)" to 5)
        ),
        listOf(
            "Derivada d/dx" to ("d/dx(, x)" to 4),
            "Derivada 2ª ordem" to ("diff(, {x, 2})" to 9),
            "Integral Indefinida" to ("int(, x)" to 4),
            "Integral Definida" to ("int(, {x, 0, 1})" to 12),
            "Limite lim(x→0)" to ("limit(, x->0)" to 7),
            "Série de Taylor" to ("series(, {x, 0, 5})" to 12),
            "EDO (DSolve)" to ("dsolve(y'' + 2*y' + 5*y = 0)" to 0),
            "Somatório Σ" to ("sum(, {n, 1, 10})" to 13)
        ),
        listOf(
            "Determinante Det" to ("det({{1,2},{3,4}})" to 0),
            "Matriz Inversa" to ("inv({{1,2},{3,4}})" to 0),
            "Transposta" to ("transpose({{1,2},{3,4}})" to 0),
            "Autovalores" to ("eigenvalues({{2,1},{1,2}})" to 0),
            "Escalonamento RREF" to ("rref({{1,2,3},{4,5,6}})" to 0),
            "Produto Vetorial Cross" to ("cross({1,0,0},{0,1,0})" to 0),
            "MDC (GCD) / MMC (LCM)" to ("gcd(, )" to 3)
        ),
        listOf(
            "Transformada de Laplace" to ("laplace(, t, s)" to 7),
            "Laplace Inversa" to ("ilaplace(, s, t)" to 7),
            "Complexo (a+bi)" to ("+i" to 0),
            "Módulo Abs(z)" to ("abs()" to 1),
            "Conjugado Conj(z)" to ("conj()" to 1),
            "Seno Hiperbólico sinh" to ("sinh()" to 1),
            "Cosseno Hiperbólico cosh" to ("cosh()" to 1)
        )
    )

    AlertDialog(
        onDismissRequest = { vm.closeDialog() },
        containerColor = colors.displayBg,
        title = { Text("Toolbox — Catálogo CAS", color = colors.keyTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.height(360.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    tabs.forEachIndexed { idx, label ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (tab == idx) colors.shiftCyan else colors.keySystem)
                                .clickable { tab = idx }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (tab == idx) colors.background else colors.keyTextPrimary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(itemsByTab[tab]) { (title, pair) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.keySystem)
                                .clickable {
                                    vm.insertToken(pair.first, pair.second)
                                    vm.closeDialog()
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(title, color = colors.keyTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(pair.first.take(18), color = colors.shiftCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.closeDialog() }) {
                Text("Fechar", color = colors.shiftCyan)
            }
        }
    )
}

@Composable
private fun TemplatePickerDialog(vm: PrimeViewModel) {
    val colors = LocalPrimeColors.current
    val templates = listOf(
        "□/□ Fração" to ("()/( )" to 5),
        "√□ Raiz" to ("√()" to 1),
        "x□ Potência" to ("^()" to 1),
        "d/dx Derivada" to ("d/dx(, x)" to 4),
        "∫ Integral" to ("int(, x)" to 4),
        "∫ᵃᵇ Definida" to ("int(, {x, 0, 1})" to 12),
        "lim Limite" to ("limit(, x->0)" to 7),
        "Σ Somatório" to ("sum(, {n, 1, 10})" to 13),
        "ℒ Laplace" to ("laplace(, t, s)" to 7),
        "ℒ⁻¹ Inversa" to ("ilaplace(, s, t)" to 7),
        "[ ] Matriz 2×2" to ("{{1,0},{0,1}}" to 0),
        "Sistema 2×2" to ("solve({x+y=5, x-y=1}, {x, y})" to 0)
    )
    AlertDialog(
        onDismissRequest = { vm.closeDialog() },
        containerColor = colors.displayBg,
        title = { Text("Templates Matemáticos", color = colors.keyTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(templates) { (label, pair) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.keySystem)
                            .border(1.dp, colors.displayBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                vm.insertToken(pair.first, pair.second)
                                vm.closeDialog()
                            }
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = colors.keyTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.closeDialog() }) { Text("Fechar", color = colors.shiftCyan) }
        }
    )
}

@Composable
private fun VarsManagerDialog(state: PrimeUiState, vm: PrimeViewModel) {
    val colors = LocalPrimeColors.current
    var newName by remember { mutableStateOf("A") }
    var newValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { vm.closeDialog() },
        containerColor = colors.displayBg,
        title = { Text("Variáveis Globais (STO▸)", color = colors.keyTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.uppercase().take(4) },
                        label = { Text("Var") },
                        modifier = Modifier.weight(0.35f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newValue,
                        onValueChange = { newValue = it },
                        label = { Text("Valor") },
                        modifier = Modifier.weight(0.65f),
                        singleLine = true
                    )
                }
                Button(
                    onClick = {
                        if (newName.isNotBlank() && newValue.isNotBlank()) {
                            vm.storeVariable(newName, newValue)
                            newValue = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Salvar Variável")
                }
                LazyColumn(modifier = Modifier.height(180.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(state.variables.entries.toList()) { (k, v) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.keySystem)
                                .clickable {
                                    vm.insertToken(k)
                                    vm.closeDialog()
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(k, color = colors.shiftCyan, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text(v, color = colors.keyTextPrimary, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.closeDialog() }) { Text("Fechar", color = colors.shiftCyan) }
        }
    )
}

@Composable
private fun HelpGuideDialog(vm: PrimeViewModel) {
    val colors = LocalPrimeColors.current
    AlertDialog(
        onDismissRequest = { vm.closeDialog() },
        containerColor = colors.displayBg,
        title = { Text("Guia Rápido — OpenPrime", color = colors.keyTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "• Swipe-Up (Arrastar p/ cima) em qualquer tecla aciona a função Shift (ciano) instantaneamente.",
                    color = colors.keyTextPrimary, fontSize = 12.sp
                )
                Text(
                    "• D-Pad Trackpad: toque nas bordas ou deslize o dedo sobre o círculo para mover o cursor, percorrer gráficos ou girar superfícies 3D.",
                    color = colors.keyTextPrimary, fontSize = 12.sp
                )
                Text(
                    "• HOME vs CAS: Home calcula resultados numéricos e suporta RPN. CAS resolve derivadas, integrais, Laplace, limites, séries de Taylor, EDOs e matrizes simbolicamente, 100% offline.",
                    color = colors.keyTextPrimary, fontSize = 12.sp
                )
                Text(
                    "• Symb / Plot / Num: definem funções, plotam gráficos 2D/3D/Polar/Paramétrico e exibem tabelas numéricas.",
                    color = colors.keyTextPrimary, fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.closeDialog() }) { Text("Entendi", color = colors.shiftCyan) }
        }
    )
}

@Composable
private fun SetupDialog(state: PrimeUiState, vm: PrimeViewModel) {
    val colors = LocalPrimeColors.current
    AlertDialog(
        onDismissRequest = { vm.closeDialog() },
        containerColor = colors.displayBg,
        title = { Text("Configurações OpenPrime", color = colors.keyTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SetupRow("Tema Escuro OLED", state.darkTheme) { vm.toggleTheme() }
                SetupRow("Modo RPN (Notação Polonesa)", state.entryMode == EntryMode.RPN) { vm.toggleEntryMode() }
                SetupRow("Resultados Exatos no CAS", state.exactMode) { vm.toggleExactMode() }
                SetupRow("Manter Tela Sempre Acesa", state.keepScreenOn) { vm.toggleKeepScreenOn() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Unidade Angular", color = colors.keyTextPrimary, fontSize = 13.sp)
                    OutlinedButton(onClick = { vm.cycleAngleUnit() }) {
                        Text(state.angleUnit.label, color = colors.shiftCyan)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.closeDialog() }) { Text("Fechar", color = colors.shiftCyan) }
        }
    )
}

@Composable
private fun SetupRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val colors = LocalPrimeColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.keyTextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
