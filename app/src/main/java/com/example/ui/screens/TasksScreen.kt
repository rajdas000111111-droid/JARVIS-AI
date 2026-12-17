package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.CapturedNotificationEntity
import com.example.data.db.MemoryFactEntity
import com.example.data.db.NoteEntity
import com.example.data.db.ReminderEntity
import com.example.data.db.TaskCategory
import com.example.data.db.TaskEntity
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisAzure
import com.example.ui.theme.JarvisBorder
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisNavy
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisVoid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
  tasks: List<TaskEntity>,
  notes: List<NoteEntity>,
  reminders: List<ReminderEntity>,
  memories: List<MemoryFactEntity>,
  capturedNotifications: List<CapturedNotificationEntity>,
  onAddTask: (title: String, appName: String, category: TaskCategory, rewardNote: String) -> Unit,
  onToggleTask: (TaskEntity) -> Unit,
  onDeleteTask: (Long) -> Unit,
  onAddNote: (title: String, content: String) -> Unit,
  onDeleteNote: (Long) -> Unit,
  onAddReminder: (title: String, delayMinutes: Int) -> Unit,
  onToggleReminder: (ReminderEntity) -> Unit,
  onDeleteReminder: (Long) -> Unit,
  onAddMemory: (key: String, value: String) -> Unit,
  onDeleteMemory: (Long) -> Unit,
  onDeleteNotification: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var showAddTaskDialog by remember { mutableStateOf(false) }
  var showAddNoteDialog by remember { mutableStateOf(false) }
  var showAddReminderDialog by remember { mutableStateOf(false) }
  var showAddMemoryDialog by remember { mutableStateOf(false) }

  val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = JarvisVoid,
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          when (selectedTab) {
            0 -> showAddTaskDialog = true
            1 -> showAddNoteDialog = true
            2 -> showAddMemoryDialog = true
          }
        },
        containerColor = JarvisCyan,
        contentColor = JarvisVoid,
        modifier = Modifier.testTag("tasks_add_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = "Add item")
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .background(Brush.verticalGradient(listOf(JarvisVoid, JarvisNavy.copy(alpha = 0.55f), JarvisVoid))),
    ) {
      Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
          text = "Tasks & Local Memory",
          style = MaterialTheme.typography.headlineSmall,
          color = JarvisCyan,
        )
        Text(
          text = "Stored 100% locally in encrypted-ready Android Room database.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      PrimaryTabRow(
        selectedTabIndex = selectedTab,
        containerColor = JarvisNavy,
        contentColor = JarvisCyan,
      ) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text("Tasks (${tasks.size})") },
          modifier = Modifier.testTag("tab_smart_tasks"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("Notes (${notes.size + reminders.size})") },
          modifier = Modifier.testTag("tab_notes_reminders"),
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text("Memory (${memories.size})") },
          modifier = Modifier.testTag("tab_memory_alerts"),
        )
      }

      when (selectedTab) {
        0 -> SmartTasksTab(
          tasks = tasks,
          onToggleTask = onToggleTask,
          onDeleteTask = onDeleteTask,
        )
        1 -> NotesAndRemindersTab(
          notes = notes,
          reminders = reminders,
          dateFormat = dateFormat,
          onOpenAddReminder = { showAddReminderDialog = true },
          onDeleteNote = onDeleteNote,
          onToggleReminder = onToggleReminder,
          onDeleteReminder = onDeleteReminder,
        )
        2 -> MemoryAndNotificationsTab(
          memories = memories,
          notifications = capturedNotifications,
          dateFormat = dateFormat,
          onDeleteMemory = onDeleteMemory,
          onDeleteNotification = onDeleteNotification,
        )
      }
    }
  }

  if (showAddTaskDialog) {
    AddTaskDialog(
      onDismiss = { showAddTaskDialog = false },
      onConfirm = { title, appName, cat, reward ->
        onAddTask(title, appName, cat, reward)
        showAddTaskDialog = false
      },
    )
  }

  if (showAddNoteDialog) {
    AddNoteDialog(
      onDismiss = { showAddNoteDialog = false },
      onConfirm = { title, content ->
        onAddNote(title, content)
        showAddNoteDialog = false
      },
    )
  }

  if (showAddReminderDialog) {
    AddReminderDialog(
      onDismiss = { showAddReminderDialog = false },
      onConfirm = { title, mins ->
        onAddReminder(title, mins)
        showAddReminderDialog = false
      },
    )
  }

  if (showAddMemoryDialog) {
    AddMemoryDialog(
      onDismiss = { showAddMemoryDialog = false },
      onConfirm = { key, value ->
        onAddMemory(key, value)
        showAddMemoryDialog = false
      },
    )
  }
}

@Composable
private fun SmartTasksTab(
  tasks: List<TaskEntity>,
  onToggleTask: (TaskEntity) -> Unit,
  onDeleteTask: (Long) -> Unit,
) {
  val completedTotal = tasks.count { it.isCompleted }
  val totalCompletions = tasks.sumOf { it.completedCount }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = JarvisSurfaceElevated,
        border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = JarvisEmerald)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Legitimate Task Tracker • $completedTotal/${tasks.size} Done ($totalCompletions Total Runs)",
              style = MaterialTheme.typography.labelLarge,
              color = JarvisEmerald,
            )
            Text(
              text = "Organizes check-ins, surveys, and reminders ethically. Never fakes ads, clicks, or CAPTCHAs.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (tasks.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Default.TaskAlt,
          title = "No Smart Tasks Yet",
          subtitle = "Tap + to track daily check-ins, legitimate earning-app milestones, or productivity tasks.",
        )
      }
    }

    items(tasks, key = { it.id }) { task ->
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated),
        border = BorderStroke(1.dp, if (task.isCompleted) JarvisEmerald.copy(alpha = 0.5f) else JarvisBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = { onToggleTask(task) },
            modifier = Modifier.testTag("toggle_task_${task.id}"),
          ) {
            Icon(
              imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
              contentDescription = "Toggle task completion",
              tint = if (task.isCompleted) JarvisEmerald else JarvisCyan,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = task.title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            val meta = listOfNotNull(
              task.category.replace("_", " "),
              task.appName.takeIf { it.isNotBlank() },
              task.rewardNote.takeIf { it.isNotBlank() },
              "Runs: ${task.completedCount}",
            ).joinToString(" • ")
            Text(
              text = meta,
              style = MaterialTheme.typography.labelSmall,
              color = JarvisAzure,
            )
          }
          IconButton(
            onClick = { onDeleteTask(task.id) },
            modifier = Modifier.testTag("delete_task_${task.id}"),
          ) {
            Icon(
              imageVector = Icons.Default.Delete,
              contentDescription = "Delete task",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
    item { Spacer(Modifier.height(72.dp)) }
  }
}

@Composable
private fun NotesAndRemindersTab(
  notes: List<NoteEntity>,
  reminders: List<ReminderEntity>,
  dateFormat: SimpleDateFormat,
  onOpenAddReminder: () -> Unit,
  onDeleteNote: (Long) -> Unit,
  onToggleReminder: (ReminderEntity) -> Unit,
  onDeleteReminder: (Long) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Offline Reminders (${reminders.size})",
          style = MaterialTheme.typography.titleMedium,
          color = JarvisAmber,
        )
        TextButton(
          onClick = onOpenAddReminder,
          modifier = Modifier.testTag("add_reminder_button"),
        ) {
          Icon(Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
          Text(" + Reminder")
        }
      }
    }

    if (reminders.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Default.Alarm,
          title = "No Reminders Scheduled",
          subtitle = "Say \"Remind me in 15 min\" or tap + Reminder to set an offline local alarm.",
        )
      }
    }

    items(reminders, key = { "rem_${it.id}" }) { reminder ->
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated),
        border = BorderStroke(1.dp, JarvisBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = reminder.isCompleted,
            onCheckedChange = { onToggleReminder(reminder) },
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(reminder.title, style = MaterialTheme.typography.bodyLarge)
            Text(
              text = dateFormat.format(Date(reminder.triggerAtMillis)),
              style = MaterialTheme.typography.labelSmall,
              color = JarvisAmber,
            )
          }
          IconButton(onClick = { onDeleteReminder(reminder.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete reminder")
          }
        }
      }
    }

    item {
      Spacer(Modifier.height(8.dp))
      Text(
        text = "Local Notes (${notes.size})",
        style = MaterialTheme.typography.titleMedium,
        color = JarvisCyan,
      )
    }

    if (notes.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Default.NoteAlt,
          title = "No Local Notes",
          subtitle = "Tap + to write a quick note or say \"Note: ...\" in Jarvis Chat.",
        )
      }
    }

    items(notes, key = { "note_${it.id}" }) { note ->
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated),
        border = BorderStroke(1.dp, JarvisBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(note.title, style = MaterialTheme.typography.titleMedium, color = JarvisCyan)
            Text(note.content, style = MaterialTheme.typography.bodyMedium)
            Text(
              text = "${note.tag} • ${dateFormat.format(Date(note.updatedAt))}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = { onDeleteNote(note.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete note")
          }
        }
      }
    }
    item { Spacer(Modifier.height(72.dp)) }
  }
}

@Composable
private fun MemoryAndNotificationsTab(
  memories: List<MemoryFactEntity>,
  notifications: List<CapturedNotificationEntity>,
  dateFormat: SimpleDateFormat,
  onDeleteMemory: (Long) -> Unit,
  onDeleteNotification: (Long) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Text(
        text = "User Preferences & Memory (${memories.size})",
        style = MaterialTheme.typography.titleMedium,
        color = JarvisCyan,
      )
    }

    if (memories.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Default.Psychology,
          title = "No Stored Preferences",
          subtitle = "Tell Jarvis \"Remember that I prefer concise replies\" or tap + to add a memory.",
        )
      }
    }

    items(memories, key = { "mem_${it.id}" }) { fact ->
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated),
        border = BorderStroke(1.dp, JarvisBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(fact.factKey, style = MaterialTheme.typography.labelMedium, color = JarvisAzure)
            Text(fact.factValue, style = MaterialTheme.typography.bodyLarge)
          }
          IconButton(onClick = { onDeleteMemory(fact.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete memory fact")
          }
        }
      }
    }

    item {
      Spacer(Modifier.height(8.dp))
      Text(
        text = "Approved App Notifications (${notifications.size})",
        style = MaterialTheme.typography.titleMedium,
        color = JarvisAzure,
      )
    }

    if (notifications.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Default.Notifications,
          title = "No Captured Notifications",
          subtitle = "Enable Notification Access & approve specific apps in Settings to let Jarvis read them.",
        )
      }
    }

    items(notifications, key = { "notif_${it.id}" }) { item ->
      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated),
        border = BorderStroke(1.dp, JarvisBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "${item.appLabel} • ${dateFormat.format(Date(item.timestamp))}",
              style = MaterialTheme.typography.labelSmall,
              color = JarvisCyan,
            )
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            if (item.text.isNotBlank()) {
              Text(item.text, style = MaterialTheme.typography.bodyMedium)
            }
          }
          IconButton(onClick = { onDeleteNotification(item.id) }) {
            Icon(Icons.Default.Delete, contentDescription = "Delete captured notification")
          }
        }
      }
    }
    item { Spacer(Modifier.height(72.dp)) }
  }
}

@Composable
private fun EmptyStateCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = JarvisSurfaceElevated.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, JarvisBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(icon, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(32.dp))
      Text(title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun AddTaskDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, String, TaskCategory, String) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var appName by remember { mutableStateOf("") }
  var rewardNote by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf(TaskCategory.EARNING_LEGIT) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Smart Task") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Task title") },
          singleLine = true,
          modifier = Modifier.testTag("dialog_task_title"),
        )
        OutlinedTextField(
          value = appName,
          onValueChange = { appName = it },
          label = { Text("App name (optional)") },
          singleLine = true,
        )
        OutlinedTextField(
          value = rewardNote,
          onValueChange = { rewardNote = it },
          label = { Text("Reward / milestone note (optional)") },
          singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(TaskCategory.EARNING_LEGIT, TaskCategory.DAILY_CHECKIN, TaskCategory.PRODUCTIVITY).forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat.name.take(7), style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(title, appName, selectedCategory, rewardNote) },
        enabled = title.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisVoid),
        modifier = Modifier.testTag("dialog_save_task_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun AddNoteDialog(onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
  var title by remember { mutableStateOf("") }
  var content by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Local Note") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, minLines = 3)
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(title, content) },
        enabled = title.isNotBlank() || content.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisVoid),
      ) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun AddReminderDialog(onDismiss: () -> Unit, onConfirm: (String, Int) -> Unit) {
  var title by remember { mutableStateOf("") }
  var minutesText by remember { mutableStateOf("15") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Schedule Offline Reminder") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reminder title") })
        OutlinedTextField(value = minutesText, onValueChange = { minutesText = it.filter(Char::isDigit) }, label = { Text("Delay in minutes") })
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(title, minutesText.toIntOrNull() ?: 15) },
        enabled = title.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisVoid),
      ) { Text("Schedule") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun AddMemoryDialog(onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
  var key by remember { mutableStateOf("") }
  var value by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Save Memory Preference") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Key (e.g., Name, Preference)") })
        OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value") })
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(key, value) },
        enabled = key.isNotBlank() && value.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisVoid),
      ) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
