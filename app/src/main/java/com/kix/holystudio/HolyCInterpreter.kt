package com.kix.holystudio

/**
 * Small, safe, in-app runner for an educational HolyC subset.
 * It is NOT the TempleOS compiler and does not implement pointers, kernel APIs or Gr* graphics.
 */
class HolyCInterpreter {
    private val variables = mutableMapOf<String, Double>()
    private val output = StringBuilder()
    private var operations = 0

    fun run(source: String): String {
        variables.clear()
        output.clear()
        operations = 0
        val cleaned = removeComments(source)
        val body = extractMainBody(cleaned) ?: cleaned
        executeBlock(body, 0)
        return output.toString()
    }

    private fun removeComments(source: String): String {
        val out = StringBuilder()
        var i = 0
        var inString = false
        while (i < source.length) {
            val c = source[i]
            if (inString) {
                out.append(c)
                if (c == '\\' && i + 1 < source.length) {
                    out.append(source[i + 1]); i += 2; continue
                }
                if (c == '"') inString = false
                i++
            } else if (c == '"') {
                inString = true; out.append(c); i++
            } else if (c == '/' && i + 1 < source.length && source[i + 1] == '/') {
                while (i < source.length && source[i] != '\n') i++
            } else if (c == '/' && i + 1 < source.length && source[i + 1] == '*') {
                i += 2
                while (i + 1 < source.length && !(source[i] == '*' && source[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(source.length)
            } else {
                out.append(c); i++
            }
        }
        return out.toString()
    }

    private fun extractMainBody(source: String): String? {
        val match = Regex("\\bMain\\s*\\([^)]*\\)\\s*\\{").find(source) ?: return null
        val open = source.indexOf('{', match.range.first)
        val close = findMatching(source, open, '{', '}')
        if (close < 0) throw IllegalArgumentException("Main(): missing closing '}'")
        return source.substring(open + 1, close)
    }

    private fun findMatching(text: String, start: Int, open: Char, close: Char): Int {
        var depth = 0
        var quoted = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            if (quoted) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == '"') quoted = false
            } else if (c == '"') quoted = true
            else if (c == open) depth++
            else if (c == close) { depth--; if (depth == 0) return i }
        }
        return -1
    }

    private fun executeBlock(code: String, depth: Int) {
        if (depth > 40) throw IllegalArgumentException("Maximum block nesting exceeded")
        val cursor = Cursor(code)
        while (true) {
            cursor.skipSpace()
            if (cursor.done()) return
            guardOperation()
            when {
                cursor.consumeWord("if") -> {
                    val condition = cursor.readParentheses()
                    val yes = cursor.readBody()
                    val result = truth(eval(condition))
                    cursor.skipSpace()
                    val no = if (cursor.consumeWord("else")) cursor.readBody() else null
                    if (result) executeBlock(yes, depth + 1) else if (no != null) executeBlock(no, depth + 1)
                }
                cursor.consumeWord("while") -> {
                    val condition = cursor.readParentheses()
                    val body = cursor.readBody()
                    var count = 0
                    while (truth(eval(condition))) {
                        if (++count > 10000) throw IllegalArgumentException("Loop limit reached (10,000 iterations)")
                        executeBlock(body, depth + 1)
                        guardOperation()
                    }
                }
                cursor.consumeWord("for") -> {
                    val header = cursor.readParentheses()
                    val parts = splitTopLevel(header, ';')
                    if (parts.size != 3) throw IllegalArgumentException("for requires: for (init; condition; step)")
                    executeSimple(parts[0])
                    val body = cursor.readBody()
                    var count = 0
                    while (parts[1].isBlank() || truth(eval(parts[1]))) {
                        if (++count > 10000) throw IllegalArgumentException("Loop limit reached (10,000 iterations)")
                        executeBlock(body, depth + 1)
                        executeSimple(parts[2])
                        guardOperation()
                    }
                }
                cursor.peek() == '{' -> executeBlock(cursor.readBody(), depth + 1)
                else -> executeSimple(cursor.readStatement())
            }
        }
    }

    private fun executeSimple(raw: String) {
        val statement = raw.trim().removeSuffix(";").trim()
        if (statement.isEmpty()) return
        guardOperation()

        val directPrint = Regex("^(\"(?:\\\\.|[^\"\\\\])*\")(?:\\s*,\\s*(.*))?$", RegexOption.DOT_MATCHES_ALL).matchEntire(statement)
        if (directPrint != null) {
            printFormatted(unquote(directPrint.groupValues[1]), directPrint.groupValues.getOrNull(2).orEmpty())
            return
        }

        val printCall = Regex("^(?:Print|printf|puts)\\s*\\((.*)\\)$", RegexOption.DOT_MATCHES_ALL).matchEntire(statement)
        if (printCall != null) {
            val args = splitTopLevel(printCall.groupValues[1], ',')
            if (args.isEmpty()) return
            val fmt = args[0].trim()
            if (!fmt.startsWith('"')) throw IllegalArgumentException("Print expects a string as its first argument")
            printFormatted(unquote(fmt), args.drop(1).joinToString(","))
            return
        }

        val declaration = Regex("^(?:I8|U8|I16|U16|I32|U32|I64|U64|F32|F64|Bool)\\s+([A-Za-z_][A-Za-z0-9_]*)(?:\\s*=\\s*(.+))?$", RegexOption.DOT_MATCHES_ALL).matchEntire(statement)
        if (declaration != null) {
            val name = declaration.groupValues[1]
            variables[name] = if (declaration.groupValues[2].isBlank()) 0.0 else number(eval(declaration.groupValues[2]))
            return
        }

        val inc = Regex("^([A-Za-z_][A-Za-z0-9_]*)\\s*(\\+\\+|--)$").matchEntire(statement)
        if (inc != null) {
            val old = variables[inc.groupValues[1]] ?: error("Unknown variable: ${inc.groupValues[1]}")
            variables[inc.groupValues[1]] = old + if (inc.groupValues[2] == "++") 1.0 else -1.0
            return
        }

        val assignment = Regex("^([A-Za-z_][A-Za-z0-9_]*)\\s*(=|\\+=|-=|\\*=|/=)\\s*(.+)$", RegexOption.DOT_MATCHES_ALL).matchEntire(statement)
        if (assignment != null) {
            val name = assignment.groupValues[1]
            val old = variables[name] ?: error("Unknown variable: $name")
            val value = number(eval(assignment.groupValues[3]))
            variables[name] = when (assignment.groupValues[2]) {
                "=" -> value
                "+=" -> old + value
                "-=" -> old - value
                "*=" -> old * value
                "/=" -> old / value
                else -> value
            }
            return
        }
        throw IllegalArgumentException("Unsupported statement: $statement")
    }

    private fun printFormatted(format: String, argumentSource: String) {
        val args = if (argumentSource.isBlank()) emptyList() else splitTopLevel(argumentSource, ',').map { eval(it) }
        val text = StringBuilder()
        var argIndex = 0
        var i = 0
        while (i < format.length) {
            if (format[i] == '%' && i + 1 < format.length) {
                val spec = format[i + 1]
                if (spec == '%') { text.append('%'); i += 2; continue }
                if (spec in "diufoxs" && argIndex < args.size) {
                    val value = args[argIndex++]
                    text.append(when (spec) {
                        's' -> value.toString()
                        'f' -> number(value).toString()
                        'x' -> number(value).toLong().toString(16)
                        else -> number(value).toLong().toString()
                    })
                    i += 2
                    continue
                }
            }
            text.append(format[i]); i++
        }
        output.append(unescape(text.toString()))
    }

    private fun unquote(value: String): String = value.trim().removeSurrounding("\"")
    private fun unescape(value: String): String = value.replace("\\n", "\n").replace("\\t", "\t").replace("\\r", "\r").replace("\\\"", "\"").replace("\\\\", "\\")

    private fun eval(source: String): Any {
        val parser = ExpressionParser(source, variables)
        return parser.parse()
    }

    private fun truth(value: Any): Boolean = when (value) {
        is Boolean -> value
        is Number -> value.toDouble() != 0.0
        else -> value.toString().isNotEmpty()
    }
    private fun number(value: Any): Double = when (value) {
        is Number -> value.toDouble()
        is Boolean -> if (value) 1.0 else 0.0
        else -> value.toString().toDoubleOrNull() ?: 0.0
    }

    private fun guardOperation() {
        operations++
        if (operations > 200000) throw IllegalArgumentException("Execution limit reached")
    }

    private class Cursor(private val text: String) {
        var position = 0
        fun done() = position >= text.length
        fun peek(): Char? = text.getOrNull(position)
        fun skipSpace() { while (peek()?.isWhitespace() == true) position++ }
        fun consumeWord(word: String): Boolean {
            skipSpace()
            if (!text.startsWith(word, position)) return false
            val before = text.getOrNull(position - 1)
            val after = text.getOrNull(position + word.length)
            if (before?.isLetterOrDigit() == true || before == '_') return false
            if (after?.isLetterOrDigit() == true || after == '_') return false
            position += word.length
            return true
        }
        fun readParentheses(): String {
            skipSpace()
            if (peek() != '(') throw IllegalArgumentException("Expected '('")
            val end = matchingEnd(position, '(', ')')
            if (end < 0) throw IllegalArgumentException("Missing ')'")
            val result = text.substring(position + 1, end)
            position = end + 1
            return result
        }
        fun readBody(): String {
            skipSpace()
            if (peek() == '{') {
                val end = matchingEnd(position, '{', '}')
                if (end < 0) throw IllegalArgumentException("Missing '}'")
                val result = text.substring(position + 1, end)
                position = end + 1
                return result
            }
            return readStatement()
        }
        fun readStatement(): String {
            skipSpace()
            val start = position
            var quoted = false
            var escaped = false
            var parens = 0
            while (!done()) {
                val c = text[position]
                if (quoted) {
                    if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false
                } else when (c) {
                    '"' -> quoted = true
                    '(' -> parens++
                    ')' -> parens--
                    ';' -> if (parens == 0) { position++; return text.substring(start, position) }
                }
                position++
            }
            if (start == position) return ""
            throw IllegalArgumentException("Missing ';' near: ${text.substring(start).take(24)}")
        }
        private fun matchingEnd(start: Int, open: Char, close: Char): Int {
            var level = 0
            var quoted = false
            var escaped = false
            for (i in start until text.length) {
                val c = text[i]
                if (quoted) {
                    if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false
                } else if (c == '"') quoted = true
                else if (c == open) level++
                else if (c == close) {
                    level--
                    if (level == 0) return i
                }
            }
            return -1
        }
    }

    private class ExpressionParser(source: String, private val vars: Map<String, Double>) {
        private val tokens = Regex("\"(?:\\\\.|[^\"\\\\])*\"|(?:\\d+(?:\\.\\d+)?)|[A-Za-z_][A-Za-z0-9_]*|&&|\\|\\||==|!=|<=|>=|[()+\\-*/%!<>]")
            .findAll(source).map { it.value }.toList()
        private var index = 0
        fun parse(): Any {
            val value = parseOr()
            if (index < tokens.size) throw IllegalArgumentException("Unexpected token: ${tokens[index]}")
            return value
        }
        private fun peek() = tokens.getOrNull(index)
        private fun take(token: String): Boolean { if (peek() == token) { index++; return true }; return false }
        private fun parseOr(): Any {
            var v = parseAnd()
            while (take("||")) {
                val right = truth(parseAnd())
                v = truth(v) || right
            }
            return v
        }
        private fun parseAnd(): Any {
            var v = equality()
            while (take("&&")) {
                val right = truth(equality())
                v = truth(v) && right
            }
            return v
        }
        private fun equality(): Any {
            var v = compare()
            while (true) {
                if (take("==")) v = number(v) == number(compare())
                else if (take("!=")) v = number(v) != number(compare())
                else return v
            }
        }
        private fun compare(): Any {
            var v = term()
            while (true) {
                v = when {
                    take("<") -> number(v) < number(term())
                    take(">") -> number(v) > number(term())
                    take("<=") -> number(v) <= number(term())
                    take(">=") -> number(v) >= number(term())
                    else -> return v
                }
            }
        }
        private fun term(): Any {
            var v = factor()
            while (true) {
                v = when {
                    take("+") -> number(v) + number(factor())
                    take("-") -> number(v) - number(factor())
                    else -> return v
                }
            }
        }
        private fun factor(): Any {
            var v = unary()
            while (true) {
                v = when {
                    take("*") -> number(v) * number(unary())
                    take("/") -> number(v) / number(unary())
                    take("%") -> number(v) % number(unary())
                    else -> return v
                }
            }
        }
        private fun unary(): Any = when {
            take("!") -> !truth(unary())
            take("-") -> -number(unary())
            take("+") -> number(unary())
            else -> primary()
        }
        private fun primary(): Any {
            val token = peek() ?: throw IllegalArgumentException("Expected expression")
            index++
            if (token == "(") {
                val value = parseOr()
                if (!take(")")) throw IllegalArgumentException("Missing ')'")
                return value
            }
            if (token.startsWith('"')) return token
            token.toDoubleOrNull()?.let { return it }
            if (token == "TRUE" || token == "true") return true
            if (token == "FALSE" || token == "false") return false
            return vars[token] ?: throw IllegalArgumentException("Unknown variable: $token")
        }
        private fun truth(v: Any) = when (v) { is Boolean -> v; is Number -> v.toDouble() != 0.0; else -> false }
        private fun number(v: Any) = when (v) { is Number -> v.toDouble(); is Boolean -> if (v) 1.0 else 0.0; else -> v.toString().toDoubleOrNull() ?: 0.0 }
    }

    private fun splitTopLevel(text: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        var start = 0
        var depth = 0
        var quoted = false
        var escaped = false
        for (i in text.indices) {
            val c = text[i]
            if (quoted) {
                if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false
            } else when (c) {
                '"' -> quoted = true
                '(', '{', '[' -> depth++
                ')', '}', ']' -> depth--
                delimiter -> if (depth == 0) { result.add(text.substring(start, i).trim()); start = i + 1 }
            }
        }
        result.add(text.substring(start).trim())
        return result
    }
}
