package ru.reminder.app.data

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromRepeatRule(rule: RepeatRule): String = rule.name

    @TypeConverter
    fun toRepeatRule(value: String): RepeatRule =
        runCatching { RepeatRule.valueOf(value) }.getOrDefault(RepeatRule.NONE)
}
