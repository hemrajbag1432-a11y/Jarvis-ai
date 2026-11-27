package com.example

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AssistantLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.PendingSmsConfirmation
import com.example.device.ContactInfo
import com.example.device.DeviceActionResult
import com.example.device.IncomingSmsBus
import com.example.device.InstalledAppInfo
import com.example.device.PermissionGroupStatus
import com.example.device.PermissionHelper
import com.example.device.SmsMessageItem
import com.example.device.VoiceAssistantManager
import com.example.device.VoiceState
import com.example.service.BabyAiForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class OrbState {
  IDLE,
  WAKE_STANDBY,
  LISTENING,
  THINKING,
  SPEAKING,
}

class BabyAiViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as BabyAiApplication
  private val chatDao = app.container.database.chatDao()
  private val prefsRepo = app.container.preferences
  private val deviceControl = app.container.deviceControl
  val geminiRepo = app.container.geminiRepository

  val preferences: StateFlow<UserPreferences> =
    prefsRepo.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = UserPreferences(),
    )

  val messages: StateFlow<List<ChatMessageEntity>> =
    chatDao.observeMessages().stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val serviceRunning: StateFlow<Boolean> = BabyAiForegroundService.isRunning

  private val _isThinking = MutableStateFlow(false)
  val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _pendingSmsConfirmation = MutableStateFlow<PendingSmsConfirmation?>(null)
  val pendingSmsConfirmation: StateFlow<PendingSmsConfirmation?> =
    _pendingSmsConfirmation.asStateFlow()

  private val _contacts = MutableStateFlow<List<ContactInfo>>(emptyList())
  val contacts: StateFlow<List<ContactInfo>> = _contacts.asStateFlow()

  private val _smsInbox = MutableStateFlow<List<SmsMessageItem>>(emptyList())
  val smsInbox: StateFlow<List<SmsMessageItem>> = _smsInbox.asStateFlow()

  private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

  private val _permissionGroups =
    MutableStateFlow(PermissionHelper.getPermissionGroups(application))
  val permissionGroups: StateFlow<List<PermissionGroupStatus>> = _permissionGroups.asStateFlow()

  private val _isFlashlightOn = MutableStateFlow(false)
  val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

  private val _volumePercent = MutableStateFlow(deviceControl.getCurrentVolumePercent())
  val volumePercent: StateFlow<Int> = _volumePercent.asStateFlow()

  private val _draftedSmsReplies = MutableStateFlow<Map<String, String>>(emptyMap())
  val draftedSmsReplies: StateFlow<Map<String, String>> = _draftedSmsReplies.asStateFlow()

  private val _draftingSmsId = MutableStateFlow<String?>(null)
  val draftingSmsId: StateFlow<String?> = _draftingSmsId.asStateFlow()

  val voiceManager =
    VoiceAssistantManager(
      context = application,
      onCommandRecognized = { recognizedText ->
        sendUserMessage(recognizedText)
      },
      onWakeWordDetected = {
        _statusBanner.value = "Wake word \"Hey Baby\" detected"
      },
      onStatusMessage = { msg ->
        _statusBanner.value = msg
      },
    )

  val voiceState: StateFlow<VoiceState> = voiceManager.voiceState
  val rmsLevel: StateFlow<Float> = voiceManager.rmsLevel
  val partialTranscript: StateFlow<String> = voiceManager.partialTranscript

  init {
    viewModelScope.launch {
      preferences.collectLatest { prefs ->
        voiceManager.updateLanguage(prefs.language)
        voiceManager.setWakeWordMode(prefs.wakeWordEnabled)
      }
    }

    viewModelScope.launch {
      IncomingSmsBus.events.collect { event ->
        refreshDeviceData()
        val note = "New SMS from ${event.sender}: \"${event.body}\""
        _statusBanner.value = note
        if (preferences.value.autoSpeakEnabled) {
          voiceManager.speak(
            "New message from ${event.sender}. ${event.body}",
            rate = preferences.value.speechRate,
            pitch = preferences.value.speechPitch,
          )
        }
      }
    }

    refreshPermissionsAndDeviceData()
  }

  fun refreshPermissionsAndDeviceData() {
    _permissionGroups.value = PermissionHelper.getPermissionGroups(app)
    refreshDeviceData()
  }

  fun refreshDeviceData() {
    viewModelScope.launch(Dispatchers.IO) {
      val loadedContacts = deviceControl.getContacts(60)
      val loadedSms = deviceControl.readRecentSms(15)
      val loadedApps = deviceControl.getLaunchableApps()
      withContext(Dispatchers.Main) {
        _contacts.value = loadedContacts
        _smsInbox.value = loadedSms
        _installedApps.value = loadedApps
        _volumePercent.value = deviceControl.getCurrentVolumePercent()
      }
    }
  }

  fun onMicOrbClick() {
    when (voiceState.value) {
      VoiceState.LISTENING -> voiceManager.stopListening()
      VoiceState.SPEAKING -> voiceManager.stopSpeaking()
      else -> voiceManager.startCommandListening()
    }
  }

  fun startListeningFromIntent() {
    voiceManager.startCommandListening()
  }

  fun sendUserMessage(rawText: String) {
    val text = rawText.trim()
    if (text.isBlank() || _isThinking.value) return

    val prefs = preferences.value
    viewModelScope.launch {
      _isThinking.value = true
      _statusBanner.value = null

      val historySnapshot = withContext(Dispatchers.IO) { chatDao.getRecentMessages(14).reversed() }
      withContext(Dispatchers.IO) {
        chatDao.insertMessage(
          ChatMessageEntity(
            role = "user",
            content = text,
            languageCode = prefs.language.code,
          )
        )
      }

      val result =
        withContext(Dispatchers.IO) {
          geminiRepo.sendTurn(
            userMessage = text,
            history = historySnapshot,
            language = prefs.language,
            confirmBeforeSendingSms = prefs.confirmBeforeSendingSms,
          )
        }

      val actionLabel =
        result.executedActions.takeIf { it.isNotEmpty() }?.joinToString(" · ")
      val sourcesJson = geminiRepo.encodeSources(result.sources)

      withContext(Dispatchers.IO) {
        chatDao.insertMessage(
          ChatMessageEntity(
            role = "assistant",
            content = result.replyText,
            languageCode = prefs.language.code,
            sourcesJson = sourcesJson,
            actionLabel = actionLabel,
            isError = result.isError,
          )
        )
      }

      _pendingSmsConfirmation.value = result.pendingSms
      _isThinking.value = false
      refreshDeviceData()

      if (prefs.autoSpeakEnabled && !result.isError) {
        voiceManager.speak(
          text = result.replyText,
          rate = prefs.speechRate,
          pitch = prefs.speechPitch,
        )
      }
    }
  }

  fun confirmAndSendPendingSms(recipient: String, message: String) {
    val result = deviceControl.sendSms(recipient, message)
    _pendingSmsConfirmation.value = null
    _statusBanner.value = result.summary
    viewModelScope.launch(Dispatchers.IO) {
      chatDao.insertMessage(
        ChatMessageEntity(
          role = "assistant",
          content = result.summary,
          actionLabel = if (result.success) "SMS Sent" else "SMS Action",
          isError = !result.success,
        )
      )
    }
  }

  fun dismissPendingSms() {
    _pendingSmsConfirmation.value = null
  }

  fun generateAiReplyForSms(sms: SmsMessageItem) {
    viewModelScope.launch {
      _draftingSmsId.value = sms.id
      val reply =
        withContext(Dispatchers.IO) {
          geminiRepo.generateSmsReply(
            senderName = sms.displayName,
            incomingBody = sms.body,
            language = preferences.value.language,
          )
        }
      _draftedSmsReplies.value = _draftedSmsReplies.value + (sms.id to reply)
      _draftingSmsId.value = null
    }
  }

  fun updateDraftedSmsReply(smsId: String, text: String) {
    _draftedSmsReplies.value = _draftedSmsReplies.value + (smsId to text)
  }

  fun sendDirectSms(target: String, message: String, smsIdToClear: String? = null) {
    val result = deviceControl.sendSms(target, message)
    _statusBanner.value = result.summary
    if (result.success && smsIdToClear != null) {
      _draftedSmsReplies.value = _draftedSmsReplies.value - smsIdToClear
    }
  }

  fun makeCall(target: String): DeviceActionResult {
    val result = deviceControl.makePhoneCall(target)
    _statusBanner.value = result.summary
    return result
  }

  fun endActiveCall(): DeviceActionResult {
    val result = deviceControl.endPhoneCall()
    _statusBanner.value = result.summary
    return result
  }

  fun openInstalledApp(appName: String): DeviceActionResult {
    val result = deviceControl.openAppByName(appName)
    _statusBanner.value = result.summary
    return result
  }

  fun toggleFlashlight() {
    val result = deviceControl.toggleFlashlight()
    _isFlashlightOn.value = deviceControl.isFlashlightOn()
    _statusBanner.value = result.summary
  }

  fun setVolume(percent: Int) {
    val result = deviceControl.setVolumePercent(percent)
    _volumePercent.value = deviceControl.getCurrentVolumePercent()
    _statusBanner.value = result.summary
  }

  fun openSettingsPanel(panel: String) {
    val result = deviceControl.openSystemSettingsPanel(panel)
    _statusBanner.value = result.summary
  }

  fun setLanguage(language: AssistantLanguage) {
    viewModelScope.launch { prefsRepo.setLanguage(language) }
  }

  fun setWakeWordEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setWakeWordEnabled(enabled) }
  }

  fun setBackgroundServiceEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setBackgroundServiceEnabled(enabled)
      if (enabled) {
        BabyAiForegroundService.start(app)
      } else {
        BabyAiForegroundService.stop(app)
      }
    }
  }

  fun setAutoSpeakEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setAutoSpeakEnabled(enabled) }
  }

  fun setSpeechRate(rate: Float) {
    viewModelScope.launch { prefsRepo.setSpeechRate(rate) }
  }

  fun setSpeechPitch(pitch: Float) {
    viewModelScope.launch { prefsRepo.setSpeechPitch(pitch) }
  }

  fun setConfirmBeforeSendingSms(confirm: Boolean) {
    viewModelScope.launch { prefsRepo.setConfirmBeforeSendingSms(confirm) }
  }

  fun testVoiceResponse() {
    val sample =
      when (preferences.value.language) {
        AssistantLanguage.HINDI -> "नमस्ते, मैं बेबी एआई हूँ। बताइए, मैं आपकी क्या मदद कर सकती हूँ?"
        AssistantLanguage.SAMBALPURI ->
          "Johar! Muinn Baby AI aen. Kaha, muinn tumar kaena sahajya kari parbi?"
        else -> "Hello! I am Baby AI, ready to assist with calls, messages, search, and device control."
      }
    voiceManager.speak(
      text = sample,
      rate = preferences.value.speechRate,
      pitch = preferences.value.speechPitch,
    )
  }

  fun clearChatHistory() {
    viewModelScope.launch(Dispatchers.IO) { chatDao.clearAll() }
  }

  fun dismissStatusBanner() {
    _statusBanner.value = null
  }

  override fun onCleared() {
    voiceManager.destroy()
    super.onCleared()
  }
}
