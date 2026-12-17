package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    ChatMessageEntity::class,
    NoteEntity::class,
    ReminderEntity::class,
    TaskEntity::class,
    MemoryFactEntity::class,
    CapturedNotificationEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class JarvisDatabase : RoomDatabase() {
  abstract fun chatDao(): ChatDao
  abstract fun noteDao(): NoteDao
  abstract fun reminderDao(): ReminderDao
  abstract fun taskDao(): TaskDao
  abstract fun memoryFactDao(): MemoryFactDao
  abstract fun capturedNotificationDao(): CapturedNotificationDao

  companion object {
    @Volatile private var instance: JarvisDatabase? = null

    fun getInstance(context: Context): JarvisDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          JarvisDatabase::class.java,
          "jarvis_offline_memory.db",
        ).build().also { instance = it }
      }
    }
  }
}
