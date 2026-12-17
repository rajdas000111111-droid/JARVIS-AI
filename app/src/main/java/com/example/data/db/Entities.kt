package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class MessageRole {
  USER,
  ASSISTANT,
  SYSTEM,
}

enum class EngineSource {
  LITERT_LM,
  COMMAND_BRAIN,
  SYSTEM,
}

enum class ActionStatus {
  NONE,
  PENDING,
  EXECUTED,
  DECLINED,
  BLOCKED,
}

@Serializable
data class ProposedAction(
  val type: String, // OPEN_APP, CREATE_NOTE, SET_REMINDER, ADD_TASK, COMPLETE_TASK, READ_NOTIFICATIONS, SAVE_MEMORY, BLOCKED_POLICY
  val title: String,
  val summary: String,
  val targetPackage: String? = null,
  val targetAppName: String? = null,
  val noteTitle: String? = null,
  val noteContent: String? = null,
  val reminderTitle: String? = null,
  val reminderDelayMinutes: Int? = null,
  val taskTitle: String? = null,
  val taskCategory: String? = null,
  val taskRewardNote: String? = null,
  val memoryKey: String? = null,
  val memoryValue: String? = null,
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val role: String,
  val content: String,
  val languageCode: String = "en",
  val engineSource: String = EngineSource.COMMAND_BRAIN.name,
  val proposedActionJson: String? = null,
  val actionStatus: String = ActionStatus.NONE.name,
  val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notes")
data class NoteEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val content: String,
  val tag: String = "General",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reminders")
data class ReminderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val triggerAtMillis: Long,
  val isCompleted: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

enum class TaskCategory {
  GENERAL,
  EARNING_LEGIT,
  PRODUCTIVITY,
  DAILY_CHECKIN,
}

@Entity(tableName = "smart_tasks")
data class TaskEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val appName: String = "",
  val category: String = TaskCategory.GENERAL.name,
  val rewardNote: String = "",
  val isCompleted: Boolean = false,
  val completedCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
  val lastCompletedAt: Long? = null,
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val factKey: String,
  val factValue: String,
  val source: String = "User",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "captured_notifications")
data class CapturedNotificationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val packageName: String,
  val appLabel: String,
  val title: String,
  val text: String,
  val timestamp: Long = System.currentTimeMillis(),
  val isRead: Boolean = false,
)
