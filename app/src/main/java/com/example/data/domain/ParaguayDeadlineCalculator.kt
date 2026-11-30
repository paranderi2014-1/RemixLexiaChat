package com.example.data.domain

import com.example.data.catalog.DeadlineDayType
import com.example.data.catalog.DeadlineRuleSpec
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DeadlineCalculationResult(
    val ruleTitle: String,
    val codeRef: String,
    val baseDateEpochMs: Long,
    val dueDateEpochMs: Long,
    val formattedBaseDate: String,
    val formattedDueDate: String,
    val daysRequested: Int,
    val dayType: DeadlineDayType,
    val skippedHolidaysAndWeekends: List<String>,
    val remainingCalendarDays: Int,
    val urgency: String
)

object ParaguayDeadlineCalculator {

    private val paraguayTz: TimeZone = TimeZone.getTimeZone("America/Asuncion")

    // Feriados nacionales fijos del Paraguay (Mes 0-indexed en java.util.Calendar)
    private val fixedHolidays: Map<Pair<Int, Int>, String> = mapOf(
        (Calendar.JANUARY to 1) to "Año Nuevo",
        (Calendar.MARCH to 1) to "Día de los Héroes",
        (Calendar.MAY to 1) to "Día del Trabajo",
        (Calendar.MAY to 14) to "Independencia Nacional (14 de Mayo)",
        (Calendar.MAY to 15) to "Independencia Nacional (15 de Mayo)",
        (Calendar.JUNE to 12) to "Paz del Chaco",
        (Calendar.AUGUST to 15) to "Fundación de Asunción",
        (Calendar.SEPTEMBER to 29) to "Victoria de Boquerón",
        (Calendar.DECEMBER to 8) to "Virgen de Caacupé",
        (Calendar.DECEMBER to 25) to "Navidad"
    )

    // Feria judicial enero en Paraguay (Art. acordada CSJ — referencial cuando coincide)
    private fun easterSunday(year: Int): Calendar {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31 // 3=March, 4=April
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return Calendar.getInstance(paraguayTz).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
    }

    fun getParaguayHolidayName(cal: Calendar): String? {
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        fixedHolidays[month to day]?.let { return it }

        val year = cal.get(Calendar.YEAR)
        val easter = easterSunday(year)
        val maundyThursday = (easter.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -3) }
        val goodFriday = (easter.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -2) }

        return when {
            isSameDate(cal, maundyThursday) -> "Jueves Santo"
            isSameDate(cal, goodFriday) -> "Viernes Santo"
            else -> null
        }
    }

    fun isBusinessDay(cal: Calendar): Boolean {
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) return false
        return getParaguayHolidayName(cal) == null
    }

    fun calculateDeadline(
        rule: DeadlineRuleSpec,
        baseDateEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): DeadlineCalculationResult {
        return calculateCustomDeadline(
            title = rule.title,
            codeRef = rule.codeRef,
            days = rule.days,
            dayType = rule.dayType,
            baseDateEpochMs = baseDateEpochMs,
            nowEpochMs = nowEpochMs
        )
    }

    fun calculateCustomDeadline(
        title: String,
        codeRef: String,
        days: Int,
        dayType: DeadlineDayType,
        baseDateEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): DeadlineCalculationResult {
        val safeDays = days.coerceIn(1, 3650)
        val cursor = Calendar.getInstance(paraguayTz).apply {
            timeInMillis = baseDateEpochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val normalizedBaseMs = cursor.timeInMillis
        val skipped = mutableListOf<String>()

        if (dayType == DeadlineDayType.CORRIDOS) {
            cursor.add(Calendar.DAY_OF_YEAR, safeDays)
            while (!isBusinessDay(cursor)) {
                val reason = getParaguayHolidayName(cursor) ?: "Fin de semana"
                skipped.add("${formatShortDate(cursor.timeInMillis)} ($reason · prórroga Art. 147 CPC)")
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }
        } else {
            // Regla procesal paraguaya: los plazos empiezan a correr desde el día siguiente hábil
            var counted = 0
            while (counted < safeDays) {
                cursor.add(Calendar.DAY_OF_YEAR, 1)
                val dow = cursor.get(Calendar.DAY_OF_WEEK)
                val holiday = getParaguayHolidayName(cursor)
                if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) {
                    skipped.add("${formatShortDate(cursor.timeInMillis)} (Fin de semana)")
                } else if (holiday != null) {
                    skipped.add("${formatShortDate(cursor.timeInMillis)} ($holiday)")
                } else {
                    counted++
                }
            }
        }

        val dueMs = cursor.timeInMillis
        val diffDays = ((dueMs - normalizeToNoon(nowEpochMs)) / (24L * 60 * 60 * 1000)).toInt()
        val urgency = when {
            diffDays <= 2 -> "CRITICA"
            diffDays <= 5 -> "ALTA"
            diffDays <= 12 -> "MEDIA"
            else -> "BAJA"
        }

        return DeadlineCalculationResult(
            ruleTitle = title,
            codeRef = codeRef,
            baseDateEpochMs = normalizedBaseMs,
            dueDateEpochMs = dueMs,
            formattedBaseDate = formatLongDate(normalizedBaseMs),
            formattedDueDate = formatLongDate(dueMs),
            daysRequested = safeDays,
            dayType = dayType,
            skippedHolidaysAndWeekends = skipped,
            remainingCalendarDays = diffDays,
            urgency = urgency
        )
    }

    private fun normalizeToNoon(epochMs: Long): Long {
        val cal = Calendar.getInstance(paraguayTz).apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun isSameDate(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun formatLongDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("EEEE dd/MM/yyyy", Locale("es", "PY")).apply {
            timeZone = paraguayTz
        }
        return sdf.format(Date(epochMs)).replaceFirstChar { it.uppercase() }
    }

    fun formatShortDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale("es", "PY")).apply {
            timeZone = paraguayTz
        }
        return sdf.format(Date(epochMs))
    }
}
