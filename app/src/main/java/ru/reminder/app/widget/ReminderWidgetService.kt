package ru.reminder.app.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import ru.reminder.app.R
import ru.reminder.app.data.ReminderEntity
import ru.reminder.app.data.ReminderRepository

class ReminderWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return ReminderRemoteViewsFactory(applicationContext)
    }
}

private class ReminderRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var reminders: List<ReminderEntity> = emptyList()

    override fun onCreate() {
        // Data is loaded in onDataSetChanged()
    }

    override fun onDataSetChanged() {
        reminders = ReminderRepository.getInstance(context).getActiveRemindersSync()
    }

    override fun onDestroy() {
        reminders = emptyList()
    }

    override fun getCount(): Int = reminders.size

    override fun getViewAt(position: Int): RemoteViews {
        val reminder = reminders.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_large_item)
        return LargeReminderWidgetProvider.buildReminderItemRemoteViews(context, reminder)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return reminders.getOrNull(position)?.id ?: position.toLong()
    }

    override fun hasStableIds(): Boolean = true
}
