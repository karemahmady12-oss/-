package com.example.core

import com.example.domain.AppLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Afghanistan Solar Hijri (Shamsi) calendar converter pinned to Asia/Kabul local time.
 * Uses the standard astronomical/Jalali JDN conversion algorithm.
 */
object SolarHijriCalendar {

    val KABUL_TIMEZONE: TimeZone = TimeZone.getTimeZone("Asia/Kabul")

    val MONTHS_ENGLISH = listOf(
        "Hamal", "Sawr", "Jawza", "Saratan", "Asad", "Sonbola",
        "Mizan", "Aqrab", "Qaws", "Jadi", "Dalwa", "Hoot"
    )

    // Exact Afghan Solar Hijri month names in Dari & Pashto scripts
    val MONTHS_SCRIPT = listOf(
        "حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله",
        "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت"
    )

    private val WEEKDAYS_DARI = listOf(
        "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه"
    )

    private val WEEKDAYS_PASHTO = listOf(
        "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه"
    )

    data class SolarHijriDate(
        val year: Int,
        val month: Int, // 1..12
        val day: Int,
        val dayOfWeek: Int // Calendar.SUNDAY..Calendar.SATURDAY
    ) {
        val monthNameScript: String get() = MONTHS_SCRIPT[(month - 1).coerceIn(0, 11)]
        val monthNameEnglish: String get() = MONTHS_ENGLISH[(month - 1).coerceIn(0, 11)]
    }

    fun fromEpochMillis(epochMillis: Long): SolarHijriDate {
        val cal = Calendar.getInstance(KABUL_TIMEZONE).apply {
            timeInMillis = epochMillis
        }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)
        return SolarHijriDate(year = jy, month = jm, day = jd, dayOfWeek = dow)
    }

    fun formatDualDate(epochMillis: Long, language: AppLanguage, includeTime: Boolean = true): String {
        if (epochMillis <= 0L) {
            return if (language == AppLanguage.DARI) "تاریخ انتشار نامشخص" else "د خپرېدو نېټه نه ده مشخصه"
        }
        val sh = fromEpochMillis(epochMillis)
        val dayStr = toLocalizedDigits(sh.day.toString())
        val yearStr = toLocalizedDigits(sh.year.toString())
        val gregorianFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = KABUL_TIMEZONE
        }
        val gregDate = gregorianFmt.format(Date(epochMillis))
        val timePart = if (includeTime) {
            val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply {
                timeZone = KABUL_TIMEZONE
            }
            val kabulLabel = if (language == AppLanguage.DARI) "وقت کابل" else "د کابل وخت"
            " • ${toLocalizedDigits(timeFmt.format(Date(epochMillis)))} ($kabulLabel)"
        } else {
            ""
        }
        return "$dayStr ${sh.monthNameScript} $yearStr$timePart | $gregDate"
    }

    fun formatHeaderDate(epochMillis: Long, language: AppLanguage): String {
        val sh = fromEpochMillis(epochMillis)
        val weekdays = if (language == AppLanguage.DARI) WEEKDAYS_DARI else WEEKDAYS_PASHTO
        val weekday = weekdays[(sh.dayOfWeek - 1).coerceIn(0, 6)]
        val dayStr = toLocalizedDigits(sh.day.toString())
        val yearStr = toLocalizedDigits(sh.year.toString())
        val gregorianFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = KABUL_TIMEZONE
        }
        return "$weekday، $dayStr ${sh.monthNameScript} $yearStr (${sh.monthNameEnglish}) • ${gregorianFmt.format(Date(epochMillis))}"
    }

    fun formatKabulTimeOnly(epochMillis: Long): String {
        if (epochMillis <= 0L) return "--:--"
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = KABUL_TIMEZONE
        }
        return toLocalizedDigits(timeFmt.format(Date(epochMillis)))
    }

    fun isSameKabulDay(epochA: Long, epochB: Long): Boolean {
        if (epochA <= 0L || epochB <= 0L) return false
        val calA = Calendar.getInstance(KABUL_TIMEZONE).apply { timeInMillis = epochA }
        val calB = Calendar.getInstance(KABUL_TIMEZONE).apply { timeInMillis = epochB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun toLocalizedDigits(input: String): String {
        val eastern = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
        return buildString(input.length) {
            for (ch in input) {
                if (ch in '0'..'9') append(eastern[ch - '0']) else append(ch)
            }
        }
    }

    /**
     * Exact Gregorian to Jalali (Afghanistan Solar Hijri) conversion.
     */
    private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }
}
