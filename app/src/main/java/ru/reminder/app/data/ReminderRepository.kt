package ru.reminder.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import ru.reminder.app.notification.ReminderAlarmScheduler
import ru.reminder.app.notification.ReminderNotificationHelper
import ru.reminder.app.widget.WidgetUpdater

sealed interface ToggleResult {
    data object Completed : ToggleResult
    data object Restored : ToggleResult
    data class Rescheduled(val nextDueMillis: Long) : ToggleResult
    data object NotFound : ToggleResult
}

class ReminderRepository private constructor(private val appContext: Context) {

    private val dao = ReminderDatabase.getInstance(appContext).reminderDao()

    val activeReminders: Flow<List<ReminderEntity>> = dao.observeActiveReminders()
    val completedReminders: Flow<List<ReminderEntity>> = dao.observeCompletedReminders()

    suspend fun getById(id: Long): ReminderEntity? = withContext(Dispatchers.IO) {
        dao.getById(id)
    }

    suspend fun saveReminder(
        id: Long? = null,
        title: String,
        notes: String = "",
        dueAtMillis: Long? = null,
        repeatRule: RepeatRule = RepeatRule.NONE
    ): Long = withContext(Dispatchers.IO) {
        val trimmedTitle = title.trim()
        val trimmedNotes = notes.trim()
        val savedEntity = if (id == null || id <= 0L) {
            val entity = ReminderEntity(
                title = trimmedTitle,
                notes = trimmedNotes,
                dueAtMillis = dueAtMillis,
                repeatRule = repeatRule
            )
            val newId = dao.insert(entity)
            entity.copy(id = newId)
        } else {
            val existing = dao.getById(id)
            val updated = (existing ?: ReminderEntity(id = id, title = trimmedTitle)).copy(
                title = trimmedTitle,
                notes = trimmedNotes,
                dueAtMillis = dueAtMillis,
                repeatRule = repeatRule
            )
            dao.update(updated)
            updated
        }

        if (!savedEntity.isCompleted && savedEntity.dueAtMillis != null) {
            ReminderAlarmScheduler.schedule(appContext, savedEntity)
        } else {
            ReminderAlarmScheduler.cancel(appContext, savedEntity.id)
        }

        WidgetUpdater.updateAllWidgetsSync(appContext)
        savedEntity.id
    }

    suspend fun toggleComplete(id: Long): ToggleResult = withContext(Dispatchers.IO) {
        val current = dao.getById(id) ?: return@withContext ToggleResult.NotFound
        val now = System.currentTimeMillis()
        ReminderNotificationHelper.cancelNotification(appContext, id)

        val result = if (!current.isCompleted) {
            if (current.repeatRule != RepeatRule.NONE && current.dueAtMillis != null) {
                val nextDue = current.repeatRule.nextOccurrenceAfter(current.dueAtMillis, now)
                // Save completed occurrence to history
                dao.insert(
                    current.copy(
                        id = 0L,
                        repeatRule = RepeatRule.NONE,
                        isCompleted = true,
                        completedAtMillis = now
                    )
                )
                // Advance active recurring reminder to next occurrence
                val rescheduled = current.copy(
                    dueAtMillis = nextDue,
                    isCompleted = false,
                    completedAtMillis = null
                )
                dao.update(rescheduled)
                ReminderAlarmScheduler.schedule(appContext, rescheduled)
                ToggleResult.Rescheduled(nextDue)
            } else {
                dao.update(
                    current.copy(
                        isCompleted = true,
                        completedAtMillis = now
                    )
                )
                ReminderAlarmScheduler.cancel(appContext, current.id)
                ToggleResult.Completed
            }
        } else {
            val restored = current.copy(
                isCompleted = false,
                completedAtMillis = null
            )
            dao.update(restored)
            if (restored.dueAtMillis != null && restored.dueAtMillis > now) {
                ReminderAlarmScheduler.schedule(appContext, restored)
            }
            ToggleResult.Restored
        }

        WidgetUpdater.updateAllWidgetsSync(appContext)
        result
    }

    suspend fun deleteReminder(id: Long) = withContext(Dispatchers.IO) {
        ReminderAlarmScheduler.cancel(appContext, id)
        ReminderNotificationHelper.cancelNotification(appContext, id)
        dao.deleteById(id)
        WidgetUpdater.updateAllWidgetsSync(appContext)
    }

    suspend fun clearCompleted() = withContext(Dispatchers.IO) {
        dao.deleteAllCompleted()
        WidgetUpdater.updateAllWidgetsSync(appContext)
    }

    fun getActiveRemindersSync(): List<ReminderEntity> = dao.getActiveRemindersSync()

    fun getActiveCountSync(): Int = dao.getActiveCountSync()

    companion object {
        @Volatile
        private var INSTANCE: ReminderRepository? = null

        fun getInstance(context: Context): ReminderRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ReminderRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
