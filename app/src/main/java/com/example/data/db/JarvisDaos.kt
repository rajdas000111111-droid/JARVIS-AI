package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
  @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
  fun observeMessages(): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
  suspend fun getRecentMessages(limit: Int): List<ChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessage(message: ChatMessageEntity): Long

  @Query("UPDATE chat_messages SET actionStatus = :status WHERE id = :id")
  suspend fun updateActionStatus(id: Long, status: String)

  @Query("DELETE FROM chat_messages WHERE id = :id")
  suspend fun deleteMessage(id: Long)

  @Query("DELETE FROM chat_messages")
  suspend fun clearAll()
}

@Dao
interface NoteDao {
  @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
  fun observeNotes(): Flow<List<NoteEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNote(note: NoteEntity): Long

  @Update
  suspend fun updateNote(note: NoteEntity)

  @Query("DELETE FROM notes WHERE id = :id")
  suspend fun deleteNote(id: Long)

  @Query("DELETE FROM notes")
  suspend fun clearAll()
}

@Dao
interface ReminderDao {
  @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, triggerAtMillis ASC")
  fun observeReminders(): Flow<List<ReminderEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertReminder(reminder: ReminderEntity): Long

  @Query("UPDATE reminders SET isCompleted = :completed WHERE id = :id")
  suspend fun setCompleted(id: Long, completed: Boolean)

  @Query("DELETE FROM reminders WHERE id = :id")
  suspend fun deleteReminder(id: Long)

  @Query("DELETE FROM reminders")
  suspend fun clearAll()
}

@Dao
interface TaskDao {
  @Query("SELECT * FROM smart_tasks ORDER BY isCompleted ASC, createdAt DESC")
  fun observeTasks(): Flow<List<TaskEntity>>

  @Query("SELECT * FROM smart_tasks WHERE isCompleted = 0 ORDER BY createdAt DESC")
  suspend fun getPendingTasks(): List<TaskEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTask(task: TaskEntity): Long

  @Update
  suspend fun updateTask(task: TaskEntity)

  @Query("DELETE FROM smart_tasks WHERE id = :id")
  suspend fun deleteTask(id: Long)

  @Query("DELETE FROM smart_tasks")
  suspend fun clearAll()
}

@Dao
interface MemoryFactDao {
  @Query("SELECT * FROM memory_facts ORDER BY createdAt DESC")
  fun observeMemories(): Flow<List<MemoryFactEntity>>

  @Query("SELECT * FROM memory_facts ORDER BY createdAt DESC")
  suspend fun getAllMemories(): List<MemoryFactEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMemory(fact: MemoryFactEntity): Long

  @Query("DELETE FROM memory_facts WHERE id = :id")
  suspend fun deleteMemory(id: Long)

  @Query("DELETE FROM memory_facts")
  suspend fun clearAll()
}

@Dao
interface CapturedNotificationDao {
  @Query("SELECT * FROM captured_notifications ORDER BY timestamp DESC LIMIT 100")
  fun observeNotifications(): Flow<List<CapturedNotificationEntity>>

  @Query("SELECT * FROM captured_notifications WHERE isRead = 0 ORDER BY timestamp DESC LIMIT 20")
  suspend fun getUnreadNotifications(): List<CapturedNotificationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNotification(notification: CapturedNotificationEntity): Long

  @Query("UPDATE captured_notifications SET isRead = 1")
  suspend fun markAllRead()

  @Query("DELETE FROM captured_notifications WHERE id = :id")
  suspend fun deleteNotification(id: Long)

  @Query("DELETE FROM captured_notifications")
  suspend fun clearAll()
}
