package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val role: String, // "user" | "assistant" | "system"
  val content: String,
  val languageCode: String = "auto",
  val timestampMs: Long = System.currentTimeMillis(),
  val sourcesJson: String? = null, // JSON array of {title, url}
  val actionLabel: String? = null, // e.g. "Dialed Mom · +91..."
  val isError: Boolean = false,
)
