package com.example.device

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.telephony.SmsManager
import androidx.core.net.toUri

data class ContactInfo(val name: String, val phoneNumber: String)

data class SmsMessageItem(
  val id: String,
  val sender: String,
  val displayName: String,
  val body: String,
  val timestampMs: Long,
  val isIncoming: Boolean = true,
)

data class InstalledAppInfo(val label: String, val packageName: String)

data class DeviceActionResult(
  val success: Boolean,
  val summary: String,
  val requiresPermission: String? = null,
)

class DeviceControlManager(private val context: Context) {

  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
  private var isTorchOn = false

  fun isFlashlightOn(): Boolean = isTorchOn

  fun getContacts(limit: Int = 50): List<ContactInfo> {
    if (!PermissionHelper.hasContactsPermission(context)) return emptyList()
    val contacts = linkedMapOf<String, ContactInfo>()
    val projection =
      arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
      )
    try {
      context.contentResolver
        .query(
          ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
          projection,
          null,
          null,
          "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
        )
        ?.use { cursor ->
          val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
          val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
          while (cursor.moveToNext() && contacts.size < limit) {
            val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim() else null
            val number = if (numIdx >= 0) cursor.getString(numIdx)?.trim() else null
            if (!name.isNullOrBlank() && !number.isNullOrBlank()) {
              val key = "${name.lowercase()}:${number.filter { it.isDigit() }}"
              contacts.putIfAbsent(key, ContactInfo(name = name, phoneNumber = number))
            }
          }
        }
    } catch (_: SecurityException) {
      return emptyList()
    } catch (_: Exception) {
      return emptyList()
    }
    return contacts.values.toList()
  }

  fun findContactByName(query: String): List<ContactInfo> {
    val cleanQuery = query.trim().lowercase()
    if (cleanQuery.isBlank()) return emptyList()
    return getContacts(limit = 200).filter {
      it.name.lowercase().contains(cleanQuery) ||
        it.phoneNumber.replace(" ", "").contains(cleanQuery.replace(" ", ""))
    }
  }

  private fun resolveTargetToNumber(target: String): Pair<String, String?> {
    val cleaned = target.trim()
    val looksLikePhone = cleaned.count { it.isDigit() } >= 3 && cleaned.none { it.isLetter() }
    if (looksLikePhone) {
      return cleaned to null
    }
    val matches = findContactByName(cleaned)
    val best = matches.firstOrNull()
    return if (best != null) {
      best.phoneNumber to best.name
    } else {
      cleaned to null
    }
  }

  @SuppressLint("MissingPermission")
  fun makePhoneCall(target: String): DeviceActionResult {
    val (numberOrName, resolvedName) = resolveTargetToNumber(target)
    val dialable = numberOrName.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    if (dialable.isBlank()) {
      return DeviceActionResult(
        success = false,
        summary = "Could not find a phone number for \"$target\". Check Contacts permission or say the full number.",
        requiresPermission =
          if (!PermissionHelper.hasContactsPermission(context)) "READ_CONTACTS" else null,
      )
    }

    val label = if (resolvedName != null) "$resolvedName ($dialable)" else dialable

    return if (PermissionHelper.hasCallPermission(context)) {
      try {
        val intent =
          Intent(Intent.ACTION_CALL, "tel:$dialable".toUri()).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
          }
        context.startActivity(intent)
        DeviceActionResult(success = true, summary = "Calling $label.")
      } catch (e: Exception) {
        DeviceActionResult(success = false, summary = "Unable to place call: ${e.message}")
      }
    } else {
      try {
        val intent =
          Intent(Intent.ACTION_DIAL, "tel:$dialable".toUri()).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
          }
        context.startActivity(intent)
        DeviceActionResult(
          success = true,
          summary = "Opened phone dialer for $label (grant Phone Call permission for direct calling).",
          requiresPermission = "CALL_PHONE",
        )
      } catch (e: Exception) {
        DeviceActionResult(
          success = false,
          summary = "Call permission is required to place calls.",
          requiresPermission = "CALL_PHONE",
        )
      }
    }
  }

  @SuppressLint("MissingPermission")
  @Suppress("DEPRECATION")
  fun endPhoneCall(): DeviceActionResult {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
      return DeviceActionResult(
        success = false,
        summary = "Ending calls programmatically requires Android 9 (Pie) or newer.",
      )
    }
    if (!PermissionHelper.hasAnswerCallPermission(context)) {
      return DeviceActionResult(
        success = false,
        summary = "Answer/End Phone Calls permission is required to end calls by voice.",
        requiresPermission = "ANSWER_PHONE_CALLS",
      )
    }
    return try {
      val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
      val ended = telecomManager.endCall()
      if (ended) {
        DeviceActionResult(success = true, summary = "Call ended.")
      } else {
        DeviceActionResult(success = false, summary = "No active phone call found to end.")
      }
    } catch (e: Exception) {
      DeviceActionResult(success = false, summary = "Could not end call: ${e.message}")
    }
  }

  fun readRecentSms(limit: Int = 15): List<SmsMessageItem> {
    if (!PermissionHelper.hasReadSmsPermission(context)) return emptyList()
    val contactsByDigits =
      if (PermissionHelper.hasContactsPermission(context)) {
        getContacts(200).associate {
          it.phoneNumber.filter { ch -> ch.isDigit() }.takeLast(10) to it.name
        }
      } else {
        emptyMap()
      }

    val messages = mutableListOf<SmsMessageItem>()
    val projection =
      arrayOf(
        Telephony.Sms._ID,
        Telephony.Sms.ADDRESS,
        Telephony.Sms.BODY,
        Telephony.Sms.DATE,
      )
    try {
      context.contentResolver
        .query(
          Telephony.Sms.Inbox.CONTENT_URI,
          projection,
          null,
          null,
          "${Telephony.Sms.DATE} DESC",
        )
        ?.use { cursor ->
          val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
          val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
          val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
          val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
          while (cursor.moveToNext() && messages.size < limit) {
            val id = if (idIdx >= 0) cursor.getString(idIdx) ?: "${messages.size}" else "${messages.size}"
            val address = if (addrIdx >= 0) cursor.getString(addrIdx) ?: "Unknown" else "Unknown"
            val body = if (bodyIdx >= 0) cursor.getString(bodyIdx) ?: "" else ""
            val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
            val tail = address.filter { it.isDigit() }.takeLast(10)
            val resolvedName =
              if (tail.length >= 6) contactsByDigits[tail] ?: address else address
            messages.add(
              SmsMessageItem(
                id = id,
                sender = address,
                displayName = resolvedName,
                body = body,
                timestampMs = date,
                isIncoming = true,
              )
            )
          }
        }
    } catch (_: SecurityException) {
      return emptyList()
    } catch (_: Exception) {
      return emptyList()
    }
    return messages
  }

  @Suppress("DEPRECATION")
  fun sendSms(target: String, message: String): DeviceActionResult {
    if (message.isBlank()) {
      return DeviceActionResult(success = false, summary = "Message text cannot be empty.")
    }
    val (numberOrName, resolvedName) = resolveTargetToNumber(target)
    val recipient = numberOrName.filter { it.isDigit() || it == '+' }
    if (recipient.isBlank()) {
      return DeviceActionResult(
        success = false,
        summary = "Could not find a phone number for \"$target\".",
      )
    }

    if (!PermissionHelper.hasSendSmsPermission(context)) {
      return try {
        val intent =
          Intent(Intent.ACTION_SENDTO, "smsto:$recipient".toUri()).apply {
            putExtra("sms_body", message)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
          }
        context.startActivity(intent)
        DeviceActionResult(
          success = true,
          summary = "Opened SMS app with your drafted reply for ${resolvedName ?: recipient}.",
          requiresPermission = "SEND_SMS",
        )
      } catch (e: Exception) {
        DeviceActionResult(
          success = false,
          summary = "Send SMS permission is required to send messages directly.",
          requiresPermission = "SEND_SMS",
        )
      }
    }

    return try {
      val smsManager =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          context.getSystemService(SmsManager::class.java)
        } else {
          SmsManager.getDefault()
        }
      val parts = smsManager.divideMessage(message)
      if (parts.size > 1) {
        smsManager.sendMultipartTextMessage(recipient, null, parts, null, null)
      } else {
        smsManager.sendTextMessage(recipient, null, message, null, null)
      }
      DeviceActionResult(
        success = true,
        summary = "SMS sent to ${resolvedName ?: recipient}.",
      )
    } catch (e: Exception) {
      DeviceActionResult(success = false, summary = "Failed to send SMS: ${e.message}")
    }
  }

  fun getLaunchableApps(): List<InstalledAppInfo> {
    val pm = context.packageManager
    val launcherIntent =
      Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
    val resolveInfos =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION") pm.queryIntentActivities(launcherIntent, 0)
      }
    return resolveInfos
      .mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
        if (label.isBlank()) return@mapNotNull null
        InstalledAppInfo(label = label, packageName = pkg)
      }
      .distinctBy { it.packageName }
      .sortedBy { it.label.lowercase() }
  }

  fun openAppByName(appName: String): DeviceActionResult {
    val query = appName.trim().lowercase()
    if (query.isBlank()) {
      return DeviceActionResult(success = false, summary = "Please specify which app to open.")
    }

    // Direct system shortcuts for common requests
    when {
      query.contains("settings") -> return openSystemSettingsPanel("general")
      query.contains("camera") -> {
        try {
          val camIntent =
            Intent("android.media.action.IMAGE_CAPTURE").apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
          if (camIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(camIntent)
            return DeviceActionResult(success = true, summary = "Opened Camera.")
          }
        } catch (_: Exception) {}
      }
    }

    val apps = getLaunchableApps()
    val exact = apps.firstOrNull { it.label.lowercase() == query }
    val startsWith = apps.firstOrNull { it.label.lowercase().startsWith(query) }
    val contains = apps.firstOrNull { it.label.lowercase().contains(query) }
    val pkgContains = apps.firstOrNull { it.packageName.lowercase().contains(query) }
    val matched = exact ?: startsWith ?: contains ?: pkgContains

    if (matched == null) {
      return DeviceActionResult(
        success = false,
        summary = "I couldn't find an installed app matching \"$appName\".",
      )
    }

    val launchIntent = context.packageManager.getLaunchIntentForPackage(matched.packageName)
    return if (launchIntent != null) {
      launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(launchIntent)
      DeviceActionResult(success = true, summary = "Opened ${matched.label}.")
    } else {
      DeviceActionResult(success = false, summary = "Unable to launch ${matched.label}.")
    }
  }

  fun toggleFlashlight(enable: Boolean? = null): DeviceActionResult {
    return try {
      val cameraId =
        cameraManager.cameraIdList.firstOrNull { id ->
          val hasFlash =
            cameraManager
              .getCameraCharacteristics(id)
              .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
          val lensFacing =
            cameraManager
              .getCameraCharacteristics(id)
              .get(CameraCharacteristics.LENS_FACING)
          hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
        }
          ?: cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager
              .getCameraCharacteristics(id)
              .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
          }

      if (cameraId == null) {
        return DeviceActionResult(
          success = false,
          summary = "No flashlight hardware detected on this device.",
        )
      }
      val targetState = enable ?: !isTorchOn
      cameraManager.setTorchMode(cameraId, targetState)
      isTorchOn = targetState
      DeviceActionResult(
        success = true,
        summary = if (targetState) "Flashlight turned on." else "Flashlight turned off.",
      )
    } catch (e: Exception) {
      DeviceActionResult(success = false, summary = "Could not toggle flashlight: ${e.message}")
    }
  }

  fun getCurrentVolumePercent(): Int {
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    return ((current.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
  }

  fun setVolumePercent(percent: Int): DeviceActionResult {
    val clamped = percent.coerceIn(0, 100)
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val targetLevel = ((clamped / 100f) * max).toInt().coerceIn(0, max)
    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetLevel, 0)
    return DeviceActionResult(success = true, summary = "Media volume set to $clamped%.")
  }

  fun adjustVolume(direction: String): DeviceActionResult {
    return when (direction.lowercase()) {
      "up", "increase", "louder" -> {
        audioManager.adjustStreamVolume(
          AudioManager.STREAM_MUSIC,
          AudioManager.ADJUST_RAISE,
          AudioManager.FLAG_SHOW_UI,
        )
        DeviceActionResult(
          success = true,
          summary = "Volume increased to ${getCurrentVolumePercent()}%.",
        )
      }
      "down", "decrease", "quieter", "lower" -> {
        audioManager.adjustStreamVolume(
          AudioManager.STREAM_MUSIC,
          AudioManager.ADJUST_LOWER,
          AudioManager.FLAG_SHOW_UI,
        )
        DeviceActionResult(
          success = true,
          summary = "Volume decreased to ${getCurrentVolumePercent()}%.",
        )
      }
      "mute", "silent" -> {
        audioManager.adjustStreamVolume(
          AudioManager.STREAM_MUSIC,
          AudioManager.ADJUST_MUTE,
          AudioManager.FLAG_SHOW_UI,
        )
        DeviceActionResult(success = true, summary = "Media audio muted.")
      }
      "unmute" -> {
        audioManager.adjustStreamVolume(
          AudioManager.STREAM_MUSIC,
          AudioManager.ADJUST_UNMUTE,
          AudioManager.FLAG_SHOW_UI,
        )
        DeviceActionResult(success = true, summary = "Media audio unmuted.")
      }
      else -> DeviceActionResult(success = false, summary = "Unknown volume command: $direction")
    }
  }

  fun setBrightnessPercent(percent: Int): DeviceActionResult {
    val clamped = percent.coerceIn(5, 100)
    if (!Settings.System.canWrite(context)) {
      try {
        val intent =
          Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:${context.packageName}".toUri())
            .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        context.startActivity(intent)
      } catch (_: Exception) {
        openSystemSettingsPanel("display")
      }
      return DeviceActionResult(
        success = false,
        summary = "Please allow \"Modify system settings\" so Baby AI can adjust screen brightness.",
      )
    }

    return try {
      Settings.System.putInt(
        context.contentResolver,
        Settings.System.SCREEN_BRIGHTNESS_MODE,
        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
      )
      val value = ((clamped / 100f) * 255f).toInt().coerceIn(10, 255)
      Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
      DeviceActionResult(success = true, summary = "Screen brightness set to $clamped%.")
    } catch (e: Exception) {
      DeviceActionResult(success = false, summary = "Could not adjust brightness: ${e.message}")
    }
  }

  fun openSystemSettingsPanel(settingType: String): DeviceActionResult {
    val normalized = settingType.lowercase().trim()
    val intent =
      when {
        normalized.contains("wifi") || normalized.contains("wi-fi") || normalized.contains("internet") ->
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
          } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
          }
        normalized.contains("bluetooth") -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        normalized.contains("display") || normalized.contains("brightness") ->
          Intent(Settings.ACTION_DISPLAY_SETTINGS)
        normalized.contains("sound") || normalized.contains("volume") ->
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_VOLUME)
          } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
          }
        normalized.contains("battery") -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        normalized.contains("location") || normalized.contains("gps") ->
          Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        normalized.contains("app") ->
          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        else -> Intent(Settings.ACTION_SETTINGS)
      }.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }

    return try {
      context.startActivity(intent)
      DeviceActionResult(success = true, summary = "Opened $normalized settings.")
    } catch (e: Exception) {
      DeviceActionResult(success = false, summary = "Could not open settings: ${e.message}")
    }
  }

  fun setAlarm(hour: Int, minute: Int, message: String?): DeviceActionResult {
    val intent =
      Intent(AlarmClock.ACTION_SET_ALARM).apply {
        putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
        putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
        if (!message.isNullOrBlank()) {
          putExtra(AlarmClock.EXTRA_MESSAGE, message)
        }
        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
    return try {
      context.startActivity(intent)
      val formattedTime = String.format("%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
      DeviceActionResult(success = true, summary = "Alarm configured for $formattedTime.")
    } catch (e: Exception) {
      DeviceActionResult(success = false, summary = "Could not open Clock app: ${e.message}")
    }
  }

  fun setTimer(seconds: Int, message: String?): DeviceActionResult {
    val intent =
      Intent(AlarmClock.ACTION_SET_TIMER).apply {
        putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
        if (!message.isNullOrBlank()) {
          putExtra(AlarmClock.EXTRA_MESSAGE, message)
        }
        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
    return try {
      context.startActivity(intent)
      DeviceActionResult(success = true, summary = "Timer set for ${seconds}s.")
    } catch (e: Exception) {
      DeviceActionResult(success = false, summary = "Could not set timer: ${e.message}")
    }
  }
}
