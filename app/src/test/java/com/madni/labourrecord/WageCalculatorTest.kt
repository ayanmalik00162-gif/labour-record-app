package com.madni.labourrecord

import com.madni.labourrecord.domain.calculator.WageCalculator
import com.madni.labourrecord.domain.model.OvertimeInputMode
import com.madni.labourrecord.util.Formatters
import com.madni.labourrecord.util.SecurityUtils
import org.junit.Assert.*
import org.junit.Test

class WageCalculatorTest {

    @Test
    fun test1_mistryFiveDays_exactTenThousand() {
        // Mistry wage Rs. 2,000, 5 days -> Expected = Rs. 10,000
        val dailyWage = WageCalculator.parseRupeesToPaisa("2000")!!
        val days = WageCalculator.parseDaysToScaled("5")!!
        val result = WageCalculator.calculateAttendance(
            dailyWagePaisa = dailyWage,
            standardHoursMinutes = 480L,
            daysScaled = days,
            overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
            extraOrActualMinutes = 0L,
            overtimeMultiplierBps = 100L
        )
        assertEquals(1_000_000L, result.totalEarningsPaisa)
        assertEquals("Rs. 10,000", Formatters.formatCurrency(result.totalEarningsPaisa))
    }

    @Test
    fun test2_labourSixDays_exactSixThousand() {
        // Labour wage Rs. 1,000, 6 days -> Expected = Rs. 6,000
        val dailyWage = WageCalculator.parseRupeesToPaisa("1000")!!
        val days = WageCalculator.parseDaysToScaled("6")!!
        val result = WageCalculator.calculateAttendance(
            dailyWagePaisa = dailyWage,
            standardHoursMinutes = 480L,
            daysScaled = days,
            overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
            extraOrActualMinutes = 0L,
            overtimeMultiplierBps = 100L
        )
        assertEquals(600_000L, result.totalEarningsPaisa)
        assertEquals("Rs. 6,000", Formatters.formatCurrency(result.totalEarningsPaisa))
    }

    @Test
    fun test3_mistryOvertime15x_exact2750() {
        // Mistry wage Rs. 2,000, 8 standard hours, 2 overtime hours, 1.5x multiplier
        // Hourly = 250, OT = 2 * 250 * 1.5 = Rs. 750, Total = Rs. 2,750
        val result = WageCalculator.calculateAttendance(
            dailyWagePaisa = 200_000L,
            standardHoursMinutes = 480L,
            daysScaled = 1000L,
            overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
            extraOrActualMinutes = 120L,
            overtimeMultiplierBps = 150L
        )
        assertEquals(25_000L, result.hourlyRatePaisaSnapshot)
        assertEquals(200_000L, result.regularWagePaisa)
        assertEquals(75_000L, result.overtimeWagePaisa)
        assertEquals(275_000L, result.totalEarningsPaisa)
        assertEquals("Rs. 750", Formatters.formatCurrency(result.overtimeWagePaisa))
        assertEquals("Rs. 2,750", Formatters.formatCurrency(result.totalEarningsPaisa))
    }

    @Test
    fun test3b_mistryOvertime1x_exact2500() {
        // Normal 1x rate: 2 * 250 * 1 = Rs. 500 -> Total = Rs. 2,500
        val result = WageCalculator.calculateAttendance(
            dailyWagePaisa = 200_000L,
            standardHoursMinutes = 480L,
            daysScaled = 1000L,
            overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
            extraOrActualMinutes = 120L,
            overtimeMultiplierBps = 100L
        )
        assertEquals(50_000L, result.overtimeWagePaisa)
        assertEquals(250_000L, result.totalEarningsPaisa)
    }

    @Test
    fun test3c_actualTotalHours_neverDoubleCountsOvertime() {
        // Worker worked 10 TOTAL hours on an 8-hour day @ Rs. 2,000, 1.5x OT
        // Regular = 8h = Rs. 2,000; OT = 2h * 250 * 1.5 = Rs. 750; Total = Rs. 2,750
        val result = WageCalculator.calculateAttendance(
            dailyWagePaisa = 200_000L,
            standardHoursMinutes = 480L,
            daysScaled = 1000L,
            overtimeInputMode = OvertimeInputMode.ACTUAL_TOTAL_HOURS,
            extraOrActualMinutes = 600L, // 10 hours total
            overtimeMultiplierBps = 150L
        )
        assertEquals(480L, result.regularMinutes)
        assertEquals(120L, result.overtimeMinutes)
        assertEquals(200_000L, result.regularWagePaisa)
        assertEquals(75_000L, result.overtimeWagePaisa)
        assertEquals(275_000L, result.totalEarningsPaisa)
    }

    @Test
    fun test4_partialPayment_remainingBalanceExact() {
        // Earnings Rs. 20,000, Payment Rs. 5,000 -> Remaining Rs. 15,000
        val balance = WageCalculator.computeRemainingBalancePaisa(2_000_000L, 500_000L)
        assertEquals(1_500_000L, balance)
        assertEquals("Rs. 15,000", Formatters.formatCurrency(balance))

        // Multiple partial payments: 50,000 earned, 10,000 + 15,000 paid -> 25,000 due
        val balance2 = WageCalculator.computeRemainingBalancePaisa(5_000_000L, 1_000_000L + 1_500_000L)
        assertEquals(2_500_000L, balance2)
        assertEquals("Rs. 25,000", Formatters.formatCurrency(balance2))
    }

    @Test
    fun test5_wageSnapshotImmutability() {
        // Old attendance snapshot at Rs. 2,000 stays Rs. 2,000 even after worker wage changes to Rs. 2,500
        val oldSnapshotWage = 200_000L
        val newWorkerWage = 250_000L
        val oldDay = WageCalculator.calculateAttendance(oldSnapshotWage, 480L, 1000L, OvertimeInputMode.ADDITIONAL_OVERTIME, 0L, 100L)
        val newDay = WageCalculator.calculateAttendance(newWorkerWage, 480L, 1000L, OvertimeInputMode.ADDITIONAL_OVERTIME, 0L, 100L)
        assertEquals(200_000L, oldDay.totalEarningsPaisa)
        assertEquals(250_000L, newDay.totalEarningsPaisa)
        assertEquals(450_000L, oldDay.totalEarningsPaisa + newDay.totalEarningsPaisa)
    }

    @Test
    fun test10_halfDayCustomDayAndAdvancePayments() {
        // Half day at Rs. 2,000 = Rs. 1,000
        val half = WageCalculator.calculateAttendance(200_000L, 480L, 500L, OvertimeInputMode.ADDITIONAL_OVERTIME, 0L, 100L)
        assertEquals(100_000L, half.regularWagePaisa)

        // Half day (4h regular) + 2h actual overtime at Rs. 2,000, 1.5x = 1,000 + 750 = 1,750
        val halfPlusOt = WageCalculator.calculateAttendance(200_000L, 480L, 500L, OvertimeInputMode.ACTUAL_TOTAL_HOURS, 360L, 150L)
        assertEquals(240L, halfPlusOt.regularMinutes)
        assertEquals(120L, halfPlusOt.overtimeMinutes)
        assertEquals(100_000L, halfPlusOt.regularWagePaisa)
        assertEquals(75_000L, halfPlusOt.overtimeWagePaisa)
        assertEquals(175_000L, halfPlusOt.totalEarningsPaisa)

        // Custom 1.25 day at Rs. 1,200 = Rs. 1,500
        val custom = WageCalculator.calculateAttendance(120_000L, 480L, 1250L, OvertimeInputMode.ADDITIONAL_OVERTIME, 0L, 100L)
        assertEquals(150_000L, custom.totalEarningsPaisa)

        // Advance exceeding earnings shows negative balance (credit with worker)
        val advanceBalance = WageCalculator.computeRemainingBalancePaisa(100_000L, 250_000L)
        assertEquals(-150_000L, advanceBalance)
        assertEquals("-Rs. 1,500", Formatters.formatCurrency(advanceBalance))
    }

    @Test
    fun test_noFloatingPointPrecisionDrift() {
        // Non-divisible wage Rs. 1,000 / 7 hrs, 3 hrs OT, 1.5x multiplier:
        // Exact = 100000 * 180 * 150 / (420 * 100) = 64285.714... -> rounds once HALF_UP to 64286 paisa (Rs. 642.86)
        val ot = WageCalculator.computeOvertimeWagePaisa(100_000L, 420L, 180L, 150L)
        assertEquals(64_286L, ot)
        assertEquals("Rs. 642.86", Formatters.formatCurrency(ot))
    }

    @Test
    fun test_pinHashingAndVerification() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPin("4321", salt)
        assertTrue(SecurityUtils.verifyPin("4321", salt, hash))
        assertFalse(SecurityUtils.verifyPin("1234", salt, hash))
        assertFalse(SecurityUtils.verifyPin("4321", salt, null))
    }

    @Test
    fun test_inputParsersHandleInvalidInputsSafely() {
        assertNull(WageCalculator.parseRupeesToPaisa(""))
        assertNull(WageCalculator.parseRupeesToPaisa("-500"))
        assertNull(WageCalculator.parseRupeesToPaisa("abc"))
        assertEquals(200_050L, WageCalculator.parseRupeesToPaisa("2,000.50"))
        assertEquals(500L, WageCalculator.parseDaysToScaled("0.5"))
        assertEquals(90L, WageCalculator.parseHoursToMinutes("1.5"))
        assertEquals(175L, WageCalculator.parseMultiplierToBps("1.75"))
    }
}
