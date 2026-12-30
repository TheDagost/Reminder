package ru.reminder.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.reminder.app.ReminderApplication
import ru.reminder.app.data.DateTimeFormatters
import ru.reminder.app.data.ReminderEntity
import ru.reminder.app.data.RepeatRule
import ru.reminder.app.data.ToggleResult

class ReminderViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as ReminderApplication).repository

    val activeReminders: StateFlow<List<ReminderEntity>> = repository.activeReminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val completedReminders: StateFlow<List<ReminderEntity>> = repository.completedReminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _showCompleted = MutableStateFlow(false)
    val showCompleted: StateFlow<Boolean> = _showCompleted.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    fun toggleShowCompleted() {
        _showCompleted.value = !_showCompleted.value
    }

    fun saveReminder(
        id: Long?,
        title: String,
        notes: String,
        dueAtMillis: Long?,
        repeatRule: RepeatRule
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.saveReminder(
                id = id,
                title = title,
                notes = notes,
                dueAtMillis = dueAtMillis,
                repeatRule = repeatRule
            )
        }
    }

    fun toggleComplete(reminderId: Long) {
        viewModelScope.launch {
            when (val result = repository.toggleComplete(reminderId)) {
                is ToggleResult.Rescheduled -> {
                    val formatted = DateTimeFormatters.formatDueDateTime(result.nextDueMillis)
                    _snackbarMessages.tryEmit("Повтор перенесён на $formatted")
                }

                ToggleResult.Completed -> Unit
                ToggleResult.Restored -> Unit
                ToggleResult.NotFound -> Unit
            }
        }
    }

    fun deleteReminder(reminderId: Long) {
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
        }
    }

    fun clearCompleted() {
        viewModelScope.launch {
            repository.clearCompleted()
        }
    }

    suspend fun getReminderById(id: Long): ReminderEntity? = repository.getById(id)
}
