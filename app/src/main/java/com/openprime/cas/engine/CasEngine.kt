package com.openprime.cas.engine

import com.openprime.cas.model.AngleUnit
import com.openprime.cas.model.CalcMode
import java.math.BigInteger
import kotlin.math.*

data class EvalOutput(
    val result: String,
    val approx: String? = null,
    val isError: Boolean = false,
    val storedVar: Pair<String, String>? = null
)

/**
 * Motor Principal OpenPrime CAS (100% nativo em Kotlin, offline e instantâneo).
 * Orquestra: Álgebra Simbólica, Cálculo, Laplace, Matrizes, Equações, EDOs e Numérico.
 */
object CasEngine {

    fun evaluate(
        rawInput: String,
        calcMode: CalcMode,
        angleUnit: AngleUnit,
        exactMode: Boolean,
        variables: Map<String, String>
    ): EvalOutput {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return EvalOutput("")

        // 1) Atribuição de variável: "5 STO▸ A" ou "A := 5"
        parseAssignment(trimmed)?.let { (varName, exprPart) ->
            val evaluated = evaluate(exprPart, calcMode, angleUnit, exactMode, variables)
            return if (evaluated.isError) evaluated else evaluated.copy(storedVar = varName to evaluated.result)
        }

        return try {
            // 2) Comandos de alto nível (diff, int, solve, dsolve, laplace, det, inv, factor, expand, series, limit...)
            tryDispatchCommand(trimmed, calcMode, angleUnit, exactMode, variables)?.let { return it }

            // 3) Expressão simbólica / aritmética / complexa geral
            val normalized = substituteHomeVars(trimmed, calcMode, variables)
            val parsed = parseExpression(normalized)
            val simplified = SymOps.simplify(parsed)

            if (calcMode == CalcMode.HOME || !exactMode) {
                val c = SymOps.evalComplex(simplified, emptyMap(), angleUnit)
                if (c.isFinite()) {
                    EvalOutput(result = c.format(10))
                } else {
                    EvalOutput(result = SymOps.format(simplified))
                }
            } else {
                val exactStr = SymOps.format(simplified)
                val approx = if (SymOps.freeVars(simplified).isEmpty()) {
                    val c = SymOps.evalComplex(simplified, emptyMap(), angleUnit)
                    if (c.isFinite()) {
                        val f = c.format(8)
                        if (f != exactStr) f else null
                    } else null
                } else null
                EvalOutput(result = exactStr, approx = approx)
            }
        } catch (t: Throwable) {
            // Fallback numérico ultra-rápido
            val compiled = FastMathEvaluator.compile(trimmed)
            if (compiled != null) {
                val doubleVars = variables.mapNotNull { (k, v) ->
                    v.toDoubleOrNull()?.let { k.lowercase() to it }
                }.toMap()
                val v = compiled.eval(doubleVars, angleUnit)
                if (v.isFinite()) {
                    return EvalOutput(result = FastMathEvaluator.formatDouble(v, 10))
                }
            }
            EvalOutput(
                result = "Erro: ${t.message?.take(95) ?: "verifique a sintaxe"}",
                isError = true
            )
        }
    }

    fun applyCasCommand(
        command: String,
        expression: String,
        angleUnit: AngleUnit,
        variables: Map<String, String>
    ): EvalOutput {
        val expr = expression.trim()
        if (expr.isEmpty()) return EvalOutput("Digite uma expressão primeiro", isError = true)
        val wrapped = when (command) {
            "SIMPLIFY" -> "simplify($expr)"
            "FACTOR" -> "factor($expr)"
            "EXPAND" -> "expand($expr)"
            "APART" -> "apart($expr)"
            "APPROX" -> "N($expr, 10)"
            "DIFF" -> "diff($expr, x)"
            "INT" -> "int($expr, x)"
            "SOLVE" -> if (expr.contains("=")) "solve($expr, x)" else "solve($expr = 0, x)"
            "LAPLACE" -> "laplace($expr, t, s)"
            "ILAPLACE" -> "ilaplace($expr, s, t)"
            else -> expr
        }
        return evaluate(wrapped, CalcMode.CAS, angleUnit, command != "APPROX", variables)
    }

    private fun tryDispatchCommand(
        input: String,
        calcMode: CalcMode,
        angleUnit: AngleUnit,
        exactMode: Boolean,
        variables: Map<String, String>
    ): EvalOutput? {
        val normalized = input
            .replace("d/dx(", "diff(")
            .replace("∫(", "int(")
            .replace("Σ(", "sum(")
            .replace("Π(", "product(")
            .trim()

        val openIdx = normalized.indexOf('(')
        if (openIdx <= 0 || !normalized.endsWith(")")) return null
        val cmdName = normalized.substring(0, openIdx).trim().lowercase()
        // Verificar se os parênteses externos envolvem toda a string
        if (!wrapsEntireCall(normalized, openIdx)) return null

        val inner = normalized.substring(openIdx + 1, normalized.length - 1)
        val args = splitTopLevelArgs(inner)

        return when (cmdName) {
            "simplify", "fullsimplify" -> {
                val e = parseExpression(args[0])
                val res = SymOps.simplify(e)
                EvalOutput(SymOps.format(res))
            }
            "expand" -> {
                val e = parseExpression(args[0])
                EvalOutput(SymOps.format(SymOps.expand(e)))
            }
            "factor" -> {
                val e = parseExpression(args[0])
                EvalOutput(SymOps.factorExpression(e))
            }
            "apart" -> {
                val e = parseExpression(args[0])
                val v = args.getOrNull(1)?.trim() ?: SymOps.freeVars(e).firstOrNull() ?: "x"
                EvalOutput(SymbolicCalculus.partialFractions(e, v))
            }
            "n" -> {
                val e = parseExpression(args[0])
                val digits = args.getOrNull(1)?.trim()?.toIntOrNull()?.coerceIn(2, 14) ?: 10
                val c = SymOps.evalComplex(e, emptyMap(), angleUnit)
                EvalOutput(if (c.isFinite()) c.format(digits) else SymOps.format(e))
            }
            "diff", "deriv" -> {
                val e = parseExpression(args[0])
                var v = "x"; var order = 1
                if (args.size >= 2) {
                    val a1 = args[1].trim()
                    if (a1.startsWith("{") && a1.endsWith("}")) {
                        val sub = splitTopLevelArgs(a1.drop(1).dropLast(1))
                        v = sub.getOrNull(0)?.trim() ?: "x"
                        order = sub.getOrNull(1)?.trim()?.toIntOrNull() ?: 1
                    } else {
                        v = a1
                        order = args.getOrNull(2)?.trim()?.toIntOrNull() ?: 1
                    }
                }
                val d = SymbolicCalculus.diff(e, v, order)
                EvalOutput(SymOps.format(d))
            }
            "int", "integrate" -> {
                val e = parseExpression(args[0])
                var v = SymOps.freeVars(e).firstOrNull() ?: "x"
                var aSym: Sym? = null; var bSym: Sym? = null
                if (args.size >= 2) {
                    val a1 = args[1].trim()
                    if (a1.startsWith("{") && a1.endsWith("}")) {
                        val sub = splitTopLevelArgs(a1.drop(1).dropLast(1))
                        v = sub.getOrNull(0)?.trim() ?: v
                        aSym = sub.getOrNull(1)?.let { parseExpression(it) }
                        bSym = sub.getOrNull(2)?.let { parseExpression(it) }
                    } else {
                        v = a1
                        if (args.size >= 4) {
                            aSym = parseExpression(args[2])
                            bSym = parseExpression(args[3])
                        }
                    }
                }
                val anti = SymbolicCalculus.integrate(e, v)
                if (aSym != null && bSym != null) {
                    // Integral definida: FTC se possível, senão Simpson
                    if (anti != null) {
                        val upper = SymOps.substitute(anti, v, bSym)
                        val lower = SymOps.substitute(anti, v, aSym)
                        val exact = SymOps.simplify(upper - lower)
                        val numVal = SymOps.evalComplex(exact, emptyMap(), angleUnit)
                        if (numVal.isFinite()) {
                            val exactFmt = SymOps.format(exact)
                            val approxFmt = numVal.format(8)
                            return EvalOutput(exactFmt, approx = if (approxFmt != exactFmt) approxFmt else null)
                        }
                    }
                    val aVal = SymOps.evalComplex(aSym, emptyMap(), angleUnit).re
                    val bVal = SymOps.evalComplex(bSym, emptyMap(), angleUnit).re
                    val compiled = FastMathEvaluator.compile(args[0])
                        ?: return EvalOutput("Integral não pôde ser avaliada", isError = true)
                    val res = FastMathEvaluator.integrateSimpson(compiled, aVal, bVal, angleUnit, steps = 400)
                    EvalOutput(FastMathEvaluator.formatDouble(res, 8))
                } else {
                    if (anti != null) EvalOutput("${SymOps.format(anti)} + C")
                    else EvalOutput("Sem antiderivada elementar fechada (use limites {x, a, b} para numérico)", isError = true)
                }
            }
            "limit", "lim" -> {
                val e = parseExpression(args[0])
                var v = "x"; var ptStr = "0"
                val a1 = args.getOrNull(1)?.trim().orEmpty()
                if (a1.contains("->")) {
                    val p = a1.split("->")
                    v = p[0].trim(); ptStr = p[1].trim()
                } else {
                    v = a1.ifEmpty { "x" }
                    ptStr = args.getOrNull(2)?.trim() ?: "0"
                }
                EvalOutput(SymbolicCalculus.limit(e, v, parseExpression(ptStr), angleUnit))
            }
            "series", "taylor" -> {
                val e = parseExpression(args[0])
                var v = "x"; var x0: Sym = SymOps.ZERO; var order = 5
                val a1 = args.getOrNull(1)?.trim().orEmpty()
                if (a1.startsWith("{") && a1.endsWith("}")) {
                    val sub = splitTopLevelArgs(a1.drop(1).dropLast(1))
                    v = sub.getOrNull(0)?.trim() ?: "x"
                    x0 = sub.getOrNull(1)?.let { parseExpression(it) } ?: SymOps.ZERO
                    order = sub.getOrNull(2)?.trim()?.toIntOrNull() ?: 5
                } else if (args.size >= 4) {
                    v = a1
                    x0 = parseExpression(args[2])
                    order = args[3].trim().toIntOrNull() ?: 5
                }
                val ser = SymbolicCalculus.taylorSeries(e, v, x0, order)
                EvalOutput(SymOps.format(ser))
            }
            "solve", "nsolve" -> {
                val numericOnly = cmdName == "nsolve"
                val first = args[0].trim()
                if (first.startsWith("{") && first.endsWith("}")) {
                    val eqStrs = splitTopLevelArgs(first.drop(1).dropLast(1))
                    val eqPairs = eqStrs.map { parseEquationPair(it) }
                    val varArg = args.getOrNull(1)?.trim().orEmpty().removePrefix("{").removeSuffix("}")
                    val varList = splitTopLevelArgs(varArg).map { it.trim() }.filter { it.isNotEmpty() }
                        .ifEmpty { listOf("x", "y") }
                    EvalOutput(SymbolicCalculus.solveLinearSystem(eqPairs, varList))
                } else {
                    val (lhs, rhs) = parseEquationPair(first)
                    val v = args.getOrNull(1)?.trim()?.ifEmpty { null }
                        ?: (SymOps.freeVars(lhs) + SymOps.freeVars(rhs)).firstOrNull() ?: "x"
                    EvalOutput(SymbolicCalculus.solveEquation(lhs, rhs, v, angleUnit, numericOnly))
                }
            }
            "dsolve" -> EvalOutput(SymbolicCalculus.solveOde(args[0]))
            "laplace" -> {
                val e = parseExpression(args[0])
                val tVar = args.getOrNull(1)?.trim() ?: "t"
                val sVar = args.getOrNull(2)?.trim() ?: "s"
                val res = SymbolicCalculus.laplaceTransform(e, tVar, sVar)
                if (res != null) EvalOutput(SymOps.format(res))
                else EvalOutput("Transformada de Laplace não tabelada para esta forma", isError = true)
            }
            "ilaplace" -> {
                val e = parseExpression(args[0])
                val sVar = args.getOrNull(1)?.trim() ?: "s"
                val tVar = args.getOrNull(2)?.trim() ?: "t"
                EvalOutput(SymbolicCalculus.inverseLaplaceTransform(e, sVar, tVar))
            }
            "sum", "product" -> {
                val e = parseExpression(args[0])
                val spec = args.getOrNull(1)?.trim()?.removePrefix("{")?.removeSuffix("}") ?: return null
                val parts = splitTopLevelArgs(spec)
                val v = parts[0].trim()
                val from = SymOps.evalComplex(parseExpression(parts[1])).re.roundToInt()
                val to = SymOps.evalComplex(parseExpression(parts[2])).re.roundToInt()
                if (to - from > 5000) return EvalOutput("Intervalo muito grande (máx 5000)", isError = true)
                var acc = if (cmdName == "sum") 0.0 else 1.0
                for (k in from..to) {
                    val valK = SymOps.evalComplex(e, mapOf(v to Complex(k.toDouble())), angleUnit).re
                    if (cmdName == "sum") acc += valK else acc *= valK
                }
                EvalOutput(Rational.fromDouble(acc)?.toString() ?: FastMathEvaluator.formatDouble(acc, 8))
            }
            "det" -> {
                val m = MatrixEngine.parseMatrix(args[0]) ?: return EvalOutput("Matriz inválida", isError = true)
                val d = MatrixEngine.determinant(m)
                EvalOutput(Rational.fromDouble(d)?.toString() ?: FastMathEvaluator.formatDouble(d, 6))
            }
            "inv", "inverse" -> {
                val m = MatrixEngine.parseMatrix(args[0]) ?: return EvalOutput("Matriz inválida", isError = true)
                val inv = MatrixEngine.inverse(m) ?: return EvalOutput("Matriz singular (det = 0)", isError = true)
                EvalOutput(MatrixEngine.formatMatrix(inv))
            }
            "transpose", "trn" -> {
                val m = MatrixEngine.parseMatrix(args[0]) ?: return EvalOutput("Matriz inválida", isError = true)
                EvalOutput(MatrixEngine.formatMatrix(MatrixEngine.transpose(m)))
            }
            "rref" -> {
                val m = MatrixEngine.parseMatrix(args[0]) ?: return EvalOutput("Matriz inválida", isError = true)
                EvalOutput(MatrixEngine.formatMatrix(MatrixEngine.rref(m)))
            }
            "rank" -> {
                val m = MatrixEngine.parseMatrix(args[0]) ?: return EvalOutput("Matriz inválida", isError = true)
                EvalOutput(MatrixEngine.rank(m).toString())
            }
            "trace" -> {
                val m = MatrixEngine.parseMatrix(args[0]) ?: return EvalOutput("Matriz inválida", isError = true)
                EvalOutput(FastMathEvaluator.formatDouble(MatrixEngine.trace(m), 6))
            }
            "eigenvalues", "eig" -> {
                val m = MatrixEngine.parseMatrix(args[0]) ?: return EvalOutput("Matriz inválida", isError = true)
                val eigs = MatrixEngine.eigenvalues(m)
                EvalOutput(eigs.joinToString(" , ") { it.format(5) })
            }
            "dot" -> {
                val u = MatrixEngine.parseVector(args[0]) ?: return EvalOutput("Vetor inválido", isError = true)
                val v = MatrixEngine.parseVector(args[1]) ?: return EvalOutput("Vetor inválido", isError = true)
                EvalOutput(FastMathEvaluator.formatDouble(MatrixEngine.dot(u, v), 6))
            }
            "cross" -> {
                val u = MatrixEngine.parseVector(args[0]) ?: return EvalOutput("Vetor 3D inválido", isError = true)
                val v = MatrixEngine.parseVector(args[1]) ?: return EvalOutput("Vetor 3D inválido", isError = true)
                val c = MatrixEngine.cross(u, v)
                EvalOutput("{ " + c.joinToString(", ") { FastMathEvaluator.formatDouble(it, 4) } + " }")
            }
            "norm" -> {
                val u = MatrixEngine.parseVector(args[0]) ?: return EvalOutput("Vetor inválido", isError = true)
                EvalOutput(FastMathEvaluator.formatDouble(MatrixEngine.norm(u), 6))
            }
            "gcd" -> {
                val a = BigInteger.valueOf(SymOps.evalComplex(parseExpression(args[0])).re.roundToLong())
                val b = BigInteger.valueOf(SymOps.evalComplex(parseExpression(args[1])).re.roundToLong())
                EvalOutput(a.abs().gcd(b.abs()).toString())
            }
            "lcm" -> {
                val a = BigInteger.valueOf(SymOps.evalComplex(parseExpression(args[0])).re.roundToLong()).abs()
                val b = BigInteger.valueOf(SymOps.evalComplex(parseExpression(args[1])).re.roundToLong()).abs()
                val g = a.gcd(b)
                EvalOutput(if (g == BigInteger.ZERO) "0" else (a * b / g).toString())
            }
            "mod" -> {
                val a = SymOps.evalComplex(parseExpression(args[0])).re
                val b = SymOps.evalComplex(parseExpression(args[1])).re
                EvalOutput(FastMathEvaluator.formatDouble(a % b, 6))
            }
            "primeq" -> {
                val n = SymOps.evalComplex(parseExpression(args[0])).re.roundToLong()
                EvalOutput(if (BigInteger.valueOf(n).isProbablePrime(20)) "Verdadeiro (Primo)" else "Falso")
            }
            "ncr", "comb" -> {
                val n = SymOps.evalComplex(parseExpression(args[0])).re.roundToInt()
                val r = SymOps.evalComplex(parseExpression(args[1])).re.roundToInt()
                if (r < 0 || r > n) return EvalOutput("0")
                var res = BigInteger.ONE
                val k = min(r, n - r)
                for (i in 1..k) res = res * BigInteger.valueOf((n - k + i).toLong()) / BigInteger.valueOf(i.toLong())
                EvalOutput(res.toString())
            }
            "npr", "perm" -> {
                val n = SymOps.evalComplex(parseExpression(args[0])).re.roundToInt()
                val r = SymOps.evalComplex(parseExpression(args[1])).re.roundToInt()
                if (r < 0 || r > n) return EvalOutput("0")
                var res = BigInteger.ONE
                for (i in 0 until r) res *= BigInteger.valueOf((n - i).toLong())
                EvalOutput(res.toString())
            }
            else -> null
        }
    }

    private fun parseEquationPair(eq: String): Pair<Sym, Sym> {
        val clean = eq.replace("==", "=")
        val idx = clean.indexOf('=')
        return if (idx > 0) {
            parseExpression(clean.substring(0, idx)) to parseExpression(clean.substring(idx + 1))
        } else {
            parseExpression(clean) to SymOps.ZERO
        }
    }

    private fun wrapsEntireCall(s: String, openIdx: Int): Boolean {
        var depth = 0
        for (i in openIdx until s.length) {
            when (s[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0 && i != s.length - 1) return false
                }
            }
        }
        return depth == 0
    }

    private fun splitTopLevelArgs(s: String): List<String> {
        val res = mutableListOf<String>()
        var depth = 0
        var start = 0
        for (i in s.indices) {
            when (s[i]) {
                '(', '{', '[' -> depth++
                ')', '}', ']' -> depth--
                ',' -> if (depth == 0) {
                    res.add(s.substring(start, i).trim())
                    start = i + 1
                }
            }
        }
        res.add(s.substring(start).trim())
        return res.filter { it.isNotEmpty() }
    }

    private fun parseAssignment(input: String): Pair<String, String>? {
        val colonIdx = input.indexOf(":=")
        if (colonIdx > 0) {
            val left = input.substring(0, colonIdx).trim()
            val right = input.substring(colonIdx + 2).trim()
            if (left.matches(Regex("[A-Za-z][A-Za-z0-9_]*")) && right.isNotEmpty()) {
                return left.uppercase() to right
            }
        }
        val stoToken = when {
            input.contains("STO▸") -> "STO▸"
            input.contains("▶") -> "▶"
            else -> null
        }
        if (stoToken != null) {
            val idx = input.lastIndexOf(stoToken)
            val exprPart = input.substring(0, idx).trim()
            val varPart = input.substring(idx + stoToken.length).trim()
            if (varPart.matches(Regex("[A-Za-z][A-Za-z0-9_]*")) && exprPart.isNotEmpty()) {
                return varPart.uppercase() to exprPart
            }
        }
        return null
    }

    private fun substituteHomeVars(input: String, calcMode: CalcMode, vars: Map<String, String>): String {
        if (calcMode != CalcMode.HOME) return input
        var s = input
        for ((k, v) in vars) {
            if (k.length == 1 && k !in setOf("E", "I") && v != "0") {
                s = s.replace(Regex("\\b$k\\b"), "($v)")
            }
        }
        return s
    }

    // =========================================================================
    // PARSER SIMBÓLICO COMPLETO (COM MULTIPLICAÇÃO IMPLÍCITA E EXATIDÃO RACIONAL)
    // =========================================================================

    fun parseExpressionOrNull(input: String): Sym? = try { parseExpression(input) } catch (_: Throwable) { null }

    fun parseExpression(rawInput: String): Sym {
        val s = rawInput
            .replace("×", "*")
            .replace("·", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace("²", "^2")
            .replace("³", "^3")
            .replace("√", "sqrt")
            .replace("π", "pi")
            .replace("∞", "inf")
            .replace("°", "*(pi/180)")
            .trim()
        val tokens = tokenize(s)
        if (tokens.isEmpty()) throw IllegalArgumentException("Expressão vazia")
        val p = SymParser(tokens)
        return p.parseAdd()
    }

    private sealed class Tok {
        data class Num(val text: String) : Tok()
        data class Id(val name: String) : Tok()
        data class Op(val ch: Char) : Tok()
        data object LP : Tok()
        data object RP : Tok()
        data object Comma : Tok()
    }

    private val symFuncs = setOf(
        "sin", "cos", "tan", "sec", "csc", "cot", "asin", "acos", "atan", "arcsin", "arccos", "arctan",
        "sinh", "cosh", "tanh", "exp", "ln", "log", "log10", "log2", "sqrt", "cbrt",
        "abs", "arg", "conj", "re", "im", "sign", "floor", "ceil", "round", "fact", "dirac", "heaviside", "step"
    )

    private fun tokenize(s: String): List<Tok> {
        val raw = mutableListOf<Tok>()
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
                        val mark = i
                        var j = i + 1
                        if (j < n && (s[j] == '+' || s[j] == '-')) j++
                        if (j < n && s[j].isDigit()) {
                            while (j < n && s[j].isDigit()) j++
                            i = j
                        } else i = mark
                    }
                    raw.add(Tok.Num(s.substring(start, i)))
                }
                c.isLetter() || c == '_' || c == 'θ' -> {
                    val start = i
                    while (i < n && (s[i].isLetterOrDigit() || s[i] == '_' || s[i] == 'θ')) i++
                    raw.add(Tok.Id(s.substring(start, i)))
                }
                c == '(' || c == '[' -> { raw.add(Tok.LP); i++ }
                c == ')' || c == ']' -> { raw.add(Tok.RP); i++ }
                c == ',' -> { raw.add(Tok.Comma); i++ }
                c in "+-*/^!%" -> { raw.add(Tok.Op(c)); i++ }
                else -> i++
            }
        }
        val out = mutableListOf<Tok>()
        for (idx in raw.indices) {
            val cur = raw[idx]
            if (idx > 0) {
                val prev = raw[idx - 1]
                val prevIsVal = prev is Tok.Num || prev is Tok.RP ||
                    (prev is Tok.Op && (prev.ch == '!' || prev.ch == '%')) ||
                    (prev is Tok.Id && prev.name.lowercase() !in symFuncs)
                val curIsVal = cur is Tok.Num || cur is Tok.LP || cur is Tok.Id
                if (prevIsVal && curIsVal) {
                    val isFn = prev is Tok.Id && prev.name.lowercase() in symFuncs && cur is Tok.LP
                    if (!isFn) out.add(Tok.Op('*'))
                }
            }
            out.add(cur)
        }
        return out
    }

    private class SymParser(private val toks: List<Tok>) {
        private var pos = 0
        private fun peek(): Tok? = toks.getOrNull(pos)
        private fun next(): Tok = toks[pos++]

        fun parseAdd(): Sym {
            var left = parseMul()
            while (true) {
                val t = peek()
                if (t is Tok.Op && (t.ch == '+' || t.ch == '-')) {
                    next()
                    val right = parseMul()
                    left = if (t.ch == '+') Sym.Add(listOf(left, right))
                    else Sym.Add(listOf(left, Sym.Mul(listOf(SymOps.NEG_ONE, right))))
                } else break
            }
            return left
        }

        private fun parseMul(): Sym {
            var left = parseUnary()
            while (true) {
                val t = peek()
                if (t is Tok.Op && (t.ch == '*' || t.ch == '/')) {
                    next()
                    val right = parseUnary()
                    left = if (t.ch == '*') Sym.Mul(listOf(left, right))
                    else Sym.Mul(listOf(left, Sym.Pow(right, SymOps.NEG_ONE)))
                } else break
            }
            return left
        }

        private fun parseUnary(): Sym {
            val t = peek()
            if (t is Tok.Op && (t.ch == '+' || t.ch == '-')) {
                next()
                val child = parseUnary()
                return if (t.ch == '-') Sym.Mul(listOf(SymOps.NEG_ONE, child)) else child
            }
            return parsePow()
        }

        private fun parsePow(): Sym {
            var base = parsePostfix()
            val t = peek()
            if (t is Tok.Op && t.ch == '^') {
                next()
                val exp = parseUnary()
                base = Sym.Pow(base, exp)
            }
            return base
        }

        private fun parsePostfix(): Sym {
            var node = parsePrimary()
            while (true) {
                val t = peek()
                if (t is Tok.Op && t.ch == '!') {
                    next()
                    node = Sym.Func("fact", listOf(node))
                } else if (t is Tok.Op && t.ch == '%') {
                    next()
                    node = Sym.Mul(listOf(node, Sym.Rat(Rational.of(1, 100))))
                } else break
            }
            return node
        }

        private fun parsePrimary(): Sym {
            return when (val t = peek()) {
                is Tok.Num -> {
                    next()
                    parseNumberToken(t.text)
                }
                is Tok.LP -> {
                    next()
                    val inner = parseAdd()
                    if (peek() is Tok.RP) next()
                    inner
                }
                is Tok.Id -> {
                    next()
                    val low = t.name.lowercase()
                    if (peek() is Tok.LP) {
                        next()
                        val args = mutableListOf<Sym>()
                        if (peek() !is Tok.RP) {
                            args.add(parseAdd())
                            while (peek() is Tok.Comma) {
                                next()
                                args.add(parseAdd())
                            }
                        }
                        if (peek() is Tok.RP) next()
                        val normFn = when (low) {
                            "arcsin" -> "asin"
                            "arccos" -> "acos"
                            "arctan" -> "atan"
                            else -> low
                        }
                        Sym.Func(normFn, args)
                    } else {
                        when (low) {
                            "pi" -> SymOps.PI_SYM
                            "e" -> SymOps.E_SYM
                            "i" -> SymOps.I_SYM
                            "inf" -> Sym.Var("∞")
                            else -> Sym.Var(t.name)
                        }
                    }
                }
                else -> throw IllegalArgumentException("Sintaxe inválida perto de '$t'")
            }
        }

        private fun parseNumberToken(text: String): Sym {
            if (!text.contains('.') && !text.contains('E', ignoreCase = true)) {
                return Sym.Rat(Rational.of(BigInteger(text)))
            }
            if (!text.contains('E', ignoreCase = true)) {
                val parts = text.split(".")
                if (parts.size == 2 && parts[1].length <= 6) {
                    val scale = BigInteger.TEN.pow(parts[1].length)
                    val num = BigInteger((parts[0].ifEmpty { "0" }) + parts[1])
                    return Sym.Rat(Rational.of(num, scale))
                }
            }
            return Sym.Real(text.toDouble())
        }
    }
}
