package com.openprime.cas.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openprime.cas.engine.CasEngine
import com.openprime.cas.engine.FastMathEvaluator
import com.openprime.cas.engine.RpnEngine
import com.openprime.cas.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

class PrimeViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(PrimeUiState())
    val uiState: StateFlow<PrimeUiState> = _uiState.asStateFlow()

    fun switchToHome() {
        _uiState.update {
            it.copy(
                activeApp = ActiveApp.CALCULATOR,
                calcMode = CalcMode.HOME,
                shiftActive = false,
                alphaActive = false,
                activeDialog = ActiveDialog.NONE
            )
        }
    }

    fun switchToCas() {
        _uiState.update {
            it.copy(
                activeApp = ActiveApp.CALCULATOR,
                calcMode = CalcMode.CAS,
                shiftActive = false,
                alphaActive = false,
                activeDialog = ActiveDialog.NONE
            )
        }
    }

    fun openDialog(dialog: ActiveDialog) {
        _uiState.update {
            it.copy(activeDialog = dialog, shiftActive = false, alphaActive = false)
        }
    }

    fun closeDialog() {
        _uiState.update { it.copy(activeDialog = ActiveDialog.NONE) }
    }

    fun selectApp(app: ActiveApp) {
        _uiState.update {
            val defaultView = when (app) {
                ActiveApp.FUNCTION_2D, ActiveApp.FUNCTION_3D, ActiveApp.POLAR, ActiveApp.PARAMETRIC -> AppView.PLOT
                else -> AppView.SYMB
            }
            it.copy(
                activeApp = app,
                appView = defaultView,
                activeDialog = ActiveDialog.NONE,
                shiftActive = false,
                alphaActive = false
            )
        }
    }

    fun switchAppView(view: AppView) {
        _uiState.update { state ->
            val targetApp = if (state.activeApp == ActiveApp.CALCULATOR) {
                ActiveApp.FUNCTION_2D
            } else {
                state.activeApp
            }
            state.copy(activeApp = targetApp, appView = view, shiftActive = false)
        }
    }

    fun handleEsc() {
        _uiState.update { state ->
            when {
                state.activeDialog != ActiveDialog.NONE -> state.copy(activeDialog = ActiveDialog.NONE)
                state.fullscreenDisplay -> state.copy(fullscreenDisplay = false)
                state.inputText.isNotEmpty() -> state.copy(inputText = "", cursorPos = 0)
                state.activeApp != ActiveApp.CALCULATOR -> state.copy(activeApp = ActiveApp.CALCULATOR)
                else -> state.copy(shiftActive = false, alphaActive = false, alphaLock = false)
            }
        }
    }

    fun handleOnKey(shifted: Boolean) {
        if (shifted) {
            openDialog(ActiveDialog.SETUP)
        } else {
            _uiState.update {
                it.copy(
                    inputText = "",
                    cursorPos = 0,
                    shiftActive = false,
                    alphaActive = false,
                    alphaLock = false,
                    statusToast = "Linha limpa"
                )
            }
        }
    }

    fun toggleShift() {
        _uiState.update { it.copy(shiftActive = !it.shiftActive, alphaActive = false) }
    }

    fun toggleAlpha() {
        _uiState.update { state ->
            when {
                !state.alphaActive && !state.alphaLock -> state.copy(alphaActive = true, shiftActive = false)
                state.alphaActive && !state.alphaLock -> state.copy(alphaActive = true, alphaLock = true)
                else -> state.copy(alphaActive = false, alphaLock = false)
            }
        }
    }

    fun cycleAngleUnit() {
        _uiState.update { state ->
            val next = when (state.angleUnit) {
                AngleUnit.RAD -> AngleUnit.DEG
                AngleUnit.DEG -> AngleUnit.GRAD
                AngleUnit.GRAD -> AngleUnit.RAD
            }
            state.copy(angleUnit = next)
        }
    }

    fun toggleEntryMode() {
        _uiState.update { state ->
            val next = if (state.entryMode == EntryMode.ALGEBRAIC) EntryMode.RPN else EntryMode.ALGEBRAIC
            state.copy(entryMode = next, statusToast = "Modo ${next.name}")
        }
    }

    fun toggleExactMode() {
        _uiState.update { it.copy(exactMode = !it.exactMode) }
    }

    fun toggleTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun toggleKeepScreenOn() {
        _uiState.update { it.copy(keepScreenOn = !it.keepScreenOn) }
    }

    fun toggleFullscreenDisplay() {
        _uiState.update { it.copy(fullscreenDisplay = !it.fullscreenDisplay) }
    }

    fun toggleCalcMode() {
        _uiState.update {
            val next = if (it.calcMode == CalcMode.CAS) CalcMode.HOME else CalcMode.CAS
            it.copy(calcMode = next, activeApp = ActiveApp.CALCULATOR)
        }
    }

    fun clearHistory() {
        _uiState.update { it.copy(history = emptyList(), rpnStack = emptyList()) }
    }

    fun insertToken(token: String, cursorBackOffset: Int = 0) {
        _uiState.update { state ->
            val cur = state.cursorPos.coerceIn(0, state.inputText.length)
            val newText = state.inputText.substring(0, cur) + token + state.inputText.substring(cur)
            val newCursor = (cur + token.length - cursorBackOffset).coerceIn(0, newText.length)
            state.copy(
                inputText = newText,
                cursorPos = newCursor,
                shiftActive = false,
                alphaActive = if (state.alphaLock) true else false,
                statusToast = null
            )
        }
    }

    fun setInputFromHistory(expr: String) {
        _uiState.update {
            it.copy(
                inputText = expr,
                cursorPos = expr.length,
                activeApp = ActiveApp.CALCULATOR
            )
        }
    }

    fun backspace() {
        _uiState.update { state ->
            if (state.inputText.isEmpty() || state.cursorPos <= 0) {
                if (state.entryMode == EntryMode.RPN && state.rpnStack.isNotEmpty()) {
                    return@update state.copy(rpnStack = RpnEngine.drop(state.rpnStack))
                }
                return@update state
            }
            val pos = state.cursorPos.coerceIn(1, state.inputText.length)
            val newText = state.inputText.removeRange(pos - 1, pos)
            state.copy(inputText = newText, cursorPos = pos - 1, shiftActive = false)
        }
    }

    fun clearAllInput() {
        _uiState.update { it.copy(inputText = "", cursorPos = 0, shiftActive = false) }
    }

    fun moveCursor(delta: Int) {
        _uiState.update { state ->
            if (state.activeApp == ActiveApp.FUNCTION_2D && state.appView == AppView.PLOT && state.viewport2D.traceEnabled) {
                val vp = state.viewport2D
                val step = (vp.xMax - vp.xMin) / 60.0
                return@update state.copy(viewport2D = vp.copy(traceX = vp.traceX + delta * step))
            }
            if (state.activeApp == ActiveApp.FUNCTION_3D && state.appView == AppView.PLOT) {
                val vp = state.viewport3D
                return@update state.copy(viewport3D = vp.copy(yawDeg = vp.yawDeg + delta * 10f))
            }
            val newPos = (state.cursorPos + delta).coerceIn(0, state.inputText.length)
            state.copy(cursorPos = newPos)
        }
    }

    fun moveVertical(delta: Int) {
        _uiState.update { state ->
            if (state.activeApp == ActiveApp.FUNCTION_3D && state.appView == AppView.PLOT) {
                val vp = state.viewport3D
                val nextPitch = (vp.pitchDeg + delta * 8f).coerceIn(-85f, 85f)
                return@update state.copy(viewport3D = vp.copy(pitchDeg = nextPitch))
            }
            if (state.activeApp == ActiveApp.FUNCTION_2D && state.appView == AppView.PLOT) {
                val vp = state.viewport2D
                if (vp.traceEnabled) {
                    val enabledSlots = state.functions2D.mapIndexedNotNull { idx, f ->
                        if (f.enabled && f.expression.isNotBlank()) idx else null
                    }
                    if (enabledSlots.isNotEmpty()) {
                        val curIdx = enabledSlots.indexOf(vp.traceSlotIndex).coerceAtLeast(0)
                        val nextIdx = (curIdx + delta + enabledSlots.size) % enabledSlots.size
                        return@update state.copy(viewport2D = vp.copy(traceSlotIndex = enabledSlots[nextIdx]))
                    }
                } else {
                    val shiftY = (vp.yMax - vp.yMin) * 0.15 * (-delta)
                    return@update state.copy(viewport2D = vp.copy(yMin = vp.yMin + shiftY, yMax = vp.yMax + shiftY))
                }
            }
            if (state.activeApp == ActiveApp.CALCULATOR && delta < 0 && state.history.isNotEmpty()) {
                val last = state.history.last().input
                return@update state.copy(inputText = last, cursorPos = last.length)
            }
            state
        }
    }

    fun negateInput() {
        val state = _uiState.value
        if (state.entryMode == EntryMode.RPN && state.inputText.isEmpty() && state.rpnStack.isNotEmpty()) {
            applyRpnUnary { "-($it)" }
            return
        }
        if (state.inputText.startsWith("-")) {
            _uiState.update {
                it.copy(
                    inputText = it.inputText.drop(1),
                    cursorPos = (it.cursorPos - 1).coerceAtLeast(0)
                )
            }
        } else {
            insertToken("-")
        }
    }

    fun onOperatorKey(op: String) {
        val state = _uiState.value
        if (state.activeApp == ActiveApp.CALCULATOR && state.entryMode == EntryMode.RPN && state.inputText.isEmpty()) {
            applyRpnBinary(op)
        } else {
            insertToken(op)
        }
    }

    fun executeEnter() {
        val state = _uiState.value
        if (state.activeApp != ActiveApp.CALCULATOR) {
            if (state.appView == AppView.SYMB && state.activeApp in setOf(
                    ActiveApp.FUNCTION_2D, ActiveApp.FUNCTION_3D, ActiveApp.POLAR, ActiveApp.PARAMETRIC
                )
            ) {
                switchAppView(AppView.PLOT)
            }
            return
        }

        val input = state.inputText.trim()
        if (state.entryMode == EntryMode.RPN) {
            if (input.isEmpty()) {
                _uiState.update { it.copy(rpnStack = RpnEngine.dup(it.rpnStack)) }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isComputing = true) }
                val out = withContext(Dispatchers.Default) {
                    withTimeoutOrNull(10_000L) {
                        CasEngine.evaluate(input, state.calcMode, state.angleUnit, state.exactMode, state.variables)
                    }
                }
                _uiState.update { s ->
                    if (out == null || out.isError) {
                        s.copy(isComputing = false, statusToast = out?.result ?: "Tempo limite excedido")
                    } else {
                        val newVars = out.storedVar?.let { s.variables + it } ?: s.variables
                        s.copy(
                            isComputing = false,
                            inputText = "",
                            cursorPos = 0,
                            rpnStack = RpnEngine.push(s.rpnStack, out.result),
                            variables = newVars
                        )
                    }
                }
            }
            return
        }

        if (input.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isComputing = true, shiftActive = false, alphaActive = false) }
            val out = withContext(Dispatchers.Default) {
                withTimeoutOrNull(10_000L) {
                    CasEngine.evaluate(input, state.calcMode, state.angleUnit, state.exactMode, state.variables)
                }
            }
            _uiState.update { s ->
                val item = if (out == null) {
                    HistoryItem(input = input, result = "Tempo limite (10s) excedido", isCas = s.calcMode == CalcMode.CAS, isError = true)
                } else {
                    HistoryItem(
                        input = input,
                        result = out.result,
                        numericApprox = out.approx,
                        isCas = s.calcMode == CalcMode.CAS,
                        isError = out.isError
                    )
                }
                val updatedVars = out?.storedVar?.let { s.variables + it } ?: s.variables
                s.copy(
                    isComputing = false,
                    inputText = "",
                    cursorPos = 0,
                    history = (s.history + item).takeLast(80),
                    variables = updatedVars
                )
            }
        }
    }

    fun applyCasSoftkey(command: String) {
        val state = _uiState.value
        val targetExpr = state.inputText.trim().ifEmpty {
            if (state.entryMode == EntryMode.RPN) state.rpnStack.lastOrNull().orEmpty()
            else state.history.lastOrNull()?.result.orEmpty()
        }
        if (targetExpr.isEmpty()) {
            _uiState.update { it.copy(statusToast = "Digite uma expressão primeiro") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isComputing = true) }
            val out = withContext(Dispatchers.Default) {
                withTimeoutOrNull(10_000L) {
                    CasEngine.applyCasCommand(command, targetExpr, state.angleUnit, state.variables)
                }
            }
            _uiState.update { s ->
                val label = "$command($targetExpr)"
                val item = if (out == null) {
                    HistoryItem(input = label, result = "Tempo limite excedido", isCas = true, isError = true)
                } else {
                    HistoryItem(input = label, result = out.result, numericApprox = out.approx, isCas = true, isError = out.isError)
                }
                s.copy(
                    isComputing = false,
                    inputText = "",
                    cursorPos = 0,
                    history = (s.history + item).takeLast(80)
                )
            }
        }
    }

    private fun applyRpnBinary(op: String) {
        val state = _uiState.value
        viewModelScope.launch {
            val (nextStack, err) = withContext(Dispatchers.Default) {
                RpnEngine.applyBinaryOp(state.rpnStack, op, state.calcMode, state.angleUnit, state.exactMode, state.variables)
            }
            _uiState.update { it.copy(rpnStack = nextStack, statusToast = err) }
        }
    }

    fun applyRpnUnary(wrapper: (String) -> String) {
        val state = _uiState.value
        viewModelScope.launch {
            val (nextStack, err) = withContext(Dispatchers.Default) {
                RpnEngine.applyUnaryOp(state.rpnStack, wrapper, state.calcMode, state.angleUnit, state.exactMode, state.variables)
            }
            _uiState.update { it.copy(rpnStack = nextStack, statusToast = err) }
        }
    }

    fun rpnStackAction(action: String) {
        _uiState.update { state ->
            val next = when (action) {
                "SWAP" -> RpnEngine.swap(state.rpnStack)
                "DROP" -> RpnEngine.drop(state.rpnStack)
                "DUP" -> RpnEngine.dup(state.rpnStack)
                "OVER" -> RpnEngine.over(state.rpnStack)
                "ROLL" -> RpnEngine.rollDown(state.rpnStack)
                "CLEAR" -> emptyList()
                else -> state.rpnStack
            }
            state.copy(rpnStack = next)
        }
    }

    fun storeVariable(name: String, value: String) {
        _uiState.update { it.copy(variables = it.variables + (name.uppercase() to value)) }
    }

    fun nextSoftkeyPage() {
        _uiState.update { it.copy(softkeyPage = (it.softkeyPage + 1) % 2) }
    }

    fun updateFunction2D(index: Int, expr: String? = null, enabled: Boolean? = null) {
        _uiState.update { state ->
            val list = state.functions2D.mapIndexed { i, slot ->
                if (i == index) slot.copy(
                    expression = expr ?: slot.expression,
                    enabled = enabled ?: slot.enabled
                ) else slot
            }
            state.copy(functions2D = list)
        }
    }

    fun updateFunction3D(index: Int, expr: String? = null, enabled: Boolean? = null) {
        _uiState.update { state ->
            val list = state.functions3D.mapIndexed { i, slot ->
                if (i == index) slot.copy(
                    expression = expr ?: slot.expression,
                    enabled = enabled ?: slot.enabled
                ) else slot
            }
            state.copy(functions3D = list)
        }
    }

    fun updateFunctionPolar(index: Int, expr: String? = null, enabled: Boolean? = null) {
        _uiState.update { state ->
            val list = state.functionsPolar.mapIndexed { i, slot ->
                if (i == index) slot.copy(
                    expression = expr ?: slot.expression,
                    enabled = enabled ?: slot.enabled
                ) else slot
            }
            state.copy(functionsPolar = list)
        }
    }

    fun updateFunctionParametric(index: Int, exprX: String? = null, exprY: String? = null, enabled: Boolean? = null) {
        _uiState.update { state ->
            val list = state.functionsParametric.mapIndexed { i, slot ->
                if (i == index) slot.copy(
                    exprX = exprX ?: slot.exprX,
                    exprY = exprY ?: slot.exprY,
                    enabled = enabled ?: slot.enabled
                ) else slot
            }
            state.copy(functionsParametric = list)
        }
    }

    fun updateViewport2D(transform: (GraphViewport2D) -> GraphViewport2D) {
        _uiState.update { it.copy(viewport2D = transform(it.viewport2D)) }
    }

    fun resetViewport2D() {
        _uiState.update { it.copy(viewport2D = GraphViewport2D()) }
    }

    fun zoomViewport2D(factor: Double) {
        _uiState.update { state ->
            val vp = state.viewport2D
            val cx = (vp.xMin + vp.xMax) / 2.0
            val cy = (vp.yMin + vp.yMax) / 2.0
            val halfW = ((vp.xMax - vp.xMin) / 2.0) * factor
            val halfH = ((vp.yMax - vp.yMin) / 2.0) * factor
            state.copy(
                viewport2D = vp.copy(
                    xMin = cx - halfW,
                    xMax = cx + halfW,
                    yMin = cy - halfH,
                    yMax = cy + halfH
                )
            )
        }
    }

    fun updateViewport3D(transform: (GraphViewport3D) -> GraphViewport3D) {
        _uiState.update { it.copy(viewport3D = transform(it.viewport3D)) }
    }

    fun updateNumTableConfig(start: Double, step: Double) {
        _uiState.update {
            it.copy(numTableConfig = it.numTableConfig.copy(start = start, step = step.coerceAtLeast(0.01)))
        }
    }

    fun updateFinanceField(transform: (FinanceState) -> FinanceState) {
        _uiState.update { it.copy(financeState = transform(it.financeState)) }
    }

    fun solveFinance(target: String) {
        val f = _uiState.value.financeState
        val n = f.n.toDoubleOrNull() ?: 0.0
        val iYr = f.iYr.toDoubleOrNull() ?: 0.0
        val pv = f.pv.toDoubleOrNull() ?: 0.0
        val pmt = f.pmt.toDoubleOrNull() ?: 0.0
        val fv = f.fv.toDoubleOrNull() ?: 0.0
        val pYr = (f.pYr.toDoubleOrNull() ?: 12.0).coerceAtLeast(1.0)
        val r = (iYr / 100.0) / pYr

        fun fmt(v: Double) = FastMathEvaluator.formatDouble(v, 4)

        val updated = try {
            when (target) {
                "PMT" -> {
                    val res = if (abs(r) < 1e-12) -(pv + fv) / n
                    else {
                        val factor = (1.0 + r).pow(n)
                        -(pv * factor + fv) * r / (factor - 1.0)
                    }
                    f.copy(pmt = fmt(res), status = "PMT calculado = ${fmt(res)}")
                }
                "FV" -> {
                    val res = if (abs(r) < 1e-12) -(pv + pmt * n)
                    else {
                        val factor = (1.0 + r).pow(n)
                        -(pv * factor + pmt * (factor - 1.0) / r)
                    }
                    f.copy(fv = fmt(res), status = "FV calculado = ${fmt(res)}")
                }
                "PV" -> {
                    val res = if (abs(r) < 1e-12) -(fv + pmt * n)
                    else {
                        val factor = (1.0 + r).pow(n)
                        -(fv + pmt * (factor - 1.0) / r) / factor
                    }
                    f.copy(pv = fmt(res), status = "PV calculado = ${fmt(res)}")
                }
                "N" -> {
                    val res = if (abs(r) < 1e-12) -(pv + fv) / pmt
                    else {
                        ln((pmt - fv * r) / (pmt + pv * r)) / ln(1.0 + r)
                    }
                    f.copy(n = fmt(res), status = "N calculado = ${fmt(res)}")
                }
                "IYR" -> {
                    var rate = 0.01
                    repeat(60) {
                        val factor = (1.0 + rate).pow(n)
                        val g = pv * factor + pmt * (factor - 1.0) / rate + fv
                        val df = n * (1.0 + rate).pow(n - 1.0)
                        val gp = pv * df + pmt * (df * rate - (factor - 1.0)) / (rate * rate)
                        if (abs(gp) > 1e-12) rate -= g / gp
                    }
                    val annual = rate * pYr * 100.0
                    f.copy(iYr = fmt(annual), status = "I%YR calculado = ${fmt(annual)}%")
                }
                else -> f
            }
        } catch (_: Throwable) {
            f.copy(status = "Erro ao resolver $target: verifique os valores")
        }
        _uiState.update { it.copy(financeState = updated) }
    }
}
