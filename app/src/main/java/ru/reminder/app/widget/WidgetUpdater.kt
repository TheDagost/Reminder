package ru.reminder.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.reminder.app.R
import ru.reminder.app.data.ReminderRepository

object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateAllWidgetsSync(appContext)
        }
    }

    /**
     * Plays a smooth odometer-style roll transition on the counter bitmap across all widgets.
     */
    suspend fun animateCountRoll(
        context: Context,
        fromCount: Int,
        toCount: Int
    ) {
        if (fromCount == toCount) return
        val appContext = context.applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(appContext)

        val largeIds = appWidgetManager.getAppWidgetIds(
            ComponentName(appContext, LargeReminderWidgetProvider::class.java)
        )
        val compactIds = appWidgetManager.getAppWidgetIds(
            ComponentName(appContext, CompactReminderWidgetProvider::class.java)
        )
        if (largeIds.isEmpty() && compactIds.isEmpty()) return

        val wideWidgetIds = mutableListOf<Int>()
        val narrowWidgetIds = mutableListOf<Int>()

        largeIds.forEach { id ->
            val options = appWidgetManager.getAppWidgetOptions(id)
            if (CompactReminderWidgetProvider.shouldUseWideLayout(appContext, options, defaultWide = true)) {
                wideWidgetIds.add(id)
            } else {
                narrowWidgetIds.add(id)
            }
        }
        compactIds.forEach { id ->
            val options = appWidgetManager.getAppWidgetOptions(id)
            if (CompactReminderWidgetProvider.shouldUseWideLayout(appContext, options, defaultWide = false)) {
                wideWidgetIds.add(id)
            } else {
                narrowWidgetIds.add(id)
            }
        }

        val steps = listOf(0.22f, 0.50f, 0.78f, 1.0f)
        for (progress in steps) {
            val frameBitmap = WidgetCountRenderer.renderRollFrame(
                context = appContext,
                fromCount = fromCount,
                toCount = toCount,
                progress = progress,
                textSizeSp = 54f
            )
            if (wideWidgetIds.isNotEmpty()) {
                val partialLarge = RemoteViews(appContext.packageName, R.layout.widget_large)
                partialLarge.setImageViewBitmap(R.id.widget_count_image, frameBitmap)
                wideWidgetIds.forEach { id ->
                    runCatching { appWidgetManager.partiallyUpdateAppWidget(id, partialLarge) }
                }
            }
            if (narrowWidgetIds.isNotEmpty()) {
                val partialCompact = RemoteViews(appContext.packageName, R.layout.widget_compact)
                partialCompact.setImageViewBitmap(R.id.widget_compact_count_image, frameBitmap)
                narrowWidgetIds.forEach { id ->
                    runCatching { appWidgetManager.partiallyUpdateAppWidget(id, partialCompact) }
                }
            }
            delay(42L)
        }
    }

    fun updateAllWidgetsSync(
        context: Context,
        checkedReminderId: Long? = null
    ) {
        val appContext = context.applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val activeReminders = ReminderRepository.getInstance(appContext).getActiveRemindersSync()

        val legacyListWidgetIds = mutableListOf<Int>()

        val largeIds = appWidgetManager.getAppWidgetIds(
            ComponentName(appContext, LargeReminderWidgetProvider::class.java)
        )
        largeIds.forEach { widgetId ->
            runCatching {
                val isWide = LargeReminderWidgetProvider.updateAppWidget(
                    context = appContext,
                    appWidgetManager = appWidgetManager,
                    appWidgetId = widgetId,
                    activeReminders = activeReminders,
                    checkedReminderId = checkedReminderId
                )
                if (isWide) {
                    legacyListWidgetIds.add(widgetId)
                }
            }
        }

        val compactIds = appWidgetManager.getAppWidgetIds(
            ComponentName(appContext, CompactReminderWidgetProvider::class.java)
        )
        compactIds.forEach { widgetId ->
            runCatching {
                val isWide = CompactReminderWidgetProvider.updateAppWidget(
                    context = appContext,
                    appWidgetManager = appWidgetManager,
                    appWidgetId = widgetId,
                    activeReminders = activeReminders,
                    checkedReminderId = checkedReminderId
                )
                if (isWide) {
                    legacyListWidgetIds.add(widgetId)
                }
            }
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && legacyListWidgetIds.isNotEmpty()) {
            appWidgetManager.notifyAppWidgetViewDataChanged(
                legacyListWidgetIds.toIntArray(),
                R.id.widget_list
            )
        }
    }
}
