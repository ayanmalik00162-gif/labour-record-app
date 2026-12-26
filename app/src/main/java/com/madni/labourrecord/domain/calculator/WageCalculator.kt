package com.madni.labourrecord.domain.calculator

import com.madni.labourrecord.domain.model.OvertimeInputMode
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Exact integer / BigDecimal wage & overtime calculation engine.
 *
 * Units:
 * - Currency: paisa (1 PKR = 100 paisa) as Long
 * - Working days: scaled by 1000 (1.0 day = 1000L, 0.5 day = 500L)
 * - Time / hours: minutes (8 hours = 480L, 1.5 hours = 90L)
 * - Overtime multiplier: scaled by 100 / basis points (1.0x = 100L, 1.5x = 150L, 2.0x = 200L)
 *
 * All divisions are performed ONCE using BigDecimal with RoundingMode.HALF_UP
 * to eliminate IEEE-754 floating-point rounding errors.
 */
object WageCalculator {

    const val PAISA_PER_RUPEE = 100L
    const val DAYS_SCALE = 1000L
    const val MINUTES_PER_HOUR = 60L
    const val MULTIPLIER_SCALE = 100L

    data class AttendanceCalculationResult(
        val daysScaled: Long,
        val dailyWagePaisaSnapshot: Long,
        val standardHoursMinutesSnapshot: Long,
        val regularMinutes: Long,
        val overtimeMinutes: Long,
        val hourlyRatePaisaSnapshot: Long,
        val overtimeMultiplierBpsSnapshot: Long,
        val regularWagePaisa: Long,
        val overtimeWagePaisa: Long,
        val totalEarningsPaisa: Long
    )

    /**
     * Converts a decimal rupee string (e.g. "2000", "1250.50") to exact paisa.
     * Returns null if blank or invalid or negative.
     */
    fun parseRupeesToPaisa(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal.valueOf(PAISA_PER_RUPEE))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts a decimal days string (e.g. "1", "0.5", "1.25", "5") to scaled Long (×1000).
     */
    fun parseDaysToScaled(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal.valueOf(DAYS_SCALE))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts a decimal hours string (e.g. "8", "2", "1.5", "10.25") to exact minutes.
     */
    fun parseHoursToMinutes(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal.valueOf(MINUTES_PER_HOUR))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts a decimal overtime multiplier string (e.g. "1", "1.5", "2", "1.75") to scaled Long (×100).
     */
    fun parseMultiplierToBps(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal.valueOf(MULTIPLIER_SCALE))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Computes exact hourly rate snapshot in paisa:
     * Hourly Rate = Daily Wage / Standard Working Hours
     *             = (dailyWagePaisa * 60) / standardHoursMinutes
     */
    fun computeHourlyRatePaisa(dailyWagePaisa: Long, standardHoursMinutes: Long): Long {
        require(dailyWagePaisa >= 0L) { "Daily wage cannot be negative" }
        require(standardHoursMinutes > 0L) { "Standard working hours must be positive" }
        val numerator = BigDecimal.valueOf(dailyWagePaisa)
            .multiply(BigDecimal.valueOf(MINUTES_PER_HOUR))
        return numerator
            .divide(BigDecimal.valueOf(standardHoursMinutes), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Computes regular wage from exact daily wage snapshot and days worked (scaled ×1000).
     */
    fun computeRegularWagePaisa(dailyWagePaisa: Long, daysScaled: Long): Long {
        require(dailyWagePaisa >= 0L) { "Daily wage cannot be negative" }
        require(daysScaled >= 0L) { "Working days cannot be negative" }
        return BigDecimal.valueOf(dailyWagePaisa)
            .multiply(BigDecimal.valueOf(daysScaled))
            .divide(BigDecimal.valueOf(DAYS_SCALE), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Computes overtime payment WITHOUT intermediate rounding loss:
     * OT = (dailyWagePaisa * overtimeMinutes * multiplierBps) / (standardHoursMinutes * 100)
     */
    fun computeOvertimeWagePaisa(
        dailyWagePaisa: Long,
        standardHoursMinutes: Long,
        overtimeMinutes: Long,
        overtimeMultiplierBps: Long
    ): Long {
        require(dailyWagePaisa >= 0L) { "Daily wage cannot be negative" }
        require(standardHoursMinutes > 0L) { "Standard working hours must be positive" }
        require(overtimeMinutes >= 0L) { "Overtime minutes cannot be negative" }
        require(overtimeMultiplierBps >= 0L) { "Multiplier cannot be negative" }
        if (overtimeMinutes == 0L || dailyWagePaisa == 0L || overtimeMultiplierBps == 0L) return 0L

        val numerator = BigDecimal.valueOf(dailyWagePaisa)
            .multiply(BigDecimal.valueOf(overtimeMinutes))
            .multiply(BigDecimal.valueOf(overtimeMultiplierBps))
        val denominator = BigDecimal.valueOf(standardHoursMinutes)
            .multiply(BigDecimal.valueOf(MULTIPLIER_SCALE))
        return numerator
            .divide(denominator, 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Full attendance calculation guaranteeing regular hours and overtime are strictly separated
     * and never double-counted.
     *
     * - When inputMode == ADDITIONAL_OVERTIME:
     *   regularDays = daysScaled
     *   regularMinutes = round(standardHoursMinutes * daysScaled / 1000)
     *   overtimeMinutes = extraOrActualMinutes (additional hours on top of regular day)
     *
     * - When inputMode == ACTUAL_TOTAL_HOURS:
     *   standardQuota = round(standardHoursMinutes * max(1.0, days) ... )
     *   Wait: for a single day (daysScaled == 1000), if worker worked 10 total hours and standard is 8:
     *   regularMinutes = min(10h, 8h) = 8h, overtimeMinutes = max(0, 10h - 8h) = 2h.
     *   For a half day (daysScaled == 500), expected standard is 4h; if worker worked 6 total hours:
     *   regularMinutes = 4h, overtimeMinutes = 2h.
     *   If worker worked 0 total hours on actual mode with days > 0, no overtime is added.
     */
    fun calculateAttendance(
        dailyWagePaisa: Long,
        standardHoursMinutes: Long,
        daysScaled: Long,
        overtimeInputMode: OvertimeInputMode,
        extraOrActualMinutes: Long,
        overtimeMultiplierBps: Long
    ): AttendanceCalculationResult {
        require(dailyWagePaisa >= 0L) { "Daily wage cannot be negative" }
        require(standardHoursMinutes > 0L) { "Standard working hours must be positive" }
        require(daysScaled >= 0L) { "Days worked cannot be negative" }
        require(extraOrActualMinutes >= 0L) { "Hours cannot be negative" }
        require(overtimeMultiplierBps >= 0L) { "Overtime multiplier cannot be negative" }

        val hourlyRatePaisa = computeHourlyRatePaisa(dailyWagePaisa, standardHoursMinutes)

        val expectedRegularMinutes = BigDecimal.valueOf(standardHoursMinutes)
            .multiply(BigDecimal.valueOf(daysScaled))
            .divide(BigDecimal.valueOf(DAYS_SCALE), 0, RoundingMode.HALF_UP)
            .longValueExact()

        val actualRegularMinutes: Long
        val overtimeMinutes: Long
        val effectiveDaysScaled: Long

        when (overtimeInputMode) {
            OvertimeInputMode.ADDITIONAL_OVERTIME -> {
                effectiveDaysScaled = daysScaled
                actualRegularMinutes = expectedRegularMinutes
                overtimeMinutes = extraOrActualMinutes
            }

            OvertimeInputMode.ACTUAL_TOTAL_HOURS -> {
                if (extraOrActualMinutes == 0L) {
                    effectiveDaysScaled = daysScaled
                    actualRegularMinutes = expectedRegularMinutes
                    overtimeMinutes = 0L
                } else {
                    // For ACTUAL_TOTAL_HOURS: cap regular hours at expectedRegularMinutes (e.g. 8h for 1 day, 4h for 0.5 day)
                    // and count only excess hours above regular threshold as overtime.
                    val baseQuota = if (expectedRegularMinutes > 0L) expectedRegularMinutes else standardHoursMinutes
                    if (extraOrActualMinutes >= baseQuota) {
                        effectiveDaysScaled = if (daysScaled > 0L) daysScaled else DAYS_SCALE
                        actualRegularMinutes = baseQuota
                        overtimeMinutes = extraOrActualMinutes - baseQuota
                    } else {
                        // Worker worked fewer than full day threshold: compute proportional day fraction, 0 OT
                        effectiveDaysScaled = BigDecimal.valueOf(extraOrActualMinutes)
                            .multiply(BigDecimal.valueOf(DAYS_SCALE))
                            .divide(BigDecimal.valueOf(standardHoursMinutes), 0, RoundingMode.HALF_UP)
                            .longValueExact()
                        actualRegularMinutes = extraOrActualMinutes
                        overtimeMinutes = 0L
                    }
                }
            }
        }

        val regularWagePaisa = computeRegularWagePaisa(dailyWagePaisa, effectiveDaysScaled)
        val overtimeWagePaisa = computeOvertimeWagePaisa(
            dailyWagePaisa = dailyWagePaisa,
            standardHoursMinutes = standardHoursMinutes,
            overtimeMinutes = overtimeMinutes,
            overtimeMultiplierBps = overtimeMultiplierBps
        )
        val totalPaisa = regularWagePaisa + overtimeWagePaisa

        return AttendanceCalculationResult(
            daysScaled = effectiveDaysScaled,
            dailyWagePaisaSnapshot = dailyWagePaisa,
            standardHoursMinutesSnapshot = standardHoursMinutes,
            regularMinutes = actualRegularMinutes,
            overtimeMinutes = overtimeMinutes,
            hourlyRatePaisaSnapshot = hourlyRatePaisa,
            overtimeMultiplierBpsSnapshot = overtimeMultiplierBps,
            regularWagePaisa = regularWagePaisa,
            overtimeWagePaisa = overtimeWagePaisa,
            totalEarningsPaisa = totalPaisa
        )
    }

    /**
     * Exact remaining balance = totalEarned - totalPaid.
     * Can be negative if worker has an advance payment exceeding current earnings.
     */
    fun computeRemainingBalancePaisa(totalEarnedPaisa: Long, totalPaidPaisa: Long): Long =
        totalEarnedPaisa - totalPaidPaisa
}
