package ru.reminder.app

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import ru.reminder.app.ui.ReminderScreen
import ru.reminder.app.ui.ReminderViewModel
import ru.reminder.app.ui.theme.ReminderTheme
import ru.reminder.app.widget.CompactReminderWidgetProvider
import ru.reminder.app.widget.LargeReminderWidgetProvider
import ru.reminder.app.widget.WidgetUpdater

class MainActivity : ComponentActivity() {

    private val viewModel: ReminderViewModel by viewModels()
    private var pendingEditReminderId by mutableStateOf<Long?>(null)
    private var pendingOpenNew by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled silently */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        requestNotificationPermissionIfNeeded()

        setContent {
            ReminderTheme {
                ReminderScreen(
                    viewModel = viewModel,
                    initialEditReminderId = pendingEditReminderId,
                    initialOpenNew = pendingOpenNew,
                    onConsumeInitialAction = {
                        pendingEditReminderId = null
                        pendingOpenNew = false
                    },
                    onRequestPinLargeWidget = {
                        requestPinWidget(LargeReminderWidgetProvider::class.java)
                    },
                    onRequestPinCompactWidget = {
                        requestPinWidget(CompactReminderWidgetProvider::class.java)
                    },
                    onRequestNotificationPermission = {
                        requestNotificationPermissionIfNeeded()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        WidgetUpdater.updateAllWidgets(this)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId > 0L) {
            pendingEditReminderId = reminderId
        } else if (intent.getBooleanExtra(EXTRA_CREATE_NEW, false)) {
            pendingOpenNew = true
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun requestPinWidget(providerClass: Class<*>) {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, providerClass)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            appWidgetManager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(
                this,
                "Добавьте виджет через меню виджетов на главном экране",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_CREATE_NEW = "extra_create_new"
    }
}
