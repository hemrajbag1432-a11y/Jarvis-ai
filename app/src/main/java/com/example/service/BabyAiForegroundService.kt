package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BabyAiForegroundService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel(this)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      _isRunning.value = false
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
    _isRunning.value = true
    return START_STICKY
  }

  override fun onDestroy() {
    _isRunning.value = false
    super.onDestroy()
  }

  private fun buildNotification(): Notification {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
      }
    val openPending =
      PendingIntent.getActivity(
        this,
        101,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val listenIntent =
      Intent(this, MainActivity::class.java).apply {
        action = ACTION_TRIGGER_LISTEN
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
      }
    val listenPending =
      PendingIntent.getActivity(
        this,
        102,
        listenIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent = Intent(this, BabyAiForegroundService::class.java).apply { action = ACTION_STOP }
    val stopPending =
      PendingIntent.getService(
        this,
        103,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("Baby AI Active")
      .setContentText("Ready in background · Say \"Hey Baby\" or tap Listen")
      .setOngoing(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setContentIntent(openPending)
      .addAction(0, "Listen", listenPending)
      .addAction(0, "Stop", stopPending)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "baby_ai_background_channel"
    const val NOTIFICATION_ID = 7001
    const val ACTION_START = "com.example.babyai.ACTION_START_SERVICE"
    const val ACTION_STOP = "com.example.babyai.ACTION_STOP_SERVICE"
    const val ACTION_TRIGGER_LISTEN = "com.example.babyai.ACTION_TRIGGER_LISTEN"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun createNotificationChannel(context: Context) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            "Baby AI Background Assistant",
            NotificationManager.IMPORTANCE_LOW,
          ).apply {
            description = "Keeps Baby AI ready for voice commands in the background."
          }
        manager?.createNotificationChannel(channel)
      }
    }

    fun start(context: Context) {
      val intent = Intent(context, BabyAiForegroundService::class.java).apply { action = ACTION_START }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      val intent = Intent(context, BabyAiForegroundService::class.java).apply { action = ACTION_STOP }
      context.startService(intent)
    }
  }
}
