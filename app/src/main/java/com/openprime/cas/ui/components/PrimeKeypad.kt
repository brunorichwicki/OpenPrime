package com.openprime.cas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openprime.cas.model.*
import com.openprime.cas.ui.theme.LocalPrimeColors
import com.openprime.cas.viewmodel.PrimeViewModel
import kotlin.math.abs

enum class KeyStyle { SYSTEM, FUNCTION, NUMBER, OPERATOR, ENTER, SHIFT, ALPHA }

data class KeySpec(
    val primary: String,
    val shiftLabel: String = "",
    val alphaLabel: String = "",
    val style: KeyStyle = KeyStyle.FUNCTION,
    val activeHighlight: Boolean = false,
    val onTap: () -> Unit,
    val onShift: (() -> Unit)? = null,
    val onAlpha: (() -> Unit)? = null
)

/**
 * Teclado completo de 51 teclas com a disposição EXATA da HP Prime + Swipe-Up para Shift
 * e D-Pad Trackpad circular híbrido no centro.
 */
@Composable
fun PrimeKeypad(
    state: PrimeUiState,
    vm: PrimeViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // BLOCO 1: SISTEMA E NAVEGAÇÃO (Apps/Symb/Plot/Num + D-PAD + Help/Esc/View/CAS/Menu)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Apps", shiftLabel = "Info", style = KeyStyle.SYSTEM,
                        activeHighlight = state.activeDialog == ActiveDialog.APPS,
                        onTap = { vm.openDialog(ActiveDialog.APPS) },
                        onShift = { vm.openDialog(ActiveDialog.HELP) }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Home", shiftLabel = "Set", style = KeyStyle.SYSTEM,
                        activeHighlight = state.activeApp == ActiveApp.CALCULATOR && state.calcMode == CalcMode.HOME,
                        onTap = { vm.switchToHome() },
                        onShift = { vm.openDialog(ActiveDialog.SETUP) }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Symb", shiftLabel = "Setup", style = KeyStyle.SYSTEM,
                        activeHighlight = state.activeApp != ActiveApp.CALCULATOR && state.appView == AppView.SYMB,
                        onTap = { vm.switchAppView(AppView.SYMB) },
                        onShift = { vm.switchAppView(AppView.SYMB) }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    compact = true
                )
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Plot", shiftLabel = "Reset", style = KeyStyle.SYSTEM,
                        activeHighlight = state.activeApp != ActiveApp.CALCULATOR && state.appView == AppView.PLOT,
                        onTap = { vm.switchAppView(AppView.PLOT) },
                        onShift = { vm.resetViewport2D(); vm.switchAppView(AppView.PLOT) }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    compact = true
                )
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Num", shiftLabel = "Setup", style = KeyStyle.SYSTEM,
                        activeHighlight = state.activeApp != ActiveApp.CALCULATOR && state.appView == AppView.NUM,
                        onTap = { vm.switchAppView(AppView.NUM) },
                        onShift = { vm.switchAppView(AppView.NUM) }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    compact = true
                )
            }

            DPadTrackpad(
                onLeft = { vm.moveCursor(-1) },
                onRight = { vm.moveCursor(1) },
                onUp = { vm.moveVertical(-1) },
                onDown = { vm.moveVertical(1) },
                onCenter = { vm.executeEnter() },
                modifier = Modifier
                    .weight(1.45f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
            )

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Help", shiftLabel = "User", style = KeyStyle.SYSTEM,
                        onTap = { vm.openDialog(ActiveDialog.HELP) },
                        onShift = { vm.openDialog(ActiveDialog.HELP) }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    compact = true
                )
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "View", shiftLabel = "Full", style = KeyStyle.SYSTEM,
                        onTap = { vm.toggleFullscreenDisplay() },
                        onShift = { vm.toggleFullscreenDisplay() }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    compact = true
                )
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Menu", shiftLabel = "Theme", style = KeyStyle.SYSTEM,
                        onTap = { vm.openDialog(ActiveDialog.TOOLBOX) },
                        onShift = { vm.toggleTheme() }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    compact = true
                )
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "Esc", shiftLabel = "Clear", style = KeyStyle.SYSTEM,
                        onTap = { vm.handleEsc() },
                        onShift = { vm.clearHistory() }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                PrimeKeyButton(
                    spec = KeySpec(
                        primary = "CAS", shiftLabel = "Exact", style = KeyStyle.SYSTEM,
                        activeHighlight = state.activeApp == ActiveApp.CALCULATOR && state.calcMode == CalcMode.CAS,
                        onTap = { vm.switchToCas() },
                        onShift = { vm.toggleExactMode() }
                    ),
                    state = state,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }

        // BLOCO 2: DUAS LINHAS DE 6 TECLAS (FERRAMENTAS E CIENTÍFICAS)
        val row4 = listOf(
            KeySpec("Vars", "π", "A", KeyStyle.FUNCTION,
                onTap = { vm.openDialog(ActiveDialog.VARS) },
                onShift = { vm.insertToken("π") },
                onAlpha = { vm.insertToken("A") }),
            KeySpec("Tool", "Units", "B", KeyStyle.FUNCTION,
                onTap = { vm.openDialog(ActiveDialog.TOOLBOX) },
                onShift = { vm.selectApp(ActiveApp.ENGINEERING) },
                onAlpha = { vm.insertToken("B") }),
            KeySpec("□/□", "∫ dx", "C", KeyStyle.FUNCTION,
                onTap = { vm.openDialog(ActiveDialog.TEMPLATE) },
                onShift = { vm.insertToken("int(, x)", cursorBackOffset = 4) },
                onAlpha = { vm.insertToken("C") }),
            KeySpec("x,t,θ", "!", "D", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("x") },
                onShift = { vm.insertToken("!") },
                onAlpha = { vm.insertToken("D") }),
            KeySpec("a b/c", "≈", "E", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("/") },
                onShift = { vm.applyCasSoftkey("APPROX") },
                onAlpha = { vm.insertToken("E") }),
            KeySpec("⌫", "Clear", "F", KeyStyle.FUNCTION,
                onTap = { vm.backspace() },
                onShift = { vm.clearAllInput() },
                onAlpha = { vm.insertToken("F") })
        )

        val row5 = listOf(
            KeySpec("xʸ", "ˣ√y", "G", KeyStyle.FUNCTION,
                onTap = { vm.onOperatorKey("^") },
                onShift = { vm.insertToken("^(1/)", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("G") }),
            KeySpec("SIN", "ASIN", "H", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("sin()", cursorBackOffset = 1) },
                onShift = { vm.insertToken("asin()", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("H") }),
            KeySpec("COS", "ACOS", "I", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("cos()", cursorBackOffset = 1) },
                onShift = { vm.insertToken("acos()", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("I") }),
            KeySpec("TAN", "ATAN", "J", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("tan()", cursorBackOffset = 1) },
                onShift = { vm.insertToken("atan()", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("J") }),
            KeySpec("LN", "eˣ", "K", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("ln()", cursorBackOffset = 1) },
                onShift = { vm.insertToken("exp()", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("K") }),
            KeySpec("LOG", "10ˣ", "L", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("log()", cursorBackOffset = 1) },
                onShift = { vm.insertToken("10^()", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("L") })
        )

        KeyRow(keys = row4, state = state, height = 39.dp)
        KeyRow(keys = row5, state = state, height = 39.dp)

        // BLOCO 3: GRADE 5x5 CLÁSSICA DA HP PRIME (ENTER ACIMA DE ÷, + NO CANTO)
        val row6 = listOf(
            KeySpec("x²", "√", "M", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("^2") },
                onShift = { vm.insertToken("√()", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("M") }),
            KeySpec("+/-", "i", "N", KeyStyle.FUNCTION,
                onTap = { vm.negateInput() },
                onShift = { vm.insertToken("i") },
                onAlpha = { vm.insertToken("N") }),
            KeySpec("( )", "[", "O", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("()", cursorBackOffset = 1) },
                onShift = { vm.insertToken("[]", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("O") }),
            KeySpec(",", "Ans", "P", KeyStyle.FUNCTION,
                onTap = { vm.insertToken(",") },
                onShift = {
                    val last = state.history.lastOrNull()?.result ?: "0"
                    vm.insertToken("($last)")
                },
                onAlpha = { vm.insertToken("P") }),
            KeySpec("ENTER", "≈", "", KeyStyle.ENTER,
                onTap = { vm.executeEnter() },
                onShift = { vm.applyCasSoftkey("APPROX") })
        )

        val row7 = listOf(
            KeySpec("EEX", "Sto▸", "Q", KeyStyle.FUNCTION,
                onTap = { vm.insertToken("E") },
                onShift = { vm.insertToken(" STO▸ ") },
                onAlpha = { vm.insertToken("Q") }),
            KeySpec("7", "{ }", "R", KeyStyle.NUMBER,
                onTap = { vm.insertToken("7") },
                onShift = { vm.insertToken("{}", cursorBackOffset = 1) },
                onAlpha = { vm.insertToken("R") }),
            KeySpec("8", "i", "S", KeyStyle.NUMBER,
                onTap = { vm.insertToken("8") },
                onShift = { vm.insertToken("i") },
                onAlpha = { vm.insertToken("S") }),
            KeySpec("9", "∞", "T", KeyStyle.NUMBER,
                onTap = { vm.insertToken("9") },
                onShift = { vm.insertToken("∞") },
                onAlpha = { vm.insertToken("T") }),
            KeySpec("÷", "1/x", "U", KeyStyle.OPERATOR,
                onTap = { vm.onOperatorKey("/") },
                onShift = { vm.insertToken("^(-1)") },
                onAlpha = { vm.insertToken("U") })
        )

        val row8 = listOf(
            KeySpec("SHIFT", "", "", KeyStyle.SHIFT,
                activeHighlight = state.shiftActive,
                onTap = { vm.toggleShift() }),
            KeySpec("4", "Matrix", "V", KeyStyle.NUMBER,
                onTap = { vm.insertToken("4") },
                onShift = { vm.selectApp(ActiveApp.MATRIX) },
                onAlpha = { vm.insertToken("V") }),
            KeySpec("5", "Solve", "W", KeyStyle.NUMBER,
                onTap = { vm.insertToken("5") },
                onShift = { vm.selectApp(ActiveApp.SOLVER) },
                onAlpha = { vm.insertToken("W") }),
            KeySpec("6", "d/dx", "X", KeyStyle.NUMBER,
                onTap = { vm.insertToken("6") },
                onShift = { vm.insertToken("d/dx(, x)", cursorBackOffset = 4) },
                onAlpha = { vm.insertToken("x") }),
            KeySpec("×", "e", "Y", KeyStyle.OPERATOR,
                onTap = { vm.onOperatorKey("*") },
                onShift = { vm.insertToken("e") },
                onAlpha = { vm.insertToken("y") })
        )

        val row9 = listOf(
            KeySpec("ALPHA", "Lock", "", KeyStyle.ALPHA,
                activeHighlight = state.alphaActive,
                onTap = { vm.toggleAlpha() },
                onShift = { vm.toggleAlpha() }),
            KeySpec("1", "t", "Z", KeyStyle.NUMBER,
                onTap = { vm.insertToken("1") },
                onShift = { vm.insertToken("t") },
                onAlpha = { vm.insertToken("z") }),
            KeySpec("2", "θ", ":", KeyStyle.NUMBER,
                onTap = { vm.insertToken("2") },
                onShift = { vm.insertToken("θ") },
                onAlpha = { vm.insertToken(":") }),
            KeySpec("3", "π", "=", KeyStyle.NUMBER,
                onTap = { vm.insertToken("3") },
                onShift = { vm.insertToken("π") },
                onAlpha = { vm.insertToken("=") }),
            KeySpec("−", "°", "_", KeyStyle.OPERATOR,
                onTap = { vm.onOperatorKey("-") },
                onShift = { vm.insertToken("°") },
                onAlpha = { vm.insertToken("_") })
        )

        val row10 = listOf(
            KeySpec("ON", "Setup", "", KeyStyle.SYSTEM,
                onTap = { vm.handleOnKey(shifted = false) },
                onShift = { vm.handleOnKey(shifted = true) }),
            KeySpec("0", "RPN", " ", KeyStyle.NUMBER,
                onTap = { vm.insertToken("0") },
                onShift = { vm.toggleEntryMode() },
                onAlpha = { vm.insertToken(" ") }),
            KeySpec(".", "=", ";", KeyStyle.NUMBER,
                onTap = { vm.insertToken(".") },
                onShift = { vm.insertToken("=") },
                onAlpha = { vm.insertToken(";") }),
            KeySpec("␣", "π", "s", KeyStyle.NUMBER,
                onTap = { vm.insertToken(" ") },
                onShift = { vm.insertToken("π") },
                onAlpha = { vm.insertToken("s") }),
            KeySpec("+", "%", "", KeyStyle.OPERATOR,
                onTap = { vm.onOperatorKey("+") },
                onShift = { vm.insertToken("%") },
                onAlpha = { vm.insertToken("+") })
        )

        KeyRow(keys = row6, state = state, height = 42.dp)
        KeyRow(keys = row7, state = state, height = 43.dp)
        KeyRow(keys = row8, state = state, height = 43.dp)
        KeyRow(keys = row9, state = state, height = 43.dp)
        KeyRow(keys = row10, state = state, height = 43.dp)
    }
}

@Composable
private fun KeyRow(keys: List<KeySpec>, state: PrimeUiState, height: Dp) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        keys.forEach { spec ->
            PrimeKeyButton(
                spec = spec,
                state = state,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun PrimeKeyButton(
    spec: KeySpec,
    state: PrimeUiState,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val colors = LocalPrimeColors.current
    val haptic = LocalHapticFeedback.current

    val bgColor = when {
        spec.style == KeyStyle.ENTER -> colors.keyEnter
        spec.style == KeyStyle.SHIFT && spec.activeHighlight -> colors.shiftCyan
        spec.style == KeyStyle.ALPHA && spec.activeHighlight -> colors.alphaAmber
        spec.activeHighlight -> colors.shiftCyan.copy(alpha = 0.25f)
        spec.style == KeyStyle.NUMBER -> colors.keyNumber
        spec.style == KeyStyle.OPERATOR -> colors.keyOperator
        spec.style == KeyStyle.SYSTEM -> colors.keySystem
        else -> colors.keyFunction
    }

    val borderColor = when {
        spec.activeHighlight && spec.style == KeyStyle.ALPHA -> colors.alphaAmber
        spec.activeHighlight -> colors.shiftCyan
        spec.style == KeyStyle.ENTER -> colors.shiftCyan.copy(alpha = 0.5f)
        else -> colors.displayBorder.copy(alpha = 0.65f)
    }

    val showShiftMode = state.shiftActive && spec.shiftLabel.isNotEmpty()
    val showAlphaMode = state.alphaActive && spec.alphaLabel.isNotEmpty()

    val mainLabel = when {
        showShiftMode -> spec.shiftLabel
        showAlphaMode -> spec.alphaLabel
        else -> spec.primary
    }

    val mainTextColor = when {
        spec.style == KeyStyle.ENTER -> Color.White
        spec.style == KeyStyle.SHIFT && spec.activeHighlight -> Color(0xFF04131C)
        spec.style == KeyStyle.ALPHA && spec.activeHighlight -> Color(0xFF1A1000)
        showShiftMode -> colors.shiftCyan
        showAlphaMode -> colors.alphaAmber
        spec.style == KeyStyle.SHIFT -> colors.shiftCyan
        spec.style == KeyStyle.ALPHA -> colors.alphaAmber
        else -> colors.keyTextPrimary
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .pointerInput(spec, state.shiftActive, state.alphaActive) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDy = 0f
                    var swipedUp = false
                    var cancelled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (swipedUp && spec.onShift != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                spec.onShift.invoke()
                            } else if (!cancelled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                when {
                                    state.shiftActive && spec.onShift != null -> spec.onShift.invoke()
                                    state.alphaActive && spec.onAlpha != null -> spec.onAlpha.invoke()
                                    else -> spec.onTap()
                                }
                            }
                            break
                        }
                        val dy = change.position.y - change.previousPosition.y
                        val dx = change.position.x - change.previousPosition.x
                        totalDy += dy
                        if (totalDy < -24f && spec.onShift != null) {
                            swipedUp = true
                            change.consume()
                        } else if (abs(dx) > 45f || totalDy > 45f) {
                            cancelled = true
                        }
                    }
                }
            }
            .padding(horizontal = 2.dp, vertical = 1.dp)
    ) {
        if (spec.shiftLabel.isNotEmpty() && !showShiftMode && !compact) {
            Text(
                text = spec.shiftLabel,
                color = colors.shiftCyan.copy(alpha = 0.85f),
                fontSize = 8.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 3.dp)
            )
        }
        if (spec.alphaLabel.isNotEmpty() && !showAlphaMode && !compact) {
            Text(
                text = spec.alphaLabel,
                color = colors.alphaAmber.copy(alpha = 0.82f),
                fontSize = 8.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 3.dp)
            )
        }

        Text(
            text = mainLabel,
            color = mainTextColor,
            fontSize = when {
                spec.style == KeyStyle.NUMBER && !showShiftMode && !showAlphaMode -> 16.sp
                spec.style == KeyStyle.OPERATOR -> 16.sp
                compact -> 10.sp
                mainLabel.length >= 5 -> 10.sp
                else -> 12.sp
            },
            fontWeight = if (spec.style == KeyStyle.NUMBER || spec.style == KeyStyle.ENTER) {
                FontWeight.Bold
            } else {
                FontWeight.SemiBold
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = if (!compact && (spec.shiftLabel.isNotEmpty() || spec.alphaLabel.isNotEmpty())) 5.dp else 0.dp)
        )
    }
}

@Composable
private fun DPadTrackpad(
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPrimeColors.current
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .aspectRatio(1f, matchHeightConstraintsFirst = true)
            .clip(CircleShape)
            .background(colors.dpadBg)
            .border(1.5.dp, colors.dpadRing, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var accumX = 0f
                    var accumY = 0f
                    var dragged = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!dragged) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = down.position.x - cx
                                val dy = down.position.y - cy
                                val radius = minOf(cx, cy)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (dx * dx + dy * dy < (radius * 0.32f) * (radius * 0.32f)) {
                                    onCenter()
                                } else if (abs(dx) > abs(dy)) {
                                    if (dx < 0) onLeft() else onRight()
                                } else {
                                    if (dy < 0) onUp() else onDown()
                                }
                            }
                            break
                        }
                        val stepX = change.position.x - change.previousPosition.x
                        val stepY = change.position.y - change.previousPosition.y
                        accumX += stepX
                        accumY += stepY
                        val threshold = 24f
                        if (abs(accumX) >= threshold) {
                            dragged = true
                            if (accumX > 0) onRight() else onLeft()
                            accumX = 0f
                            change.consume()
                        }
                        if (abs(accumY) >= threshold) {
                            dragged = true
                            if (accumY > 0) onDown() else onUp()
                            accumY = 0f
                            change.consume()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text("▲", color = colors.keyTextSecondary, fontSize = 10.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
        Text("▼", color = colors.keyTextSecondary, fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
        Text("◄", color = colors.keyTextSecondary, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 7.dp))
        Text("►", color = colors.keyTextSecondary, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 7.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(colors.keySystem)
                .border(1.dp, colors.shiftCyan.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("OK", color = colors.shiftCyan, fontSize = 7.sp, fontWeight = FontWeight.Bold)
        }
    }
}
