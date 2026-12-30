package ru.reminder.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.reminder.app.data.DateTimeFormatters
import ru.reminder.app.data.ReminderEntity
import ru.reminder.app.ui.components.OdometerCounter
import ru.reminder.app.ui.theme.InterDisplayFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderScreen(
    viewModel: ReminderViewModel,
    initialEditReminderId: Long?,
    initialOpenNew: Boolean,
    onConsumeInitialAction: () -> Unit,
    onRequestPinLargeWidget: () -> Unit,
    onRequestPinCompactWidget: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val activeReminders by viewModel.activeReminders.collectAsStateWithLifecycle()
    val completedReminders by viewModel.completedReminders.collectAsStateWithLifecycle()
    val showCompleted by viewModel.showCompleted.collectAsStateWithLifecycle()

    var editorOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var widgetMenuExpanded by remember { mutableStateOf(false) }

    // Visual state for smooth checkbox-fill -> row-collapse -> odometer-roll animation
    var checkedVisualIds by remember { mutableStateOf(setOf<Long>()) }
    var collapsingIds by remember { mutableStateOf(setOf<Long>()) }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val displayedActiveCount = (activeReminders.size - collapsingIds.count { id ->
        activeReminders.any { it.id == id }
    }).coerceAtLeast(0)

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(initialEditReminderId, initialOpenNew) {
        if (initialEditReminderId != null && initialEditReminderId > 0L) {
            val found = viewModel.getReminderById(initialEditReminderId)
            if (found != null) {
                editingReminder = found
                editorOpen = true
            }
            onConsumeInitialAction()
        } else if (initialOpenNew) {
            editingReminder = null
            editorOpen = true
            onConsumeInitialAction()
        }
    }

    fun triggerAnimatedComplete(reminder: ReminderEntity) {
        if (reminder.id in checkedVisualIds) return
        val willStayActive = reminder.isRepeating && reminder.dueAtMillis != null

        scope.launch {
            // Phase 1: Spring-pop blue checkmark & fade title
            checkedVisualIds = checkedVisualIds + reminder.id
            delay(230L)

            if (willStayActive) {
                // Recurring with due date: commit reschedule and bounce back cleanly
                viewModel.toggleComplete(reminder.id)
                delay(140L)
                checkedVisualIds = checkedVisualIds - reminder.id
            } else {
                // Phase 2: Collapse row smoothly while odometer counter rolls down
                collapsingIds = collapsingIds + reminder.id
                delay(300L)

                // Phase 3: Persist completion in Room + update widgets
                viewModel.toggleComplete(reminder.id)
                delay(80L)
                checkedVisualIds = checkedVisualIds - reminder.id
                collapsingIds = collapsingIds - reminder.id
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "Напоминания",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                },
                actions = {
                    if (completedReminders.isNotEmpty()) {
                        IconButton(onClick = { viewModel.toggleShowCompleted() }) {
                            Icon(
                                imageVector = if (showCompleted) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (showCompleted) {
                                    "Скрыть выполненные"
                                } else {
                                    "Показать выполненные"
                                },
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { widgetMenuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Widgets,
                                contentDescription = "Добавить виджет на экран",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = widgetMenuExpanded,
                            onDismissRequest = { widgetMenuExpanded = false },
                            containerColor = if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color.White,
                            tonalElevation = 0.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Добавить большой виджет") },
                                onClick = {
                                    widgetMenuExpanded = false
                                    onRequestPinLargeWidget()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Добавить компактный виджет") },
                                onClick = {
                                    widgetMenuExpanded = false
                                    onRequestPinCompactWidget()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingReminder = null
                    editorOpen = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = "Новое напоминание",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OdometerCounter(
                            count = displayedActiveCount,
                            style = TextStyle(
                                fontFamily = InterDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                lineHeight = 38.sp,
                                letterSpacing = (-0.8).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "активных",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    if (completedReminders.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 5.dp)
                        ) {
                            Text(
                                text = "Выполнено:",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            OdometerCounter(
                                count = completedReminders.size,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (activeReminders.isEmpty()) {
                item(key = "empty_state") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Нет активных напоминаний",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Text(
                                text = "Нажмите «Новое напоминание», чтобы добавить задачу или день рождения",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            } else {
                item(key = "active_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            activeReminders.forEachIndexed { index, reminder ->
                                key(reminder.id) {
                                    val isCollapsing = reminder.id in collapsingIds
                                    val isVisuallyChecked = reminder.id in checkedVisualIds

                                    AnimatedVisibility(
                                        visible = !isCollapsing,
                                        enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                                        exit = shrinkVertically(
                                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                                            shrinkTowards = Alignment.Top
                                        ) + fadeOut(tween(220)) + slideOutHorizontally(
                                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                                            targetOffsetX = { it / 8 }
                                        )
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            ReminderRow(
                                                reminder = reminder,
                                                visuallyChecked = isVisuallyChecked,
                                                onToggle = { triggerAnimatedComplete(reminder) },
                                                onClick = {
                                                    if (!isVisuallyChecked) {
                                                        editingReminder = reminder
                                                        editorOpen = true
                                                    }
                                                }
                                            )
                                            if (index < activeReminders.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                                                    thickness = 0.5.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (completedReminders.isNotEmpty()) {
                item(key = "completed_section") {
                    AnimatedVisibility(visible = showCompleted) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Выполненные (${completedReminders.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                TextButton(onClick = { viewModel.clearCompleted() }) {
                                    Text(
                                        text = "Очистить",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    completedReminders.forEachIndexed { index, reminder ->
                                        key(reminder.id) {
                                            ReminderRow(
                                                reminder = reminder,
                                                visuallyChecked = true,
                                                onToggle = { viewModel.toggleComplete(reminder.id) },
                                                onClick = {
                                                    editingReminder = reminder
                                                    editorOpen = true
                                                }
                                            )
                                            if (index < completedReminders.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                                                    thickness = 0.5.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editorOpen) {
        ReminderEditorSheet(
            initialReminder = editingReminder,
            onDismiss = { editorOpen = false },
            onSave = { title, notes, dueAtMillis, repeatRule ->
                if (dueAtMillis != null) {
                    onRequestNotificationPermission()
                }
                viewModel.saveReminder(
                    id = editingReminder?.id,
                    title = title,
                    notes = notes,
                    dueAtMillis = dueAtMillis,
                    repeatRule = repeatRule
                )
                editorOpen = false
            },
            onDelete = editingReminder?.let { existing ->
                {
                    viewModel.deleteReminder(existing.id)
                    editorOpen = false
                }
            }
        )
    }
}

@Composable
private fun ReminderRow(
    reminder: ReminderEntity,
    visuallyChecked: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val checked = reminder.isCompleted || visuallyChecked
    val overdue = !checked && DateTimeFormatters.isOverdue(reminder.dueAtMillis)

    val checkboxScale by animateFloatAsState(
        targetValue = if (visuallyChecked && !reminder.isCompleted) 1.14f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "checkbox_scale"
    )
    val checkboxFillColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "checkbox_fill"
    )
    val checkboxBorderColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(180),
        label = "checkbox_border"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (checked) 0.48f else 1f,
        animationSpec = tween(200),
        label = "row_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .scale(checkboxScale)
                .clip(CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(checkboxFillColor)
                    .border(
                        width = 1.8.dp,
                        color = checkboxBorderColor,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = checked,
                    enter = scaleIn(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(tween(140)),
                    exit = scaleOut(tween(120)) + fadeOut(tween(120))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Выполнено",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(contentAlpha),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = reminder.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (checked) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    }
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (reminder.notes.isNotBlank()) {
                Text(
                    text = reminder.notes,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (reminder.dueAtMillis != null || reminder.isRepeating) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    reminder.dueAtMillis?.let { due ->
                        Text(
                            text = DateTimeFormatters.formatDueDateTime(due),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (overdue) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        )
                    }
                    if (reminder.isRepeating) {
                        Text(
                            text = reminder.repeatRule.labelRu,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }

        if (reminder.isRepeating) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Repeat,
                contentDescription = reminder.repeatRule.labelRu,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .alpha(contentAlpha)
            )
        }
    }
}
