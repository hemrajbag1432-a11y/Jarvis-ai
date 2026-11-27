package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.babyAiDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "baby_ai_preferences")

data class UserPreferences(
  val language: AssistantLanguage = AssistantLanguage.AUTO,
  val wakeWordEnabled: Boolean = false,
  val backgroundServiceEnabled: Boolean = false,
  val autoSpeakEnabled: Boolean = true,
  val speechRate: Float = 1.0f,
  val speechPitch: Float = 1.0f,
  val confirmBeforeSendingSms: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val LANGUAGE = stringPreferencesKey("language_code")
    val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
    val BACKGROUND_SERVICE = booleanPreferencesKey("background_service_enabled")
    val AUTO_SPEAK = booleanPreferencesKey("auto_speak_enabled")
    val SPEECH_RATE = floatPreferencesKey("speech_rate")
    val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
    val CONFIRM_SMS = booleanPreferencesKey("confirm_before_sending_sms")
  }

  val preferencesFlow: Flow<UserPreferences> =
    context.babyAiDataStore.data.map { prefs ->
      UserPreferences(
        language = AssistantLanguage.fromCode(prefs[Keys.LANGUAGE]),
        wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: false,
        backgroundServiceEnabled = prefs[Keys.BACKGROUND_SERVICE] ?: false,
        autoSpeakEnabled = prefs[Keys.AUTO_SPEAK] ?: true,
        speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
        speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.0f,
        confirmBeforeSendingSms = prefs[Keys.CONFIRM_SMS] ?: true,
      )
    }

  suspend fun setLanguage(language: AssistantLanguage) {
    context.babyAiDataStore.edit { it[Keys.LANGUAGE] = language.code }
  }

  suspend fun setWakeWordEnabled(enabled: Boolean) {
    context.babyAiDataStore.edit { it[Keys.WAKE_WORD] = enabled }
  }

  suspend fun setBackgroundServiceEnabled(enabled: Boolean) {
    context.babyAiDataStore.edit { it[Keys.BACKGROUND_SERVICE] = enabled }
  }

  suspend fun setAutoSpeakEnabled(enabled: Boolean) {
    context.babyAiDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
  }

  suspend fun setSpeechRate(rate: Float) {
    context.babyAiDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
  }

  suspend fun setSpeechPitch(pitch: Float) {
    context.babyAiDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.4f) }
  }

  suspend fun setConfirmBeforeSendingSms(confirm: Boolean) {
    context.babyAiDataStore.edit { it[Keys.CONFIRM_SMS] = confirm }
  }
}
