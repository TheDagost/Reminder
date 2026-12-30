package ru.reminder.app

import android.app.Application
import ru.reminder.app.data.ReminderRepository
import ru.reminder.app.notification.ReminderNotificationHelper

class ReminderApplication : Application() {
    val repository: ReminderRepository by lazy {
        ReminderRepository.getInstance(this)
    }

    override fun onCreate() {
        super.onCreate()
        ReminderNotificationHelper.ensureChannel(this)
    }
}
