package com.madni.labourrecord.domain.model

enum class WorkerType(val code: String) {
    MISTRY("MISTRY"),
    LABOUR("LABOUR"),
    OTHER("OTHER");

    companion object {
        fun fromCode(code: String?): WorkerType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: OTHER
    }
}

enum class PaymentMethod(val code: String) {
    CASH("CASH"),
    BANK("BANK"),
    OTHER("OTHER");

    companion object {
        fun fromCode(code: String?): PaymentMethod =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: CASH
    }
}

enum class PaymentType(val code: String) {
    REGULAR("REGULAR"),
    ADVANCE("ADVANCE");

    companion object {
        fun fromCode(code: String?): PaymentType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: REGULAR
    }
}

enum class OvertimeInputMode(val code: String) {
    ADDITIONAL_OVERTIME("ADDITIONAL_OVERTIME"),
    ACTUAL_TOTAL_HOURS("ACTUAL_TOTAL_HOURS");

    companion object {
        fun fromCode(code: String?): OvertimeInputMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ADDITIONAL_OVERTIME
    }
}

enum class ThemeMode(val code: String) {
    LIGHT("LIGHT"),
    DARK("DARK"),
    SYSTEM("SYSTEM");

    companion object {
        fun fromCode(code: String?): ThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: LIGHT
    }
}

enum class BackupType(val code: String) {
    MANUAL("MANUAL"),
    AUTO("AUTO"),
    PRE_RESTORE("PRE_RESTORE"),
    EXPORT("EXPORT"),
    IMPORT("IMPORT");

    companion object {
        fun fromCode(code: String?): BackupType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MANUAL
    }
}

enum class PaymentStatusFilter {
    ALL,
    PAID,
    UNPAID,
    PARTIALLY_PAID
}

enum class ReportPeriod {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM
}

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    ENGLISH("en", false),
    URDU("ur", true);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code.equals("ur", ignoreCase = true)) URDU else ENGLISH
    }
}
