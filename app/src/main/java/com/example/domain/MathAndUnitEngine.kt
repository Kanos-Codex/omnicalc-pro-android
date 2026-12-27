package com.example.domain

import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class UnitCategory(val labelEn: String, val iconSymbol: String) {
    LENGTH("Length", "📏"),
    WEIGHT("Weight / Mass", "⚖️"),
    TEMPERATURE("Temperature", "🌡️"),
    DATA("Digital Data", "💾"),
    SPEED("Speed", "🚀"),
    AREA("Area", "📐"),
    VOLUME("Volume", "🧪"),
    TIME("Time", "⏱️")
}

data class UnitDef(
    val code: String,
    val name: String,
    val factorToBase: Double = 1.0 // For non-temperature categories
)

object MathAndUnitEngine {

    private val standardFormat = DecimalFormat("#,##0.########")
    private val sciFormat = DecimalFormat("0.######E0")

    /**
     * Evaluates an arithmetic and scientific expression.
     * Supports +, -, *, /, ×, ÷, ^, %, parentheses, sin, cos, tan, asin, acos, atan,
     * log, ln, sqrt, √, abs, factorial (!), π, e, scientific E notation.
     */
    fun evaluate(
        rawExpression: String,
        isDegrees: Boolean = true,
        scientificNotationOutput: Boolean = false
    ): Result<String> {
        return try {
            val cleaned = preprocessExpression(rawExpression)
            if (cleaned.isBlank()) return Result.success("0")
            val value = RecursiveParser(cleaned, isDegrees).parse()
            if (value.isNaN() || value.isInfinite()) {
                Result.failure(ArithmeticException("Math Error"))
            } else {
                Result.success(formatNumber(value, scientificNotationOutput))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatNumber(value: Double, forceScientific: Boolean): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val cleanZero = if (abs(value) < 1e-14) 0.0 else value
        val shouldUseSci = forceScientific || (cleanZero != 0.0 && (abs(cleanZero) >= 1e10 || abs(cleanZero) < 1e-5))
        return if (shouldUseSci) {
            sciFormat.format(cleanZero).replace("E", "e+")
                .replace("e+-", "e-")
        } else {
            val longVal = cleanZero.toLong()
            if (cleanZero == longVal.toDouble()) {
                String.format(Locale.US, "%,d", longVal)
            } else {
                standardFormat.format(cleanZero)
            }
        }
    }

    private fun preprocessExpression(expr: String): String {
        var s = expr.trim()
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", "(${PI})")
            .replace("√(", "sqrt(")
            .replace("√", "sqrt")
            .replace(",", "")
            .replace(" ", "")

        // Replace standalone constant 'e' when not part of scientific notation or function name
        s = Regex("(?<![a-zA-Z0-9_])e(?![a-zA-Z0-9_+\\-])").replace(s, "(${E})")
        return s
    }

    /**
     * Parses spoken natural language math or conversion queries into calculator expressions.
     */
    fun parseVoiceCommand(spokenText: String): VoiceCommandAction {
        val lower = spokenText.lowercase(Locale.US).trim()

        if (lower.contains("clear") || lower.contains("reset")) {
            return VoiceCommandAction.Clear
        }
        if (lower.contains("scientific notation")) {
            return VoiceCommandAction.ToggleScientificNotation
        }
        if (lower.contains("dark mode") || lower.contains("light mode") || lower.contains("theme")) {
            return VoiceCommandAction.ToggleDarkMode
        }
        if (lower.contains("emoji")) {
            return VoiceCommandAction.TriggerEmoji
        }

        // Convert natural language math words into symbols
        var expr = lower
            .replace("what is", "")
            .replace("calculate", "")
            .replace("compute", "")
            .replace("square root of", "sqrt(")
            .replace("sine of", "sin(")
            .replace("cosine of", "cos(")
            .replace("tangent of", "tan(")
            .replace("log of", "log(")
            .replace("natural log of", "ln(")
            .replace("plus", "+")
            .replace("added to", "+")
            .replace("minus", "-")
            .replace("subtract", "-")
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace("divided by", "/")
            .replace("over", "/")
            .replace("to the power of", "^")
            .replace("squared", "^2")
            .replace("cubed", "^3")
            .replace("percent", "%")
            .replace("pi", "π")
            .trim()

        // Balance open parentheses from functions
        val openCount = expr.count { it == '(' }
        val closeCount = expr.count { it == ')' }
        if (openCount > closeCount) {
            expr += ")".repeat(openCount - closeCount)
        }

        return VoiceCommandAction.EvaluateExpression(expr.ifBlank { spokenText })
    }

    fun getUnitsForCategory(category: UnitCategory): List<UnitDef> = when (category) {
        UnitCategory.LENGTH -> listOf(
            UnitDef("m", "Meter (m)", 1.0),
            UnitDef("km", "Kilometer (km)", 1000.0),
            UnitDef("cm", "Centimeter (cm)", 0.01),
            UnitDef("mm", "Millimeter (mm)", 0.001),
            UnitDef("mi", "Mile (mi)", 1609.344),
            UnitDef("yd", "Yard (yd)", 0.9144),
            UnitDef("ft", "Foot (ft)", 0.3048),
            UnitDef("in", "Inch (in)", 0.0254),
            UnitDef("nm", "Nautical Mile (nmi)", 1852.0)
        )
        UnitCategory.WEIGHT -> listOf(
            UnitDef("kg", "Kilogram (kg)", 1.0),
            UnitDef("g", "Gram (g)", 0.001),
            UnitDef("mg", "Milligram (mg)", 1e-6),
            UnitDef("lb", "Pound (lb)", 0.45359237),
            UnitDef("oz", "Ounce (oz)", 0.0283495231),
            UnitDef("ton", "Metric Ton (t)", 1000.0)
        )
        UnitCategory.TEMPERATURE -> listOf(
            UnitDef("C", "Celsius (°C)"),
            UnitDef("F", "Fahrenheit (°F)"),
            UnitDef("K", "Kelvin (K)")
        )
        UnitCategory.DATA -> listOf(
            UnitDef("B", "Byte (B)", 1.0),
            UnitDef("KB", "Kilobyte (KB)", 1024.0),
            UnitDef("MB", "Megabyte (MB)", 1024.0 * 1024.0),
            UnitDef("GB", "Gigabyte (GB)", 1024.0 * 1024.0 * 1024.0),
            UnitDef("TB", "Terabyte (TB)", 1024.0.pow(4)),
            UnitDef("PB", "Petabyte (PB)", 1024.0.pow(5))
        )
        UnitCategory.SPEED -> listOf(
            UnitDef("m/s", "Meters/sec (m/s)", 1.0),
            UnitDef("km/h", "Kilometers/hr (km/h)", 1.0 / 3.6),
            UnitDef("mph", "Miles/hr (mph)", 0.44704),
            UnitDef("kn", "Knot (kn)", 0.514444)
        )
        UnitCategory.AREA -> listOf(
            UnitDef("m²", "Square Meter (m²)", 1.0),
            UnitDef("km²", "Square Kilometer (km²)", 1e6),
            UnitDef("ft²", "Square Foot (ft²)", 0.09290304),
            UnitDef("acre", "Acre (ac)", 4046.8564224),
            UnitDef("ha", "Hectare (ha)", 10000.0)
        )
        UnitCategory.VOLUME -> listOf(
            UnitDef("L", "Liter (L)", 1.0),
            UnitDef("mL", "Milliliter (mL)", 0.001),
            UnitDef("gal", "US Gallon (gal)", 3.785411784),
            UnitDef("qt", "US Quart (qt)", 0.946352946),
            UnitDef("cup", "US Cup", 0.2365882365),
            UnitDef("fl_oz", "Fluid Ounce (fl oz)", 0.0295735296)
        )
        UnitCategory.TIME -> listOf(
            UnitDef("s", "Second (s)", 1.0),
            UnitDef("ms", "Millisecond (ms)", 0.001),
            UnitDef("min", "Minute (min)", 60.0),
            UnitDef("hr", "Hour (hr)", 3600.0),
            UnitDef("day", "Day (d)", 86400.0),
            UnitDef("wk", "Week (wk)", 604800.0),
            UnitDef("yr", "Year (yr)", 31557600.0)
        )
    }

    fun convertUnit(
        value: Double,
        category: UnitCategory,
        fromUnit: UnitDef,
        toUnit: UnitDef,
        scientificNotation: Boolean = false
    ): String {
        val converted = if (category == UnitCategory.TEMPERATURE) {
            val celsius = when (fromUnit.code) {
                "C" -> value
                "F" -> (value - 32.0) * 5.0 / 9.0
                "K" -> value - 273.15
                else -> value
            }
            when (toUnit.code) {
                "C" -> celsius
                "F" -> celsius * 9.0 / 5.0 + 32.0
                "K" -> celsius + 273.15
                else -> celsius
            }
        } else {
            val baseValue = value * fromUnit.factorToBase
            baseValue / toUnit.factorToBase
        }
        return formatNumber(converted, scientificNotation)
    }

    private class RecursiveParser(private val input: String, private val isDegrees: Boolean) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            pos++
            ch = if (pos < input.length) input[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < input.length) throw IllegalArgumentException("Unexpected char: ${ch.toChar()}")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> {
                        val divisor = parseFactor()
                        if (divisor == 0.0) throw ArithmeticException("Division by zero")
                        x /= divisor
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                eat(')'.code)
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code || ch == 'E'.code || ch == 'e'.code) {
                    if ((ch == 'E'.code || ch == 'e'.code) && pos + 1 < input.length &&
                        (input[pos + 1] == '+' || input[pos + 1] == '-')
                    ) {
                        nextChar() // eat E/e
                    }
                    nextChar()
                }
                x = input.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
                while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code || ch in '0'.code..'9'.code) {
                    nextChar()
                }
                val func = input.substring(startPos, pos).lowercase(Locale.US)
                x = parseFactor()
                x = when (func) {
                    "sqrt" -> sqrt(x)
                    "sin" -> sin(if (isDegrees) Math.toRadians(x) else x)
                    "cos" -> cos(if (isDegrees) Math.toRadians(x) else x)
                    "tan" -> tan(if (isDegrees) Math.toRadians(x) else x)
                    "asin" -> {
                        val r = asin(x)
                        if (isDegrees) Math.toDegrees(r) else r
                    }
                    "acos" -> {
                        val r = acos(x)
                        if (isDegrees) Math.toDegrees(r) else r
                    }
                    "atan" -> {
                        val r = atan(x)
                        if (isDegrees) Math.toDegrees(r) else r
                    }
                    "log" -> log10(x)
                    "ln" -> ln(x)
                    "abs" -> abs(x)
                    else -> throw IllegalArgumentException("Unknown function: $func")
                }
            } else {
                throw IllegalArgumentException("Unexpected character: ${ch.toChar()}")
            }

            while (true) {
                when {
                    eat('^'.code) -> x = x.pow(parseFactor())
                    eat('!'.code) -> x = factorial(x)
                    eat('%'.code) -> x /= 100.0
                    else -> break
                }
            }
            return x
        }

        private fun factorial(n: Double): Double {
            if (n < 0 || n != n.toLong().toDouble() || n > 170) return Double.NaN
            var res = 1.0
            for (i in 2..n.toInt()) {
                res *= i.toDouble()
            }
            return res
        }
    }
}

sealed interface VoiceCommandAction {
    data class EvaluateExpression(val expression: String) : VoiceCommandAction
    data object Clear : VoiceCommandAction
    data object ToggleScientificNotation : VoiceCommandAction
    data object ToggleDarkMode : VoiceCommandAction
    data object TriggerEmoji : VoiceCommandAction
}
