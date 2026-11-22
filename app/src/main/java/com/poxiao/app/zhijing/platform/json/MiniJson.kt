package com.poxiao.app.zhijing.platform.json

/**
 * 极简、无依赖、严格模式的 JSON 编解码器。
 *
 * 为什么不用 org.json：
 * - `org.json` 属于 Android SDK，JVM 单元测试默认只会拿到抛异常的桩实现；
 * - 知径备份必须能在纯 JVM 上做 round-trip、损坏注入和版本迁移测试；
 * - 本项目禁止改 `app/build.gradle.kts`，不能为测试新增 JSON 依赖。
 *
 * 设计约束：
 * - 只支持 RFC 8259 的 JSON 子集，拒绝注释、尾逗号、前导零、`NaN`/`Infinity`；
 * - 对象键重复直接报错（避免同一字段出现两次导致校验绕过）；
 * - 嵌套深度上限 64，防止恶意备份把解析器打爆；
 * - 字符串保留非 ASCII 字符，输出 UTF-8 文本，不做转义猜测。
 */
sealed class JsonValue {

    class Obj(val fields: LinkedHashMap<String, JsonValue> = LinkedHashMap()) : JsonValue() {
        operator fun get(key: String): JsonValue? = fields[key]
        fun has(key: String): Boolean = fields.containsKey(key)
    }

    class Arr(val items: List<JsonValue>) : JsonValue()

    data class Str(val value: String) : JsonValue()

    /** 保留原始数字文本，避免 Long 精度在 Double 往返中丢失。 */
    data class Num(val raw: String) : JsonValue() {
        fun toLongOrNull(): Long? {
            raw.toLongOrNull()?.let { return it }
            val d = raw.toDoubleOrNull() ?: return null
            if (!d.isFinite() || d % 1.0 != 0.0) return null
            return if (d >= Long.MIN_VALUE.toDouble() && d <= Long.MAX_VALUE.toDouble()) d.toLong() else null
        }

        fun toDoubleOrNull(): Double? = raw.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    data class Bool(val value: Boolean) : JsonValue()

    object Null : JsonValue()
}

class MiniJsonParseException(
    message: String,
    val offset: Int,
) : Exception("$message（位置 $offset）")

object MiniJson {

    fun parse(text: String): JsonValue = Parser(text).parseRoot()

    fun stringify(value: JsonValue, pretty: Boolean = true): String {
        val out = StringBuilder(512)
        Writer(out, pretty).write(value)
        return out.toString()
    }

    private class Parser(private val text: String) {
        private var index = if (text.startsWith('\uFEFF')) 1 else 0

        fun parseRoot(): JsonValue {
            val value = parseValue(depth = 0)
            skipWhitespace()
            if (index != text.length) fail("JSON 末尾存在多余内容")
            return value
        }

        private fun parseValue(depth: Int): JsonValue {
            if (depth > MAX_DEPTH) fail("JSON 嵌套层级超过 $MAX_DEPTH")
            skipWhitespace()
            if (index >= text.length) fail("JSON 意外结束")
            return when (val c = text[index]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> JsonValue.Str(parseString())
                't' -> {
                    expectLiteral("true")
                    JsonValue.Bool(true)
                }

                'f' -> {
                    expectLiteral("false")
                    JsonValue.Bool(false)
                }

                'n' -> {
                    expectLiteral("null")
                    JsonValue.Null
                }

                '-', in '0'..'9' -> parseNumber()
                else -> fail("非法字符 '$c'")
            }
        }

        private fun parseObject(depth: Int): JsonValue.Obj {
            expect('{')
            skipWhitespace()
            val fields = LinkedHashMap<String, JsonValue>()
            if (consume('}')) return JsonValue.Obj(fields)
            while (true) {
                skipWhitespace()
                if (index >= text.length || text[index] != '"') fail("对象键必须是字符串")
                val key = parseString()
                if (fields.containsKey(key)) fail("对象键重复：$key")
                skipWhitespace()
                expect(':')
                fields[key] = parseValue(depth + 1)
                skipWhitespace()
                if (consume('}')) return JsonValue.Obj(fields)
                expect(',')
                skipWhitespace()
                if (index < text.length && text[index] == '}') fail("对象不允许尾逗号")
            }
        }

        private fun parseArray(depth: Int): JsonValue.Arr {
            expect('[')
            skipWhitespace()
            val items = mutableListOf<JsonValue>()
            if (consume(']')) return JsonValue.Arr(items)
            while (true) {
                items += parseValue(depth + 1)
                skipWhitespace()
                if (consume(']')) return JsonValue.Arr(items)
                expect(',')
                skipWhitespace()
                if (index < text.length && text[index] == ']') fail("数组不允许尾逗号")
            }
        }

        private fun parseString(): String {
            expect('"')
            val out = StringBuilder()
            while (index < text.length) {
                val c = text[index++]
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (index >= text.length) fail("字符串转义意外结束")
                        when (val escaped = text[index++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> out.append(readUnicodeEscape())
                            else -> fail("非法转义 \\$escaped")
                        }
                    }

                    else -> {
                        if (c.code < 0x20) fail("字符串中包含未转义控制字符")
                        out.append(c)
                    }
                }
            }
            fail("字符串未闭合")
        }

        private fun readUnicodeEscape(): Char {
            if (index + 4 > text.length) fail("\\u 转义不足 4 位")
            var value = 0
            repeat(4) {
                val digit = Character.digit(text[index++], 16)
                if (digit < 0) fail("\\u 转义包含非十六进制字符")
                value = value * 16 + digit
            }
            return value.toChar()
        }

        private fun parseNumber(): JsonValue.Num {
            val start = index
            if (text[index] == '-') index++
            if (index >= text.length) fail("数字意外结束")
            when {
                text[index] == '0' -> index++
                text[index] in '1'..'9' -> while (index < text.length && text[index].isDigit()) index++
                else -> fail("数字整数部分非法")
            }
            if (index < text.length && text[index] == '.') {
                index++
                if (index >= text.length || !text[index].isDigit()) fail("数字小数部分非法")
                while (index < text.length && text[index].isDigit()) index++
            }
            if (index < text.length && (text[index] == 'e' || text[index] == 'E')) {
                index++
                if (index < text.length && (text[index] == '+' || text[index] == '-')) index++
                if (index >= text.length || !text[index].isDigit()) fail("数字指数部分非法")
                while (index < text.length && text[index].isDigit()) index++
            }
            return JsonValue.Num(text.substring(start, index))
        }

        private fun expectLiteral(literal: String) {
            if (index + literal.length > text.length) fail("字面量 $literal 不完整")
            if (!text.regionMatches(index, literal, 0, literal.length)) fail("非法字面量")
            index += literal.length
        }

        private fun skipWhitespace() {
            while (index < text.length) {
                when (text[index]) {
                    ' ', '\t', '\r', '\n' -> index++
                    else -> return
                }
            }
        }

        private fun consume(c: Char): Boolean {
            if (index < text.length && text[index] == c) {
                index++
                return true
            }
            return false
        }

        private fun expect(c: Char) {
            if (index >= text.length || text[index] != c) fail("期望 '$c'")
            index++
        }

        private fun fail(message: String): Nothing = throw MiniJsonParseException(message, index)

        companion object {
            private const val MAX_DEPTH = 64
        }
    }

    private class Writer(
        private val out: StringBuilder,
        private val pretty: Boolean,
    ) {
        fun write(value: JsonValue, depth: Int = 0) {
            when (value) {
                is JsonValue.Obj -> writeObject(value, depth)
                is JsonValue.Arr -> writeArray(value, depth)
                is JsonValue.Str -> writeString(value.value)
                is JsonValue.Num -> out.append(value.raw)
                is JsonValue.Bool -> out.append(if (value.value) "true" else "false")
                JsonValue.Null -> out.append("null")
            }
        }

        private fun writeObject(value: JsonValue.Obj, depth: Int) {
            out.append('{')
            if (value.fields.isEmpty()) {
                out.append('}')
                return
            }
            var first = true
            for ((key, child) in value.fields) {
                if (!first) out.append(',')
                first = false
                newline(depth + 1)
                writeString(key)
                out.append(':')
                if (pretty) out.append(' ')
                write(child, depth + 1)
            }
            newline(depth)
            out.append('}')
        }

        private fun writeArray(value: JsonValue.Arr, depth: Int) {
            out.append('[')
            if (value.items.isEmpty()) {
                out.append(']')
                return
            }
            value.items.forEachIndexed { i, child ->
                if (i > 0) out.append(',')
                newline(depth + 1)
                write(child, depth + 1)
            }
            newline(depth)
            out.append(']')
        }

        private fun writeString(value: String) {
            out.append('"')
            for (c in value) {
                when (c) {
                    '"' -> out.append("\\\"")
                    '\\' -> out.append("\\\\")
                    '\b' -> out.append("\\b")
                    '\u000C' -> out.append("\\f")
                    '\n' -> out.append("\\n")
                    '\r' -> out.append("\\r")
                    '\t' -> out.append("\\t")
                    else -> {
                        if (c.code < 0x20) {
                            out.append("\\u")
                            out.append(c.code.toString(16).padStart(4, '0'))
                        } else {
                            out.append(c)
                        }
                    }
                }
            }
            out.append('"')
        }

        private fun newline(depth: Int) {
            if (!pretty) return
            out.append('\n')
            repeat(depth) { out.append("  ") }
        }
    }
}

// ---------------------------------------------------------------------------
// 类型安全的读取辅助（供备份解码器复用，错误信息带字段路径）
// ---------------------------------------------------------------------------

class JsonTypeException(val path: String, val expected: String) :
    Exception("字段 $path 应为 $expected")

internal fun JsonValue.requireObject(path: String): JsonValue.Obj =
    this as? JsonValue.Obj ?: throw JsonTypeException(path, "object")

internal fun JsonValue.requireArray(path: String): JsonValue.Arr =
    this as? JsonValue.Arr ?: throw JsonTypeException(path, "array")

internal fun JsonValue.Obj.requiredField(key: String, path: String): JsonValue =
    fields[key] ?: throw JsonTypeException("$path.$key", "present")

internal fun JsonValue.Obj.requireString(key: String, path: String): String =
    (requiredField(key, path) as? JsonValue.Str)?.value
        ?: throw JsonTypeException("$path.$key", "string")

internal fun JsonValue.Obj.string(key: String, path: String, default: String = ""): String =
    when (val value = fields[key]) {
        null, JsonValue.Null -> default
        is JsonValue.Str -> value.value
        else -> throw JsonTypeException("$path.$key", "string")
    }

internal fun JsonValue.Obj.nullableString(key: String, path: String): String? =
    when (val value = fields[key]) {
        null -> null
        JsonValue.Null -> null
        is JsonValue.Str -> value.value
        else -> throw JsonTypeException("$path.$key", "string|null")
    }

internal fun JsonValue.Obj.long(key: String, path: String, default: Long = 0L): Long =
    when (val value = fields[key]) {
        null -> default
        is JsonValue.Num -> value.toLongOrNull() ?: throw JsonTypeException("$path.$key", "integer")
        else -> throw JsonTypeException("$path.$key", "integer")
    }

internal fun JsonValue.Obj.nullableLong(key: String, path: String): Long? =
    when (val value = fields[key]) {
        null, JsonValue.Null -> null
        is JsonValue.Num -> value.toLongOrNull() ?: throw JsonTypeException("$path.$key", "integer|null")
        else -> throw JsonTypeException("$path.$key", "integer|null")
    }

internal fun JsonValue.Obj.int(key: String, path: String, default: Int = 0): Int =
    long(key, path, default.toLong()).let {
        if (it < Int.MIN_VALUE || it > Int.MAX_VALUE) {
            throw JsonTypeException("$path.$key", "32-bit integer")
        }
        it.toInt()
    }

internal fun JsonValue.Obj.nullableInt(key: String, path: String): Int? =
    nullableLong(key, path)?.let {
        if (it < Int.MIN_VALUE || it > Int.MAX_VALUE) {
            throw JsonTypeException("$path.$key", "32-bit integer|null")
        }
        it.toInt()
    }

internal fun JsonValue.Obj.double(key: String, path: String, default: Double = 0.0): Double =
    when (val value = fields[key]) {
        null -> default
        is JsonValue.Num -> value.toDoubleOrNull() ?: throw JsonTypeException("$path.$key", "number")
        else -> throw JsonTypeException("$path.$key", "number")
    }

internal fun JsonValue.Obj.nullableDouble(key: String, path: String): Double? =
    when (val value = fields[key]) {
        null, JsonValue.Null -> null
        is JsonValue.Num -> value.toDoubleOrNull() ?: throw JsonTypeException("$path.$key", "number|null")
        else -> throw JsonTypeException("$path.$key", "number|null")
    }

internal fun JsonValue.Obj.bool(key: String, path: String, default: Boolean = false): Boolean =
    when (val value = fields[key]) {
        null -> default
        is JsonValue.Bool -> value.value
        else -> throw JsonTypeException("$path.$key", "boolean")
    }

internal fun JsonValue.Obj.nullableBool(key: String, path: String): Boolean? =
    when (val value = fields[key]) {
        null, JsonValue.Null -> null
        is JsonValue.Bool -> value.value
        else -> throw JsonTypeException("$path.$key", "boolean|null")
    }

internal fun JsonValue.Obj.arrayOrEmpty(key: String, path: String): List<JsonValue.Obj> =
    when (val value = fields[key]) {
        null -> emptyList()
        is JsonValue.Arr -> value.items.mapIndexed { index, item ->
            item as? JsonValue.Obj ?: throw JsonTypeException("$path.$key[$index]", "object")
        }

        else -> throw JsonTypeException("$path.$key", "array")
    }

// 写入辅助：所有数值都校验为有限值，避免产出非法 JSON。
internal fun objOf(build: LinkedHashMap<String, JsonValue>.() -> Unit): JsonValue.Obj {
    val map = LinkedHashMap<String, JsonValue>()
    map.build()
    return JsonValue.Obj(map)
}

internal fun jsonString(value: String): JsonValue.Str = JsonValue.Str(value)

internal fun jsonLong(value: Long): JsonValue.Num = JsonValue.Num(value.toString())

internal fun jsonInt(value: Int): JsonValue.Num = JsonValue.Num(value.toString())

internal fun jsonDouble(value: Double): JsonValue.Num {
    require(value.isFinite()) { "JSON 不支持 NaN/Infinity" }
    return JsonValue.Num(value.toString())
}

internal fun jsonBool(value: Boolean): JsonValue.Bool = JsonValue.Bool(value)

internal fun jsonNullableString(value: String?): JsonValue =
    if (value == null) JsonValue.Null else JsonValue.Str(value)

internal fun jsonNullableLong(value: Long?): JsonValue =
    if (value == null) JsonValue.Null else JsonValue.Num(value.toString())

internal fun jsonNullableInt(value: Int?): JsonValue =
    if (value == null) JsonValue.Null else JsonValue.Num(value.toString())

internal fun jsonNullableDouble(value: Double?): JsonValue =
    if (value == null) JsonValue.Null else jsonDouble(value)

internal fun jsonNullableBool(value: Boolean?): JsonValue =
    if (value == null) JsonValue.Null else JsonValue.Bool(value)
