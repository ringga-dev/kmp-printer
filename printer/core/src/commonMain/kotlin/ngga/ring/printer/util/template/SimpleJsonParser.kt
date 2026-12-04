package ngga.ring.printer.util.template

/**
 * Lightweight, zero-dependency recursive-descent JSON parser used for
 * server-driven receipt template deserialization across all KMP targets.
 */
internal class SimpleJsonParser(private val src: String) {
    private var pos = 0

    fun parse(): Any? {
        skipWhitespace()
        val result = parseValue()
        skipWhitespace()
        if (pos < src.length) {
            throw IllegalArgumentException("Unexpected character '${src[pos]}' after root element at position $pos")
        }
        return result
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos].isWhitespace()) {
            pos++
        }
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON input at position $pos")
        return when (val ch = src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected character '$ch' at position $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        match('{')
        val map = mutableMapOf<String, Any?>()
        skipWhitespace()
        if (pos < src.length && src[pos] == '}') {
            pos++
            return map
        }
        while (true) {
            skipWhitespace()
            if (pos >= src.length || src[pos] != '"') {
                throw IllegalArgumentException("Expected string key in object at position $pos")
            }
            val key = parseString()
            skipWhitespace()
            match(':')
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            if (pos >= src.length) {
                throw IllegalArgumentException("Unterminated object at position $pos")
            }
            when (src[pos]) {
                ',' -> {
                    pos++
                    skipWhitespace()
                    if (pos < src.length && src[pos] == '}') {
                        pos++
                        break
                    }
                }
                '}' -> {
                    pos++
                    break
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' in object at position $pos but found '${src[pos]}'")
            }
        }
        return map
    }

    private fun parseArray(): List<Any?> {
        match('[')
        val list = mutableListOf<Any?>()
        skipWhitespace()
        if (pos < src.length && src[pos] == ']') {
            pos++
            return list
        }
        while (true) {
            val value = parseValue()
            list.add(value)
            skipWhitespace()
            if (pos >= src.length) {
                throw IllegalArgumentException("Unterminated array at position $pos")
            }
            when (src[pos]) {
                ',' -> {
                    pos++
                    skipWhitespace()
                    if (pos < src.length && src[pos] == ']') {
                        pos++
                        break
                    }
                }
                ']' -> {
                    pos++
                    break
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' in array at position $pos but found '${src[pos]}'")
            }
        }
        return list
    }

    private fun parseString(): String {
        match('"')
        val sb = StringBuilder()
        while (pos < src.length) {
            val ch = src[pos++]
            if (ch == '"') {
                return sb.toString()
            }
            if (ch == '\\') {
                if (pos >= src.length) throw IllegalArgumentException("Unterminated escape sequence at end of string")
                when (val esc = src[pos++]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape at position $pos")
                        val hex = src.substring(pos, pos + 4)
                        pos += 4
                        sb.append(hex.toInt(16).toChar())
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string literal")
    }

    private fun parseBoolean(): Boolean {
        if (src.startsWith("true", pos)) {
            pos += 4
            return true
        }
        if (src.startsWith("false", pos)) {
            pos += 5
            return false
        }
        throw IllegalArgumentException("Expected boolean at position $pos")
    }

    private fun parseNull(): Any? {
        if (src.startsWith("null", pos)) {
            pos += 4
            return null
        }
        throw IllegalArgumentException("Expected null at position $pos")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (pos < src.length && src[pos] == '-') pos++
        while (pos < src.length && src[pos].isDigit()) pos++
        var isFloating = false
        if (pos < src.length && src[pos] == '.') {
            isFloating = true
            pos++
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
            isFloating = true
            pos++
            if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
            while (pos < src.length && src[pos].isDigit()) pos++
        }
        val numStr = src.substring(start, pos)
        if (numStr.isEmpty() || numStr == "-") {
            throw IllegalArgumentException("Invalid number at position $start")
        }
        return if (isFloating) {
            numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid float number '$numStr' at $start")
        } else {
            numStr.toLongOrNull()?.let { l ->
                if (l in Int.MIN_VALUE..Int.MAX_VALUE) l.toInt() else l
            } ?: numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid integer number '$numStr' at $start")
        }
    }

    private fun match(expected: Char) {
        if (pos >= src.length || src[pos] != expected) {
            val found = if (pos < src.length) "'${src[pos]}'" else "EOF"
            throw IllegalArgumentException("Expected '$expected' at position $pos but found $found")
        }
        pos++
    }
}
