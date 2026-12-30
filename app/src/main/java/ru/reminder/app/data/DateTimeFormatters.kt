package ru.reminder.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeFormatters {
    private val ruLocale = Locale("ru", "RU")

    fun formatDueDateTime(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val timeStr = SimpleDateFormat("HH:mm", ruLocale).format(Date(millis))

        if (isSameDay(target, now)) {
            return "Сегодня, $timeStr"
        }

        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        if (isSameDay(target, tomorrow)) {
            return "Завтра, $timeStr"
        }

        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (isSameDay(target, yesterday)) {
            return "Вчера, $timeStr"
        }

        val sameYear = target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
        val pattern = if (sameYear) "d MMM, HH:mm" else "d MMM yyyy, HH:mm"
        return SimpleDateFormat(pattern, ruLocale).format(Date(millis))
    }

    fun formatDateOnly(millis: Long): String {
        return SimpleDateFormat("d MMMM yyyy", ruLocale).format(Date(millis))
    }

    fun formatTimeOnly(hour: Int, minute: Int): String {
        return String.format(ruLocale, "%02d:%02d", hour, minute)
    }

    fun isOverdue(dueAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return dueAtMillis != null && dueAtMillis < nowMillis
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
