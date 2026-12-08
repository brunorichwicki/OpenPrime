package com.openprime.cas.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import com.openprime.cas.model.*
import com.openprime.cas.ui.apps.*
import com.openprime.cas.ui.components.*
import com.openprime.cas.ui.theme.LocalPrimeColors
import com.openprime.cas.viewmodel.PrimeViewModel

@Composable
fun OpenPrimeApp(viewModel: PrimeViewModel) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalPrimeColors.current
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    val softkeys = buildSoftkeys(state, viewModel)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (isLandscape && !state.fullscreenDisplay) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
                    StatusBar(
                        state = state,
                        onToggleMode = { viewModel.toggleCalcMode() },
                        onCycleAngle = { viewModel.cycleAngleUnit() },
                        onToggleEntry = { viewModel.toggleEntryMode() },
                        onToggleExact = { viewModel.toggleExactMode() },
                        onToggleFullscreen = { viewModel.toggleFullscreenDisplay() },
                        onOpenSetup = { viewModel.openDialog(ActiveDialog.SETUP) }
                    )
                    ActiveScreenHost(state, viewModel, modifier = Modifier.weight(1f))
                    SoftkeyBar(actions = softkeys)
                }
                PrimeKeypad(
                    state = state,
                    vm = viewModel,
                    modifier = Modifier.weight(0.95f).fillMaxHeight()
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                StatusBar(
                    state = state,
                    onToggleMode = { viewModel.toggleCalcMode() },
                    onCycleAngle = { viewModel.cycleAngleUnit() },
                    onToggleEntry = { viewModel.toggleEntryMode() },
                    onToggleExact = { viewModel.toggleExactMode() },
                    onToggleFullscreen = { viewModel.toggleFullscreenDisplay() },
                    onOpenSetup = { viewModel.openDialog(ActiveDialog.SETUP) }
                )

                ActiveScreenHost(
                    state = state,
                    vm = viewModel,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                SoftkeyBar(actions = softkeys)

                if (!state.fullscreenDisplay) {
                    PrimeKeypad(
                        state = state,
                        vm = viewModel,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        ToolboxDialogHost(state = state, vm = viewModel)
    }
}

@Composable
private fun ActiveScreenHost(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    when (state.activeApp) {
        ActiveApp.CALCULATOR -> CalculatorDisplay(
            state = state,
            onReuseExpression = { vm.setInputFromHistory(it) },
            modifier = modifier
        )
        ActiveApp.FUNCTION_2D -> Function2DView(state, vm, modifier)
        ActiveApp.FUNCTION_3D -> Function3DView(state, vm, modifier)
        ActiveApp.POLAR, ActiveApp.PARAMETRIC -> PolarParametricView(state, vm, modifier)
        ActiveApp.SOLVER -> SolverAppView(state, modifier)
        ActiveApp.MATRIX -> MatrixAppView(state, modifier)
        ActiveApp.SPREADSHEET -> SpreadsheetAppView(modifier)
        ActiveApp.STATISTICS -> StatisticsAppView(modifier)
        ActiveApp.FINANCE -> FinanceAppView(state, vm, modifier)
        ActiveApp.ENGINEERING -> EngineeringAppView(modifier)
    }
}

private fun buildSoftkeys(state: PrimeUiState, vm: PrimeViewModel): List<SoftkeyAction> {
    if (state.activeApp == ActiveApp.FUNCTION_2D && state.appView == AppView.PLOT) {
        val vp = state.viewport2D
        return listOf(
            SoftkeyAction("Trace", highlighted = vp.traceEnabled) {
                vm.updateViewport2D { it.copy(traceEnabled = !it.traceEnabled) }
            },
            SoftkeyAction("Raízes", highlighted = vp.showRoots) {
                vm.updateViewport2D { it.copy(showRoots = !it.showRoots) }
            },
            SoftkeyAction("Extrem", highlighted = vp.showExtrema) {
                vm.updateViewport2D { it.copy(showExtrema = !it.showExtrema) }
            },
            SoftkeyAction("∫ Área", highlighted = vp.integralFrom != null) {
                vm.updateViewport2D { cur ->
                    if (cur.integralFrom == null) cur.copy(integralFrom = 0.0, integralTo = 3.0)
                    else cur.copy(integralFrom = null, integralTo = null)
                }
            },
            SoftkeyAction("Zoom+") { vm.zoomViewport2D(0.7) },
            SoftkeyAction("Reset") { vm.resetViewport2D() }
        )
    }

    if (state.activeApp == ActiveApp.FUNCTION_3D && state.appView == AppView.PLOT) {
        val vp = state.viewport3D
        return listOf(
            SoftkeyAction("Grade", highlighted = vp.wireframeOnly) {
                vm.updateViewport3D { it.copy(wireframeOnly = !it.wireframeOnly) }
            },
            SoftkeyAction("Zoom+") { vm.updateViewport3D { it.copy(zoom = (it.zoom * 1.2f).coerceAtMost(2.8f)) } },
            SoftkeyAction("Zoom−") { vm.updateViewport3D { it.copy(zoom = (it.zoom / 1.2f).coerceAtLeast(0.45f)) } },
            SoftkeyAction("Topo") { vm.updateViewport3D { it.copy(yawDeg = 0f, pitchDeg = 80f) } },
            SoftkeyAction("Reset") { vm.updateViewport3D { GraphViewport3D() } },
            SoftkeyAction("Symb") { vm.switchAppView(AppView.SYMB) }
        )
    }

    if (state.activeApp == ActiveApp.CALCULATOR && state.entryMode == EntryMode.RPN) {
        return listOf(
            SoftkeyAction("SWAP") { vm.rpnStackAction("SWAP") },
            SoftkeyAction("DUP") { vm.rpnStackAction("DUP") },
            SoftkeyAction("DROP") { vm.rpnStackAction("DROP") },
            SoftkeyAction("OVER") { vm.rpnStackAction("OVER") },
            SoftkeyAction("ROLL") { vm.rpnStackAction("ROLL") },
            SoftkeyAction("CLEAR") { vm.rpnStackAction("CLEAR") }
        )
    }

    if (state.activeApp != ActiveApp.CALCULATOR) {
        return listOf(
            SoftkeyAction("Symb", highlighted = state.appView == AppView.SYMB) { vm.switchAppView(AppView.SYMB) },
            SoftkeyAction("Plot", highlighted = state.appView == AppView.PLOT) { vm.switchAppView(AppView.PLOT) },
            SoftkeyAction("Num", highlighted = state.appView == AppView.NUM) { vm.switchAppView(AppView.NUM) },
            SoftkeyAction("Apps") { vm.openDialog(ActiveDialog.APPS) },
            SoftkeyAction("Tela", highlighted = state.fullscreenDisplay) { vm.toggleFullscreenDisplay() },
            SoftkeyAction("CAS") { vm.switchToCas() }
        )
    }

    return if (state.softkeyPage == 0) {
        listOf(
            SoftkeyAction("Sto▸") { vm.insertToken(" STO▸ ") },
            SoftkeyAction("Simplif") { vm.applyCasSoftkey("SIMPLIFY") },
            SoftkeyAction("Factor") { vm.applyCasSoftkey("FACTOR") },
            SoftkeyAction("Expand") { vm.applyCasSoftkey("EXPAND") },
            SoftkeyAction("≈") { vm.applyCasSoftkey("APPROX") },
            SoftkeyAction("⋯") { vm.nextSoftkeyPage() }
        )
    } else {
        listOf(
            SoftkeyAction("d/dx") { vm.applyCasSoftkey("DIFF") },
            SoftkeyAction("∫ dx") { vm.applyCasSoftkey("INT") },
            SoftkeyAction("Solve") { vm.applyCasSoftkey("SOLVE") },
            SoftkeyAction("Apart") { vm.applyCasSoftkey("APART") },
            SoftkeyAction("ℒ(t)") { vm.applyCasSoftkey("LAPLACE") },
            SoftkeyAction("⋯") { vm.nextSoftkeyPage() }
        )
    }
}
