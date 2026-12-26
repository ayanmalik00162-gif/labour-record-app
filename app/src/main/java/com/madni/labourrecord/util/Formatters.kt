package com.madni.labourrecord.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object Formatters {

    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val displayDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

    private val integerCurrencyFormat: DecimalFormat
        get() = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.ENGLISH))

    private val decimalCurrencyFormat: DecimalFormat
        get() = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.ENGLISH))

    fun todayIso(): String = LocalDate.now().format(isoDateFormatter)

    fun formatIsoDate(date: LocalDate): String = date.format(isoDateFormatter)

    fun parseIsoDate(dateStr: String): LocalDate =
        try {
            LocalDate.parse(dateStr, isoDateFormatter)
        } catch (_: Exception) {
            LocalDate.now()
        }

    fun formatDisplayDate(isoDate: String): String =
        try {
            LocalDate.parse(isoDate, isoDateFormatter).format(displayDateFormatter)
        } catch (_: Exception) {
            isoDate
        }

    fun formatTimestamp(millis: Long): String {
        val instant = java.time.Instant.ofEpochMilli(millis)
        val zdt = instant.atZone(java.time.ZoneId.systemDefault())
        return zdt.format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH))
    }

    /**
     * Formats paisa to exact PKR display string, e.g. "Rs. 2,000" or "Rs. 1,250.50".
     */
    fun formatCurrency(paisa: Long, symbol: String = "Rs."): String {
        val absPaisa = kotlin.math.abs(paisa)
        val sign = if (paisa < 0L) "-" else ""
        val rupees = absPaisa / 100L
        val remainder = absPaisa % 100L
        val formatted = if (remainder == 0L) {
            integerCurrencyFormat.format(rupees)
        } else {
            val bd = BigDecimal.valueOf(absPaisa).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
            DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.ENGLISH)).format(bd)
        }
        return "$sign$symbol $formatted"
    }

    /**
     * Formats paisa to plain numeric input string without symbol or commas, e.g. "2000" or "1250.50".
     */
    fun paisaToInputString(paisa: Long): String {
        val rupees = paisa / 100L
        val remainder = paisa % 100L
        return if (remainder == 0L) {
            rupees.toString()
        } else {
            BigDecimal.valueOf(paisa)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        }
    }

    /**
     * Formats scaled days (×1000), e.g. 1000 -> "1", 500 -> "0.5", 1250 -> "1.25".
     */
    fun formatDays(daysScaled: Long): String {
        val bd = BigDecimal.valueOf(daysScaled)
            .divide(BigDecimal.valueOf(1000), 3, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
    }

    /**
     * Formats minutes as decimal hours, e.g. 480 -> "8", 90 -> "1.5", 120 -> "2".
     */
    fun formatHours(minutes: Long): String {
        if (minutes == 0L) return "0"
        val bd = BigDecimal.valueOf(minutes)
            .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return bd.toPlainString()
    }

    /**
     * Formats minutes as human-readable hours with suffix, e.g. "2 hrs" or "1.5 hrs".
     */
    fun formatHoursLabel(minutes: Long, isUrdu: Boolean = false): String {
        val num = formatHours(minutes)
        return if (isUrdu) "$num گھنٹے" else "$num hrs"
    }

    /**
     * Formats basis-point multiplier (×100), e.g. 150 -> "1.5x", 100 -> "1x", 200 -> "2x".
     */
    fun formatMultiplier(bps: Long): String {
        val bd = BigDecimal.valueOf(bps)
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return "${bd.toPlainString()}x"
    }

    fun currentWeekRange(anchor: LocalDate = LocalDate.now()): Pair<String, String> {
        val start = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val end = start.plusDays(6)
        return formatIsoDate(start) to formatIsoDate(end)
    }

    fun monthRange(yearMonth: YearMonth = YearMonth.now()): Pair<String, String> {
        return formatIsoDate(yearMonth.atDay(1)) to formatIsoDate(yearMonth.atEndOfMonth())
    }

    fun yearRange(year: Int = LocalDate.now().year): Pair<String, String> {
        return formatIsoDate(LocalDate.of(year, 1, 1)) to formatIsoDate(LocalDate.of(year, 12, 31))
    }

    fun decimalHoursString(bpsOrScaled: Long, divisor: Long): String {
        return BigDecimal.valueOf(bpsOrScaled)
            .divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${decimalCurrencyFormat.format(bytes / 1024.0)} KB"
            else -> "${decimalCurrencyFormat.format(bytes / (1024.0 * 1024.0))} MB"
        }
    }
}

object SecurityUtils {

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String?, expectedHash: String?): Boolean {
        if (salt.isNullOrEmpty() || expectedHash.isNullOrEmpty()) return false
        return hashPin(pin, salt) == expectedHash
    }

    fun sha256Hex(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(content.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
