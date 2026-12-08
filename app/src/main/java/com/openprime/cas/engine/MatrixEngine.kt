package com.openprime.cas.engine

import kotlin.math.*

/**
 * Motor Completo de Álgebra Linear e Matrizes:
 * det, inv, transpose, rref, rank, trace, eigenvalues (reais e complexos),
 * resolução de sistemas lineares Ax=b, dot, cross e norm.
 */
object MatrixEngine {

    fun parseMatrix(raw: String): Array<DoubleArray>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return null
        val inner = trimmed.drop(1).dropLast(1).trim()
        val rows = mutableListOf<DoubleArray>()
        var i = 0
        while (i < inner.length) {
            if (inner[i] == '{' || inner[i] == '[') {
                val closeChar = if (inner[i] == '{') '}' else ']'
                val end = inner.indexOf(closeChar, i + 1)
                if (end == -1) return null
                val rowStr = inner.substring(i + 1, end)
                val vals = rowStr.split(",").mapNotNull { tok ->
                    val clean = tok.trim()
                    clean.toDoubleOrNull() ?: FastMathEvaluator.compile(clean)?.eval()
                }
                if (vals.isEmpty()) return null
                rows.add(vals.toDoubleArray())
                i = end + 1
            } else {
                i++
            }
        }
        if (rows.isEmpty()) return null
        val cols = rows[0].size
        if (rows.any { it.size != cols }) return null
        return rows.toTypedArray()
    }

    fun parseVector(raw: String): DoubleArray? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return null
        val inner = trimmed.drop(1).dropLast(1).trim()
        if (inner.contains("{") || inner.contains("[")) return null
        val vals = inner.split(",").mapNotNull { tok ->
            val clean = tok.trim()
            clean.toDoubleOrNull() ?: FastMathEvaluator.compile(clean)?.eval()
        }
        return if (vals.isEmpty()) null else vals.toDoubleArray()
    }

    fun formatMatrix(m: Array<DoubleArray>): String {
        return m.joinToString("\n") { row ->
            "[ " + row.joinToString(" , ") { FastMathEvaluator.formatDouble(it, 4) } + " ]"
        }
    }

    fun transpose(m: Array<DoubleArray>): Array<DoubleArray> {
        val r = m.size
        val c = m[0].size
        return Array(c) { j -> DoubleArray(r) { i -> m[i][j] } }
    }

    fun trace(m: Array<DoubleArray>): Double {
        val n = min(m.size, m[0].size)
        var s = 0.0
        for (i in 0 until n) s += m[i][i]
        return s
    }

    fun determinant(m: Array<DoubleArray>): Double {
        val n = m.size
        if (n != m[0].size) throw IllegalArgumentException("Matriz não é quadrada")
        val a = Array(n) { i -> m[i].clone() }
        var det = 1.0
        for (i in 0 until n) {
            var pivot = i
            for (r in i + 1 until n) {
                if (abs(a[r][i]) > abs(a[pivot][i])) pivot = r
            }
            if (abs(a[pivot][i]) < 1e-12) return 0.0
            if (pivot != i) {
                val tmp = a[i]; a[i] = a[pivot]; a[pivot] = tmp
                det = -det
            }
            det *= a[i][i]
            for (r in i + 1 until n) {
                val factor = a[r][i] / a[i][i]
                for (c in i until n) a[r][c] -= factor * a[i][c]
            }
        }
        return det
    }

    fun inverse(m: Array<DoubleArray>): Array<DoubleArray>? {
        val n = m.size
        if (n != m[0].size) return null
        val aug = Array(n) { i ->
            DoubleArray(2 * n) { j ->
                when {
                    j < n -> m[i][j]
                    j - n == i -> 1.0
                    else -> 0.0
                }
            }
        }
        for (i in 0 until n) {
            var pivot = i
            for (r in i + 1 until n) {
                if (abs(aug[r][i]) > abs(aug[pivot][i])) pivot = r
            }
            if (abs(aug[pivot][i]) < 1e-12) return null
            if (pivot != i) {
                val tmp = aug[i]; aug[i] = aug[pivot]; aug[pivot] = tmp
            }
            val diag = aug[i][i]
            for (c in 0 until 2 * n) aug[i][c] /= diag
            for (r in 0 until n) {
                if (r != i) {
                    val f = aug[r][i]
                    for (c in 0 until 2 * n) aug[r][c] -= f * aug[i][c]
                }
            }
        }
        return Array(n) { i -> DoubleArray(n) { j -> aug[i][j + n] } }
    }

    fun rref(m: Array<DoubleArray>): Array<DoubleArray> {
        val rows = m.size
        val cols = m[0].size
        val a = Array(rows) { i -> m[i].clone() }
        var lead = 0
        for (r in 0 until rows) {
            if (lead >= cols) break
            var i = r
            while (abs(a[i][lead]) < 1e-12) {
                i++
                if (i == rows) {
                    i = r
                    lead++
                    if (lead == cols) return a
                }
            }
            val tmp = a[i]; a[i] = a[r]; a[r] = tmp
            val lv = a[r][lead]
            if (abs(lv) > 1e-12) {
                for (c in 0 until cols) a[r][c] /= lv
            }
            for (k in 0 until rows) {
                if (k != r) {
                    val factor = a[k][lead]
                    for (c in 0 until cols) a[k][c] -= factor * a[r][c]
                }
            }
            lead++
        }
        return a
    }

    fun rank(m: Array<DoubleArray>): Int {
        val red = rref(m)
        return red.count { row -> row.any { abs(it) > 1e-9 } }
    }

    fun solveLinearSystem(aIn: Array<DoubleArray>, bIn: DoubleArray): DoubleArray? {
        val n = aIn.size
        if (n == 0 || aIn[0].size != n || bIn.size != n) return null
        val aug = Array(n) { i ->
            DoubleArray(n + 1) { j -> if (j < n) aIn[i][j] else bIn[i] }
        }
        for (i in 0 until n) {
            var pivot = i
            for (r in i + 1 until n) {
                if (abs(aug[r][i]) > abs(aug[pivot][i])) pivot = r
            }
            if (abs(aug[pivot][i]) < 1e-12) return null
            if (pivot != i) {
                val tmp = aug[i]; aug[i] = aug[pivot]; aug[pivot] = tmp
            }
            val diag = aug[i][i]
            for (c in i..n) aug[i][c] /= diag
            for (r in 0 until n) {
                if (r != i) {
                    val f = aug[r][i]
                    for (c in i..n) aug[r][c] -= f * aug[i][c]
                }
            }
        }
        return DoubleArray(n) { i -> aug[i][n] }
    }

    /**
     * Calcula autovalores exatos (2x2 e 3x3 via polinômio característico + Cardano/Durand-Kerner)
     * e QR-iteration para matrizes maiores. Suporta pares complexos conjugados.
     */
    fun eigenvalues(m: Array<DoubleArray>): List<Complex> {
        val n = m.size
        if (n != m[0].size) throw IllegalArgumentException("Matriz deve ser quadrada")
        if (n == 1) return listOf(Complex(m[0][0]))
        if (n == 2) {
            val tr = m[0][0] + m[1][1]
            val det = m[0][0] * m[1][1] - m[0][1] * m[1][0]
            val disc = tr * tr - 4.0 * det
            return if (disc >= 0) {
                val s = sqrt(disc)
                listOf(Complex((tr + s) / 2.0), Complex((tr - s) / 2.0))
            } else {
                val s = sqrt(-disc)
                listOf(Complex(tr / 2.0, s / 2.0), Complex(tr / 2.0, -s / 2.0))
            }
        }
        if (n == 3) {
            // λ^3 - tr*λ^2 + c1*λ - det = 0
            val tr = m[0][0] + m[1][1] + m[2][2]
            val m01 = m[0][0] * m[1][1] - m[0][1] * m[1][0]
            val m02 = m[0][0] * m[2][2] - m[0][2] * m[2][0]
            val m12 = m[1][1] * m[2][2] - m[1][2] * m[2][1]
            val c1 = m01 + m02 + m12
            val det = determinant(m)
            return findPolynomialRoots(doubleArrayOf(1.0, -tr, c1, -det))
        }
        // QR iteration para N >= 4
        var a = Array(n) { i -> m[i].clone() }
        repeat(80) {
            val (q, r) = qrDecomposition(a)
            a = multiply(r, q)
        }
        val res = mutableListOf<Complex>()
        var i = 0
        while (i < n) {
            if (i + 1 < n && abs(a[i + 1][i]) > 1e-6) {
                val sub = arrayOf(doubleArrayOf(a[i][i], a[i][i + 1]), doubleArrayOf(a[i + 1][i], a[i + 1][i + 1]))
                res.addAll(eigenvalues(sub))
                i += 2
            } else {
                res.add(Complex(a[i][i]))
                i++
            }
        }
        return res
    }

    /**
     * Método de Durand-Kerner para encontrar todas as raízes (reais e complexas)
     * de um polinômio a_n*x^n + ... + a_0 = 0.
     */
    fun findPolynomialRoots(coeffsIn: DoubleArray): List<Complex> {
        val firstNonZero = coeffsIn.indexOfFirst { abs(it) > 1e-12 }
        if (firstNonZero == -1) return emptyList()
        val c = coeffsIn.sliceArray(firstNonZero until coeffsIn.size)
        val deg = c.size - 1
        if (deg == 0) return emptyList()
        val norm = DoubleArray(c.size) { i -> c[i] / c[0] }
        if (deg == 1) return listOf(Complex(-norm[1]))
        if (deg == 2) {
            val b = norm[1]; val d = norm[2]
            val disc = b * b - 4.0 * d
            return if (disc >= 0) {
                val s = sqrt(disc)
                listOf(Complex((-b + s) / 2.0), Complex((-b - s) / 2.0))
            } else {
                val s = sqrt(-disc)
                listOf(Complex(-b / 2.0, s / 2.0), Complex(-b / 2.0, -s / 2.0))
            }
        }

        // Chute inicial no círculo de Cauchy
        val radius = 1.0 + (1..deg).maxOf { abs(norm[it]) }
        val roots = Array(deg) { k ->
            val angle = 2.0 * PI * k / deg + 0.17
            Complex(radius * cos(angle), radius * sin(angle))
        }

        fun evalPoly(z: Complex): Complex {
            var acc = Complex(norm[0])
            for (i in 1..deg) acc = acc * z + Complex(norm[i])
            return acc
        }

        repeat(200) {
            var maxDelta = 0.0
            for (i in 0 until deg) {
                var denom = Complex(1.0)
                for (j in 0 until deg) {
                    if (i != j) denom *= (roots[i] - roots[j])
                }
                val delta = evalPoly(roots[i]) / denom
                roots[i] = roots[i] - delta
                maxDelta = max(maxDelta, delta.absVal())
            }
            if (maxDelta < 1e-12) return roots.toList()
        }
        return roots.toList()
    }

    private fun qrDecomposition(a: Array<DoubleArray>): Pair<Array<DoubleArray>, Array<DoubleArray>> {
        val n = a.size
        val q = Array(n) { DoubleArray(n) }
        val r = Array(n) { DoubleArray(n) }
        for (k in 0 until n) {
            val v = DoubleArray(n) { i -> a[i][k] }
            for (j in 0 until k) {
                var dot = 0.0
                for (i in 0 until n) dot += q[i][j] * a[i][k]
                r[j][k] = dot
                for (i in 0 until n) v[i] -= dot * q[i][j]
            }
            var norm = 0.0
            for (i in 0 until n) norm += v[i] * v[i]
            norm = sqrt(norm)
            r[k][k] = norm
            if (norm > 1e-12) {
                for (i in 0 until n) q[i][k] = v[i] / norm
            }
        }
        return q to r
    }

    fun multiply(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
        val r = a.size; val k = a[0].size; val c = b[0].size
        return Array(r) { i ->
            DoubleArray(c) { j ->
                var s = 0.0
                for (t in 0 until k) s += a[i][t] * b[t][j]
                s
            }
        }
    }

    fun dot(u: DoubleArray, v: DoubleArray): Double {
        if (u.size != v.size) throw IllegalArgumentException("Vetores com dimensões diferentes")
        var s = 0.0
        for (i in u.indices) s += u[i] * v[i]
        return s
    }

    fun cross(u: DoubleArray, v: DoubleArray): DoubleArray {
        if (u.size != 3 || v.size != 3) throw IllegalArgumentException("Cross requer vetores 3D")
        return doubleArrayOf(
            u[1] * v[2] - u[2] * v[1],
            u[2] * v[0] - u[0] * v[2],
            u[0] * v[1] - u[1] * v[0]
        )
    }

    fun norm(u: DoubleArray): Double = sqrt(u.sumOf { it * it })
}
