package ru.reminder.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.reminder.app.MainActivity
import ru.reminder.app.R
import ru.reminder.app.data.DateTimeFormatters
import ru.reminder.app.data.ReminderEntity
import ru.reminder.app.data.ReminderRepository
import ru.reminder.app.data.ToggleResult

class LargeReminderWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val activeReminders = ReminderRepository.getInstance(context).getActiveRemindersSync()
                val wideIds = mutableListOf<Int>()
                appWidgetIds.forEach { appWidgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                    val isWide = updateAppWidget(
                        context = context,
                        appWidgetManager = appWidgetManager,
                        appWidgetId = appWidgetId,
                        activeReminders = activeReminders,
                        options = options
                    )
                    if (isWide) {
                        wideIds.add(appWidgetId)
                    }
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && wideIds.isNotEmpty()) {
                    appWidgetManager.notifyAppWidgetViewDataChanged(
                        wideIds.toIntArray(),
                        R.id.widget_list
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val activeReminders = ReminderRepository.getInstance(context).getActiveRemindersSync()
                val isWide = updateAppWidget(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetId = appWidgetId,
                    activeReminders = activeReminders,
                    options = newOptions
                )
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && isWide) {
                    appWidgetManager.notifyAppWidgetViewDataChanged(
                        intArrayOf(appWidgetId),
                        R.id.widget_list
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        when (intent.action) {
            ACTION_ITEM_CLICK -> {
                val clickType = intent.getStringExtra(EXTRA_CLICK_TYPE)
                val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                if (reminderId <= 0L) return

                when (clickType) {
                    CLICK_TYPE_TOGGLE -> {
                        val pendingResult = goAsync()
                        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                        scope.launch {
                            try {
                                val repo = ReminderRepository.getInstance(context)
                                val activeBefore = repo.getActiveRemindersSync()
                                val target = activeBefore.firstOrNull { it.id == reminderId }
                                val willRemove = target != null &&
                                    !(target.isRepeating && target.dueAtMillis != null)

                                // Step 1: Pop blue checked circle on the tapped row
                                WidgetUpdater.updateAllWidgetsSync(
                                    context = context,
                                    checkedReminderId = reminderId
                                )
                                delay(170L)

                                // Step 2: Roll counter smoothly before row disappears
                                if (willRemove && activeBefore.isNotEmpty()) {
                                    WidgetUpdater.animateCountRoll(
                                        context = context,
                                        fromCount = activeBefore.size,
                                        toCount = (activeBefore.size - 1).coerceAtLeast(0)
                                    )
                                }

                                // Step 3: Commit completion and refresh final clean state
                                val result = repo.toggleComplete(reminderId)
                                if (result is ToggleResult.Rescheduled) {
                                    val formatted = DateTimeFormatters.formatDueDateTime(
                                        result.nextDueMillis
                                    )
                                    Handler(Looper.getMainLooper()).post {
                                        Toast.makeText(
                                            context.applicationContext,
                                            "Повтор перенесён на $formatted",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            } finally {
                                pendingResult.finish()
                            }
                        }
                    }

                    CLICK_TYPE_OPEN -> {
                        val openIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(MainActivity.EXTRA_REMINDER_ID, reminderId)
                        }
                        context.startActivity(openIntent)
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_ITEM_CLICK = "ru.reminder.app.ACTION_WIDGET_ITEM_CLICK"
        const val EXTRA_REMINDER_ID = "extra_widget_reminder_id"
        const val EXTRA_CLICK_TYPE = "extra_widget_click_type"
        const val CLICK_TYPE_TOGGLE = "toggle"
        const val CLICK_TYPE_OPEN = "open"

        fun buildReminderItemRemoteViews(
            context: Context,
            reminder: ReminderEntity,
            isCheckedVisual: Boolean = false
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_large_item)
            views.setImageViewResource(
                R.id.item_checkbox_icon,
                if (isCheckedVisual) {
                    R.drawable.widget_checkbox_checked
                } else {
                    R.drawable.widget_checkbox_ring
                }
            )
            views.setTextViewText(R.id.item_title, reminder.title)
            views.setTextColor(
                R.id.item_title,
                ContextCompat.getColor(
                    context,
                    if (isCheckedVisual) R.color.widget_secondary_text else R.color.widget_title_text
                )
            )
            views.setInt(
                R.id.item_title,
                "setPaintFlags",
                if (isCheckedVisual) {
                    Paint.ANTI_ALIAS_FLAG or Paint.STRIKE_THRU_TEXT_FLAG
                } else {
                    Paint.ANTI_ALIAS_FLAG
                }
            )

            val due = reminder.dueAtMillis
            if (due != null) {
                views.setViewVisibility(R.id.item_due, View.VISIBLE)
                views.setTextViewText(R.id.item_due, DateTimeFormatters.formatDueDateTime(due))
                val colorRes = if (!isCheckedVisual && DateTimeFormatters.isOverdue(due)) {
                    R.color.widget_overdue_text
                } else {
                    R.color.widget_secondary_text
                }
                views.setTextColor(R.id.item_due, ContextCompat.getColor(context, colorRes))
            } else {
                views.setViewVisibility(R.id.item_due, View.GONE)
            }

            views.setViewVisibility(
                R.id.item_repeat_icon,
                if (reminder.isRepeating) View.VISIBLE else View.GONE
            )

            val toggleFillIn = Intent().apply {
                putExtra(EXTRA_REMINDER_ID, reminder.id)
                putExtra(EXTRA_CLICK_TYPE, CLICK_TYPE_TOGGLE)
            }
            views.setOnClickFillInIntent(R.id.item_checkbox_container, toggleFillIn)

            val openFillIn = Intent().apply {
                putExtra(EXTRA_REMINDER_ID, reminder.id)
                putExtra(EXTRA_CLICK_TYPE, CLICK_TYPE_OPEN)
            }
            views.setOnClickFillInIntent(R.id.item_text_container, openFillIn)

            return views
        }

        fun buildLargeRemoteViews(
            context: Context,
            appWidgetId: Int,
            activeReminders: List<ReminderEntity>,
            checkedReminderId: Long? = null
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_large)
            val countBitmap = WidgetCountRenderer.renderCountBitmap(
                context = context,
                count = activeReminders.size,
                textSizeSp = 54f
            )
            views.setImageViewBitmap(R.id.widget_count_image, countBitmap)
            views.setContentDescription(R.id.widget_count_image, activeReminders.size.toString())

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 10_000,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_left_panel, openAppPendingIntent)

            val createNewIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_CREATE_NEW, true)
            }
            val createNewPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 30_000,
                createNewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_empty_view, createNewPendingIntent)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val itemsBuilder = RemoteViews.RemoteCollectionItems.Builder()
                    .setHasStableIds(true)
                    .setViewTypeCount(1)
                activeReminders.forEach { reminder ->
                    itemsBuilder.addItem(
                        reminder.id,
                        buildReminderItemRemoteViews(
                            context = context,
                            reminder = reminder,
                            isCheckedVisual = (reminder.id == checkedReminderId)
                        )
                    )
                }
                views.setRemoteAdapter(R.id.widget_list, itemsBuilder.build())
            } else {
                val serviceIntent = Intent(context, ReminderWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                @Suppress("DEPRECATION")
                views.setRemoteAdapter(R.id.widget_list, serviceIntent)
            }
            views.setEmptyView(R.id.widget_list, R.id.widget_empty_view)

            val itemClickTemplate = Intent(context, LargeReminderWidgetProvider::class.java).apply {
                action = ACTION_ITEM_CLICK
            }
            val templateFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val itemClickPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId + 40_000,
                itemClickTemplate,
                templateFlags
            )
            views.setPendingIntentTemplate(R.id.widget_list, itemClickPendingIntent)
            return views
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            activeReminders: List<ReminderEntity>,
            options: Bundle? = appWidgetManager.getAppWidgetOptions(appWidgetId),
            checkedReminderId: Long? = null
        ): Boolean {
            val isWide = CompactReminderWidgetProvider.shouldUseWideLayout(
                context = context,
                options = options,
                defaultWide = true
            )
            if (!isWide) {
                val compactViews = CompactReminderWidgetProvider.buildCompactRemoteViews(
                    context = context,
                    appWidgetId = appWidgetId,
                    activeCount = activeReminders.size
                )
                appWidgetManager.updateAppWidget(appWidgetId, compactViews)
                return false
            }

            val views = buildLargeRemoteViews(
                context = context,
                appWidgetId = appWidgetId,
                activeReminders = activeReminders,
                checkedReminderId = checkedReminderId
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
            return true
        }
    }
}
