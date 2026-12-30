package ru.reminder.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val dueAtMillis: Long? = null,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val isRepeating: Boolean
        get() = repeatRule != RepeatRule.NONE
}
