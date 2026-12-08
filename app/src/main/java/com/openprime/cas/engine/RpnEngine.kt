package com.openprime.cas.engine

import com.openprime.cas.model.AngleUnit
import com.openprime.cas.model.CalcMode

/**
 * Pilha RPN (Reverse Polish Notation) estilo clássico HP Prime / HP 50g.
 */
object RpnEngine {

    fun push(stack: List<String>, value: String): List<String> = stack + value

    fun drop(stack: List<String>): List<String> =
        if (stack.isEmpty()) stack else stack.dropLast(1)

    fun dup(stack: List<String>): List<String> =
        if (stack.isEmpty()) stack else stack + stack.last()

    fun swap(stack: List<String>): List<String> {
        if (stack.size < 2) return stack
        val m = stack.toMutableList()
        val last = m.removeAt(m.lastIndex)
        val prev = m.removeAt(m.lastIndex)
        m.add(last)
        m.add(prev)
        return m
    }

    fun over(stack: List<String>): List<String> {
        if (stack.size < 2) return stack
        return stack + stack[stack.size - 2]
    }

    fun rollDown(stack: List<String>): List<String> {
        if (stack.size < 2) return stack
        val top = stack.last()
        return listOf(top) + stack.dropLast(1)
    }

    fun applyBinaryOp(
        stack: List<String>,
        op: String,
        calcMode: CalcMode,
        angleUnit: AngleUnit,
        exactMode: Boolean,
        vars: Map<String, String>
    ): Pair<List<String>, String?> {
        if (stack.size < 2) return stack to "RPN requer 2 itens na pilha"
        val y = stack[stack.size - 2]
        val x = stack[stack.size - 1]
        val expr = "($y)$op($x)"
        val out = CasEngine.evaluate(expr, calcMode, angleUnit, exactMode, vars)
        return if (out.isError) {
            stack to out.result
        } else {
            (stack.dropLast(2) + out.result) to null
        }
    }

    fun applyUnaryOp(
        stack: List<String>,
        funcWrapper: (String) -> String,
        calcMode: CalcMode,
        angleUnit: AngleUnit,
        exactMode: Boolean,
        vars: Map<String, String>
    ): Pair<List<String>, String?> {
        if (stack.isEmpty()) return stack to "Pilha RPN vazia"
        val x = stack.last()
        val expr = funcWrapper(x)
        val out = CasEngine.evaluate(expr, calcMode, angleUnit, exactMode, vars)
        return if (out.isError) {
            stack to out.result
        } else {
            (stack.dropLast(1) + out.result) to null
        }
    }
}
