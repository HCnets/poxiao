package com.poxiao.app.zhijing.domain.paper

import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.floor

/**
 * 试卷文本归一化（D2）。
 *
 * 统一入口，避免解析器、去重、答案恢复各自维护一套"全角/空白/标点"规则：
 * - [toHalfWidth]：全角 ASCII 字符转半角，兼容中文试卷常见的全角数字与括号；
 * - [comparisonKey]：小写 + 去空白/标点/符号，用于答案与选项文本比较；
 * - [dedupKey]：在 [comparisonKey] 基础上把所有数字折叠为 `#`，用于 SimHash 去重；
 * - [canonicalNumber]：把 `１２`、`12.0`、`1,200` 统一成稳定字符串，用于数值比对。
 *
 * 纯函数、无依赖，可直接在 JVM 单测中运行。
 */
object PaperTextNormalizer {

    private const val FULL_WIDTH_START = '\uFF01' // ！
    private const val FULL_WIDTH_END = '\uFF5E' // ～
    private const val FULL_WIDTH_OFFSET = 0xFEE0

    private val NOISE = Regex("[\\s\\p{P}\\p{S}]+")
    private val DIGITS = Regex("\\d+")
    private val WHITESPACE = Regex("[\\s\\u00A0\\u3000]+")
    private val NUMERIC = Regex("[-+]?\\d+(?:\\.\\d+)?")

    /** 全角转半角；`−`、`–`、`—` 统一为 `-`，`×`/`÷` 保留（算术求值器会识别）。 */
    fun toHalfWidth(text: String): String {
        if (text.isEmpty()) return text
        val builder = StringBuilder(text.length)
        for (char in text) {
            when {
                char == '\u3000' -> builder.append(' ')
                char.code in FULL_WIDTH_START.code..FULL_WIDTH_END.code ->
                    builder.append((char.code - FULL_WIDTH_OFFSET).toChar())
                char == '\u2212' || char == '\u2013' || char == '\u2014' -> builder.append('-')
                else -> builder.append(char)
            }
        }
        return builder.toString()
    }

    /** 压缩空白，去掉行首行尾空行。 */
    fun normalizeWhitespace(text: String): String =
        WHITESPACE.replace(text, " ").trim()

    /** 小写 + 去空白/标点/符号。 */
    fun comparisonKey(text: String): String =
        NOISE.replace(toHalfWidth(text).lowercase(), "")

    /** 去重键：数字归一为 `#`。 */
    fun dedupKey(text: String): String =
        DIGITS.replace(comparisonKey(text), "#")

    /** 答案比较键；与 [comparisonKey] 相同，单独命名以表达语义。 */
    fun answerKey(text: String): String = comparisonKey(text)

    /**
     * 数字答案的规范形式：
     * - `１２` → `12`
     * - `12.0` → `12`
     * - `1,200` → `1200`
     * 无法解析时返回 null。
     */
    fun canonicalNumber(raw: String): String? {
        val cleaned = toHalfWidth(raw)
            .trim()
            .replace(",", "")
            .replace("，", "")
        val match = NUMERIC.matchEntire(cleaned) ?: return null
        val value = match.value.toDoubleOrNull() ?: return null
        if (!value.isFinite()) return null
        return if (abs(value) < 9.0e15 && value == floor(value)) {
            value.toLong().toString()
        } else {
            BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        }
    }

    /** 两个答案是否在归一化后相等（数字按数值比较）。 */
    fun answersEquivalent(left: String, right: String): Boolean {
        val leftKey = answerKey(left)
        val rightKey = answerKey(right)
        if (leftKey.isEmpty() || rightKey.isEmpty()) return false
        if (leftKey == rightKey) return true
        val leftNumber = canonicalNumber(left)
        val rightNumber = canonicalNumber(right)
        return leftNumber != null && leftNumber == rightNumber
    }

    /** 是否为"纯数字/小数"答案。 */
    fun isNumericAnswer(raw: String): Boolean = canonicalNumber(raw) != null

    /** 去掉题干尾部的分值标记，避免分值参与答案推断。 */
    fun stripScoreMarkers(text: String): String =
        Regex("[（(]\\s*\\d+(?:\\.\\d+)?\\s*分\\s*[)）]").replace(text, " ")
}
