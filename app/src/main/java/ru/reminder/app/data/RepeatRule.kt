package ru.reminder.app.data

import java.util.Calendar

enum class RepeatRule(val labelRu: String) {
    NONE("Не повторять"),
    DAILY("Ежедневно"),
    WEEKLY("Еженедельно"),
    MONTHLY("Ежемесячно"),
    YEARLY("Ежегодно");

    fun nextOccurrenceAfter(baseMillis: Long, referenceNowMillis: Long = System.currentTimeMillis()): Long {
        if (this == NONE) return baseMillis
        val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
        var guard = 0
        do {
            when (this) {
                DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                MONTHLY -> cal.add(Calendar.MONTH, 1)
                YEARLY -> cal.add(Calendar.YEAR, 1)
                NONE -> break
            }
            guard++
        } while (cal.timeInMillis <= referenceNowMillis && guard < 1000)
        return cal.timeInMillis
    }
}
