package ru.reminder.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.reminder.app.data.ReminderRepository
import ru.reminder.app.widget.WidgetUpdater

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val repo = ReminderRepository.getInstance(context)
                when (intent.action) {
                    ACTION_REMINDER_ALARM -> {
                        val reminder = repo.getById(reminderId)
                        if (reminder != null && !reminder.isCompleted) {
                            ReminderNotificationHelper.showReminderNotification(context, reminder)
                            WidgetUpdater.updateAllWidgets(context)
                        }
                    }

                    ACTION_COMPLETE_FROM_NOTIFICATION -> {
                        repo.toggleComplete(reminderId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REMINDER_ALARM = "ru.reminder.app.ACTION_REMINDER_ALARM"
        const val ACTION_COMPLETE_FROM_NOTIFICATION = "ru.reminder.app.ACTION_COMPLETE_FROM_NOTIFICATION"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
    }
}
