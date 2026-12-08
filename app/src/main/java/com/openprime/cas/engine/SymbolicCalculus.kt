package com.openprime.cas.engine

import com.openprime.cas.model.AngleUnit
import kotlin.math.*

/**
 * Motor de Cálculo Simbólico, Transformadas de Laplace, Limites,
 * Séries de Taylor, Frações Parciais, Solucionador de Equações/Sistemas e EDOs.
 */
object SymbolicCalculus {

    // =========================================================================
    // 1. DERIVAÇÃO SIMBÓLICA COMPLETA (ORDEM 1 OU N)
    // =========================================================================

    fun diff(expr: Sym, v: String, order: Int = 1): Sym {
        var cur = SymOps.simplify(expr)
        repeat(order.coerceIn(1, 10)) {
            cur = SymOps.simplify(diffOnce(cur, v))
        }
        return cur
    }

    private fun diffOnce(e: Sym, v: String): Sym {
        if (!SymOps.containsVar(e, v)) return SymOps.ZERO
        return when (e) {
            is Sym.Rat, is Sym.Real -> SymOps.ZERO
            is Sym.Var -> if (e.name == v) SymOps.ONE else SymOps.ZERO
            is Sym.Add -> Sym.Add(e.terms.map { diffOnce(it, v) })
            is Sym.Mul -> {
                // Regra do Produto generalizada: sum_i (f_i' * prod_{j!=i} f_j)
                val terms = e.factors.indices.map { i ->
                    val df = diffOnce(e.factors[i], v)
                    val others = e.factors.filterIndexed { idx, _ -> idx != i }
                    Sym.Mul(listOf(df) + others)
                }
                Sym.Add(terms)
            }
            is Sym.Pow -> {
                val u = e.base
                val n = e.exp
                val uHas = SymOps.containsVar(u, v)
                val nHas = SymOps.containsVar(n, v)
                when {
                    uHas && !nHas -> {
                        // Regra da potência + cadeia: n * u^(n-1) * u'
                        val nMinus1 = n - SymOps.ONE
                        n * Sym.Pow(u, nMinus1) * diffOnce(u, v)
                    }
                    !uHas && nHas -> {
                        // Exponencial a^g(x): a^g * ln(a) * g'
                        val lnBase = if (u == SymOps.E_SYM) SymOps.ONE else Sym.Func("ln", listOf(u))
                        e * lnBase * diffOnce(n, v)
                    }
                    else -> {
                        // Geral u(x)^v(x): u^v * (v'*ln(u) + v*u'/u)
                        e * (diffOnce(n, v) * Sym.Func("ln", listOf(u)) + n * diffOnce(u, v) / u)
                    }
                }
            }
            is Sym.Func -> {
                val u = e.args.firstOrNull() ?: return SymOps.ZERO
                val du = diffOnce(u, v)
                val outer = when (e.name) {
                    "sin" -> Sym.Func("cos", listOf(u))
                    "cos" -> -Sym.Func("sin", listOf(u))
                    "tan" -> Sym.Pow(Sym.Func("cos", listOf(u)), SymOps.rat(-2))
                    "cot" -> -Sym.Pow(Sym.Func("sin", listOf(u)), SymOps.rat(-2))
                    "sec" -> Sym.Func("sec", listOf(u)) * Sym.Func("tan", listOf(u))
                    "csc" -> -Sym.Func("csc", listOf(u)) * Sym.Func("cot", listOf(u))
                    "asin" -> Sym.Pow(SymOps.ONE - (u pow SymOps.TWO), Sym.Rat(-Rational.HALF))
                    "acos" -> -Sym.Pow(SymOps.ONE - (u pow SymOps.TWO), Sym.Rat(-Rational.HALF))
                    "atan" -> Sym.Pow(SymOps.ONE + (u pow SymOps.TWO), SymOps.NEG_ONE)
                    "sinh" -> Sym.Func("cosh", listOf(u))
                    "cosh" -> Sym.Func("sinh", listOf(u))
                    "tanh" -> Sym.Pow(Sym.Func("cosh", listOf(u)), SymOps.rat(-2))
                    "exp" -> Sym.Pow(SymOps.E_SYM, u)
                    "ln" -> Sym.Pow(u, SymOps.NEG_ONE)
                    "log", "log10" -> Sym.Pow(u * Sym.Func("ln", listOf(SymOps.rat(10))), SymOps.NEG_ONE)
                    "log2" -> Sym.Pow(u * Sym.Func("ln", listOf(SymOps.TWO)), SymOps.NEG_ONE)
                    "sqrt" -> Sym.Rat(Rational.HALF) * Sym.Pow(u, Sym.Rat(-Rational.HALF))
                    "abs" -> u / Sym.Func("abs", listOf(u))
                    else -> Sym.Func("d_${e.name}", listOf(u))
                }
                outer * du
            }
        }
    }

    // =========================================================================
    // 2. INTEGRAÇÃO SIMBÓLICA (LINEARIDADE, U-SUB, PARTES, RACIONAIS)
    // =========================================================================

    fun integrate(expr: Sym, v: String): Sym? {
        val s = SymOps.simplify(expr)
        integrateCore(s, v, depth = 0)?.let { return SymOps.simplify(it) }
        val expanded = SymOps.expand(s)
        if (expanded != s) {
            integrateCore(expanded, v, depth = 0)?.let { return SymOps.simplify(it) }
        }
        return null
    }

    private fun integrateCore(e: Sym, v: String, depth: Int): Sym? {
        if (depth > 4) return null
        val x = Sym.Var(v)

        // Constante
        if (!SymOps.containsVar(e, v)) return e * x

        // Soma (linearidade)
        if (e is Sym.Add) {
            val parts = e.terms.map { integrateCore(it, v, depth) ?: return null }
            return Sym.Add(parts)
        }

        // Separar fator constante c * g(x)
        if (e is Sym.Mul) {
            val consts = e.factors.filter { !SymOps.containsVar(it, v) }
            val vars = e.factors.filter { SymOps.containsVar(it, v) }
            if (consts.isNotEmpty() && vars.isNotEmpty()) {
                val c = if (consts.size == 1) consts[0] else Sym.Mul(consts)
                val body = if (vars.size == 1) vars[0] else Sym.Mul(vars)
                val inner = integrateCore(body, v, depth) ?: return null
                return c * inner
            }
        }

        // Variável isolada: ∫x dx = x^2/2
        if (e is Sym.Var && e.name == v) {
            return Sym.Rat(Rational.HALF) * (x pow SymOps.TWO)
        }

        // Potência u^n
        if (e is Sym.Pow) {
            // x^n
            if (e.base == x && !SymOps.containsVar(e.exp, v)) {
                return if (e.exp == SymOps.NEG_ONE) {
                    Sym.Func("ln", listOf(Sym.Func("abs", listOf(x))))
                } else {
                    val np1 = e.exp + SymOps.ONE
                    (x pow np1) / np1
                }
            }
            // (a*x + b)^n
            val lin = extractLinear(e.base, v)
            if (lin != null && !SymOps.containsVar(e.exp, v)) {
                val (a, _) = lin
                return if (e.exp == SymOps.NEG_ONE) {
                    Sym.Func("ln", listOf(Sym.Func("abs", listOf(e.base)))) / a
                } else {
                    val np1 = e.exp + SymOps.ONE
                    (e.base pow np1) / (a * np1)
                }
            }
            // a^(c*x + d) ou e^(c*x + d)
            if (!SymOps.containsVar(e.base, v)) {
                val linExp = extractLinear(e.exp, v)
                if (linExp != null) {
                    val c = linExp.first
                    val lnBase = if (e.base == SymOps.E_SYM) SymOps.ONE else Sym.Func("ln", listOf(e.base))
                    return e / (c * lnBase)
                }
            }
            // 1/(x^2 + a^2) -> (1/a)*atan(x/a)
            if (e.exp == SymOps.NEG_ONE && e.base is Sym.Add && e.base.terms.size == 2) {
                val poly = SymOps.toPolynomialCoeffs(e.base, v)
                if (poly != null && poly.keys.maxOrNull() == 2 && abs(poly[1] ?: 0.0) < 1e-10) {
                    val a2 = poly[2] ?: 0.0
                    val c0 = poly[0] ?: 0.0
                    if (a2 > 0 && c0 > 0) {
                        val k = sqrt(c0 / a2)
                        val kSym = Rational.fromDouble(k)?.let { Sym.Rat(it) } ?: Sym.Real(k)
                        val a2Sym = Rational.fromDouble(a2)?.let { Sym.Rat(it) } ?: Sym.Real(a2)
                        return Sym.Func("atan", listOf(x / kSym)) / (a2Sym * kSym)
                    }
                }
            }
        }

        // Funções elementares com argumento linear f(a*x + b)
        if (e is Sym.Func && e.args.size == 1) {
            val u = e.args[0]
            val lin = extractLinear(u, v)
            if (lin != null) {
                val a = lin.first
                val prim: Sym? = when (e.name) {
                    "sin" -> -Sym.Func("cos", listOf(u))
                    "cos" -> Sym.Func("sin", listOf(u))
                    "tan" -> -Sym.Func("ln", listOf(Sym.Func("abs", listOf(Sym.Func("cos", listOf(u))))))
                    "sinh" -> Sym.Func("cosh", listOf(u))
                    "cosh" -> Sym.Func("sinh", listOf(u))
                    "exp" -> Sym.Pow(SymOps.E_SYM, u)
                    "ln" -> u * Sym.Func("ln", listOf(u)) - u
                    else -> null
                }
                if (prim != null) return prim / a
            }
        }

        // Produtos: U-Substituição e Integração por Partes (x^n * exp/sin/cos/ln, exp*sin/cos)
        if (e is Sym.Mul) {
            // 1) Tentar integração por partes para padrões clássicos
            integrateProductByParts(e, v, depth)?.let { return it }
            // 2) Tentar substituição u = g(x) onde g'(x) divide o restante do integrando
            integrateByUSubstitution(e, v, depth)?.let { return it }
        }

        return null
    }

    private fun integrateProductByParts(mul: Sym.Mul, v: String, depth: Int): Sym? {
        if (mul.factors.size != 2) return null
        val x = Sym.Var(v)
        val pairs = listOf(mul.factors[0] to mul.factors[1], mul.factors[1] to mul.factors[0])

        for ((a, b) in pairs) {
            // Padrão A: x^n * exp(k*x), x^n * sin(k*x), x^n * cos(k*x)
            val powerDeg = when {
                a == x -> 1
                a is Sym.Pow && a.base == x && a.exp is Sym.Rat && a.exp.r.isInteger -> a.exp.r.toIntOrNull()
                else -> null
            }
            if (powerDeg != null && powerDeg in 1..4) {
                // Caso x^n * ln(x)
                if (b is Sym.Func && b.name == "ln" && b.args.size == 1 && b.args[0] == x) {
                    val np1 = SymOps.rat((powerDeg + 1).toLong())
                    return (x pow np1) / np1 * (Sym.Func("ln", listOf(x)) - (SymOps.ONE / np1))
                }
                // Partes padrão: u = a, dv = b
                val vInt = integrateCore(b, v, depth + 1)
                if (vInt != null) {
                    val du = diff(a, v)
                    val rem = integrateCore(SymOps.simplify(vInt * du), v, depth + 1)
                    if (rem != null) return a * vInt - rem
                }
            }

            // Padrão B: e^(a*x) * sin(b*x) ou e^(a*x) * cos(b*x)
            if (a is Sym.Pow && a.base == SymOps.E_SYM && b is Sym.Func && b.args.size == 1 && (b.name == "sin" || b.name == "cos")) {
                val linA = extractLinear(a.exp, v)
                val linB = extractLinear(b.args[0], v)
                if (linA != null && linB != null) {
                    val ka = linA.first
                    val kb = linB.first
                    val denom = (ka pow SymOps.TWO) + (kb pow SymOps.TWO)
                    return if (b.name == "sin") {
                        a * (ka * Sym.Func("sin", listOf(b.args[0])) - kb * Sym.Func("cos", listOf(b.args[0]))) / denom
                    } else {
                        a * (ka * Sym.Func("cos", listOf(b.args[0])) + kb * Sym.Func("sin", listOf(b.args[0]))) / denom
                    }
                }
            }
        }
        return null
    }

    private fun integrateByUSubstitution(mul: Sym.Mul, v: String, depth: Int): Sym? {
        // Coletar subexpressões candidatas para u = g(x)
        val candidates = mutableListOf<Sym>()
        for (f in mul.factors) {
            if (f is Sym.Func && f.args.size == 1 && SymOps.containsVar(f.args[0], v) && f.args[0] != Sym.Var(v)) {
                candidates.add(f.args[0])
            }
            if (f is Sym.Pow) {
                if (SymOps.containsVar(f.base, v) && f.base != Sym.Var(v)) candidates.add(f.base)
                if (SymOps.containsVar(f.exp, v) && f.exp != Sym.Var(v)) candidates.add(f.exp)
            }
        }
        val uVar = "__u__"
        for (g in candidates) {
            val dg = diff(g, v)
            if (dg == SymOps.ZERO) continue
            // Verificar se expr / dg pode ser escrito só em termos de g
            val quotient = SymOps.simplify(mul / dg)
            val replaced = replaceSubtree(quotient, g, Sym.Var(uVar))
            if (!SymOps.containsVar(replaced, v)) {
                val intU = integrateCore(replaced, uVar, depth + 1)
                if (intU != null) {
                    return SymOps.substitute(intU, uVar, g)
                }
            }
        }
        return null
    }

    private fun replaceSubtree(e: Sym, target: Sym, replacement: Sym): Sym {
        if (e == target) return replacement
        return when (e) {
            is Sym.Add -> SymOps.simplify(Sym.Add(e.terms.map { replaceSubtree(it, target, replacement) }))
            is Sym.Mul -> SymOps.simplify(Sym.Mul(e.factors.map { replaceSubtree(it, target, replacement) }))
            is Sym.Pow -> SymOps.simplify(Sym.Pow(replaceSubtree(e.base, target, replacement), replaceSubtree(e.exp, target, replacement)))
            is Sym.Func -> SymOps.simplify(Sym.Func(e.name, e.args.map { replaceSubtree(it, target, replacement) }))
            else -> e
        }
    }

    fun extractLinear(e: Sym, v: String): Pair<Sym, Sym>? {
        val poly = SymOps.toPolynomialCoeffs(e, v) ?: return null
        val deg = poly.keys.maxOrNull() ?: return null
        if (deg != 1) return null
        val aD = poly[1] ?: return null
        val bD = poly[0] ?: 0.0
        val aSym = Rational.fromDouble(aD)?.let { Sym.Rat(it) } ?: Sym.Real(aD)
        val bSym = Rational.fromDouble(bD)?.let { Sym.Rat(it) } ?: Sym.Real(bD)
        return aSym to bSym
    }

    // =========================================================================
    // 3. LIMITES (SUBSTITUIÇÃO DIRETA + L'HÔPITAL + NUMÉRICO)
    // =========================================================================

    fun limit(expr: Sym, v: String, point: Sym, unit: AngleUnit): String {
        val s = SymOps.simplify(expr)
        // Tentativa 1: Substituição direta
        val ptVal = SymOps.evalComplex(point, emptyMap(), unit)
        if (ptVal.isReal() && ptVal.re.isFinite()) {
            val direct = SymOps.evalComplex(s, mapOf(v to ptVal), unit)
            if (direct.isFinite() && direct.absVal() < 1e12) {
                val exact = SymOps.simplify(SymOps.substitute(s, v, point))
                val exactCheck = SymOps.evalComplex(exact, emptyMap(), unit)
                if (exactCheck.isFinite() && !exact.toString().contains("∞")) {
                    return SymOps.format(exact)
                }
                return direct.format(6)
            }
            // Tentativa 2: L'Hôpital para quocientes 0/0
            val (num, den) = splitFraction(s)
            if (den != SymOps.ONE) {
                var nCur = num; var dCur = den
                repeat(4) {
                    val nv = SymOps.evalComplex(nCur, mapOf(v to ptVal), unit)
                    val dv = SymOps.evalComplex(dCur, mapOf(v to ptVal), unit)
                    if (nv.absVal() < 1e-7 && dv.absVal() < 1e-7) {
                        nCur = diff(nCur, v)
                        dCur = diff(dCur, v)
                        val res = SymOps.evalComplex(nCur / dCur, mapOf(v to ptVal), unit)
                        if (res.isFinite() && res.absVal() < 1e12) {
                            return Rational.fromDouble(res.re)?.toString() ?: res.format(6)
                        }
                    }
                }
            }
            // Tentativa 3: Aproximação bilateral
            val eps = 1e-6
            val left = SymOps.evalComplex(s, mapOf(v to Complex(ptVal.re - eps)), unit)
            val right = SymOps.evalComplex(s, mapOf(v to Complex(ptVal.re + eps)), unit)
            if (left.isFinite() && right.isFinite() && (left - right).absVal() < 1e-3) {
                val avg = (left.re + right.re) * 0.5
                return Rational.fromDouble(avg)?.toString() ?: FastMathEvaluator.formatDouble(avg, 6)
            }
            return "Não existe (ou ±∞)"
        } else {
            // Limite no infinito
            val v1 = SymOps.evalComplex(s, mapOf(v to Complex(1e5)), unit)
            val v2 = SymOps.evalComplex(s, mapOf(v to Complex(1e6)), unit)
            if (v1.isFinite() && v2.isFinite()) {
                if (abs(v2.re) > 1e8) return if (v2.re > 0) "∞" else "-∞"
                if (abs(v1.re - v2.re) < 1e-3) {
                    return Rational.fromDouble(v2.re)?.toString() ?: FastMathEvaluator.formatDouble(v2.re, 6)
                }
            }
            return "∞ / Indeterminado"
        }
    }

    private fun splitFraction(e: Sym): Pair<Sym, Sym> {
        if (e is Sym.Mul) {
            val num = mutableListOf<Sym>()
            val den = mutableListOf<Sym>()
            for (f in e.factors) {
                if (f is Sym.Pow && f.exp is Sym.Rat && f.exp.r.isNegative) {
                    val pos = -f.exp.r
                    den.add(if (pos.isOne) f.base else Sym.Pow(f.base, Sym.Rat(pos)))
                } else num.add(f)
            }
            return (if (num.isEmpty()) SymOps.ONE else SymOps.simplify(Sym.Mul(num))) to
                (if (den.isEmpty()) SymOps.ONE else SymOps.simplify(Sym.Mul(den)))
        }
        return e to SymOps.ONE
    }

    // =========================================================================
    // 4. SÉRIE DE TAYLOR / MACLAURIN SIMBÓLICA
    // =========================================================================

    fun taylorSeries(expr: Sym, v: String, center: Sym, order: Int): Sym {
        val x = Sym.Var(v)
        val nMax = order.coerceIn(1, 8)
        val terms = mutableListOf<Sym>()
        var deriv = SymOps.simplify(expr)
        var fact = 1L

        for (k in 0..nMax) {
            if (k > 0) {
                deriv = diff(deriv, v)
                fact *= k.toLong()
            }
            val coeff = SymOps.simplify(SymOps.substitute(deriv, v, center))
            if (coeff != SymOps.ZERO) {
                val dx = if (center == SymOps.ZERO) x else (x - center)
                val term = if (k == 0) coeff else coeff / SymOps.rat(fact) * (dx pow SymOps.rat(k.toLong()))
                terms.add(term)
            }
        }
        return if (terms.isEmpty()) SymOps.ZERO else SymOps.simplify(Sym.Add(terms))
    }

    // =========================================================================
    // 5. FRAÇÕES PARCIAIS (APART) — ESSENCIAL PARA CONTROLE & LAPLACE
    // =========================================================================

    fun partialFractions(expr: Sym, v: String): String {
        val (num, den) = splitFraction(SymOps.simplify(expr))
        val pNum = SymOps.toPolynomialCoeffs(num, v) ?: return SymOps.format(expr)
        val pDen = SymOps.toPolynomialCoeffs(den, v) ?: return SymOps.format(expr)
        val degDen = pDen.keys.maxOrNull() ?: return SymOps.format(expr)
        val degNum = pNum.keys.maxOrNull() ?: 0
        if (degDen < 2 || degNum >= degDen) return SymOps.format(expr)

        val denArr = DoubleArray(degDen + 1) { i -> pDen[degDen - i] ?: 0.0 }
        val roots = MatrixEngine.findPolynomialRoots(denArr)
        // Verificar se todas as raízes são reais e distintas (Método de Heaviside)
        if (roots.all { it.isReal() }) {
            val realRoots = roots.map { it.re }.sorted()
            val distinct = (0 until realRoots.size - 1).all { abs(realRoots[it + 1] - realRoots[it]) > 1e-4 }
            if (distinct) {
                val denDeriv = diff(den, v)
                val parts = mutableListOf<String>()
                for (r in realRoots) {
                    val nv = SymOps.evalComplex(num, mapOf(v to Complex(r))).re
                    val dv = SymOps.evalComplex(denDeriv, mapOf(v to Complex(r))).re
                    if (abs(dv) > 1e-10) {
                        val residue = nv / dv
                        if (abs(residue) > 1e-8) {
                            val resStr = Rational.fromDouble(residue)?.toString() ?: FastMathEvaluator.formatDouble(residue, 4)
                            val rootStr = when {
                                abs(r) < 1e-8 -> v
                                r > 0 -> "($v - ${Rational.fromDouble(r) ?: FastMathEvaluator.formatDouble(r, 4)})"
                                else -> "($v + ${Rational.fromDouble(-r) ?: FastMathEvaluator.formatDouble(-r, 4)})"
                            }
                            parts.add("($resStr)/$rootStr")
                        }
                    }
                }
                if (parts.isNotEmpty()) return parts.joinToString(" + ").replace("+ (-", "- (")
            }
        }
        return SymOps.format(expr)
    }

    // =========================================================================
    // 6. TRANSFORMADA DE LAPLACE E INVERSA (ENGENHARIA DE CONTROLE)
    // =========================================================================

    fun laplaceTransform(expr: Sym, tVar: String = "t", sVar: String = "s"): Sym? {
        val e = SymOps.simplify(expr)
        val s = Sym.Var(sVar)
        val t = Sym.Var(tVar)

        if (!SymOps.containsVar(e, tVar)) return e / s
        if (e is Sym.Add) {
            val parts = e.terms.map { laplaceTransform(it, tVar, sVar) ?: return null }
            return SymOps.simplify(Sym.Add(parts))
        }
        if (e is Sym.Mul) {
            val consts = e.factors.filter { !SymOps.containsVar(it, tVar) }
            val vars = e.factors.filter { SymOps.containsVar(it, tVar) }
            if (consts.isNotEmpty() && vars.isNotEmpty()) {
                val c = if (consts.size == 1) consts[0] else Sym.Mul(consts)
                val body = if (vars.size == 1) vars[0] else Sym.Mul(vars)
                return laplaceTransform(body, tVar, sVar)?.let { SymOps.simplify(c * it) }
            }
            // Deslocamento em frequência: e^(a*t) * f(t) -> F(s - a)
            val expFactor = e.factors.firstOrNull { it is Sym.Pow && it.base == SymOps.E_SYM } as? Sym.Pow
            if (expFactor != null) {
                val lin = extractLinear(expFactor.exp, tVar)
                if (lin != null && lin.second == SymOps.ZERO) {
                    val a = lin.first
                    val rest = e.factors.filter { it !== expFactor }
                    val restExpr = if (rest.size == 1) rest[0] else Sym.Mul(rest)
                    val fS = laplaceTransform(restExpr, tVar, sVar)
                    if (fS != null) return SymOps.substitute(fS, sVar, s - a)
                }
            }
            // Multiplicação por t: t * f(t) -> -d/ds F(s)
            if (e.factors.any { it == t }) {
                val idx = e.factors.indexOfFirst { it == t }
                val rest = e.factors.filterIndexed { i, _ -> i != idx }
                val restExpr = if (rest.size == 1) rest[0] else Sym.Mul(rest)
                val fS = laplaceTransform(restExpr, tVar, sVar)
                if (fS != null) return SymOps.simplify(-diff(fS, sVar))
            }
        }
        if (e == t) return SymOps.ONE / (s pow SymOps.TWO)
        if (e is Sym.Pow) {
            // t^n -> n! / s^(n+1)
            if (e.base == t && e.exp is Sym.Rat && e.exp.r.isInteger) {
                val n = e.exp.r.toIntOrNull()
                if (n != null && n in 1..12) {
                    var fact = 1L
                    for (k in 2..n) fact *= k.toLong()
                    return SymOps.rat(fact) / (s pow SymOps.rat((n + 1).toLong()))
                }
            }
            // e^(a*t) -> 1/(s - a)
            if (e.base == SymOps.E_SYM) {
                val lin = extractLinear(e.exp, tVar)
                if (lin != null && lin.second == SymOps.ZERO) {
                    return SymOps.ONE / (s - lin.first)
                }
            }
        }
        if (e is Sym.Func && e.args.size == 1) {
            val u = e.args[0]
            if (e.name == "dirac" && u == t) return SymOps.ONE
            if ((e.name == "heaviside" || e.name == "step") && u == t) return SymOps.ONE / s
            val lin = extractLinear(u, tVar)
            if (lin != null && lin.second == SymOps.ZERO) {
                val w = lin.first
                return when (e.name) {
                    "sin" -> w / ((s pow SymOps.TWO) + (w pow SymOps.TWO))
                    "cos" -> s / ((s pow SymOps.TWO) + (w pow SymOps.TWO))
                    "sinh" -> w / ((s pow SymOps.TWO) - (w pow SymOps.TWO))
                    "cosh" -> s / ((s pow SymOps.TWO) - (w pow SymOps.TWO))
                    else -> null
                }
            }
        }
        return null
    }

    fun inverseLaplaceTransform(expr: Sym, sVar: String = "s", tVar: String = "t"): String {
        val (num, den) = splitFraction(SymOps.simplify(expr))
        val pNum = SymOps.toPolynomialCoeffs(num, sVar) ?: return "Não suportado simbolicamente"
        val pDen = SymOps.toPolynomialCoeffs(den, sVar) ?: return "Não suportado simbolicamente"
        val degDen = pDen.keys.maxOrNull() ?: return "0"
        val degNum = pNum.keys.maxOrNull() ?: 0
        if (degNum >= degDen) return "Grau do numerador deve ser menor que o denominador"

        val denArr = DoubleArray(degDen + 1) { i -> pDen[degDen - i] ?: 0.0 }
        val lead = denArr[0]
        val roots = MatrixEngine.findPolynomialRoots(denArr)

        // Caso especial: 1 / s^n -> t^(n-1)/(n-1)!
        if (roots.all { it.absVal() < 1e-8 } && degNum == 0) {
            val k = (pNum[0] ?: 0.0) / lead
            var fact = 1L
            for (i in 2 until degDen) fact *= i.toLong()
            val coeff = Rational.fromDouble(k / fact)?.toString() ?: FastMathEvaluator.formatDouble(k / fact, 4)
            return when (degDen) {
                1 -> coeff
                2 -> "$coeff*$tVar"
                else -> "$coeff*$tVar^${degDen - 1}"
            }
        }

        // Método dos resíduos para polos distintos (reais e pares complexos conjugados!)
        val distinct = (0 until roots.size).all { i ->
            (i + 1 until roots.size).all { j -> (roots[i] - roots[j]).absVal() > 1e-4 }
        }
        if (distinct) {
            val denDeriv = diff(den, sVar)
            val terms = mutableListOf<String>()
            val used = BooleanArray(roots.size)
            for (i in roots.indices) {
                if (used[i]) continue
                val p = roots[i]
                val numVal = SymOps.evalComplex(num, mapOf(sVar to p))
                val denVal = SymOps.evalComplex(denDeriv, mapOf(sVar to p))
                val res = numVal / denVal
                if (p.isReal()) {
                    used[i] = true
                    val rStr = Rational.fromDouble(res.re)?.toString() ?: FastMathEvaluator.formatDouble(res.re, 4)
                    if (abs(p.re) < 1e-8) {
                        terms.add(rStr)
                    } else {
                        val aStr = Rational.fromDouble(p.re)?.toString() ?: FastMathEvaluator.formatDouble(p.re, 4)
                        terms.add("$rStr*exp($aStr*$tVar)")
                    }
                } else {
                    // Par conjugado p = σ + jω -> 2*e^(σt)*(Re(res)*cos(ωt) - Im(res)*sin(ωt))
                    val conjIdx = (i + 1 until roots.size).firstOrNull { j ->
                        !used[j] && abs(roots[j].re - p.re) < 1e-4 && abs(roots[j].im + p.im) < 1e-4
                    }
                    used[i] = true
                    if (conjIdx != null) used[conjIdx] = true
                    val sigma = p.re
                    val omega = abs(p.im)
                    val resPos = if (p.im >= 0) res else res.conj()
                    val cCos = 2.0 * resPos.re
                    val cSin = -2.0 * resPos.im
                    val wStr = FastMathEvaluator.formatDouble(omega, 4)
                    val trigParts = mutableListOf<String>()
                    if (abs(cCos) > 1e-6) trigParts.add("${FastMathEvaluator.formatDouble(cCos, 4)}*cos($wStr*$tVar)")
                    if (abs(cSin) > 1e-6) trigParts.add("${FastMathEvaluator.formatDouble(cSin, 4)}*sin($wStr*$tVar)")
                    val trig = trigParts.joinToString(" + ").replace("+ -", "- ")
                    if (abs(sigma) < 1e-7) {
                        terms.add(trig)
                    } else {
                        terms.add("exp(${FastMathEvaluator.formatDouble(sigma, 4)}*$tVar)*($trig)")
                    }
                }
            }
            if (terms.isNotEmpty()) return terms.joinToString(" + ").replace("+ -", "- ")
        }
        return "Polos múltiplos complexos: tente expandir em frações parciais"
    }

    // =========================================================================
    // 7. SOLUCIONADOR DE EQUAÇÕES, SISTEMAS LINEARES E EDOs
    // =========================================================================

    fun solveEquation(lhs: Sym, rhs: Sym, v: String, unit: AngleUnit, numericOnly: Boolean = false): String {
        val f = SymOps.simplify(lhs - rhs)
        // 1) Se for polinômio em v: solução exata (grau 1 e 2) ou Durand-Kerner (grau >= 3)
        val poly = SymOps.toPolynomialCoeffs(f, v)
        if (poly != null && poly.isNotEmpty()) {
            val deg = poly.keys.maxOrNull() ?: 0
            if (deg == 1) {
                val a = poly[1]!!; val b = poly[0] ?: 0.0
                val root = -b / a
                val exactStr = if (!numericOnly) Rational.fromDouble(root)?.toString() else null
                return "$v = ${exactStr ?: FastMathEvaluator.formatDouble(root, 8)}"
            }
            if (deg == 2 && !numericOnly) {
                val a = poly[2]!!; val b = poly[1] ?: 0.0; val c = poly[0] ?: 0.0
                val disc = b * b - 4.0 * a * c
                if (disc >= 0) {
                    val s = sqrt(disc)
                    val r1 = (-b + s) / (2.0 * a)
                    val r2 = (-b - s) / (2.0 * a)
                    val s1 = Rational.fromDouble(r1)?.toString() ?: FastMathEvaluator.formatDouble(r1, 6)
                    val s2 = Rational.fromDouble(r2)?.toString() ?: FastMathEvaluator.formatDouble(r2, 6)
                    return if (abs(r1 - r2) < 1e-10) "$v = $s1" else "$v = $s1  |  $v = $s2"
                } else {
                    val re = -b / (2.0 * a)
                    val im = sqrt(-disc) / (2.0 * a)
                    val c1 = Complex(re, im); val c2 = Complex(re, -im)
                    return "$v = ${c1.format(5)}  |  $v = ${c2.format(5)}"
                }
            }
            if (deg >= 2) {
                val arr = DoubleArray(deg + 1) { i -> poly[deg - i] ?: 0.0 }
                val roots = MatrixEngine.findPolynomialRoots(arr)
                return roots.joinToString("  |  ") { r ->
                    val exact = if (!numericOnly && r.isReal()) Rational.fromDouble(r.re)?.toString() else null
                    "$v = ${exact ?: r.format(6)}"
                }
            }
        }

        // 2) Equação transcendente: Newton-Raphson multi-start em [-50, 50]
        val df = diff(f, v)
        val seeds = listOf(-20.0, -10.0, -5.0, -2.0, -1.0, -0.3, 0.0, 0.3, 1.0, 2.0, 5.0, 10.0, 20.0)
        val found = mutableListOf<Double>()
        for (seed in seeds) {
            var x = seed
            var ok = false
            repeat(45) {
                val y = SymOps.evalComplex(f, mapOf(v to Complex(x)), unit).re
                val dy = SymOps.evalComplex(df, mapOf(v to Complex(x)), unit).re
                if (!y.isFinite() || !dy.isFinite()) return@repeat
                if (abs(y) < 1e-10) { ok = true; return@repeat }
                if (abs(dy) < 1e-12) return@repeat
                x -= y / dy
            }
            val finalY = SymOps.evalComplex(f, mapOf(v to Complex(x)), unit).re
            if ((ok || abs(finalY) < 1e-6) && x.isFinite() && found.none { abs(it - x) < 1e-4 }) {
                found.add(x)
            }
        }
        return if (found.isEmpty()) "Nenhuma raiz real encontrada no intervalo"
        else found.sorted().take(6).joinToString("  |  ") { "$v = ${FastMathEvaluator.formatDouble(it, 6)}" }
    }

    fun solveLinearSystem(equations: List<Pair<Sym, Sym>>, vars: List<String>): String {
        val n = vars.size
        if (equations.size < n) return "Sistema subdeterminado (poucas equações)"
        val aMat = Array(n) { DoubleArray(n) }
        val bVec = DoubleArray(n)

        for (r in 0 until n) {
            val diffExpr = SymOps.expand(equations[r].first - equations[r].second)
            // Extrair termo constante avaliando tudo em 0
            val zeroMap = vars.associateWith { Complex(0.0) }
            val c0 = SymOps.evalComplex(diffExpr, zeroMap).re
            bVec[r] = -c0
            for (c in 0 until n) {
                val dVar = diff(diffExpr, vars[c])
                val coeff = SymOps.evalComplex(dVar, zeroMap).re
                aMat[r][c] = coeff
            }
        }
        val sol = MatrixEngine.solveLinearSystem(aMat, bVec)
            ?: return "Sistema sem solução única (determinante = 0)"
        return vars.indices.joinToString("  |  ") { i ->
            val exact = Rational.fromDouble(sol[i])?.toString()
            "${vars[i]} = ${exact ?: FastMathEvaluator.formatDouble(sol[i], 6)}"
        }
    }

    /**
     * Resolve EDOs lineares de coeficientes constantes de 1ª e 2ª ordem:
     * Ex: dsolve(y'' + 2*y' + 5*y = 0) ou dsolve(y' + 3*y = 6)
     */
    fun solveOde(rawEq: String): String {
        val clean = rawEq.replace("(x)", "").replace("(t)", "").replace(" ", "")
        val parts = clean.split("=")
        val lhsStr = parts[0]
        val rhsVal = parts.getOrNull(1)?.toDoubleOrNull() ?: 0.0

        // Substituir y'' -> D2, y' -> D1, y -> D0 para extrair coeficientes a*D2 + b*D1 + c*D0
        val mapped = lhsStr.replace("y''", "__D2__").replace("y'", "__D1__").replace("y", "__D0__")
        val sym = CasEngine.parseExpressionOrNull(mapped) ?: return "Formato esperado: a*y'' + b*y' + c*y = 0"
        val zero = mapOf("__D2__" to Complex(0.0), "__D1__" to Complex(0.0), "__D0__" to Complex(0.0))
        val a = SymOps.evalComplex(diff(sym, "__D2__"), zero).re
        val b = SymOps.evalComplex(diff(sym, "__D1__"), zero).re
        val c = SymOps.evalComplex(diff(sym, "__D0__"), zero).re
        val freeC = rhsVal - SymOps.evalComplex(sym, zero).re

        // 1ª Ordem: b*y' + c*y = freeC
        if (abs(a) < 1e-10 && abs(b) > 1e-10) {
            val k = -c / b
            val yp = if (abs(c) > 1e-10) freeC / c else 0.0
            val kStr = FastMathEvaluator.formatDouble(k, 4)
            val ypStr = if (abs(yp) > 1e-10) " + ${FastMathEvaluator.formatDouble(yp, 4)}" else ""
            return "y(x) = C1*exp($kStr*x)$ypStr"
        }

        // 2ª Ordem: a*y'' + b*y' + c*y = freeC
        if (abs(a) > 1e-10) {
            val disc = b * b - 4.0 * a * c
            val ypStr = if (abs(freeC) > 1e-10 && abs(c) > 1e-10) {
                " + ${FastMathEvaluator.formatDouble(freeC / c, 4)}"
            } else ""
            return when {
                disc > 1e-9 -> {
                    val r1 = (-b + sqrt(disc)) / (2.0 * a)
                    val r2 = (-b - sqrt(disc)) / (2.0 * a)
                    "y(x) = C1*exp(${FastMathEvaluator.formatDouble(r1, 4)}*x) + C2*exp(${FastMathEvaluator.formatDouble(r2, 4)}*x)$ypStr"
                }
                abs(disc) <= 1e-9 -> {
                    val r = -b / (2.0 * a)
                    "y(x) = (C1 + C2*x)*exp(${FastMathEvaluator.formatDouble(r, 4)}*x)$ypStr"
                }
                else -> {
                    val alpha = -b / (2.0 * a)
                    val beta = sqrt(-disc) / (2.0 * a)
                    val bStr = FastMathEvaluator.formatDouble(beta, 4)
                    val env = if (abs(alpha) < 1e-9) "" else "exp(${FastMathEvaluator.formatDouble(alpha, 4)}*x)*"
                    "y(x) = ${env}(C1*cos($bStr*x) + C2*sin($bStr*x))$ypStr"
                }
            }
        }
        return "Informe uma EDO linear de 1ª ou 2ª ordem em y"
    }
}
