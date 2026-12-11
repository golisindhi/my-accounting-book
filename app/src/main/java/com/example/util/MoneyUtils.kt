package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object MoneyUtils {
    fun parseToPaise(input: String): Long {
        val cleaned = input.trim().replace(",", "").replace("₹", "").replace(" ", "")
        if (cleaned.isEmpty()) return 0L
        val value = cleaned.toDoubleOrNull() ?: return 0L
        return (value * 100.0).roundToLong()
    }

    fun paiseToEditableString(paise: Long): String {
        if (paise == 0L) return ""
        val rupees = paise / 100.0
        return if (paise % 100L == 0L) {
            (paise / 100L).toString()
        } else {
            String.format(Locale.US, "%.2f", rupees)
        }
    }

    fun formatPaise(paise: Long, currencySymbol: String = "₹", showSign: Boolean = false): String {
        val isNegative = paise < 0
        val absPaise = abs(paise)
        val whole = absPaise / 100L
        val fraction = absPaise % 100L
        val formattedWhole = formatIndianNumber(whole)
        val sign = when {
            isNegative -> "-"
            showSign && paise > 0 -> "+"
            else -> ""
        }
        return "$sign$currencySymbol$formattedWhole.${fraction.toString().padStart(2, '0')}"
    }

    fun formatPlainNumber(paise: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("0.00", symbols)
        return df.format(paise / 100.0)
    }

    private fun formatIndianNumber(number: Long): String {
        val str = number.toString()
        if (str.length <= 3) return str
        val lastThree = str.substring(str.length - 3)
        val rest = str.substring(0, str.length - 3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().toString() + "," + lastThree
    }

    fun formatDate(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        return sdf.format(Date(epochMillis))
    }

    fun formatDateShort(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
        return sdf.format(Date(epochMillis))
    }

    fun formatDateTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(epochMillis))
    }

    fun parseDate(dateStr: String): Long? {
        val trimmed = dateStr.trim()
        val patterns = listOf(
            "dd/MM/yyyy",
            "dd-MM-yyyy",
            "d/M/yyyy",
            "d-M-yyyy",
            "dd/MM/yy",
            "dd-MM-yy",
            "yyyy-MM-dd",
            "dd MMM yyyy"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
                val parsed = sdf.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }
}
