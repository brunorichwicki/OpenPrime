package com.openprime.cas.engine

import com.openprime.cas.model.AngleUnit
import java.util.Locale
import kotlin.math.*

data class Complex(val re: Double, val im: Double = 0.0) {
    operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)
    operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)
    operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)
    operator fun div(o: Complex): Complex {
        val d = o.re * o.re + o.im * o.im
        return Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
    }
    operator fun unaryMinus() = Complex(-re, -im)

    fun absVal(): Double = hypot(re, im)
    fun arg(): Double = atan2(im, re)
    fun conj(): Complex = Complex(re, -im)
    fun isReal(): Boolean = abs(im) < 1e-10
    fun isFinite(): Boolean = re.isFinite() && im.isFinite()

    fun pow(o: Complex): Complex {
        if (re == 0.0 && im == 0.0) return if (o.re == 0.0 && o.im == 0.0) Complex(1.0) else Complex(0.0)
        // ln(z) = ln|z| + i*arg(z)
        val lnZ = Complex(ln(absVal()), arg())
        val prod = o * lnZ
        val r = exp(prod.re)
        return Complex(r * cos(prod.im), r * sin(prod.im))
    }

    fun format(digits: Int = 6): String {
        val rClean = if (abs(re) < 1e-11) 0.0 else re
        val iClean = if (abs(im) < 1e-11) 0.0 else im
        if (iClean == 0.0) return FastMathEvaluator.formatDouble(rClean, digits)
        val imAbs = abs(iClean)
        val imStr = if (abs(imAbs - 1.0) < 1e-10) "i" else "${FastMathEvaluator.formatDouble(imAbs, digits)}*i"
        if (rClean == 0.0) return if (iClean < 0) "-$imStr" else imStr
        val sign = if (iClean < 0) " - " else " + "
        return "${FastMathEvaluator.formatDouble(rClean, digits)}$sign$imStr"
    }
}

/**
 * Avaliador numérico de alta velocidade (AST compilada em memória)
 * usado para plotagem 2D/3D em 60fps, cálculo numérico e fallback ultra-rápido.
 */
object FastMathEvaluator {

    sealed class Node {
        data class Num(val v: Double) : Node()
        data class Var(val name: String) : Node()
        data class Unary(val op: Char, val child: Node) : Node()
        data class Binary(val op: Char, val left: Node, val right: Node) : Node()
        data class Func(val name: String, val args: List<Node>) : Node()
        data class Factorial(val child: Node) : Node()
    }

    class CompiledExpr(val root: Node) {
        fun eval(
            vars: Map<String, Double> = emptyMap(),
            angleUnit: AngleUnit = AngleUnit.RAD
        ): Double = evaluate(root, vars, angleUnit)

        fun evalX(x: Double, angleUnit: AngleUnit = AngleUnit.RAD): Double =
            evaluateFast1(root, x, angleUnit)

        fun evalXY(x: Double, y: Double, angleUnit: AngleUnit = AngleUnit.RAD): Double =
            evaluateFast2(root, x, y, angleUnit)
    }

    fun toRad(v: Double, unit: AngleUnit): Double = when (unit) {
        AngleUnit.RAD -> v
        AngleUnit.DEG -> v * PI / 180.0
        AngleUnit.GRAD -> v * PI / 200.0
    }

    fun fromRad(v: Double, unit: AngleUnit): Double = when (unit) {
        AngleUnit.RAD -> v
        AngleUnit.DEG -> v * 180.0 / PI
        AngleUnit.GRAD -> v * 200.0 / PI
    }

    fun compile(rawInput: String): CompiledExpr? {
        val cleaned = normalizeInput(rawInput)
        if (cleaned.isBlank()) return null
        return try {
            val tokens = tokenize(cleaned)
            if (tokens.isEmpty()) return null
            val parser = Parser(tokens)
            val node = parser.parseExpression()
            CompiledExpr(node)
        } catch (_: Throwable) {
            null
        }
    }

    private fun normalizeInput(input: String): String {
        return input
            .replace("×", "*")
            .replace("·", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace("²", "^2")
            .replace("³", "^3")
            .replace("√", "sqrt")
            .replace("π", "pi")
            .replace("θ", "t")
            .replace("τ", "tau")
            .replace("°", "*(pi/180)")
            .trim()
    }

    private sealed class Token {
        data class Number(val value: Double) : Token()
        data class Ident(val name: String) : Token()
        data class Op(val ch: Char) : Token()
        data object LParen : Token()
        data object RParen : Token()
        data object Comma : Token()
    }

    private fun tokenize(s: String): List<Token> {
        val raw = mutableListOf<Token>()
        var i = 0
        val n = s.length
        while (i < n) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || (c == '.' && i + 1 < n && s[i + 1].isDigit()) -> {
                    val start = i
                    while (i < n && (s[i].isDigit() || s[i] == '.')) i++
                    if (i < n && (s[i] == 'E' || s[i] == 'e')) {
                        val expPos = i
                        var j = i + 1
                        if (j < n && (s[j] == '+' || s[j] == '-')) j++
                        if (j < n && s[j].isDigit()) {
                            while (j < n && s[j].isDigit()) j++
                            i = j
                        } else {
                            i = expPos
                        }
                    }
                    raw.add(Token.Number(s.substring(start, i).toDouble()))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < n && (s[i].isLetterOrDigit() || s[i] == '_')) i++
                    raw.add(Token.Ident(s.substring(start, i).lowercase()))
                }
                c == '(' || c == '[' -> { raw.add(Token.LParen); i++ }
                c == ')' || c == ']' -> { raw.add(Token.RParen); i++ }
                c == ',' -> { raw.add(Token.Comma); i++ }
                c in "+-*/^!%" -> { raw.add(Token.Op(c)); i++ }
                else -> i++
            }
        }

        val out = mutableListOf<Token>()
        for (idx in raw.indices) {
            val cur = raw[idx]
            if (idx > 0) {
                val prev = raw[idx - 1]
                val prevEndsValue = prev is Token.Number || prev is Token.RParen ||
                    (prev is Token.Op && (prev.ch == '!' || prev.ch == '%')) ||
                    (prev is Token.Ident && !isKnownFunction(prev.name))
                val curStartsValue = cur is Token.Number || cur is Token.LParen || cur is Token.Ident
                if (prevEndsValue && curStartsValue) {
                    val isFuncCall = prev is Token.Ident && isKnownFunction(prev.name) && cur is Token.LParen
                    if (!isFuncCall) {
                        out.add(Token.Op('*'))
                    }
                }
            }
            out.add(cur)
        }
        return out
    }

    private val knownFunctions = setOf(
        "sin", "cos", "tan", "asin", "acos", "atan", "arcsin", "arccos", "arctan",
        "sinh", "cosh", "tanh", "asinh", "acosh", "atanh",
        "sec", "csc", "cot", "ln", "log", "log10", "log2", "exp",
        "sqrt", "cbrt", "abs", "sign", "sgn", "floor", "ceil", "round",
        "min", "max", "mod", "fact", "gamma", "ncr", "npr", "deg", "rad", "atan2", "heaviside", "step"
    )

    private fun isKnownFunction(name: String): Boolean = name in knownFunctions

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        private fun peek(): Token? = tokens.getOrNull(pos)
        private fun next(): Token = tokens[pos++]

        fun parseExpression(): Node {
            var left = parseTerm()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                    next()
                    val right = parseTerm()
                    left = Node.Binary(t.ch, left, right)
                } else break
            }
            return left
        }

        private fun parseTerm(): Node {
            var left = parseUnary()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '*' || t.ch == '/')) {
                    next()
                    val right = parseUnary()
                    left = Node.Binary(t.ch, left, right)
                } else break
            }
            return left
        }

        private fun parseUnary(): Node {
            val t = peek()
            if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                next()
                return Node.Unary(t.ch, parseUnary())
            }
            return parsePower()
        }

        private fun parsePower(): Node {
            val base = parsePostfix()
            val t = peek()
            if (t is Token.Op && t.ch == '^') {
                next()
                val exp = parseUnary()
                return Node.Binary('^', base, exp)
            }
            return base
        }

        private fun parsePostfix(): Node {
            var node = parsePrimary()
            while (true) {
                val t = peek()
                if (t is Token.Op && t.ch == '!') {
                    next()
                    node = Node.Factorial(node)
                } else if (t is Token.Op && t.ch == '%') {
                    next()
                    node = Node.Binary('/', node, Node.Num(100.0))
                } else break
            }
            return node
        }

        private fun parsePrimary(): Node {
            return when (val t = peek()) {
                is Token.Number -> {
                    next()
                    Node.Num(t.value)
                }
                is Token.LParen -> {
                    next()
                    val inner = parseExpression()
                    if (peek() is Token.RParen) next()
                    inner
                }
                is Token.Ident -> {
                    next()
                    if (peek() is Token.LParen) {
                        next()
                        val args = mutableListOf<Node>()
                        if (peek() !is Token.RParen) {
                            args.add(parseExpression())
                            while (peek() is Token.Comma) {
                                next()
                                args.add(parseExpression())
                            }
                        }
                        if (peek() is Token.RParen) next()
                        Node.Func(t.name, args)
                    } else {
                        when (t.name) {
                            "pi" -> Node.Num(PI)
                            "e" -> Node.Num(E)
                            "tau" -> Node.Num(2.0 * PI)
                            "phi" -> Node.Num((1.0 + sqrt(5.0)) / 2.0)
                            "inf" -> Node.Num(Double.POSITIVE_INFINITY)
                            else -> Node.Var(t.name)
                        }
                    }
                }
                else -> throw IllegalArgumentException("Token inesperado: $t")
            }
        }
    }

    private fun evaluateFast1(node: Node, x: Double, angleUnit: AngleUnit): Double = when (node) {
        is Node.Num -> node.v
        is Node.Var -> when (node.name) {
            "x", "t", "theta", "n" -> x
            else -> Double.NaN
        }
        is Node.Unary -> {
            val v = evaluateFast1(node.child, x, angleUnit)
            if (node.op == '-') -v else v
        }
        is Node.Binary -> evalBinary(
            node.op,
            evaluateFast1(node.left, x, angleUnit),
            evaluateFast1(node.right, x, angleUnit)
        )
        is Node.Factorial -> gamma(evaluateFast1(node.child, x, angleUnit) + 1.0)
        is Node.Func -> evalFunc(node.name, node.args.map { evaluateFast1(it, x, angleUnit) }, angleUnit)
    }

    private fun evaluateFast2(node: Node, x: Double, y: Double, angleUnit: AngleUnit): Double = when (node) {
        is Node.Num -> node.v
        is Node.Var -> when (node.name) {
            "x" -> x
            "y" -> y
            "r" -> hypot(x, y)
            else -> Double.NaN
        }
        is Node.Unary -> {
            val v = evaluateFast2(node.child, x, y, angleUnit)
            if (node.op == '-') -v else v
        }
        is Node.Binary -> evalBinary(
            node.op,
            evaluateFast2(node.left, x, y, angleUnit),
            evaluateFast2(node.right, x, y, angleUnit)
        )
        is Node.Factorial -> gamma(evaluateFast2(node.child, x, y, angleUnit) + 1.0)
        is Node.Func -> evalFunc(node.name, node.args.map { evaluateFast2(it, x, y, angleUnit) }, angleUnit)
    }

    private fun evaluate(node: Node, vars: Map<String, Double>, angleUnit: AngleUnit): Double = when (node) {
        is Node.Num -> node.v
        is Node.Var -> vars[node.name] ?: vars[node.name.uppercase()] ?: Double.NaN
        is Node.Unary -> {
            val v = evaluate(node.child, vars, angleUnit)
            if (node.op == '-') -v else v
        }
        is Node.Binary -> evalBinary(
            node.op,
            evaluate(node.left, vars, angleUnit),
            evaluate(node.right, vars, angleUnit)
        )
        is Node.Factorial -> gamma(evaluate(node.child, vars, angleUnit) + 1.0)
        is Node.Func -> evalFunc(node.name, node.args.map { evaluate(it, vars, angleUnit) }, angleUnit)
    }

    private fun evalBinary(op: Char, a: Double, b: Double): Double = when (op) {
        '+' -> a + b
        '-' -> a - b
        '*' -> a * b
        '/' -> a / b
        '^' -> a.pow(b)
        else -> Double.NaN
    }

    private fun evalFunc(name: String, args: List<Double>, unit: AngleUnit): Double {
        if (args.isEmpty()) return Double.NaN
        val a = args[0]
        val b = args.getOrElse(1) { Double.NaN }
        return when (name) {
            "sin" -> sin(toRad(a, unit))
            "cos" -> cos(toRad(a, unit))
            "tan" -> tan(toRad(a, unit))
            "sec" -> 1.0 / cos(toRad(a, unit))
            "csc" -> 1.0 / sin(toRad(a, unit))
            "cot" -> 1.0 / tan(toRad(a, unit))
            "asin", "arcsin" -> fromRad(asin(a), unit)
            "acos", "arccos" -> fromRad(acos(a), unit)
            "atan", "arctan" -> fromRad(atan(a), unit)
            "atan2" -> fromRad(atan2(a, b), unit)
            "sinh" -> sinh(a)
            "cosh" -> cosh(a)
            "tanh" -> tanh(a)
            "asinh" -> asinh(a)
            "acosh" -> acosh(a)
            "atanh" -> atanh(a)
            "ln" -> ln(a)
            "log", "log10" -> if (args.size >= 2) ln(a) / ln(b) else log10(a)
            "log2" -> log2(a)
            "exp" -> exp(a)
            "sqrt" -> sqrt(a)
            "cbrt" -> cbrt(a)
            "abs" -> abs(a)
            "sign", "sgn" -> sign(a)
            "floor" -> floor(a)
            "ceil" -> ceil(a)
            "round" -> round(a)
            "min" -> args.minOrNull() ?: Double.NaN
            "max" -> args.maxOrNull() ?: Double.NaN
            "mod" -> a % b
            "fact" -> gamma(a + 1.0)
            "gamma" -> gamma(a)
            "ncr" -> gamma(a + 1.0) / (gamma(b + 1.0) * gamma(a - b + 1.0))
            "npr" -> gamma(a + 1.0) / gamma(a - b + 1.0)
            "deg" -> a * 180.0 / PI
            "rad" -> a * PI / 180.0
            "heaviside", "step" -> if (a >= 0.0) 1.0 else 0.0
            else -> Double.NaN
        }
    }

    fun gamma(z: Double): Double {
        if (z < 0.5) return PI / (sin(PI * z) * gamma(1.0 - z))
        val g = 7
        val p = doubleArrayOf(
            0.99999999999980993,
            676.5203681218851,
            -1259.1392167224028,
            771.32342877765313,
            -176.61502916214059,
            12.507343278686905,
            -0.13857109526572012,
            9.9843695780195716e-6,
            1.5056327351493116e-7
        )
        val zm1 = z - 1.0
        var x = p[0]
        for (i in 1..g + 1) x += p[i] / (zm1 + i)
        val t = zm1 + g + 0.5
        return sqrt(2.0 * PI) * t.pow(zm1 + 0.5) * exp(-t) * x
    }

    fun derivative(expr: CompiledExpr, x: Double, unit: AngleUnit): Double {
        val h = 1e-5 * max(1.0, abs(x))
        val f1 = expr.evalX(x - 2 * h, unit)
        val f2 = expr.evalX(x - h, unit)
        val f3 = expr.evalX(x + h, unit)
        val f4 = expr.evalX(x + 2 * h, unit)
        return (f1 - 8 * f2 + 8 * f3 - f4) / (12.0 * h)
    }

    fun integrateSimpson(
        expr: CompiledExpr,
        a: Double,
        b: Double,
        unit: AngleUnit,
        steps: Int = 240
    ): Double {
        val n = if (steps % 2 == 0) steps else steps + 1
        val h = (b - a) / n
        var sum = expr.evalX(a, unit) + expr.evalX(b, unit)
        for (i in 1 until n) {
            val x = a + i * h
            val y = expr.evalX(x, unit)
            if (y.isFinite()) {
                sum += if (i % 2 == 0) 2.0 * y else 4.0 * y
            }
        }
        return sum * h / 3.0
    }

    fun findRoots(
        expr: CompiledExpr,
        xMin: Double,
        xMax: Double,
        unit: AngleUnit,
        samples: Int = 260
    ): List<Pair<Double, Double>> {
        val roots = mutableListOf<Pair<Double, Double>>()
        val dx = (xMax - xMin) / samples
        var prevX = xMin
        var prevY = expr.evalX(prevX, unit)
        for (i in 1..samples) {
            val curX = xMin + i * dx
            val curY = expr.evalX(curX, unit)
            if (prevY.isFinite() && curY.isFinite()) {
                if (abs(curY) < 1e-10) {
                    addUniquePoint(roots, curX, 0.0, dx)
                } else if (prevY * curY < 0.0 && abs(curY - prevY) < 1e4) {
                    val rootX = bisect(expr, prevX, curX, unit)
                    val rootY = expr.evalX(rootX, unit)
                    if (rootY.isFinite() && abs(rootY) < 1e-3) {
                        addUniquePoint(roots, rootX, 0.0, dx * 0.5)
                    }
                }
            }
            prevX = curX
            prevY = curY
        }
        return roots
    }

    fun findExtrema(
        expr: CompiledExpr,
        xMin: Double,
        xMax: Double,
        unit: AngleUnit,
        samples: Int = 220
    ): List<Pair<Double, Double>> {
        val extrema = mutableListOf<Pair<Double, Double>>()
        val dx = (xMax - xMin) / samples
        var prevX = xMin
        var prevD = derivative(expr, prevX, unit)
        for (i in 1..samples) {
            val curX = xMin + i * dx
            val curD = derivative(expr, curX, unit)
            if (prevD.isFinite() && curD.isFinite() && prevD * curD < 0.0) {
                var lo = prevX
                var hi = curX
                var dLo = prevD
                repeat(24) {
                    val mid = 0.5 * (lo + hi)
                    val dMid = derivative(expr, mid, unit)
                    if (dLo * dMid <= 0.0) hi = mid else { lo = mid; dLo = dMid }
                }
                val ex = 0.5 * (lo + hi)
                val ey = expr.evalX(ex, unit)
                if (ey.isFinite()) addUniquePoint(extrema, ex, ey, dx * 0.5)
            }
            prevX = curX
            prevD = curD
        }
        return extrema
    }

    private fun bisect(expr: CompiledExpr, aInit: Double, bInit: Double, unit: AngleUnit): Double {
        var a = aInit
        var b = bInit
        var fa = expr.evalX(a, unit)
        repeat(34) {
            val mid = 0.5 * (a + b)
            val fm = expr.evalX(mid, unit)
            if (!fm.isFinite()) return mid
            if (fa * fm <= 0.0) b = mid else { a = mid; fa = fm }
        }
        return 0.5 * (a + b)
    }

    private fun addUniquePoint(
        list: MutableList<Pair<Double, Double>>,
        x: Double,
        y: Double,
        tol: Double
    ) {
        if (list.none { abs(it.first - x) < tol }) {
            list.add(x to y)
        }
    }

    fun formatDouble(v: Double, digits: Int = 6): String {
        if (v.isNaN()) return "Indefinido"
        if (v.isInfinite()) return if (v > 0) "∞" else "-∞"
        if (abs(v) < 1e-12) return "0"
        val rounded = round(v)
        if (abs(v - rounded) < 1e-10 && abs(v) < 1e12) {
            return rounded.toLong().toString()
        }
        return if (abs(v) >= 1e9 || abs(v) < 1e-4) {
            String.format(Locale.US, "%.${digits}E", v)
        } else {
            String.format(Locale.US, "%.${digits}f", v)
                .trimEnd('0')
                .trimEnd('.')
        }
    }
}
