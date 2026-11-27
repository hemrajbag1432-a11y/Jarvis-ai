package com.example.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

data class PermissionGroupStatus(
  val id: String,
  val title: String,
  val description: String,
  val permissions: List<String>,
  val isGranted: Boolean,
)

object PermissionHelper {
  fun hasPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) ==
      PackageManager.PERMISSION_GRANTED
  }

  fun hasRecordAudio(context: Context): Boolean =
    hasPermission(context, Manifest.permission.RECORD_AUDIO)

  fun hasCallPermission(context: Context): Boolean =
    hasPermission(context, Manifest.permission.CALL_PHONE)

  fun hasAnswerCallPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      hasPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
    } else {
      true
    }
  }

  fun hasContactsPermission(context: Context): Boolean =
    hasPermission(context, Manifest.permission.READ_CONTACTS)

  fun hasReadSmsPermission(context: Context): Boolean =
    hasPermission(context, Manifest.permission.READ_SMS)

  fun hasSendSmsPermission(context: Context): Boolean =
    hasPermission(context, Manifest.permission.SEND_SMS)

  fun hasNotificationsPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
    } else {
      true
    }
  }

  fun coreAssistantPermissions(): Array<String> {
    val list =
      mutableListOf(
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_SMS,
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.SEND_SMS,
      )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      list.add(Manifest.permission.ANSWER_PHONE_CALLS)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      list.add(Manifest.permission.POST_NOTIFICATIONS)
    }
    return list.toTypedArray()
  }

  fun getPermissionGroups(context: Context): List<PermissionGroupStatus> {
    val callPerms =
      buildList {
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          add(Manifest.permission.ANSWER_PHONE_CALLS)
        }
        add(Manifest.permission.READ_CONTACTS)
      }

    val smsPerms =
      listOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.SEND_SMS,
      )

    val notifPerms =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(Manifest.permission.POST_NOTIFICATIONS)
      } else {
        emptyList()
      }

    return buildList {
      add(
        PermissionGroupStatus(
          id = "mic",
          title = "Microphone & Wake Word",
          description = "Needed to hear voice commands and detect \"Hey Baby\".",
          permissions = listOf(Manifest.permission.RECORD_AUDIO),
          isGranted = hasRecordAudio(context),
        )
      )
      add(
        PermissionGroupStatus(
          id = "calls",
          title = "Calling & Contacts",
          description = "Needed to call contacts by name and end calls via voice.",
          permissions = callPerms,
          isGranted = callPerms.all { hasPermission(context, it) },
        )
      )
      add(
        PermissionGroupStatus(
          id = "sms",
          title = "SMS Messaging",
          description = "Needed to read incoming texts and send AI-generated replies.",
          permissions = smsPerms,
          isGranted = smsPerms.all { hasPermission(context, it) },
        )
      )
      if (notifPerms.isNotEmpty()) {
        add(
          PermissionGroupStatus(
            id = "notifications",
            title = "Background Service Alerts",
            description = "Required on Android 13+ to run Baby AI in the background.",
            permissions = notifPerms,
            isGranted = hasNotificationsPermission(context),
          )
        )
      }
    }
  }
}
