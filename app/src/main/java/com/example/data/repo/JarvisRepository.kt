package com.example.data.repo

import com.example.data.db.ActionStatus
import com.example.data.db.CapturedNotificationEntity
import com.example.data.db.ChatMessageEntity
import com.example.data.db.JarvisDatabase
import com.example.data.db.MemoryFactEntity
import com.example.data.db.NoteEntity
import com.example.data.db.ReminderEntity
import com.example.data.db.TaskCategory
import com.example.data.db.TaskEntity
import kotlinx.coroutines.flow.Flow

class JarvisRepository(private val db: JarvisDatabase) {

  private val chatDao = db.chatDao()
  private val noteDao = db.noteDao()
  private val reminderDao = db.reminderDao()
  private val taskDao = db.taskDao()
  private val memoryDao = db.memoryFactDao()
  private val notificationDao = db.capturedNotificationDao()

  val messages: Flow<List<ChatMessageEntity>> = chatDao.observeMessages()
  val notes: Flow<List<NoteEntity>> = noteDao.observeNotes()
  val reminders: Flow<List<ReminderEntity>> = reminderDao.observeReminders()
  val tasks: Flow<List<TaskEntity>> = taskDao.observeTasks()
  val memories: Flow<List<MemoryFactEntity>> = memoryDao.observeMemories()
  val capturedNotifications: Flow<List<CapturedNotificationEntity>> =
    notificationDao.observeNotifications()

  suspend fun addMessage(message: ChatMessageEntity): Long = chatDao.insertMessage(message)

  suspend fun getRecentMessages(limit: Int = 12): List<ChatMessageEntity> =
    chatDao.getRecentMessages(limit).reversed()

  suspend fun updateActionStatus(messageId: Long, status: ActionStatus) {
    chatDao.updateActionStatus(messageId, status.name)
  }

  suspend fun deleteMessage(id: Long) = chatDao.deleteMessage(id)

  suspend fun clearChatHistory() = chatDao.clearAll()

  suspend fun addNote(title: String, content: String, tag: String = "General"): Long =
    noteDao.insertNote(NoteEntity(title = title, content = content, tag = tag))

  suspend fun deleteNote(id: Long) = noteDao.deleteNote(id)

  suspend fun addReminder(title: String, triggerAtMillis: Long): Long =
    reminderDao.insertReminder(ReminderEntity(title = title, triggerAtMillis = triggerAtMillis))

  suspend fun setReminderCompleted(id: Long, completed: Boolean) =
    reminderDao.setCompleted(id, completed)

  suspend fun deleteReminder(id: Long) = reminderDao.deleteReminder(id)

  suspend fun addTask(
    title: String,
    appName: String = "",
    category: TaskCategory = TaskCategory.GENERAL,
    rewardNote: String = "",
  ): Long =
    taskDao.insertTask(
      TaskEntity(
        title = title,
        appName = appName,
        category = category.name,
        rewardNote = rewardNote,
      )
    )

  suspend fun toggleTaskCompleted(task: TaskEntity) {
    val nextCompleted = !task.isCompleted
    taskDao.updateTask(
      task.copy(
        isCompleted = nextCompleted,
        completedCount = if (nextCompleted) task.completedCount + 1 else task.completedCount,
        lastCompletedAt = if (nextCompleted) System.currentTimeMillis() else task.lastCompletedAt,
      )
    )
  }

  suspend fun getPendingTasks(): List<TaskEntity> = taskDao.getPendingTasks()

  suspend fun deleteTask(id: Long) = taskDao.deleteTask(id)

  suspend fun addMemory(key: String, value: String, source: String = "User"): Long =
    memoryDao.insertMemory(MemoryFactEntity(factKey = key, factValue = value, source = source))

  suspend fun getAllMemories(): List<MemoryFactEntity> = memoryDao.getAllMemories()

  suspend fun deleteMemory(id: Long) = memoryDao.deleteMemory(id)

  suspend fun saveCapturedNotification(
    packageName: String,
    appLabel: String,
    title: String,
    text: String,
  ): Long =
    notificationDao.insertNotification(
      CapturedNotificationEntity(
        packageName = packageName,
        appLabel = appLabel,
        title = title,
        text = text,
      )
    )

  suspend fun getUnreadNotifications(): List<CapturedNotificationEntity> =
    notificationDao.getUnreadNotifications()

  suspend fun markNotificationsRead() = notificationDao.markAllRead()

  suspend fun deleteCapturedNotification(id: Long) = notificationDao.deleteNotification(id)

  suspend fun clearAllLocalData() {
    chatDao.clearAll()
    noteDao.clearAll()
    reminderDao.clearAll()
    taskDao.clearAll()
    memoryDao.clearAll()
    notificationDao.clearAll()
  }
}
