package com.example

import android.app.Application
import com.example.data.local.BabyAiDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.GeminiApiService
import com.example.data.remote.GeminiRepository
import com.example.device.DeviceControlManager
import com.example.service.BabyAiForegroundService

class AppContainer(application: Application) {
  val database: BabyAiDatabase by lazy { BabyAiDatabase.getInstance(application) }
  val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(application) }
  val deviceControl: DeviceControlManager by lazy { DeviceControlManager(application) }
  val moshi by lazy { GeminiApiService.createMoshi() }
  val geminiApiService: GeminiApiService by lazy { GeminiApiService.create() }
  val geminiRepository: GeminiRepository by lazy {
    GeminiRepository(
      apiService = geminiApiService,
      deviceControl = deviceControl,
      moshi = moshi,
    )
  }
}

class BabyAiApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    BabyAiForegroundService.createNotificationChannel(this)
  }
}
