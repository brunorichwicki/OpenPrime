package com.openprime.cas.model

import androidx.compose.ui.graphics.Color

enum class CalcMode { HOME, CAS }
enum class EntryMode { ALGEBRAIC, RPN }
enum class AngleUnit(val label: String) { RAD("RAD"), DEG("DEG"), GRAD("GRAD") }

enum class ActiveApp(val title: String, val subtitle: String) {
    CALCULATOR("Home / CAS", "Motor Simbólico e Numérico"),
    FUNCTION_2D("Função 2D", "Gráficos F(X), Raízes e Área"),
    FUNCTION_3D("Gráficos 3D", "Superfícies Z(X,Y) Interativas"),
    POLAR("Polar", "Curvas R(θ) em Coordenadas Polares"),
    PARAMETRIC("Paramétrico", "Curvas X(T), Y(T)"),
    SOLVER("Solucionador", "Equações, Polinômios e Sistemas"),
    MATRIX("Matrizes", "Álgebra Linear, Det, Inv, Autovalores"),
    SPREADSHEET("Planilha", "Células A1:D12 com Fórmulas"),
    STATISTICS("Estatística", "1-Var, 2-Var e Regressão"),
    FINANCE("Finanças TVM", "Juros Compostos, PMT, PV, FV"),
    ENGINEERING("Engenharia", "Bode G(s), Conversor e Constantes")
}

enum class AppView { SYMB, PLOT, NUM }
enum class ActiveDialog { NONE, APPS, TOOLBOX, VARS, TEMPLATE, HELP, SETUP }

data class HistoryItem(
    val id: Long = System.nanoTime(),
    val input: String,
    val result: String,
    val numericApprox: String? = null,
    val isCas: Boolean = false,
    val isError: Boolean = false
)

data class FunctionSlot(
    val id: Int,
    val label: String,
    val expression: String,
    val enabled: Boolean,
    val colorHex: Long
) {
    val color: Color get() = Color(colorHex)
}

data class ParametricSlot(
    val id: Int,
    val label: String,
    val exprX: String,
    val exprY: String,
    val enabled: Boolean,
    val colorHex: Long
) {
    val color: Color get() = Color(colorHex)
}

data class GraphViewport2D(
    val xMin: Double = -6.5,
    val xMax: Double = 6.5,
    val yMin: Double = -4.5,
    val yMax: Double = 4.5,
    val traceEnabled: Boolean = false,
    val traceX: Double = 0.0,
    val traceSlotIndex: Int = 0,
    val showGrid: Boolean = true,
    val showRoots: Boolean = false,
    val showExtrema: Boolean = false,
    val integralFrom: Double? = null,
    val integralTo: Double? = null
)

data class GraphViewport3D(
    val xMin: Double = -3.5,
    val xMax: Double = 3.5,
    val yMin: Double = -3.5,
    val yMax: Double = 3.5,
    val yawDeg: Float = 42f,
    val pitchDeg: Float = 28f,
    val zoom: Float = 1.0f,
    val gridResolution: Int = 26,
    val wireframeOnly: Boolean = false
)

data class NumTableConfig(
    val start: Double = -5.0,
    val step: Double = 0.5,
    val rows: Int = 40
)

data class FinanceState(
    val n: String = "36",
    val iYr: String = "12",
    val pv: String = "-50000",
    val pmt: String = "0",
    val fv: String = "0",
    val pYr: String = "12",
    val status: String = "Toque em 'Resolver' na variável desejada"
)

data class PrimeUiState(
    val calcMode: CalcMode = CalcMode.CAS,
    val entryMode: EntryMode = EntryMode.ALGEBRAIC,
    val angleUnit: AngleUnit = AngleUnit.RAD,
    val exactMode: Boolean = true,
    val darkTheme: Boolean = true,
    val keepScreenOn: Boolean = false,
    val fullscreenDisplay: Boolean = false,
    val shiftActive: Boolean = false,
    val alphaActive: Boolean = false,
    val alphaLock: Boolean = false,
    val activeApp: ActiveApp = ActiveApp.CALCULATOR,
    val appView: AppView = AppView.PLOT,
    val activeDialog: ActiveDialog = ActiveDialog.NONE,
    val inputText: String = "",
    val cursorPos: Int = 0,
    val isComputing: Boolean = false,
    val history: List<HistoryItem> = listOf(
        HistoryItem(
            input = "d/dx(sin(x^2), x)",
            result = "2*x*cos(x^2)",
            numericApprox = null,
            isCas = true
        ),
        HistoryItem(
            input = "int(x^2*exp(x), x)",
            result = "exp(x)*(x^2 - 2*x + 2)",
            numericApprox = null,
            isCas = true
        )
    ),
    val rpnStack: List<String> = emptyList(),
    val variables: Map<String, String> = mapOf(
        "A" to "0", "B" to "0", "C" to "0", "X" to "0", "Y" to "0", "Z" to "0"
    ),
    val functions2D: List<FunctionSlot> = listOf(
        FunctionSlot(0, "F1(X)", "sin(x)*x/2", true, 0xFF22D3EE),
        FunctionSlot(1, "F2(X)", "x^2/4 - 2", true, 0xFFF59E0B),
        FunctionSlot(2, "F3(X)", "cos(2*x)", false, 0xFF4ADE80),
        FunctionSlot(3, "F4(X)", "ln(abs(x)+0.1)", false, 0xFFF472B6),
        FunctionSlot(4, "F5(X)", "exp(-x^2/4)*3", false, 0xFFA78BFA),
        FunctionSlot(5, "F6(X)", "", false, 0xFFFB7185),
        FunctionSlot(6, "F7(X)", "", false, 0xFF38BDF8),
        FunctionSlot(7, "F8(X)", "", false, 0xFFFACC15)
    ),
    val functions3D: List<FunctionSlot> = listOf(
        FunctionSlot(0, "Z1(X,Y)", "sin(sqrt(x^2+y^2))*2", true, 0xFF22D3EE),
        FunctionSlot(1, "Z2(X,Y)", "(x^2 - y^2)/4", false, 0xFFF59E0B),
        FunctionSlot(2, "Z3(X,Y)", "cos(x)*sin(y)*2", false, 0xFF4ADE80),
        FunctionSlot(3, "Z4(X,Y)", "exp(-(x^2+y^2)/4)*3", false, 0xFFF472B6)
    ),
    val functionsPolar: List<FunctionSlot> = listOf(
        FunctionSlot(0, "R1(θ)", "2 + 2*cos(3*t)", true, 0xFF22D3EE),
        FunctionSlot(1, "R2(θ)", "3*sin(2*t)", false, 0xFFF59E0B),
        FunctionSlot(2, "R3(θ)", "0.5*t", false, 0xFF4ADE80)
    ),
    val functionsParametric: List<ParametricSlot> = listOf(
        ParametricSlot(0, "P1(T)", "3*cos(t) + cos(3*t)", "3*sin(t) - sin(3*t)", true, 0xFF22D3EE),
        ParametricSlot(1, "P2(T)", "4*sin(3*t)", "3*sin(2*t)", false, 0xFFF59E0B)
    ),
    val viewport2D: GraphViewport2D = GraphViewport2D(),
    val viewport3D: GraphViewport3D = GraphViewport3D(),
    val numTableConfig: NumTableConfig = NumTableConfig(),
    val financeState: FinanceState = FinanceState(),
    val softkeyPage: Int = 0,
    val statusToast: String? = null
)
