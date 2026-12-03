package com.myhisab.app.domain.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object MoneyAndDate {
    val DHAKA_ZONE: ZoneId = ZoneId.of("Asia/Dhaka")
    val DD_MM_YYYY: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH)
    val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

    private val BENGALI_DIGITS = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    fun normalizeMathInput(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in BENGALI_DIGITS -> sb.append(BENGALI_DIGITS[ch])
                '×', 'x', 'X' -> sb.append('*')
                '÷' -> sb.append('/')
                '৳', ',', ' ' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace("BDT", "", ignoreCase = true).trim()
    }

    /**
     * Evaluates either a plain number ("250.50", "১২৫০") or a full math expression ("120+80*2-10%").
     * Uses BigDecimal so 0.1+0.2=0.30 exactly with zero floating-point drift.
     * Supports +, -, *, x, ×, /, ÷, %, parentheses, and Bengali digits ০-৯.
     */
    fun parsePoisha(raw: String, allowZero: Boolean = false): Long {
        val cleaned = normalizeMathInput(raw)
        if (cleaned.isEmpty()) {
            throw IllegalArgumentException("Enter an amount.")
        }

        // Fast path for plain decimal number
        if (Regex("^\\d{1,11}(\\.\\d{1,2})?$").matches(cleaned)) {
            val bd = BigDecimal(cleaned)
            val poisha = bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
            if (!allowZero && poisha <= 0L) {
                throw IllegalArgumentException("Amount must be greater than zero.")
            }
            return poisha
        }

        val value = evaluateBigDecimal(cleaned)
        val poisha = value.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        if (poisha < 0L || (!allowZero && poisha <= 0L)) {
            throw IllegalArgumentException("Calculated amount must be greater than zero.")
        }
        return poisha
    }

    fun tryEvaluatePoisha(raw: String): Long? =
        runCatching { parsePoisha(raw, allowZero = false) }.getOrNull()

    fun tryEvaluatePoishaAllowZero(raw: String): Long? =
        runCatching { parsePoisha(raw, allowZero = true) }.getOrNull()

    private fun evaluateBigDecimal(expr: String): BigDecimal {
        if (!Regex("^[0-9.+\\-*/()%]+$").matches(expr)) {
            throw IllegalArgumentException("Enter a valid amount or math expression (e.g. 250+150*2).")
        }
        var pos = 0
        val mc = MathContext(16, RoundingMode.HALF_UP)
        val hundred = BigDecimal(100)

        fun peek(): Char? = if (pos < expr.length) expr[pos] else null

        fun parseNumber(): BigDecimal {
            val start = pos
            var dotCount = 0
            while (pos < expr.length && (expr[pos].isDigit() || expr[pos] == '.')) {
                if (expr[pos] == '.') dotCount++
                if (dotCount > 1) throw IllegalArgumentException("Invalid decimal in amount.")
                pos++
            }
            if (start == pos) throw IllegalArgumentException("Invalid expression.")
            val token = expr.substring(start, pos)
            if (token == ".") throw IllegalArgumentException("Invalid decimal in amount.")
            return BigDecimal(token)
        }

        lateinit var parseExpr: () -> BigDecimal

        // Returns (value, hadPercentSuffix)
        fun parseFactorWithPercent(): Pair<BigDecimal, Boolean> {
            val base = when (peek()) {
                '+' -> {
                    pos++
                    val (v, p) = parseFactorWithPercent()
                    return v to p
                }
                '-' -> {
                    pos++
                    val (v, p) = parseFactorWithPercent()
                    return v.negate() to p
                }
                '(' -> {
                    pos++
                    val v = parseExpr()
                    if (peek() != ')') throw IllegalArgumentException("Missing closing ')'.")
                    pos++
                    v
                }
                else -> parseNumber()
            }
            var hasPercent = false
            var current = base
            while (peek() == '%') {
                pos++
                hasPercent = true
                current = current.divide(hundred, 10, RoundingMode.HALF_UP)
            }
            return current to hasPercent
        }

        // Returns (value, isPurePercentTerm)
        fun parseTermWithPercent(): Pair<BigDecimal, Boolean> {
            val (firstVal, firstPct) = parseFactorWithPercent()
            var v = firstVal
            var isSoloPercent = firstPct
            while (true) {
                when (peek()) {
                    '*' -> {
                        pos++
                        val (rhs, _) = parseFactorWithPercent()
                        v = v.multiply(rhs, mc)
                        isSoloPercent = false
                    }
                    '/' -> {
                        pos++
                        val (rhs, _) = parseFactorWithPercent()
                        if (rhs.compareTo(BigDecimal.ZERO) == 0) {
                            throw IllegalArgumentException("Cannot divide by zero.")
                        }
                        v = v.divide(rhs, 10, RoundingMode.HALF_UP)
                        isSoloPercent = false
                    }
                    else -> return v to isSoloPercent
                }
            }
        }

        parseExpr = {
            var (v, _) = parseTermWithPercent()
            var cont = true
            while (cont) {
                when (peek()) {
                    '+' -> {
                        pos++
                        val (rhs, rhsIsPct) = parseTermWithPercent()
                        v = if (rhsIsPct) v.add(v.multiply(rhs, mc), mc) else v.add(rhs, mc)
                    }
                    '-' -> {
                        pos++
                        val (rhs, rhsIsPct) = parseTermWithPercent()
                        v = if (rhsIsPct) v.subtract(v.multiply(rhs, mc), mc) else v.subtract(rhs, mc)
                    }
                    else -> cont = false
                }
            }
            v
        }

        val result = parseExpr()
        if (pos != expr.length) throw IllegalArgumentException("Unexpected character in amount.")
        return result
    }

    fun formatPoisha(poisha: Long, showPlus: Boolean = false): String {
        val abs = kotlin.math.abs(poisha)
        val formatter = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val sign = when {
            poisha < 0L -> "-"
            showPlus && poisha > 0L -> "+"
            else -> ""
        }
        return "${sign}৳${formatter.format(abs / 100.0)}"
    }

    fun poishaToInputString(poisha: Long): String {
        val whole = poisha / 100L
        val rem = kotlin.math.abs(poisha % 100L)
        return String.format(Locale.ENGLISH, "%d.%02d", whole, rem)
    }

    fun poishaToCleanInputString(poisha: Long): String {
        val whole = poisha / 100L
        val rem = kotlin.math.abs(poisha % 100L)
        return if (rem == 0L) whole.toString() else String.format(Locale.ENGLISH, "%d.%02d", whole, rem)
    }

    fun todayDhaka(): LocalDate = LocalDate.now(DHAKA_ZONE)

    fun parseDateDdMmYyyy(input: String): LocalDate {
        return try {
            LocalDate.parse(input.trim(), DD_MM_YYYY)
        } catch (_: Exception) {
            throw IllegalArgumentException("Date must be in DD-MM-YYYY format.")
        }
    }

    fun formatDateDdMmYyyy(date: LocalDate): String = date.format(DD_MM_YYYY)

    fun formatMillisDdMmYyyy(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(DHAKA_ZONE).toLocalDate().format(DD_MM_YYYY)

    fun dateToStartMillis(date: LocalDate): Long =
        date.atStartOfDay(DHAKA_ZONE).toInstant().toEpochMilli()

    fun dateToEndMillis(date: LocalDate): Long =
        date.plusDays(1).atStartOfDay(DHAKA_ZONE).toInstant().toEpochMilli() - 1L

    fun millisToLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(DHAKA_ZONE).toLocalDate()

    fun monthRange(date: LocalDate): Pair<LocalDate, LocalDate> {
        val ym = YearMonth.from(date)
        return ym.atDay(1) to ym.atEndOfMonth()
    }

    fun weekRange(date: LocalDate): Pair<LocalDate, LocalDate> {
        val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return start to start.plusDays(6)
    }

    fun yearRange(date: LocalDate): Pair<LocalDate, LocalDate> =
        LocalDate.of(date.year, 1, 1) to LocalDate.of(date.year, 12, 31)
}
