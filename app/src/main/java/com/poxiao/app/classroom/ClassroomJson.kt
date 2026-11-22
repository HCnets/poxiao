package com.poxiao.app.classroom

/**
 * 一个刻意保持极小的 JSON 解析器/序列化器。
 *
 * 之所以不直接用 org.json：项目的 JVM 单元测试没有 Android 运行时，
 * org.json 在普通 JVM 测试中会抛 "not mocked"。这里只覆盖课堂 API 需要的
 * JSON 子集（对象、数组、字符串、数字、布尔、null），既可单元测试，
 * 也避免为演示功能引入额外序列化依赖。
 */
sealed interface ClassroomJsonValue

data class ClassroomJsonString(val value: String) : ClassroomJsonValue

data class ClassroomJsonNumber(val raw: String) : ClassroomJsonValue {
    val asDouble: Double get() = raw.toDouble()
    val asLong: Long? get() = raw.toDoubleOrNull()?.toLong()
    val asInt: Int? get() = raw.toDoubleOrNull()?.toInt()
}

data class ClassroomJsonBoolean(val value: Boolean) : ClassroomJsonValue

data object ClassroomJsonNull : ClassroomJsonValue

data class ClassroomJsonArray(val items: List<ClassroomJsonValue>) : ClassroomJsonValue

data class ClassroomJsonObject(val fields: Map<String, ClassroomJsonValue>) : ClassroomJsonValue {
    operator fun get(key: String): ClassroomJsonValue? = fields[key]

    fun string(key: String): String? = (fields[key] as? ClassroomJsonString)?.value

    fun stringOrEmpty(key: String): String = string(key).orEmpty()

    fun long(key: String): Long? = (fields[key] as? ClassroomJsonNumber)?.asLong

    fun int(key: String): Int? = (fields[key] as? ClassroomJsonNumber)?.asInt

    fun double(key: String): Double? = (fields[key] as? ClassroomJsonNumber)?.asDouble

    fun boolean(key: String): Boolean? = (fields[key] as? ClassroomJsonBoolean)?.value

    fun obj(key: String): ClassroomJsonObject? = fields[key] as? ClassroomJsonObject

    fun array(key: String): ClassroomJsonArray? = fields[key] as? ClassroomJsonArray

    fun stringList(key: String): List<String> =
        array(key)?.items?.mapNotNull { (it as? ClassroomJsonString)?.value }.orEmpty()
}

class ClassroomJsonException(message: String) : IllegalArgumentException(message)

object ClassroomJson {

    fun parse(text: String): ClassroomJsonValue = _Parser(text).parseDocument()

    fun stringify(value: ClassroomJsonValue): String = buildString { _write(value, this) }

    fun obj(vararg pairs: Pair<String, ClassroomJsonValue>): ClassroomJsonObject =
        ClassroomJsonObject(linkedMapOf(*pairs))

    fun string(value: String): ClassroomJsonString = ClassroomJsonString(value)

    fun number(value: Number): ClassroomJsonNumber = ClassroomJsonNumber(value.toString())

    fun bool(value: Boolean): ClassroomJsonBoolean = ClassroomJsonBoolean(value)

    fun array(values: Iterable<ClassroomJsonValue>): ClassroomJsonArray =
        ClassroomJsonArray(values.toList())

    private fun _write(value: ClassroomJsonValue, out: StringBuilder) {
        when (value) {
            is ClassroomJsonString -> _writeString(value.value, out)
            is ClassroomJsonNumber -> out.append(value.raw)
            is ClassroomJsonBoolean -> out.append(if (value.value) "true" else "false")
            is ClassroomJsonNull -> out.append("null")
            is ClassroomJsonArray -> {
                out.append('[')
                value.items.forEachIndexed { index, item ->
                    if (index > 0) out.append(',')
                    _write(item, out)
                }
                out.append(']')
            }
            is ClassroomJsonObject -> {
                out.append('{')
                var first = true
                for ((key, item) in value.fields) {
                    if (!first) out.append(',')
                    first = false
                    _writeString(key, out)
                    out.append(':')
                    _write(item, out)
                }
                out.append('}')
            }
        }
    }

    private fun _writeString(value: String, out: StringBuilder) {
        out.append('"')
        for (char in value) {
            when (char) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (char < ' ') {
                    out.append("\\u")
                    out.append(char.code.toString(16).padStart(4, '0'))
                } else {
                    out.append(char)
                }
            }
        }
        out.append('"')
    }

    private class _Parser(private val text: String) {
        private var index = 0
        private var depth = 0

        fun parseDocument(): ClassroomJsonValue {
            skipWhitespace()
            if (index >= text.length) throw ClassroomJsonException("JSON 为空")
            val value = parseValue()
            skipWhitespace()
            if (index != text.length) {
                throw ClassroomJsonException("JSON 末尾存在多余内容（位置 $index）")
            }
            return value
        }

        private fun parseValue(): ClassroomJsonValue {
            skipWhitespace()
            if (index >= text.length) throw ClassroomJsonException("JSON 意外结束")
            return when (val char = text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> ClassroomJsonString(parseString())
                't' -> parseLiteral("true", ClassroomJsonBoolean(true))
                'f' -> parseLiteral("false", ClassroomJsonBoolean(false))
                'n' -> parseLiteral("null", ClassroomJsonNull)
                else -> if (char == '-' || char.isDigit()) parseNumber() else {
                    throw ClassroomJsonException("非法 JSON 字符 '$char'（位置 $index）")
                }
            }
        }

        private fun parseObject(): ClassroomJsonObject {
            enter()
            expect('{')
            skipWhitespace()
            val fields = linkedMapOf<String, ClassroomJsonValue>()
            if (peek() == '}') {
                index++
                leave()
                return ClassroomJsonObject(fields)
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') {
                    throw ClassroomJsonException("对象的键必须是字符串（位置 $index）")
                }
                val key = parseString()
                skipWhitespace()
                expect(':')
                fields[key] = parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    '}' -> {
                        index++
                        leave()
                        return ClassroomJsonObject(fields)
                    }
                    else -> throw ClassroomJsonException("对象缺少逗号或右花括号（位置 $index）")
                }
            }
        }

        private fun parseArray(): ClassroomJsonArray {
            enter()
            expect('[')
            skipWhitespace()
            val items = mutableListOf<ClassroomJsonValue>()
            if (peek() == ']') {
                index++
                leave()
                return ClassroomJsonArray(items)
            }
            while (true) {
                items.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    ']' -> {
                        index++
                        leave()
                        return ClassroomJsonArray(items)
                    }
                    else -> throw ClassroomJsonException("数组缺少逗号或右方括号（位置 $index）")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val builder = StringBuilder()
            while (index < text.length) {
                val char = text[index++]
                when (char) {
                    '"' -> return builder.toString()
                    '\\' -> {
                        if (index >= text.length) {
                            throw ClassroomJsonException("字符串转义不完整")
                        }
                        when (val escaped = text[index++]) {
                            '"' -> builder.append('"')
                            '\\' -> builder.append('\\')
                            '/' -> builder.append('/')
                            'b' -> builder.append('\b')
                            'f' -> builder.append('\u000C')
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                if (index + 4 > text.length) {
                                    throw ClassroomJsonException("\\u 转义不完整")
                                }
                                val hex = text.substring(index, index + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw ClassroomJsonException("非法 \\u 转义 $hex")
                                builder.append(code.toChar())
                                index += 4
                            }
                            else -> throw ClassroomJsonException("不支持的转义 \\$escaped")
                        }
                    }
                    else -> {
                        if (char < ' ') {
                            throw ClassroomJsonException("字符串中存在未转义的控制字符")
                        }
                        builder.append(char)
                    }
                }
            }
            throw ClassroomJsonException("字符串未闭合")
        }

        private fun parseNumber(): ClassroomJsonNumber {
            val start = index
            if (peek() == '-') index++
            if (peek() == '0') {
                index++
            } else {
                if (!peek().isDigit()) throw ClassroomJsonException("非法数字（位置 $index）")
                while (peek().isDigit()) index++
            }
            if (peek() == '.') {
                index++
                if (!peek().isDigit()) throw ClassroomJsonException("小数点后缺少数字")
                while (peek().isDigit()) index++
            }
            if (peek() == 'e' || peek() == 'E') {
                index++
                if (peek() == '+' || peek() == '-') index++
                if (!peek().isDigit()) throw ClassroomJsonException("指数部分缺少数字")
                while (peek().isDigit()) index++
            }
            val raw = text.substring(start, index)
            if (raw.toDoubleOrNull() == null) {
                throw ClassroomJsonException("非法数字 $raw")
            }
            return ClassroomJsonNumber(raw)
        }

        private fun parseLiteral(literal: String, value: ClassroomJsonValue): ClassroomJsonValue {
            if (!text.startsWith(literal, index)) {
                throw ClassroomJsonException("非法字面量（位置 $index）")
            }
            index += literal.length
            return value
        }

        private fun enter() {
            depth++
            if (depth > 64) throw ClassroomJsonException("JSON 嵌套过深")
        }

        private fun leave() {
            depth--
        }

        private fun skipWhitespace() {
            while (index < text.length && text[index].isJsonWhitespace()) index++
        }

        private fun peek(): Char = if (index < text.length) text[index] else '\u0000'

        private fun expect(char: Char) {
            if (peek() != char) {
                throw ClassroomJsonException("期望 '$char'，实际 '${peek()}'（位置 $index）")
            }
            index++
        }
    }
}

private fun Char.isJsonWhitespace(): Boolean = this == ' ' || this == '\t' || this == '\n' || this == '\r'
