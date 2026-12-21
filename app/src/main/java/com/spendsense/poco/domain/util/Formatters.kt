package com.spendsense.poco.domain.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {

    /**
     * Formats INR amounts with Indian digit grouping (e.g. ₹1,24,500 or ₹499.50).
     */
    fun formatInr(amount: Double, showSign: Boolean = false, isCredit: Boolean = false): String {
        val safeAmount = if (amount.isFinite()) amount else 0.0
        val absVal = abs(safeAmount)
        val hasPaise = abs((absVal * 100).toLong() % 100) != 0L
        val whole = absVal.toLong()
        val groupedWhole = formatIndianInteger(whole)
        val formatted = if (hasPaise) {
            val paise = String.format(Locale.US, "%02d", Math.round((absVal - whole) * 100).coerceIn(0, 99))
            "₹$groupedWhole.$paise"
        } else {
            "₹$groupedWhole"
        }
        return when {
            showSign && isCredit -> "+$formatted"
            showSign && !isCredit -> "-$formatted"
            amount < 0 -> "-$formatted"
            else -> formatted
        }
    }

    private fun formatIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val pairs = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$pairs,$lastThree"
    }

    fun formatMonthLabel(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatShortMonth(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatDateGroupLabel(timestampMs: Long): String {
        val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            isSameDay(target, today) -> "Today"
            isSameDay(target, yesterday) -> "Yesterday"
            else -> SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(timestampMs))
        }
    }

    fun formatTime(timestampMs: Long): String {
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs))
    }

    fun formatDateTime(timestampMs: Long): String {
        return SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(timestampMs))
    }

    fun monthBounds(year: Int, monthZeroBased: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val end = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, 1)
        }.timeInMillis - 1L

        return start to end
    }

    fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
