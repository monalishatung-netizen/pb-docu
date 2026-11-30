package com.universalconverter.app.tools.calc

import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

class CalcException(message: String) : Exception(message)

/** Digits written in Bengali (০-৯) are accepted everywhere. */
fun normalizeDigits(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
        if (ch in '০'..'৯') sb.append('0' + (ch - '০')) else sb.append(ch)
    }
    return sb.toString()
}

// =====================================================================================
// Scientific calculator: a real expression parser (no eval, no scripting engine).
// Supports + - * / ^ % (percent) ! mod, brackets, implicit multiplication (2pi, 3(4+5)),
// constants pi and e, and sin cos tan asin acos atan sinh cosh tanh ln log log2 sqrt cbrt abs exp
// floor ceil round fact. Trigonometry works in degrees or radians.
// =====================================================================================
object ExprEngine {

    fun evaluate(input: String, degrees: Boolean): Double {
        val value = Parser(input, degrees).parseAll()
        if (value.isNaN() || value.isInfinite()) throw CalcException("Math error")
        return value
    }

    /** At most 12 significant digits, so 0.1 + 0.2 shows 0.3. */
    fun format(value: Double): String {
        if (value == 0.0) return "0"
        val rounded = BigDecimal(value).round(MathContext(12)).stripTrailingZeros()
        val size = abs(value)
        return if (size >= 1e15 || size < 1e-6) rounded.toString() else rounded.toPlainString()
    }

    private class Parser(source: String, private val degrees: Boolean) {
        private val s: String = normalizeDigits(source)
            .replace('×', '*').replace('÷', '/').replace('−', '-').replace('–', '-')
            .replace("π", "pi").replace("√", "sqrt")
        private var i = 0

        private fun skip() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun peek(): Char {
            skip()
            return if (i < s.length) s[i] else '\u0000'
        }

        private fun wordAhead(w: String): Boolean {
            skip()
            if (!s.startsWith(w, i)) return false
            val end = i + w.length
            return end >= s.length || !s[end].isLetter()
        }

        fun parseAll(): Double {
            if (s.isBlank()) throw CalcException("Type an expression")
            val v = parseExpr()
            skip()
            if (i < s.length) throw CalcException("Unexpected '${s[i]}'")
            return v
        }

        private fun parseExpr(): Double {
            var v = parseTerm()
            while (true) {
                val c = peek()
                if (c == '+') {
                    i++
                    v += parseTerm()
                } else if (c == '-') {
                    i++
                    v -= parseTerm()
                } else {
                    return v
                }
            }
        }

        private fun parseTerm(): Double {
            var v = parseUnary()
            while (true) {
                val c = peek()
                if (c == '*') {
                    i++
                    v *= parseUnary()
                } else if (c == '/') {
                    i++
                    val d = parseUnary()
                    if (d == 0.0) throw CalcException("Cannot divide by zero")
                    v /= d
                } else if (wordAhead("mod")) {
                    i += 3
                    val d = parseUnary()
                    if (d == 0.0) throw CalcException("Cannot divide by zero")
                    v %= d
                } else if (c == '(' || c.isLetter()) {
                    v *= parseUnary() // implicit multiplication: 2pi, 3(4+5), 2sin(30)
                } else {
                    return v
                }
            }
        }

        private fun parseUnary(): Double {
            val c = peek()
            if (c == '-') {
                i++
                return -parseUnary()
            }
            if (c == '+') {
                i++
                return parseUnary()
            }
            return parsePower()
        }

        private fun parsePower(): Double {
            val base = parsePostfix()
            if (peek() == '^') {
                i++
                val exponent = parseUnary() // right associative: 2^3^2 = 2^9
                return base.pow(exponent)
            }
            return base
        }

        private fun parsePostfix(): Double {
            var v = parsePrimary()
            while (true) {
                val c = peek()
                if (c == '!') {
                    i++
                    v = factorial(v)
                } else if (c == '%') {
                    i++
                    v /= 100.0
                } else {
                    return v
                }
            }
        }

        private fun parsePrimary(): Double {
            val c = peek()
            if (c == '(') {
                i++
                val v = parseExpr()
                if (peek() != ')') throw CalcException("Missing )")
                i++
                return v
            }
            if (c.isDigit() || c == '.') return parseNumber()
            if (c.isLetter()) {
                val start = i
                while (i < s.length && (s[i].isLetter() || s[i].isDigit())) i++
                val name = s.substring(start, i).lowercase(Locale.ROOT)
                if (name == "pi") return PI
                if (name == "e") return Math.E
                if (peek() != '(') throw CalcException("Unknown '$name' (functions need brackets, e.g. sin(30))")
                i++
                val arg = parseExpr()
                if (peek() != ')') throw CalcException("Missing )")
                i++
                return call(name, arg)
            }
            if (c == '\u0000') throw CalcException("Expression is incomplete")
            throw CalcException("Unexpected '$c'")
        }

        private fun parseNumber(): Double {
            val start = i
            var seenDot = false
            while (i < s.length && (s[i].isDigit() || (s[i] == '.' && !seenDot))) {
                if (s[i] == '.') seenDot = true
                i++
            }
            val text = s.substring(start, i)
            return text.toDoubleOrNull() ?: throw CalcException("Bad number '$text'")
        }

        private fun toRad(x: Double): Double = if (degrees) Math.toRadians(x) else x
        private fun fromRad(x: Double): Double = if (degrees) Math.toDegrees(x) else x
        private fun clean(x: Double): Double = if (abs(x) < 1e-12) 0.0 else x

        private fun call(name: String, x: Double): Double {
            return when (name) {
                "sin" -> clean(sin(toRad(x)))
                "cos" -> clean(cos(toRad(x)))
                "tan" -> {
                    val c = cos(toRad(x))
                    if (abs(c) < 1e-12) throw CalcException("tan is undefined for this angle")
                    clean(sin(toRad(x)) / c)
                }
                "asin" -> {
                    if (x < -1.0 || x > 1.0) throw CalcException("asin needs a value from -1 to 1")
                    fromRad(asin(x))
                }
                "acos" -> {
                    if (x < -1.0 || x > 1.0) throw CalcException("acos needs a value from -1 to 1")
                    fromRad(acos(x))
                }
                "atan" -> fromRad(atan(x))
                "sinh" -> sinh(x)
                "cosh" -> cosh(x)
                "tanh" -> tanh(x)
                "ln" -> {
                    if (x <= 0.0) throw CalcException("ln needs a positive number")
                    ln(x)
                }
                "log", "log10" -> {
                    if (x <= 0.0) throw CalcException("log needs a positive number")
                    log10(x)
                }
                "log2" -> {
                    if (x <= 0.0) throw CalcException("log2 needs a positive number")
                    log2(x)
                }
                "sqrt" -> {
                    if (x < 0.0) throw CalcException("Square root of a negative number")
                    sqrt(x)
                }
                "cbrt" -> cbrt(x)
                "abs" -> abs(x)
                "exp" -> exp(x)
                "floor" -> floor(x)
                "ceil" -> ceil(x)
                "round" -> floor(x + 0.5)
                "fact" -> factorial(x)
                else -> throw CalcException("Unknown function '$name'")
            }
        }

        private fun factorial(x: Double): Double {
            if (x < 0.0 || x != floor(x)) throw CalcException("Factorial needs a whole number 0 or more")
            if (x > 170.0) throw CalcException("Factorial is too large")
            var r = 1.0
            var k = 2
            while (k <= x.toInt()) {
                r *= k
                k++
            }
            return r
        }
    }
}

// =====================================================================================
// Money
// =====================================================================================
class EmiRow(val month: Int, val interest: Double, val principal: Double, val balance: Double)

class GstResult(val base: Double, val gst: Double, val total: Double)

object Finance {

    /** Indian digit grouping: 12,34,567.50 */
    fun inr(value: Double): String {
        val negative = value < 0
        val text = String.format(Locale.US, "%.2f", abs(value))
        val whole = text.substringBefore('.')
        val frac = text.substringAfter('.')
        val grouped = if (whole.length <= 3) whole else {
            val last3 = whole.takeLast(3)
            var rest = whole.dropLast(3)
            val parts = ArrayList<String>()
            while (rest.length > 2) {
                parts.add(0, rest.takeLast(2))
                rest = rest.dropLast(2)
            }
            if (rest.isNotEmpty()) parts.add(0, rest)
            parts.joinToString(",") + "," + last3
        }
        return (if (negative) "-" else "") + grouped + "." + frac
    }

    fun emi(principal: Double, annualPercent: Double, months: Int): Double {
        if (principal <= 0.0 || months <= 0) throw CalcException("Enter the loan amount and the number of months")
        val r = annualPercent / 1200.0
        if (r == 0.0) return principal / months
        val growth = (1 + r).pow(months)
        return principal * r * growth / (growth - 1)
    }

    fun schedule(principal: Double, annualPercent: Double, months: Int, maxRows: Int): List<EmiRow> {
        val payment = emi(principal, annualPercent, months)
        val r = annualPercent / 1200.0
        var balance = principal
        val rows = ArrayList<EmiRow>()
        val count = minOf(months, maxRows)
        for (m in 1..count) {
            val interest = balance * r
            val principalPart = payment - interest
            balance = maxOf(0.0, balance - principalPart)
            rows.add(EmiRow(m, interest, principalPart, balance))
        }
        return rows
    }

    /** [inclusive] = the amount already contains GST (so GST is taken out of it). */
    fun gst(amount: Double, ratePercent: Double, inclusive: Boolean): GstResult {
        return if (inclusive) {
            val base = amount / (1 + ratePercent / 100.0)
            GstResult(base, amount - base, amount)
        } else {
            val tax = amount * ratePercent / 100.0
            GstResult(amount, tax, amount + tax)
        }
    }

    fun gradeFor(percent: Double, passPercent: Double): String = when {
        percent >= 90 -> "A+"
        percent >= 80 -> "A"
        percent >= 70 -> "B+"
        percent >= 60 -> "B"
        percent >= 50 -> "C+"
        percent >= 40 -> "C"
        percent >= passPercent -> "D"
        else -> "Fail"
    }

    fun divisionFor(percent: Double, passPercent: Double): String = when {
        percent >= 60 -> "First division"
        percent >= 45 -> "Second division"
        percent >= passPercent -> "Third division"
        else -> "Not passed"
    }
}

// =====================================================================================
// Units
// =====================================================================================
class UnitDef(val name: String, val factor: Double)

class UnitCategory(val name: String, val units: List<UnitDef>, val note: String = "")

object Units {

    private const val SQFT = 0.09290304

    val categories: List<UnitCategory> = listOf(
        UnitCategory(
            "Length",
            listOf(
                UnitDef("millimetre (mm)", 0.001), UnitDef("centimetre (cm)", 0.01), UnitDef("metre (m)", 1.0),
                UnitDef("kilometre (km)", 1000.0), UnitDef("inch", 0.0254), UnitDef("foot", 0.3048),
                UnitDef("yard", 0.9144), UnitDef("mile", 1609.344), UnitDef("nautical mile", 1852.0),
                UnitDef("haat / cubit (হাত)", 0.4572)
            ),
            "1 haat is taken as 18 inches."
        ),
        UnitCategory(
            "Weight",
            listOf(
                UnitDef("milligram (mg)", 0.000001), UnitDef("gram (g)", 0.001), UnitDef("kilogram (kg)", 1.0),
                UnitDef("quintal", 100.0), UnitDef("tonne", 1000.0), UnitDef("ounce (oz)", 0.028349523125),
                UnitDef("pound (lb)", 0.45359237), UnitDef("tola (ভরি)", 0.011663804),
                UnitDef("seer (সের)", 0.933105), UnitDef("maund (মণ)", 37.3242)
            ),
            "Tola, seer and maund are the traditional Indian values (1 tola = 11.664 g, 1 maund = 40 seer)."
        ),
        UnitCategory(
            "Area",
            listOf(
                UnitDef("square cm", 0.0001), UnitDef("square metre", 1.0), UnitDef("square km", 1_000_000.0),
                UnitDef("square inch", 0.00064516), UnitDef("square foot", SQFT), UnitDef("square yard", 9 * SQFT),
                UnitDef("acre", 4046.8564224), UnitDef("hectare", 10_000.0),
                UnitDef("decimal / shatak (শতক)", 40.468564224),
                UnitDef("katha (কাঠা, WB)", 720 * SQFT), UnitDef("bigha (বিঘা, WB)", 14400 * SQFT)
            ),
            "Katha and bigha differ by state and district. Here: West Bengal, 1 katha = 720 sq ft and 1 bigha = 20 katha. 1 decimal = 1/100 acre."
        ),
        UnitCategory(
            "Volume",
            listOf(
                UnitDef("millilitre (ml)", 0.001), UnitDef("litre (L)", 1.0), UnitDef("cubic metre", 1000.0),
                UnitDef("teaspoon (US)", 0.00492892159375), UnitDef("tablespoon (US)", 0.01478676478125),
                UnitDef("fluid ounce (US)", 0.0295735295625), UnitDef("cup (US)", 0.2365882365),
                UnitDef("pint (US)", 0.473176473), UnitDef("quart (US)", 0.946352946),
                UnitDef("gallon (US)", 3.785411784), UnitDef("gallon (UK)", 4.54609)
            )
        ),
        UnitCategory(
            "Temperature",
            listOf(UnitDef("°C", 1.0), UnitDef("°F", 1.0), UnitDef("K", 1.0))
        ),
        UnitCategory(
            "Speed",
            listOf(
                UnitDef("metre/second", 1.0), UnitDef("km/hour", 1.0 / 3.6), UnitDef("mile/hour", 0.44704),
                UnitDef("knot", 1852.0 / 3600.0), UnitDef("foot/second", 0.3048)
            )
        ),
        UnitCategory(
            "Data",
            listOf(
                UnitDef("bit", 0.125), UnitDef("byte (B)", 1.0), UnitDef("kilobyte (KB)", 1024.0),
                UnitDef("megabyte (MB)", 1024.0 * 1024.0), UnitDef("gigabyte (GB)", 1024.0 * 1024.0 * 1024.0),
                UnitDef("terabyte (TB)", 1024.0 * 1024.0 * 1024.0 * 1024.0)
            ),
            "1 KB = 1024 bytes."
        ),
        UnitCategory(
            "Time",
            listOf(
                UnitDef("millisecond", 0.001), UnitDef("second", 1.0), UnitDef("minute", 60.0),
                UnitDef("hour", 3600.0), UnitDef("day", 86400.0), UnitDef("week", 604800.0),
                UnitDef("year (365 days)", 31_536_000.0)
            )
        ),
        UnitCategory(
            "Angle",
            listOf(UnitDef("degree", 1.0), UnitDef("radian", 180.0 / PI), UnitDef("gradian", 0.9))
        )
    )

    fun convert(category: UnitCategory, from: UnitDef, to: UnitDef, value: Double): Double {
        if (category.name == "Temperature") {
            val celsius = when (from.name) {
                "°C" -> value
                "°F" -> (value - 32.0) * 5.0 / 9.0
                else -> value - 273.15
            }
            return when (to.name) {
                "°C" -> celsius
                "°F" -> celsius * 9.0 / 5.0 + 32.0
                else -> celsius + 273.15
            }
        }
        return value * from.factor / to.factor
    }
}

// =====================================================================================
// Number to words: Indian (lakh / crore), International (million / billion) and Bengali.
// =====================================================================================
class Amount(val whole: Long, val paise: Int)

object NumberWords {

    private val ONES = listOf(
        "Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
        "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
    )
    private val TENS = listOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

    private val BN = listOf(
        "শূন্য", "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়",
        "দশ", "এগারো", "বারো", "তেরো", "চৌদ্দ", "পনেরো", "ষোলো", "সতেরো", "আঠারো", "উনিশ",
        "বিশ", "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আটাশ", "ঊনত্রিশ",
        "ত্রিশ", "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "ঊনচল্লিশ",
        "চল্লিশ", "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "ঊনপঞ্চাশ",
        "পঞ্চাশ", "একান্ন", "বাহান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "ঊনষাট",
        "ষাট", "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি", "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "ঊনসত্তর",
        "সত্তর", "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর", "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "ঊনআশি",
        "আশি", "একাশি", "বিরাশি", "তিরাশি", "চুরাশি", "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "ঊননব্বই",
        "নব্বই", "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই", "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই"
    )

    const val MAX_VALUE = 999_999_999_999L

    private fun below100(n: Int): String =
        if (n < 20) ONES[n] else TENS[n / 10] + (if (n % 10 != 0) " " + ONES[n % 10] else "")

    /** n in 1..999 */
    private fun below1000(n: Int): String {
        val parts = ArrayList<String>()
        if (n / 100 > 0) parts.add(ONES[n / 100] + " Hundred")
        if (n % 100 > 0) parts.add(below100(n % 100))
        return parts.joinToString(" ")
    }

    /** x in 1..99999 */
    private fun below100000(x: Int): String {
        val parts = ArrayList<String>()
        if (x / 1000 > 0) parts.add(below100(x / 1000) + " Thousand")
        if (x % 1000 > 0) parts.add(below1000(x % 1000))
        return parts.joinToString(" ")
    }

    fun indian(n: Long): String {
        if (n !in 0..MAX_VALUE) throw CalcException("Use a number from 0 to 999,999,999,999")
        if (n == 0L) return "Zero"
        val crore = (n / 10_000_000L).toInt()
        var rest = n % 10_000_000L
        val lakh = (rest / 100_000L).toInt()
        rest %= 100_000L
        val thousand = (rest / 1000L).toInt()
        rest %= 1000L
        val parts = ArrayList<String>()
        if (crore > 0) parts.add(below100000(crore) + " Crore")
        if (lakh > 0) parts.add(below100(lakh) + " Lakh")
        if (thousand > 0) parts.add(below100(thousand) + " Thousand")
        if (rest > 0) parts.add(below1000(rest.toInt()))
        return parts.joinToString(" ")
    }

    fun international(n: Long): String {
        if (n !in 0..MAX_VALUE) throw CalcException("Use a number from 0 to 999,999,999,999")
        if (n == 0L) return "Zero"
        val billion = (n / 1_000_000_000L).toInt()
        val million = ((n / 1_000_000L) % 1000L).toInt()
        val thousand = ((n / 1000L) % 1000L).toInt()
        val rest = (n % 1000L).toInt()
        val parts = ArrayList<String>()
        if (billion > 0) parts.add(below1000(billion) + " Billion")
        if (million > 0) parts.add(below1000(million) + " Million")
        if (thousand > 0) parts.add(below1000(thousand) + " Thousand")
        if (rest > 0) parts.add(below1000(rest))
        return parts.joinToString(" ")
    }

    private fun bnBelow1000(n: Int): String {
        val parts = ArrayList<String>()
        if (n / 100 > 0) parts.add(BN[n / 100] + "শো")
        if (n % 100 > 0) parts.add(BN[n % 100])
        return parts.joinToString(" ")
    }

    private fun bnBelow100000(x: Int): String {
        val parts = ArrayList<String>()
        if (x / 1000 > 0) parts.add(BN[x / 1000] + " হাজার")
        if (x % 1000 > 0) parts.add(bnBelow1000(x % 1000))
        return parts.joinToString(" ")
    }

    fun bengali(n: Long): String {
        if (n !in 0..MAX_VALUE) throw CalcException("Use a number from 0 to 999,999,999,999")
        if (n == 0L) return BN[0]
        val crore = (n / 10_000_000L).toInt()
        var rest = n % 10_000_000L
        val lakh = (rest / 100_000L).toInt()
        rest %= 100_000L
        val thousand = (rest / 1000L).toInt()
        rest %= 1000L
        val parts = ArrayList<String>()
        if (crore > 0) parts.add(bnBelow100000(crore) + " কোটি")
        if (lakh > 0) parts.add(BN[lakh] + " লক্ষ")
        if (thousand > 0) parts.add(BN[thousand] + " হাজার")
        if (rest > 0) parts.add(bnBelow1000(rest.toInt()))
        return parts.joinToString(" ")
    }

    /** "12,34,567.5" → 1234567 rupees and 50 paise. Null when the text is not a valid amount. */
    fun parseAmount(text: String): Amount? {
        val t = normalizeDigits(text).replace(",", "").replace(" ", "")
        if (!Regex("^\\d{1,12}(\\.\\d{1,2})?$").matches(t)) return null
        val whole = t.substringBefore('.').toLong()
        val paise = if (t.contains('.')) t.substringAfter('.').padEnd(2, '0').toInt() else 0
        return Amount(whole, paise)
    }

    fun rupeesEnglish(a: Amount, indian: Boolean): String {
        val words = if (indian) indian(a.whole) else international(a.whole)
        val head = "Rupees $words"
        return if (a.paise > 0) "$head and ${below100(a.paise)} Paise Only" else "$head Only"
    }

    fun takaBengali(a: Amount): String {
        val head = bengali(a.whole) + " টাকা"
        return if (a.paise > 0) "$head ${BN[a.paise]} পয়সা মাত্র" else "$head মাত্র"
    }
}

// =====================================================================================
// Text statistics and clean-up
// =====================================================================================
class TextStats(
    val characters: Int,
    val charactersNoSpaces: Int,
    val words: Int,
    val lines: Int,
    val sentences: Int,
    val paragraphs: Int,
    val readingMinutes: Double
)

object TextTools {

    fun stats(text: String): TextStats {
        val words = text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        return TextStats(
            characters = text.length,
            charactersNoSpaces = text.count { !it.isWhitespace() },
            words = words,
            lines = if (text.isEmpty()) 0 else text.lines().size,
            sentences = text.split(Regex("[.!?।]+")).count { it.isNotBlank() },
            paragraphs = text.split(Regex("\\n\\s*\\n")).count { it.isNotBlank() },
            readingMinutes = words / 200.0
        )
    }

    fun titleCase(text: String): String =
        Regex("(^|\\s)(\\p{L})").replace(text.lowercase(Locale.getDefault())) { m ->
            m.groupValues[1] + m.groupValues[2].uppercase(Locale.getDefault())
        }

    fun sentenceCase(text: String): String =
        Regex("(^|[.!?]\\s+)(\\p{L})").replace(text.lowercase(Locale.getDefault())) { m ->
            m.groupValues[1] + m.groupValues[2].uppercase(Locale.getDefault())
        }

    fun toggleCase(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch.isUpperCase()) sb.append(ch.lowercaseChar()) else sb.append(ch.uppercaseChar())
        }
        return sb.toString()
    }

    fun collapseSpaces(text: String): String =
        text.lines().joinToString("\n") { it.trim().replace(Regex("[ \\t]+"), " ") }

    fun removeBlankLines(text: String): String = text.lines().filter { it.isNotBlank() }.joinToString("\n")

    fun joinLines(text: String): String = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

    fun removeDuplicateLines(text: String): String = text.lines().distinct().joinToString("\n")

    fun sortLines(text: String): String = text.lines().filter { it.isNotBlank() }.sortedBy { it.lowercase(Locale.getDefault()) }.joinToString("\n")
}
