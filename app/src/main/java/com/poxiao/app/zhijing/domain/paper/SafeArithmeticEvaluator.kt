package com.poxiao.app.zhijing.domain.paper

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow

/**
 * 安全算术求值器（D2 答案恢复 / 数值校验）。
 *
 * 只支持四则运算、乘方、括号、百分号与小数；**不执行任何代码**，也不支持变量、函数调用。
 * 实现为 词法分析 → 调度场（shunting-yard）→ RPN 求值，长度和 token 数都有上限，
 * 因此对任意用户输入都是线性可控的。
 *
 * 约定：
 * - `×`、`÷`、`−`、全角括号/数字自动转半角；
 * - `^` 为右结合乘方；
 * - `%` 作为后缀百分号（`50%` → `0.5`）；
 * - 除零、非有限结果、非法字符一律返回 null，由调用方决定降级策略。
 */
object SafeArithmeticEvaluator {

    private const val MAX_EXPRESSION_LENGTH = 240
    private const val MAX_TOKENS = 320
    private const val EPSILON = 1e-12

    fun evaluate(raw: String): Double? {
        val expression = normalize(raw)
        if (expression.isEmpty() || expression.length > MAX_EXPRESSION_LENGTH) return null
        val tokens = tokenize(expression) ?: return null
        if (tokens.isEmpty() || tokens.size > MAX_TOKENS) return null
        val rpn = toRpn(tokens) ?: return null
        val value = evaluateRpn(rpn) ?: return null
        return value.takeIf { it.isFinite() }
    }

    /** 表达式是否为可求值的纯算术表达式。 */
    fun isPureExpression(raw: String): Boolean = evaluate(raw) != null

    /** 把 `１２ × (３ + ４)` 归一为 `12*(3+4)`。 */
    fun normalize(raw: String): String {
        val half = PaperTextNormalizer.toHalfWidth(raw)
        return half
            .replace('×', '*')
            .replace('÷', '/')
            .replace('（', '(')
            .replace('）', ')')
            .replace(" ", "")
            .trim()
    }

    /** 稳定格式化：整数不带小数点，小数最多 6 位并去掉尾零。 */
    fun format(value: Double): String {
        if (!value.isFinite()) return ""
        val decimal = BigDecimal.valueOf(value)
            .setScale(6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return decimal.toPlainString()
    }

    /** 与 [evaluate] 结果比较，容差 1e-9。 */
    fun nearlyEqual(left: Double, right: Double): Boolean =
        abs(left - right) <= 1e-9 * maxOf(1.0, abs(left), abs(right))

    // ---------------------------------------------------------------------
    // 词法
    // ---------------------------------------------------------------------

    private sealed interface Token {
        data class Number(val value: Double) : Token
        data class Operator(val symbol: Char) : Token
        data object LeftParen : Token
        data object RightParen : Token
    }

    private fun tokenize(expression: String): List<Token>? {
        val tokens = mutableListOf<Token>()
        var index = 0
        while (index < expression.length) {
            val char = expression[index]
            when {
                char.isDigit() || char == '.' -> {
                    val start = index
                    var dots = 0
                    while (index < expression.length &&
                        (expression[index].isDigit() || expression[index] == '.')
                    ) {
                        if (expression[index] == '.' && ++dots > 1) return null
                        index++
                    }
                    val text = expression.substring(start, index)
                    if (text == ".") return null
                    val value = text.toDoubleOrNull() ?: return null
                    if (!value.isFinite()) return null
                    tokens += Token.Number(value)
                }

                char == '+' || char == '-' || char == '*' || char == '/' || char == '^' -> {
                    val previous = tokens.lastOrNull()
                    val isUnary = char == '-' || char == '+'
                    val afterOperator = previous == null ||
                        previous is Token.Operator ||
                        previous is Token.LeftParen
                    if (isUnary && afterOperator) {
                        if (char == '-') {
                            tokens += Token.Number(-1.0)
                            tokens += Token.Operator('*')
                        }
                        // 一元 + 直接忽略
                    } else {
                        tokens += Token.Operator(char)
                    }
                    index++
                }

                char == '%' -> {
                    // 后缀百分号：x% 等价于 x / 100（只允许紧跟在数字后）
                    val previous = tokens.lastOrNull()
                    if (previous !is Token.Number) return null
                    tokens[tokens.lastIndex] = Token.Number(previous.value / 100.0)
                    index++
                }

                char == '(' -> {
                    tokens += Token.LeftParen
                    index++
                }

                char == ')' -> {
                    tokens += Token.RightParen
                    index++
                }

                else -> return null
            }
        }
        // 结尾不能是二元运算符/左括号
        return when (tokens.lastOrNull()) {
            null, is Token.LeftParen, is Token.Operator -> null
            else -> tokens
        }
    }

    // ---------------------------------------------------------------------
    // 调度场
    // ---------------------------------------------------------------------

    private fun toRpn(tokens: List<Token>): List<Token>? {
        val output = mutableListOf<Token>()
        val operators = ArrayDeque<Token>()
        for (token in tokens) {
            when (token) {
                is Token.Number -> output += token
                is Token.LeftParen -> operators.addLast(token)
                is Token.RightParen -> {
                    var found = false
                    while (operators.isNotEmpty()) {
                        val top = operators.removeLast()
                        if (top is Token.LeftParen) {
                            found = true
                            break
                        }
                        output += top
                    }
                    if (!found) return null
                }

                is Token.Operator -> {
                    while (operators.isNotEmpty()) {
                        val top = operators.last()
                        if (top !is Token.Operator) break
                        val shouldPop = if (token.symbol == '^') {
                            precedence(top.symbol) > precedence(token.symbol)
                        } else {
                            precedence(top.symbol) >= precedence(token.symbol)
                        }
                        if (!shouldPop) break
                        output += operators.removeLast()
                    }
                    operators.addLast(token)
                }
            }
        }
        while (operators.isNotEmpty()) {
            val top = operators.removeLast()
            if (top is Token.LeftParen) return null
            output += top
        }
        return output
    }

    private fun precedence(operator: Char): Int = when (operator) {
        '+', '-' -> 1
        '*', '/' -> 2
        '^' -> 3
        else -> 0
    }

    // ---------------------------------------------------------------------
    // RPN 求值
    // ---------------------------------------------------------------------

    private fun evaluateRpn(rpn: List<Token>): Double? {
        val stack = ArrayDeque<Double>()
        for (token in rpn) {
            when (token) {
                is Token.Number -> stack.addLast(token.value)
                is Token.Operator -> {
                    if (stack.size < 2) return null
                    val right = stack.removeLast()
                    val left = stack.removeLast()
                    val result = when (token.symbol) {
                        '+' -> left + right
                        '-' -> left - right
                        '*' -> left * right
                        '/' -> {
                            if (abs(right) < EPSILON) return null
                            left / right
                        }

                        '^' -> {
                            if (left < 0.0 && abs(right - right.toLong()) > EPSILON) return null
                            left.pow(right)
                        }

                        else -> return null
                    }
                    if (!result.isFinite()) return null
                    stack.addLast(result)
                }
                else -> return null
            }
        }
        return if (stack.size == 1) stack.removeLast() else null
    }
}
