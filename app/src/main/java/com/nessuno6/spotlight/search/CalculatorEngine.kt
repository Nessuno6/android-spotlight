package com.nessuno6.spotlight.search

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class CalculationOutput(
    val formattedResult: String,
    val subtitle: String,
    val rawCopyValue: String,
)

object CalculatorEngine {

    private val unitConversionRegex = Regex(
        """^\s*([+-]?\d+(?:\.\d+)?)\s*([a-zA-Z°]+)\s+(?:to|in)\s+([a-zA-Z°]+)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private val formatter = DecimalFormat("#,##0.##########", DecimalFormatSymbols(Locale.US))
    private val plainFormatter = DecimalFormat("0.##########", DecimalFormatSymbols(Locale.US))

    fun evaluate(input: String): CalculationOutput? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        // 1. Check unit conversions (e.g., "100 km to mi", "72 f in c")
        tryUnitConversion(trimmed)?.let { return it }

        // 2. Only treat as math if it contains an operator, parenthesis, or known math function
        val hasMathSignal = trimmed.any { it in "+-*/^%()" } ||
            Regex("""\b(sqrt|sin|cos|tan|log|ln|abs|pi)\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        if (!hasMathSignal) return null

        // Must contain at least one digit or pi/e constant
        val hasNumberOrConst = trimmed.any { it.isDigit() } ||
            Regex("""\b(pi|e)\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        if (!hasNumberOrConst) return null

        val value = runCatching { Parser(trimmed).parseExpression() }.getOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null

        val formatted = formatNumber(value)
        val plain = formatPlain(value)
        return CalculationOutput(
            formattedResult = formatted,
            subtitle = "$trimmed = $formatted  •  Enter to copy",
            rawCopyValue = plain,
        )
    }

    private fun formatNumber(value: Double): String {
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        return formatter.format(normalized)
    }

    private fun formatPlain(value: Double): String {
        val normalized = if (abs(value) < 1e-12) 0.0 else value
        return plainFormatter.format(normalized)
    }

    private fun tryUnitConversion(input: String): CalculationOutput? {
        val match = unitConversionRegex.matchEntire(input) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = match.groupValues[2].lowercase(Locale.US).replace("°", "")
        val to = match.groupValues[3].lowercase(Locale.US).replace("°", "")

        // Temperature
        val tempResult = convertTemperature(amount, from, to)
        if (tempResult != null) {
            val formatted = "${formatNumber(tempResult)} ${to.uppercase(Locale.US)}"
            return CalculationOutput(
                formattedResult = formatted,
                subtitle = "$input  •  Enter to copy",
                rawCopyValue = formatPlain(tempResult),
            )
        }

        // Linear unit families
        val families = listOf(lengthMeters, massGrams, dataBytes, timeSeconds)
        for (family in families) {
            val fromFactor = family[from]
            val toFactor = family[to]
            if (fromFactor != null && toFactor != null) {
                val result = amount * fromFactor / toFactor
                val formatted = "${formatNumber(result)} $to"
                return CalculationOutput(
                    formattedResult = formatted,
                    subtitle = "$input  •  Enter to copy",
                    rawCopyValue = formatPlain(result),
                )
            }
        }
        return null
    }

    private fun convertTemperature(value: Double, from: String, to: String): Double? {
        val c = when (from) {
            "c", "celsius" -> value
            "f", "fahrenheit" -> (value - 32.0) * 5.0 / 9.0
            "k", "kelvin" -> value - 273.15
            else -> return null
        }
        return when (to) {
            "c", "celsius" -> c
            "f", "fahrenheit" -> c * 9.0 / 5.0 + 32.0
            "k", "kelvin" -> c + 273.15
            else -> null
        }
    }

    private val lengthMeters = mapOf(
        "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
        "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344,
    )

    private val massGrams = mapOf(
        "mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "t" to 1_000_000.0,
        "oz" to 28.349523125, "lb" to 453.59237, "lbs" to 453.59237,
    )

    private val dataBytes = mapOf(
        "b" to 1.0,
        "kb" to 1024.0,
        "mb" to 1024.0 * 1024.0,
        "gb" to 1024.0 * 1024.0 * 1024.0,
        "tb" to 1024.0 * 1024.0 * 1024.0 * 1024.0,
    )

    private val timeSeconds = mapOf(
        "ms" to 0.001, "s" to 1.0, "sec" to 1.0, "min" to 60.0, "m" to 60.0,
        "h" to 3600.0, "hr" to 3600.0, "d" to 86400.0, "day" to 86400.0,
    )

    private class Parser(private val source: String) {
        private var pos = 0

        fun parseExpression(): Double {
            val result = parseAddSub()
            skipWhitespace()
            if (pos < source.length) {
                throw IllegalArgumentException("Unexpected char '${source[pos]}'")
            }
            return result
        }

        private fun parseAddSub(): Double {
            var left = parseMulDiv()
            while (true) {
                skipWhitespace()
                left = when {
                    match('+') -> left + parseMulDiv()
                    match('-') -> left - parseMulDiv()
                    else -> return left
                }
            }
        }

        private fun parseMulDiv(): Double {
            var left = parsePower()
            while (true) {
                skipWhitespace()
                left = when {
                    match('*') || match('×') -> left * parsePower()
                    match('/') || match('÷') -> {
                        val right = parsePower()
                        if (right == 0.0) throw ArithmeticException("Division by zero")
                        left / right
                    }
                    match('%') -> left % parsePower()
                    else -> return left
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            skipWhitespace()
            return if (match('^')) base.pow(parsePower()) else base
        }

        private fun parseUnary(): Double {
            skipWhitespace()
            if (match('+')) return parseUnary()
            if (match('-')) return -parseUnary()
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            if (match('(')) {
                val inner = parseAddSub()
                skipWhitespace()
                if (!match(')')) throw IllegalArgumentException("Missing closing ')'")
                return inner
            }

            if (pos < source.length && (source[pos].isDigit() || source[pos] == '.')) {
                val start = pos
                while (pos < source.length && (source[pos].isDigit() || source[pos] == '.')) pos++
                return source.substring(start, pos).toDouble()
            }

            if (pos < source.length && source[pos].isLetter()) {
                val start = pos
                while (pos < source.length && source[pos].isLetter()) pos++
                val ident = source.substring(start, pos).lowercase(Locale.US)
                if (ident == "pi") return Math.PI
                if (ident == "e") return Math.E
                skipWhitespace()
                if (!match('(')) throw IllegalArgumentException("Expected '(' after $ident")
                val arg = parseAddSub()
                skipWhitespace()
                if (!match(')')) throw IllegalArgumentException("Missing ')' after $ident")
                return when (ident) {
                    "sqrt" -> sqrt(arg)
                    "sin" -> sin(Math.toRadians(arg))
                    "cos" -> cos(Math.toRadians(arg))
                    "tan" -> tan(Math.toRadians(arg))
                    "log" -> log10(arg)
                    "ln" -> ln(arg)
                    "abs" -> abs(arg)
                    else -> throw IllegalArgumentException("Unknown function $ident")
                }
            }

            throw IllegalArgumentException("Unexpected token at $pos")
        }

        private fun skipWhitespace() {
            while (pos < source.length && source[pos].isWhitespace()) pos++
        }

        private fun match(ch: Char): Boolean {
            if (pos < source.length && source[pos] == ch) {
                pos++
                return true
            }
            return false
        }
    }
}
