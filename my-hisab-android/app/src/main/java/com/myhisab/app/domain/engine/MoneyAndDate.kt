package com.myhisab.app.domain.engine

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToLong

object MoneyAndDate {
    val DHAKA_ZONE: ZoneId = ZoneId.of("Asia/Dhaka")
    val DD_MM_YYYY: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH)
    val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

    /**
     * Evaluates either a plain number ("250.50") or a basic arithmetic expression ("120+80*2-30").
     * Supports +, -, *, x, ×, /, ÷ and parentheses. Returns poisha (Long) or throws IllegalArgumentException.
     */
    fun parsePoisha(raw: String, allowZero: Boolean = false): Long {
        val cleaned = raw.trim()
            .replace(",", "")
            .replace("×", "*")
            .replace("x", "*")
            .replace("X", "*")
            .replace("÷", "/")
            .replace(" ", "")

        if (cleaned.isEmpty()) {
            throw IllegalArgumentException("Enter an amount.")
        }

        // Fast path for plain decimal number
        if (Regex("^\\d{1,11}(\\.\\d{1,2})?$").matches(cleaned)) {
            val parts = cleaned.split(".")
            val whole = parts[0].toLong()
            val frac = (parts.getOrElse(1) { "" }).padEnd(2, '0').toLong()
            val poisha = Math.addExact(Math.multiplyExact(whole, 100L), frac)
            if (!allowZero && poisha <= 0L) {
                throw IllegalArgumentException("Amount must be greater than zero.")
            }
            return poisha
        }

        val value = evaluateExpression(cleaned)
        if (!value.isFinite()) {
            throw IllegalArgumentException("Invalid amount calculation.")
        }
        val poisha = (value * 100.0).roundToLong()
        if (poisha < 0L || (!allowZero && poisha <= 0L)) {
            throw IllegalArgumentException("Calculated amount must be greater than zero.")
        }
        return poisha
    }

    fun tryEvaluatePoisha(raw: String): Long? =
        runCatching { parsePoisha(raw, allowZero = false) }.getOrNull()

    private fun evaluateExpression(expr: String): Double {
        if (!Regex("^[0-9.+\\-*/()]+$").matches(expr)) {
            throw IllegalArgumentException("Enter a valid amount or math expression (e.g. 250+150*2).")
        }
        var pos = 0

        fun peek(): Char? = if (pos < expr.length) expr[pos] else null

        fun parseNumber(): Double {
            val start = pos
            var dotCount = 0
            while (pos < expr.length && (expr[pos].isDigit() || expr[pos] == '.')) {
                if (expr[pos] == '.') dotCount++
                if (dotCount > 1) throw IllegalArgumentException("Invalid decimal in amount.")
                pos++
            }
            if (start == pos) throw IllegalArgumentException("Invalid expression.")
            return expr.substring(start, pos).toDouble()
        }

        lateinit var parseExpr: () -> Double

        fun parseFactor(): Double {
            return when (peek()) {
                '+' -> {
                    pos++
                    parseFactor()
                }
                '-' -> {
                    pos++
                    -parseFactor()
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
        }

        fun parseTerm(): Double {
            var v = parseFactor()
            while (true) {
                when (peek()) {
                    '*' -> {
                        pos++
                        v *= parseFactor()
                    }
                    '/' -> {
                        pos++
                        val d = parseFactor()
                        if (d == 0.0) throw IllegalArgumentException("Cannot divide by zero.")
                        v /= d
                    }
                    else -> return v
                }
            }
        }

        parseExpr = {
            var v = parseTerm()
            var cont = true
            while (cont) {
                when (peek()) {
                    '+' -> {
                        pos++
                        v += parseTerm()
                    }
                    '-' -> {
                        pos++
                        v -= parseTerm()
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
