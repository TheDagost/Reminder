package ru.reminder.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.reminder.app.MainActivity
import ru.reminder.app.R
import ru.reminder.app.data.ReminderEntity
import ru.reminder.app.data.ReminderRepository
import kotlin.math.max

class CompactReminderWidgetProvider : AppWidgetProvider() {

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
                val stretchedIds = mutableListOf<Int>()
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
                        stretchedIds.add(appWidgetId)
                    }
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && stretchedIds.isNotEmpty()) {
                    appWidgetManager.notifyAppWidgetViewDataChanged(
                        stretchedIds.toIntArray(),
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

    companion object {
        fun shouldUseWideLayout(
            context: Context,
            options: Bundle?,
            defaultWide: Boolean
        ): Boolean {
            if (options == null) return defaultWide
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            if (minWidthDp <= 0) return defaultWide
            val screenWidthDp = context.resources.configuration.smallestScreenWidthDp
            val fullWidthThresholdDp = if (screenWidthDp > 0) {
                max(250, (screenWidthDp * 0.70f).toInt())
            } else {
                250
            }
            return minWidthDp >= fullWidthThresholdDp
        }

        fun buildCompactRemoteViews(
            context: Context,
            appWidgetId: Int,
            activeCount: Int
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_compact)
            val countBitmap = WidgetCountRenderer.renderCountBitmap(
                context = context,
                count = activeCount,
                textSizeSp = 54f
            )
            views.setImageViewBitmap(R.id.widget_compact_count_image, countBitmap)
            views.setContentDescription(
                R.id.widget_compact_count_image,
                activeCount.toString()
            )

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 20_000,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_compact_root, openAppPendingIntent)
            return views
        }

        /**
         * Updates the compact widget. When stretched horizontally to the edge of the screen,
         * automatically morphs into the full-width layout with the reminder list on the right.
         * Returns true if rendered in wide (list) mode.
         */
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            activeReminders: List<ReminderEntity>,
            options: Bundle? = appWidgetManager.getAppWidgetOptions(appWidgetId),
            checkedReminderId: Long? = null
        ): Boolean {
            val isWide = shouldUseWideLayout(
                context = context,
                options = options,
                defaultWide = false
            )
            if (isWide) {
                val wideViews = LargeReminderWidgetProvider.buildLargeRemoteViews(
                    context = context,
                    appWidgetId = appWidgetId,
                    activeReminders = activeReminders,
                    checkedReminderId = checkedReminderId
                )
                appWidgetManager.updateAppWidget(appWidgetId, wideViews)
                return true
            }

            val views = buildCompactRemoteViews(context, appWidgetId, activeReminders.size)
            appWidgetManager.updateAppWidget(appWidgetId, views)
            return false
        }
    }
}
