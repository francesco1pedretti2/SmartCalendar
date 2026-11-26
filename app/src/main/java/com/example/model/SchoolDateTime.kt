package com.example.model

import androidx.compose.runtime.Immutable
import java.util.Calendar

private fun parse4Digits(s: String, start: Int): Int {
    var acc = 0
    for (i in start until start + 4) {
        val d = s[i] - '0'
        if (d !in 0..9) return -1
        acc = acc * 10 + d
    }
    return acc
}

private fun parse2Digits(s: String, start: Int): Int {
    val d1 = s[start] - '0'
    val d2 = s[start + 1] - '0'
    if (d1 !in 0..9 || d2 !in 0..9) return -1
    return d1 * 10 + d2
}

@Immutable
data class AppDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<AppDate> {

    override fun compareTo(other: AppDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIsoString(): String = buildString(10) {
        if (year in 0..9999) {
            append(('0' + (year / 1000) % 10))
            append(('0' + (year / 100) % 10))
            append(('0' + (year / 10) % 10))
            append(('0' + (year % 10)))
        } else {
            append(year)
        }
        append('-')
        append(('0' + (month / 10) % 10))
        append(('0' + (month % 10)))
        append('-')
        append(('0' + (day / 10) % 10))
        append(('0' + (day % 10)))
    }

    fun toCalendar(hour: Int = 0, minute: Int = 0): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    fun toEpochDay(): Int {
        val y = if (month <= 2) year - 1 else year
        val era = if (y >= 0) y / 400 else (y - 399) / 400
        val yoe = y - era * 400
        val mPrime = month + if (month > 2) -3 else 9
        val doy = (153 * mPrime + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun plusDays(days: Int): AppDate =
        if (days == 0) this else fromEpochDay(toEpochDay() + days)

    fun minusDays(days: Int): AppDate = plusDays(-days)

    fun plusMonths(months: Int): AppDate {
        if (months == 0) return this
        val totalMonths = year * 12 + (month - 1) + months
        val targetYear = Math.floorDiv(totalMonths, 12)
        val targetMonth = Math.floorMod(totalMonths, 12) + 1
        val maxDay = daysInMonth(targetYear, targetMonth)
        return AppDate(targetYear, targetMonth, day.coerceAtMost(maxDay))
    }

    fun plusYears(years: Int): AppDate {
        if (years == 0) return this
        val targetYear = year + years
        val maxDay = daysInMonth(targetYear, month)
        return AppDate(targetYear, month, day.coerceAtMost(maxDay))
    }

    /** Returns 1 = Monday .. 7 = Sunday */
    fun dayOfWeek(): Int = ((toEpochDay() + 3).mod(7)) + 1

    fun formatItalianShort(): String = "$day ${italianMonthShort(month)}"

    fun formatItalianFull(): String =
        "${italianDayName(dayOfWeek())} $day ${italianMonthName(month)} $year"

    fun formatItalianDayMonth(): String =
        "${italianDayName(dayOfWeek())} $day ${italianMonthName(month)}"

    companion object {
        fun today(): AppDate = fromCalendar(Calendar.getInstance())

        fun fromCalendar(cal: Calendar): AppDate = AppDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )

        fun fromEpochDay(epochDay: Int): AppDate {
            val z = epochDay + 719468
            val era = if (z >= 0) z / 146097 else (z - 146096) / 146097
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            val y = yoe + era * 400
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = doy - (153 * mp + 2) / 5 + 1
            val m = mp + if (mp < 10) 3 else -9
            val finalYear = y + if (m <= 2) 1 else 0
            return AppDate(finalYear, m, d)
        }

        fun parseIso(iso: String): AppDate? {
            if (iso.length == 10 && iso[4] == '-' && iso[7] == '-') {
                val y = parse4Digits(iso, 0)
                val m = parse2Digits(iso, 5)
                val d = parse2Digits(iso, 8)
                if (y >= 0 && m in 1..12 && d in 1..daysInMonth(y, m)) {
                    return AppDate(y, m, d)
                }
            }
            val parts = iso.trim().split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..daysInMonth(y, m)) return null
            return AppDate(y, m, d)
        }

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            else -> 30
        }

        fun daysBetween(start: AppDate, end: AppDate): Int =
            end.toEpochDay() - start.toEpochDay()

        fun previousMonth(year: Int, month: Int): Pair<Int, Int> =
            if (month == 1) (year - 1) to 12 else year to (month - 1)

        fun nextMonth(year: Int, month: Int): Pair<Int, Int> =
            if (month == 12) (year + 1) to 1 else year to (month + 1)

        fun italianMonthName(month: Int): String = when (month) {
            1 -> "Gennaio"
            2 -> "Febbraio"
            3 -> "Marzo"
            4 -> "Aprile"
            5 -> "Maggio"
            6 -> "Giugno"
            7 -> "Luglio"
            8 -> "Agosto"
            9 -> "Settembre"
            10 -> "Ottobre"
            11 -> "Novembre"
            12 -> "Dicembre"
            else -> ""
        }

        fun italianMonthShort(month: Int): String = when (month) {
            1 -> "Gen"
            2 -> "Feb"
            3 -> "Mar"
            4 -> "Apr"
            5 -> "Mag"
            6 -> "Giu"
            7 -> "Lug"
            8 -> "Ago"
            9 -> "Set"
            10 -> "Ott"
            11 -> "Nov"
            12 -> "Dic"
            else -> ""
        }

        fun italianDayName(dayOfWeek: Int): String = when (dayOfWeek) {
            1 -> "Lunedì"
            2 -> "Martedì"
            3 -> "Mercoledì"
            4 -> "Giovedì"
            5 -> "Venerdì"
            6 -> "Sabato"
            7 -> "Domenica"
            else -> ""
        }

        fun italianDayShort(dayOfWeek: Int): String = when (dayOfWeek) {
            1 -> "Lun"
            2 -> "Mar"
            3 -> "Mer"
            4 -> "Gio"
            5 -> "Ven"
            6 -> "Sab"
            7 -> "Dom"
            else -> ""
        }
    }
}

@Immutable
data class AppTime(
    val hour: Int,   // 0..23
    val minute: Int  // 0..59
) : Comparable<AppTime> {

    override fun compareTo(other: AppTime): Int {
        if (hour != other.hour) return hour.compareTo(other.hour)
        return minute.compareTo(other.minute)
    }

    fun toTotalMinutes(): Int = hour * 60 + minute

    fun formatHHmm(): String = buildString(5) {
        append(('0' + (hour / 10) % 10))
        append(('0' + (hour % 10)))
        append(':')
        append(('0' + (minute / 10) % 10))
        append(('0' + (minute % 10)))
    }

    fun plusMinutes(minutesToAdd: Int): AppTime {
        val total = (toTotalMinutes() + minutesToAdd).coerceIn(0, 23 * 60 + 59)
        return AppTime(total / 60, total % 60)
    }

    companion object {
        fun now(): AppTime {
            val cal = Calendar.getInstance()
            return AppTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        }

        fun parse(value: String?): AppTime? {
            if (value.isNullOrBlank()) return null
            if (value.length == 5 && value[2] == ':') {
                val h = parse2Digits(value, 0)
                val m = parse2Digits(value, 3)
                if (h in 0..23 && m in 0..59) {
                    return AppTime(h, m)
                }
            }
            val parts = value.trim().split(":")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return AppTime(h, m)
        }

        fun durationMinutes(start: AppTime, end: AppTime): Int =
            (end.toTotalMinutes() - start.toTotalMinutes()).coerceAtLeast(15)
    }
}
