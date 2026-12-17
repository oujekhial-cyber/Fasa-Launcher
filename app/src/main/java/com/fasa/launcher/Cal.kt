package com.fasa.launcher

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

object Cal {
    val jMonthsFa = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    val jMonthsEn = listOf("Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar", "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand")

    fun faDay(d: DayOfWeek) = when (d) {
        DayOfWeek.SATURDAY -> "شنبه"
        DayOfWeek.SUNDAY -> "یکشنبه"
        DayOfWeek.MONDAY -> "دوشنبه"
        DayOfWeek.TUESDAY -> "سه‌شنبه"
        DayOfWeek.WEDNESDAY -> "چهارشنبه"
        DayOfWeek.THURSDAY -> "پنجشنبه"
        DayOfWeek.FRIDAY -> "جمعه"
    }

    /** Gregorian to Jalali (Solar Hijri). */
    fun toJalali(d: LocalDate): Triple<Int, Int, Int> {
        val gy = d.year; val gm = d.monthValue; val gd = d.dayOfMonth
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) { jy += (days - 1) / 365; days = (days - 1) % 365 }
        val jm: Int; val jd: Int
        if (days < 186) { jm = 1 + days / 31; jd = 1 + days % 31 } else { jm = 7 + (days - 186) / 30; jd = 1 + (days - 186) % 30 }
        return Triple(jy, jm, jd)
    }

    fun digits(s: String, fa: Boolean): String =
        if (!fa) s else s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

    fun shamsi(d: LocalDate, fa: Boolean): String {
        val (y, m, day) = toJalali(d)
        val wd = if (fa) faDay(d.dayOfWeek) else d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val mn = if (fa) jMonthsFa[m - 1] else jMonthsEn[m - 1]
        return "$wd $day $mn $y"
    }

    fun gregorian(d: LocalDate, fa: Boolean): String {
        val loc = if (fa) Locale("fa") else Locale.ENGLISH
        val wd = d.dayOfWeek.getDisplayName(TextStyle.FULL, loc)
        val mn = d.month.getDisplayName(TextStyle.FULL, loc)
        return "$wd ${d.dayOfMonth} $mn ${d.year}"
    }
}
