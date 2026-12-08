package com.openprime.cas.engine

import com.openprime.cas.model.AngleUnit
import java.math.BigInteger
import kotlin.math.*

/**
 * Fração racional exata de precisão arbitrária (BigInteger).
 */
data class Rational(val num: BigInteger, val den: BigInteger = BigInteger.ONE) : Comparable<Rational> {
    init {
        require(den != BigInteger.ZERO) { "Divisão por zero" }
    }

    val isZero: Boolean get() = num == BigInteger.ZERO
    val isOne: Boolean get() = num == BigInteger.ONE && den == BigInteger.ONE
    val isNegOne: Boolean get() = num == BigInteger.valueOf(-1) && den == BigInteger.ONE
    val isInteger: Boolean get() = den == BigInteger.ONE
    val isNegative: Boolean get() = num < BigInteger.ZERO

    fun toDouble(): Double = num.toDouble() / den.toDouble()
    fun toIntOrNull(): Int? = if (isInteger && num >= BigInteger.valueOf(Int.MIN_VALUE.toLong()) && num <= BigInteger.valueOf(Int.MAX_VALUE.toLong())) num.toInt() else null
    fun toLongOrNull(): Long? = if (isInteger && num >= BigInteger.valueOf(Long.MIN_VALUE) && num <= BigInteger.valueOf(Long.MAX_VALUE)) num.toLong() else null

    operator fun plus(o: Rational): Rational = of(num * o.den + o.num * den, den * o.den)
    operator fun minus(o: Rational): Rational = of(num * o.den - o.num * den, den * o.den)
    operator fun times(o: Rational): Rational = of(num * o.num, den * o.den)
    operator fun div(o: Rational): Rational = of(num * o.den, den * o.num)
    operator fun unaryMinus(): Rational = Rational(-num, den)
    fun absVal(): Rational = if (num < BigInteger.ZERO) Rational(-num, den) else this

    fun pow(exp: Int): Rational {
        if (exp == 0) return ONE
        return if (exp > 0) of(num.pow(exp), den.pow(exp))
        else of(den.pow(-exp), num.pow(-exp))
    }

    override fun compareTo(other: Rational): Int = (num * other.den).compareTo(other.num * den)

    override fun toString(): String = if (isInteger) num.toString() else "$num/$den"

    companion object {
        val ZERO = Rational(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Rational(BigInteger.ONE, BigInteger.ONE)
        val NEG_ONE = Rational(BigInteger.valueOf(-1), BigInteger.ONE)
        val TWO = Rational(BigInteger.valueOf(2), BigInteger.ONE)
        val HALF = Rational(BigInteger.ONE, BigInteger.valueOf(2))

        fun of(n: Long, d: Long = 1L): Rational = of(BigInteger.valueOf(n), BigInteger.valueOf(d))

        fun of(n: BigInteger, d: BigInteger = BigInteger.ONE): Rational {
            if (d == BigInteger.ZERO) throw ArithmeticException("Divisão por zero")
            if (n == BigInteger.ZERO) return ZERO
            val sign = if (d < BigInteger.ZERO) -1 else 1
            val nn = if (sign < 0) -n else n
            val dd = if (sign < 0) -d else d
            val g = nn.abs().gcd(dd)
            return Rational(nn / g, dd / g)
        }

        fun fromDouble(v: Double): Rational? {
            if (!v.isFinite()) return null
            val rounded = round(v)
            if (abs(v - rounded) < 1e-10 && abs(rounded) < 1e15) {
                return of(rounded.toLong())
            }
            // Fração contínua para recuperar frações simples (ex: 0.3333333 -> 1/3)
            var x = abs(v)
            var h1 = 1L; var h2 = 0L
            var k1 = 0L; var k2 = 1L
            var b = x
            repeat(12) {
                val a = floor(b).toLong()
                val h = a * h1 + h2
                val k = a * k1 + k2
                if (k > 10000L) return null
                h2 = h1; h1 = h
                k2 = k1; k1 = k
                if (abs(x - h1.toDouble() / k1.toDouble()) < 1e-9) {
                    return of(if (v < 0) -h1 else h1, k1)
                }
                val rem = b - a
                if (rem < 1e-12) return null
                b = 1.0 / rem
            }
            return null
        }
    }
}

/**
 * Árvore Simbólica (AST) do motor CAS OpenPrime.
 */
sealed class Sym {
    data class Rat(val r: Rational) : Sym()
    data class Real(val v: Double) : Sym()
    data class Var(val name: String) : Sym()
    data class Add(val terms: List<Sym>) : Sym()
    data class Mul(val factors: List<Sym>) : Sym()
    data class Pow(val base: Sym, val exp: Sym) : Sym()
    data class Func(val name: String, val args: List<Sym>) : Sym()

    operator fun plus(o: Sym): Sym = SymOps.simplify(Add(listOf(this, o)))
    operator fun minus(o: Sym): Sym = SymOps.simplify(Add(listOf(this, Mul(listOf(Rat(Rational.NEG_ONE), o)))))
    operator fun times(o: Sym): Sym = SymOps.simplify(Mul(listOf(this, o)))
    operator fun div(o: Sym): Sym = SymOps.simplify(Mul(listOf(this, Pow(o, Rat(Rational.NEG_ONE)))))
    operator fun unaryMinus(): Sym = SymOps.simplify(Mul(listOf(Rat(Rational.NEG_ONE), this)))
    infix fun pow(o: Sym): Sym = SymOps.simplify(Pow(this, o))
}

object SymOps {

    val ZERO = Sym.Rat(Rational.ZERO)
    val ONE = Sym.Rat(Rational.ONE)
    val NEG_ONE = Sym.Rat(Rational.NEG_ONE)
    val TWO = Sym.Rat(Rational.TWO)
    val PI_SYM = Sym.Var("π")
    val E_SYM = Sym.Var("e")
    val I_SYM = Sym.Var("i")

    fun rat(n: Long, d: Long = 1L): Sym = Sym.Rat(Rational.of(n, d))

    fun containsVar(e: Sym, v: String): Boolean = when (e) {
        is Sym.Rat, is Sym.Real -> false
        is Sym.Var -> e.name == v
        is Sym.Add -> e.terms.any { containsVar(it, v) }
        is Sym.Mul -> e.factors.any { containsVar(it, v) }
        is Sym.Pow -> containsVar(e.base, v) || containsVar(e.exp, v)
        is Sym.Func -> e.args.any { containsVar(it, v) }
    }

    fun freeVars(e: Sym): Set<String> = when (e) {
        is Sym.Rat, is Sym.Real -> emptySet()
        is Sym.Var -> if (e.name in setOf("π", "e", "i", "∞")) emptySet() else setOf(e.name)
        is Sym.Add -> e.terms.flatMap { freeVars(it) }.toSet()
        is Sym.Mul -> e.factors.flatMap { freeVars(it) }.toSet()
        is Sym.Pow -> freeVars(e.base) + freeVars(e.exp)
        is Sym.Func -> e.args.flatMap { freeVars(it) }.toSet()
    }

    fun substitute(e: Sym, varName: String, replacement: Sym): Sym {
        val replaced = when (e) {
            is Sym.Rat, is Sym.Real -> e
            is Sym.Var -> if (e.name == varName) replacement else e
            is Sym.Add -> Sym.Add(e.terms.map { substitute(it, varName, replacement) })
            is Sym.Mul -> Sym.Mul(e.factors.map { substitute(it, varName, replacement) })
            is Sym.Pow -> Sym.Pow(substitute(e.base, varName, replacement), substitute(e.exp, varName, replacement))
            is Sym.Func -> Sym.Func(e.name, e.args.map { substitute(it, varName, replacement) })
        }
        return simplify(replaced)
    }

    fun evalComplex(e: Sym, vars: Map<String, Complex> = emptyMap(), unit: AngleUnit = AngleUnit.RAD): Complex = when (e) {
        is Sym.Rat -> Complex(e.r.toDouble())
        is Sym.Real -> Complex(e.v)
        is Sym.Var -> when (e.name) {
            "π", "pi" -> Complex(PI)
            "e" -> Complex(E)
            "i" -> Complex(0.0, 1.0)
            "∞" -> Complex(Double.POSITIVE_INFINITY)
            else -> vars[e.name] ?: vars[e.name.lowercase()] ?: Complex(Double.NaN)
        }
        is Sym.Add -> e.terms.fold(Complex(0.0)) { acc, t -> acc + evalComplex(t, vars, unit) }
        is Sym.Mul -> e.factors.fold(Complex(1.0)) { acc, f -> acc * evalComplex(f, vars, unit) }
        is Sym.Pow -> evalComplex(e.base, vars, unit).pow(evalComplex(e.exp, vars, unit))
        is Sym.Func -> evalComplexFunc(e.name, e.args.map { evalComplex(it, vars, unit) }, unit)
    }

    private fun evalComplexFunc(name: String, args: List<Complex>, unit: AngleUnit): Complex {
        if (args.isEmpty()) return Complex(Double.NaN)
        val z = args[0]
        val r = z.re
        val isReal = z.isReal()
        return when (name) {
            "sin" -> if (isReal) Complex(sin(FastMathEvaluator.toRad(r, unit)))
                else Complex(sin(z.re) * cosh(z.im), cos(z.re) * sinh(z.im))
            "cos" -> if (isReal) Complex(cos(FastMathEvaluator.toRad(r, unit)))
                else Complex(cos(z.re) * cosh(z.im), -sin(z.re) * sinh(z.im))
            "tan" -> if (isReal) Complex(tan(FastMathEvaluator.toRad(r, unit)))
                else evalComplexFunc("sin", args, AngleUnit.RAD) / evalComplexFunc("cos", args, AngleUnit.RAD)
            "sec" -> Complex(1.0) / evalComplexFunc("cos", args, unit)
            "csc" -> Complex(1.0) / evalComplexFunc("sin", args, unit)
            "cot" -> evalComplexFunc("cos", args, unit) / evalComplexFunc("sin", args, unit)
            "asin" -> Complex(FastMathEvaluator.fromRad(asin(r), unit))
            "acos" -> Complex(FastMathEvaluator.fromRad(acos(r), unit))
            "atan" -> Complex(FastMathEvaluator.fromRad(atan(r), unit))
            "sinh" -> Complex(sinh(z.re) * cos(z.im), cosh(z.re) * sin(z.im))
            "cosh" -> Complex(cosh(z.re) * cos(z.im), sinh(z.re) * sin(z.im))
            "tanh" -> evalComplexFunc("sinh", args, unit) / evalComplexFunc("cosh", args, unit)
            "exp" -> Complex(exp(z.re) * cos(z.im), exp(z.re) * sin(z.im))
            "ln" -> Complex(ln(z.absVal()), z.arg())
            "log", "log10" -> Complex(ln(z.absVal()), z.arg()) / Complex(ln(10.0))
            "log2" -> Complex(ln(z.absVal()), z.arg()) / Complex(ln(2.0))
            "sqrt" -> z.pow(Complex(0.5))
            "cbrt" -> if (isReal) Complex(cbrt(r)) else z.pow(Complex(1.0 / 3.0))
            "abs" -> Complex(z.absVal())
            "arg" -> Complex(FastMathEvaluator.fromRad(z.arg(), unit))
            "conj" -> z.conj()
            "re" -> Complex(z.re)
            "im" -> Complex(z.im)
            "sign" -> Complex(sign(r))
            "floor" -> Complex(floor(r))
            "ceil" -> Complex(ceil(r))
            "round" -> Complex(round(r))
            "fact" -> Complex(FastMathEvaluator.gamma(r + 1.0))
            else -> Complex(Double.NaN)
        }
    }

    // =========================================================================
    // SIMPLIFICAÇÃO SIMBÓLICA CANÔNICA
    // =========================================================================

    fun simplify(expr: Sym): Sym = when (expr) {
        is Sym.Rat, is Sym.Var -> expr
        is Sym.Real -> {
            if (expr.v.isNaN()) expr
            else {
                val r = round(expr.v)
                if (abs(expr.v - r) < 1e-11 && abs(r) < 1e14) Sym.Rat(Rational.of(r.toLong()))
                else expr
            }
        }
        is Sym.Add -> simplifyAdd(expr.terms.map { simplify(it) })
        is Sym.Mul -> simplifyMul(expr.factors.map { simplify(it) })
        is Sym.Pow -> simplifyPow(simplify(expr.base), simplify(expr.exp))
        is Sym.Func -> simplifyFunc(expr.name, expr.args.map { simplify(it) })
    }

    private fun extractCoeffAndBody(term: Sym): Pair<Rational?, Sym> {
        if (term is Sym.Rat) return term.r to ONE
        if (term is Sym.Mul && term.factors.isNotEmpty()) {
            val first = term.factors[0]
            if (first is Sym.Rat) {
                val rest = term.factors.drop(1)
                val body = if (rest.size == 1) rest[0] else Sym.Mul(rest)
                return first.r to body
            }
        }
        return Rational.ONE to term
    }

    private fun simplifyAdd(rawTerms: List<Sym>): Sym {
        val flat = mutableListOf<Sym>()
        for (t in rawTerms) {
            if (t is Sym.Add) flat.addAll(t.terms) else flat.add(t)
        }

        var ratConst = Rational.ZERO
        var realConst = 0.0
        var hasReal = false
        val buckets = LinkedHashMap<Sym, Rational>()
        val others = mutableListOf<Sym>()

        for (t in flat) {
            when (t) {
                is Sym.Rat -> ratConst += t.r
                is Sym.Real -> { realConst += t.v; hasReal = true }
                else -> {
                    val (c, body) = extractCoeffAndBody(t)
                    if (c != null) {
                        buckets[body] = (buckets[body] ?: Rational.ZERO) + c
                    } else {
                        others.add(t)
                    }
                }
            }
        }

        // Identidade trigonométrica básica: c*sin(u)^2 + c*cos(u)^2 -> c
        val keys = buckets.keys.toList()
        val consumed = mutableSetOf<Sym>()
        for (k in keys) {
            if (k in consumed) continue
            if (k is Sym.Pow && k.exp == TWO && k.base is Sym.Func && k.base.name == "sin" && k.base.args.size == 1) {
                val u = k.base.args[0]
                val cosSq = Sym.Pow(Sym.Func("cos", listOf(u)), TWO)
                val cSin = buckets[k]
                val cCos = buckets[cosSq]
                if (cSin != null && cCos != null && cSin == cCos && !cSin.isZero) {
                    ratConst += cSin
                    consumed.add(k)
                    consumed.add(cosSq)
                }
            }
        }

        val out = mutableListOf<Sym>()
        for ((body, coeff) in buckets) {
            if (body in consumed || coeff.isZero) continue
            val term = when {
                coeff.isOne -> body
                else -> simplifyMul(listOf(Sym.Rat(coeff), body))
            }
            out.add(term)
        }
        out.addAll(others)

        if (hasReal) {
            val total = realConst + ratConst.toDouble()
            if (abs(total) > 1e-12) out.add(Sym.Real(total))
        } else if (!ratConst.isZero) {
            out.add(Sym.Rat(ratConst))
        }

        return when (out.size) {
            0 -> ZERO
            1 -> out[0]
            else -> Sym.Add(out.sortedBy { sortRank(it) })
        }
    }

    private fun simplifyMul(rawFactors: List<Sym>): Sym {
        val flat = mutableListOf<Sym>()
        for (f in rawFactors) {
            if (f is Sym.Mul) flat.addAll(f.factors) else flat.add(f)
        }

        var ratCoeff = Rational.ONE
        var realCoeff = 1.0
        var hasReal = false
        val powers = LinkedHashMap<Sym, Sym>()

        for (f in flat) {
            when (f) {
                is Sym.Rat -> {
                    if (f.r.isZero) return ZERO
                    ratCoeff *= f.r
                }
                is Sym.Real -> {
                    if (abs(f.v) < 1e-15) return ZERO
                    realCoeff *= f.v
                    hasReal = true
                }
                is Sym.Pow -> {
                    val existing = powers[f.base]
                    powers[f.base] = if (existing == null) f.exp else simplify(Sym.Add(listOf(existing, f.exp)))
                }
                else -> {
                    val existing = powers[f]
                    powers[f] = if (existing == null) ONE else simplify(Sym.Add(listOf(existing, ONE)))
                }
            }
        }

        // Tratar i^2 = -1, i^3 = -i, i^4 = 1
        val iExp = powers[I_SYM]
        if (iExp is Sym.Rat && iExp.r.isInteger) {
            val k = iExp.r.toIntOrNull()
            if (k != null) {
                val mod4 = ((k % 4) + 4) % 4
                when (mod4) {
                    0 -> powers.remove(I_SYM)
                    1 -> powers[I_SYM] = ONE
                    2 -> { powers.remove(I_SYM); ratCoeff = -ratCoeff }
                    3 -> { powers[I_SYM] = ONE; ratCoeff = -ratCoeff }
                }
            }
        }

        val factors = mutableListOf<Sym>()
        if (hasReal) {
            val total = realCoeff * ratCoeff.toDouble()
            if (abs(total) < 1e-15) return ZERO
            if (abs(total - 1.0) > 1e-12) factors.add(Sym.Real(total))
        } else if (!ratCoeff.isOne) {
            factors.add(Sym.Rat(ratCoeff))
        }

        for ((base, exp) in powers) {
            if (exp == ZERO) continue
            val item = if (exp == ONE) base else simplifyPow(base, exp)
            if (item == ZERO) return ZERO
            if (item != ONE) factors.add(item)
        }

        // Caso especial: -1 * (a + b) com soma simples mantemos fatorado ou distribuímos? Manter fatorado exceto escalar * escalar
        return when (factors.size) {
            0 -> ONE
            1 -> factors[0]
            else -> Sym.Mul(factors.sortedBy { mulSortRank(it) })
        }
    }

    private fun simplifyPow(base: Sym, exp: Sym): Sym {
        if (exp == ZERO) return ONE
        if (exp == ONE) return base
        if (base == ONE) return ONE
        if (base == ZERO) {
            return if (exp is Sym.Rat && exp.r.isNegative) Sym.Var("∞") else ZERO
        }

        // Potência racional de número racional
        if (base is Sym.Rat && exp is Sym.Rat) {
            val intExp = exp.r.toIntOrNull()
            if (intExp != null && abs(intExp) <= 40) {
                return Sym.Rat(base.r.pow(intExp))
            }
            // Raiz quadrada exata ou simplificada (ex: 8^(1/2) = 2*sqrt(2), (9/4)^(1/2) = 3/2)
            if (exp.r == Rational.HALF && !base.r.isNegative && base.r.num.bitLength() < 60 && base.r.den.bitLength() < 60) {
                val (nOut, nIn) = simplifyIntSqrt(base.r.num.toLong())
                val (dOut, dIn) = simplifyIntSqrt(base.r.den.toLong())
                if (nIn == 1L && dIn == 1L) return Sym.Rat(Rational.of(nOut, dOut))
                if (dIn == 1L && nOut > 1L) {
                    return simplifyMul(listOf(Sym.Rat(Rational.of(nOut, dOut)), Sym.Pow(rat(nIn), Sym.Rat(Rational.HALF))))
                }
            }
        }

        // Potência de real
        if (base is Sym.Real && exp is Sym.Rat) {
            val v = base.v.pow(exp.r.toDouble())
            if (v.isFinite()) return simplify(Sym.Real(v))
        }
        if (base is Sym.Real && exp is Sym.Real) {
            val v = base.v.pow(exp.v)
            if (v.isFinite()) return simplify(Sym.Real(v))
        }

        // (a^b)^c = a^(b*c) quando expoente é inteiro
        if (base is Sym.Pow && exp is Sym.Rat && exp.r.isInteger) {
            return simplifyPow(base.base, simplifyMul(listOf(base.exp, exp)))
        }

        // (a * b)^n = a^n * b^n para expoente inteiro pequeno
        if (base is Sym.Mul && exp is Sym.Rat && exp.r.isInteger) {
            val n = exp.r.toIntOrNull()
            if (n != null && abs(n) <= 12) {
                return simplifyMul(base.factors.map { simplifyPow(it, exp) })
            }
        }

        // e^(ln(u)) = u e e^(i*π) = -1
        if (base == E_SYM) {
            if (exp is Sym.Func && exp.name == "ln" && exp.args.size == 1) return exp.args[0]
            if (exp == simplifyMul(listOf(I_SYM, PI_SYM))) return NEG_ONE
        }

        // i^n
        if (base == I_SYM && exp is Sym.Rat && exp.r.isInteger) {
            val k = exp.r.toIntOrNull()
            if (k != null) {
                return when (((k % 4) + 4) % 4) {
                    0 -> ONE
                    1 -> I_SYM
                    2 -> NEG_ONE
                    else -> simplifyMul(listOf(NEG_ONE, I_SYM))
                }
            }
        }

        return Sym.Pow(base, exp)
    }

    private fun simplifyFunc(name: String, args: List<Sym>): Sym {
        if (args.isEmpty()) return Sym.Func(name, args)
        val a = args[0]
        when (name) {
            "sqrt" -> return simplifyPow(a, Sym.Rat(Rational.HALF))
            "exp" -> {
                if (a == ZERO) return ONE
                if (a is Sym.Func && a.name == "ln" && a.args.size == 1) return a.args[0]
                return simplifyPow(E_SYM, a)
            }
            "ln" -> {
                if (a == ONE) return ZERO
                if (a == E_SYM) return ONE
                if (a is Sym.Pow && a.base == E_SYM) return a.exp
            }
            "log", "log10" -> {
                if (a == ONE) return ZERO
                if (a == rat(10)) return ONE
            }
            "sin" -> {
                exactTrigSin(a)?.let { return it }
            }
            "cos" -> {
                exactTrigCos(a)?.let { return it }
            }
            "tan" -> {
                if (a == ZERO) return ZERO
                if (a == simplifyMul(listOf(Sym.Rat(Rational.of(1, 4)), PI_SYM))) return ONE
            }
            "abs" -> {
                if (a is Sym.Rat) return Sym.Rat(a.r.absVal())
                if (a is Sym.Real) return Sym.Real(abs(a.v))
            }
            "fact" -> {
                if (a is Sym.Rat && a.r.isInteger) {
                    val n = a.r.toIntOrNull()
                    if (n != null && n in 0..30) {
                        var acc = BigInteger.ONE
                        for (k in 2..n) acc = acc.multiply(BigInteger.valueOf(k.toLong()))
                        return Sym.Rat(Rational.of(acc))
                    }
                }
            }
        }
        return Sym.Func(name, args)
    }

    private fun exactTrigSin(arg: Sym): Sym? {
        if (arg == ZERO || arg == PI_SYM) return ZERO
        val k = extractPiFraction(arg) ?: return null
        val mod2 = ((k.num.toDouble() / k.den.toDouble()) % 2.0 + 2.0) % 2.0
        val eps = 1e-9
        return when {
            abs(mod2) < eps || abs(mod2 - 1.0) < eps -> ZERO
            abs(mod2 - 0.5) < eps -> ONE
            abs(mod2 - 1.5) < eps -> NEG_ONE
            abs(mod2 - 1.0 / 6.0) < eps || abs(mod2 - 5.0 / 6.0) < eps -> Sym.Rat(Rational.HALF)
            abs(mod2 - 1.0 / 4.0) < eps || abs(mod2 - 3.0 / 4.0) < eps -> simplifyMul(listOf(Sym.Rat(Rational.HALF), simplifyPow(TWO, Sym.Rat(Rational.HALF))))
            abs(mod2 - 1.0 / 3.0) < eps || abs(mod2 - 2.0 / 3.0) < eps -> simplifyMul(listOf(Sym.Rat(Rational.HALF), simplifyPow(rat(3), Sym.Rat(Rational.HALF))))
            else -> null
        }
    }

    private fun exactTrigCos(arg: Sym): Sym? {
        if (arg == ZERO) return ONE
        if (arg == PI_SYM) return NEG_ONE
        val k = extractPiFraction(arg) ?: return null
        val mod2 = ((k.num.toDouble() / k.den.toDouble()) % 2.0 + 2.0) % 2.0
        val eps = 1e-9
        return when {
            abs(mod2) < eps -> ONE
            abs(mod2 - 1.0) < eps -> NEG_ONE
            abs(mod2 - 0.5) < eps || abs(mod2 - 1.5) < eps -> ZERO
            abs(mod2 - 1.0 / 3.0) < eps -> Sym.Rat(Rational.HALF)
            abs(mod2 - 2.0 / 3.0) < eps -> Sym.Rat(-Rational.HALF)
            abs(mod2 - 1.0 / 4.0) < eps -> simplifyMul(listOf(Sym.Rat(Rational.HALF), simplifyPow(TWO, Sym.Rat(Rational.HALF))))
            abs(mod2 - 1.0 / 6.0) < eps -> simplifyMul(listOf(Sym.Rat(Rational.HALF), simplifyPow(rat(3), Sym.Rat(Rational.HALF))))
            else -> null
        }
    }

    private fun extractPiFraction(e: Sym): Rational? {
        if (e == PI_SYM) return Rational.ONE
        if (e is Sym.Mul && e.factors.size == 2) {
            val a = e.factors[0]; val b = e.factors[1]
            if (a is Sym.Rat && b == PI_SYM) return a.r
            if (b is Sym.Rat && a == PI_SYM) return b.r
        }
        return null
    }

    private fun simplifyIntSqrt(n: Long): Pair<Long, Long> {
        if (n <= 1L) return n to 1L
        var out = 1L
        var rem = n
        var d = 2L
        while (d * d <= rem && d <= 10000L) {
            while (rem % (d * d) == 0L) {
                out *= d
                rem /= (d * d)
            }
            d++
        }
        return out to rem
    }

    // =========================================================================
    // EXPANSÃO E POLINÔMIOS
    // =========================================================================

    fun expand(expr: Sym): Sym = when (val s = simplify(expr)) {
        is Sym.Add -> simplify(Sym.Add(s.terms.map { expand(it) }))
        is Sym.Mul -> {
            val expandedFactors = s.factors.map { expand(it) }
            expandedFactors.reduce { acc, f -> distributeMul(acc, f) }
        }
        is Sym.Pow -> {
            val b = expand(s.base)
            if (b is Sym.Add && s.exp is Sym.Rat && s.exp.r.isInteger) {
                val n = s.exp.r.toIntOrNull()
                if (n != null && n in 2..8) {
                    var res: Sym = ONE
                    repeat(n) { res = distributeMul(res, b) }
                    res
                } else simplify(Sym.Pow(b, s.exp))
            } else simplify(Sym.Pow(b, expand(s.exp)))
        }
        is Sym.Func -> simplify(Sym.Func(s.name, s.args.map { expand(it) }))
        else -> s
    }

    private fun distributeMul(a: Sym, b: Sym): Sym {
        val aTerms = if (a is Sym.Add) a.terms else listOf(a)
        val bTerms = if (b is Sym.Add) b.terms else listOf(b)
        val prod = mutableListOf<Sym>()
        for (x in aTerms) {
            for (y in bTerms) {
                prod.add(simplify(Sym.Mul(listOf(x, y))))
            }
        }
        return simplify(Sym.Add(prod))
    }

    /**
     * Extrai coeficientes polinomiais [a_0, a_1, ..., a_n] em relação à variável v.
     * Retorna null se a expressão não for um polinômio em v.
     */
    fun toPolynomialCoeffs(expr: Sym, v: String): Map<Int, Double>? {
        val exp = expand(expr)
        val terms = if (exp is Sym.Add) exp.terms else listOf(exp)
        val coeffs = mutableMapOf<Int, Double>()

        for (t in terms) {
            val factors = if (t is Sym.Mul) t.factors else listOf(t)
            var deg = 0
            var coeff = 1.0
            for (f in factors) {
                when {
                    f is Sym.Var && f.name == v -> deg += 1
                    f is Sym.Pow && f.base is Sym.Var && f.base.name == v -> {
                        val n = (f.exp as? Sym.Rat)?.r?.toIntOrNull()
                        if (n == null || n < 0) return null
                        deg += n
                    }
                    !containsVar(f, v) -> {
                        val c = evalComplex(f)
                        if (!c.isReal() || !c.isFinite()) return null
                        coeff *= c.re
                    }
                    else -> return null
                }
            }
            coeffs[deg] = (coeffs[deg] ?: 0.0) + coeff
        }
        return coeffs.filterValues { abs(it) > 1e-11 }
    }

    fun factorExpression(expr: Sym): String {
        val s = simplify(expr)
        // Fatoração de inteiros
        if (s is Sym.Rat && s.r.isInteger) {
            val n = s.r.toLongOrNull()
            if (n != null && abs(n) >= 2L) {
                return factorInteger(n)
            }
        }
        // Fatoração polinomial em uma variável
        val vars = freeVars(s)
        if (vars.size == 1) {
            val v = vars.first()
            val poly = toPolynomialCoeffs(s, v)
            if (poly != null && poly.isNotEmpty()) {
                val maxDeg = poly.keys.maxOrNull() ?: 0
                if (maxDeg >= 2) {
                    val arr = DoubleArray(maxDeg + 1) { i -> poly[maxDeg - i] ?: 0.0 }
                    val lead = arr[0]
                    val roots = MatrixEngine.findPolynomialRoots(arr)
                    val factorsStr = mutableListOf<String>()
                    if (abs(lead - 1.0) > 1e-9) {
                        factorsStr.add(FastMathEvaluator.formatDouble(lead, 4))
                    }
                    val used = BooleanArray(roots.size)
                    for (i in roots.indices) {
                        if (used[i]) continue
                        val r = roots[i]
                        if (r.isReal()) {
                            used[i] = true
                            val rVal = r.re
                            val term = when {
                                abs(rVal) < 1e-9 -> v
                                rVal > 0 -> "($v - ${FastMathEvaluator.formatDouble(rVal, 4)})"
                                else -> "($v + ${FastMathEvaluator.formatDouble(-rVal, 4)})"
                            }
                            factorsStr.add(term)
                        } else {
                            // Agrupar par conjugado (x^2 - 2*Re*x + |r|^2)
                            val conjIdx = (i + 1 until roots.size).firstOrNull { j ->
                                !used[j] && abs(roots[j].re - r.re) < 1e-5 && abs(roots[j].im + r.im) < 1e-5
                            }
                            used[i] = true
                            if (conjIdx != null) {
                                used[conjIdx] = true
                                val b = -2.0 * r.re
                                val c = r.re * r.re + r.im * r.im
                                val bPart = when {
                                    abs(b) < 1e-8 -> ""
                                    b > 0 -> " + ${FastMathEvaluator.formatDouble(b, 4)}*$v"
                                    else -> " - ${FastMathEvaluator.formatDouble(-b, 4)}*$v"
                                }
                                factorsStr.add("($v^2$bPart + ${FastMathEvaluator.formatDouble(c, 4)})")
                            } else {
                                factorsStr.add("($v - (${r.format(4)}))")
                            }
                        }
                    }
                    return factorsStr.joinToString("*")
                }
            }
        }
        return format(s)
    }

    fun factorInteger(nIn: Long): String {
        var n = abs(nIn)
        val sign = if (nIn < 0) "-" else ""
        val parts = mutableListOf<String>()
        var d = 2L
        while (d * d <= n) {
            var count = 0
            while (n % d == 0L) {
                count++
                n /= d
            }
            if (count > 0) parts.add(if (count == 1) "$d" else "$d^$count")
            d++
        }
        if (n > 1L) parts.add("$n")
        return sign + parts.joinToString("*")
    }

    // =========================================================================
    // FORMATAÇÃO LEGÍVEL (ESTILO HP PRIME)
    // =========================================================================

    private fun sortRank(e: Sym): Int = when (e) {
        is Sym.Pow -> 1
        is Sym.Mul -> 2
        is Sym.Func -> 3
        is Sym.Var -> 4
        is Sym.Rat, is Sym.Real -> 9
        is Sym.Add -> 5
    }

    private fun mulSortRank(e: Sym): Int = when (e) {
        is Sym.Rat, is Sym.Real -> 0
        is Sym.Var -> if (e.name == "π" || e.name == "e") 1 else 2
        is Sym.Pow -> 3
        is Sym.Func -> 4
        else -> 5
    }

    fun format(e: Sym): String = when (e) {
        is Sym.Rat -> e.r.toString()
        is Sym.Real -> FastMathEvaluator.formatDouble(e.v, 8)
        is Sym.Var -> e.name
        is Sym.Add -> {
            val sb = StringBuilder()
            e.terms.forEachIndexed { idx, term ->
                val raw = format(term)
                if (idx == 0) {
                    sb.append(raw)
                } else if (raw.startsWith("-")) {
                    sb.append(" - ").append(raw.drop(1))
                } else {
                    sb.append(" + ").append(raw)
                }
            }
            sb.toString()
        }
        is Sym.Mul -> formatMul(e.factors)
        is Sym.Pow -> {
            if (e.exp == Sym.Rat(Rational.HALF)) {
                "√(${format(e.base)})"
            } else if (e.base == E_SYM) {
                val expStr = format(e.exp)
                if (e.exp is Sym.Add || e.exp is Sym.Mul) "exp($expStr)" else "e^$expStr"
            } else {
                val bStr = if (e.base is Sym.Add || e.base is Sym.Mul || (e.base is Sym.Rat && !e.base.r.isInteger)) {
                    "(${format(e.base)})"
                } else format(e.base)
                val eStr = if (e.exp is Sym.Add || e.exp is Sym.Mul || (e.exp is Sym.Rat && !e.exp.r.isInteger)) {
                    "(${format(e.exp)})"
                } else format(e.exp)
                "$bStr^$eStr"
            }
        }
        is Sym.Func -> "${e.name}(${e.args.joinToString(", ") { format(it) }})"
    }

    private fun formatMul(factors: List<Sym>): String {
        val num = mutableListOf<Sym>()
        val den = mutableListOf<Sym>()
        var neg = false

        for (f in factors) {
            when {
                f == NEG_ONE -> neg = !neg
                f is Sym.Rat && f.r.isNegative -> {
                    neg = !neg
                    val pos = f.r.absVal()
                    if (!pos.num.equals(BigInteger.ONE)) num.add(Sym.Rat(Rational.of(pos.num)))
                    if (!pos.den.equals(BigInteger.ONE)) den.add(Sym.Rat(Rational.of(pos.den)))
                }
                f is Sym.Rat && !f.r.isInteger -> {
                    if (f.r.num != BigInteger.ONE) num.add(Sym.Rat(Rational.of(f.r.num)))
                    den.add(Sym.Rat(Rational.of(f.r.den)))
                }
                f is Sym.Pow && f.exp is Sym.Rat && f.exp.r.isNegative -> {
                    val posExp = -f.exp.r
                    den.add(if (posExp.isOne) f.base else Sym.Pow(f.base, Sym.Rat(posExp)))
                }
                else -> num.add(f)
            }
        }

        val numStr = if (num.isEmpty()) "1" else num.joinToString("*") { f ->
            if (f is Sym.Add) "(${format(f)})" else format(f)
        }
        val sign = if (neg) "-" else ""
        return if (den.isEmpty()) {
            "$sign$numStr"
        } else {
            val denStr = den.joinToString("*") { f ->
                if (f is Sym.Add) "(${format(f)})" else format(f)
            }
            val denWrapped = if (den.size > 1) "($denStr)" else denStr
            "$sign$numStr/$denWrapped"
        }
    }
}
