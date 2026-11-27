package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ChatMessageEntity::class], version = 1, exportSchema = false)
abstract class BabyAiDatabase : RoomDatabase() {
  abstract fun chatDao(): ChatDao

  companion object {
    @Volatile private var instance: BabyAiDatabase? = null

    fun getInstance(context: Context): BabyAiDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                BabyAiDatabase::class.java,
                "baby_ai_db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
