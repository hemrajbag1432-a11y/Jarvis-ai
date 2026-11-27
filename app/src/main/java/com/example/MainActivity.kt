package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.device.PermissionHelper
import com.example.device.VoiceState
import com.example.service.BabyAiForegroundService
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.DeviceHubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanDim
import com.example.ui.theme.BabyAiTheme
import com.example.ui.theme.HudDeepNavy
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.ObsidianVoid

class MainActivity : ComponentActivity() {
  private val viewModel: BabyAiViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    handleLaunchIntent(intent)

    setContent {
      BabyAiTheme {
        BabyAiRoot(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleLaunchIntent(intent)
  }

  private fun handleLaunchIntent(intent: Intent?) {
    if (intent?.action == BabyAiForegroundService.ACTION_TRIGGER_LISTEN) {
      viewModel.startListeningFromIntent()
    }
  }
}

@Composable
private fun BabyAiRoot(viewModel: BabyAiViewModel) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var selectedTab by rememberSaveable { mutableIntStateOf(0) }

  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val messages by viewModel.messages.collectAsStateWithLifecycle()
  val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
  val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
  val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
  val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val pendingSms by viewModel.pendingSmsConfirmation.collectAsStateWithLifecycle()
  val contacts by viewModel.contacts.collectAsStateWithLifecycle()
  val smsInbox by viewModel.smsInbox.collectAsStateWithLifecycle()
  val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
  val permissionGroups by viewModel.permissionGroups.collectAsStateWithLifecycle()
  val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
  val volumePercent by viewModel.volumePercent.collectAsStateWithLifecycle()
  val draftedReplies by viewModel.draftedSmsReplies.collectAsStateWithLifecycle()
  val draftingSmsId by viewModel.draftingSmsId.collectAsStateWithLifecycle()
  val serviceRunning by viewModel.serviceRunning.collectAsStateWithLifecycle()

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
      viewModel.refreshPermissionsAndDeviceData()
    }

  // Request core mic permission gently on first run if needed, or let user control from Settings/Hub
  LaunchedEffect(Unit) {
    if (!PermissionHelper.hasRecordAudio(context)) {
      permissionLauncher.launch(PermissionHelper.coreAssistantPermissions())
    }
  }

  // Refresh permissions & device data whenever user returns to app
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionsAndDeviceData()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val orbState =
    when {
      isThinking -> OrbState.THINKING
      voiceState == VoiceState.LISTENING -> OrbState.LISTENING
      voiceState == VoiceState.SPEAKING -> OrbState.SPEAKING
      voiceState == VoiceState.WAKE_STANDBY -> OrbState.WAKE_STANDBY
      else -> OrbState.IDLE
    }

  Scaffold(
    modifier = Modifier.fillMaxSize().imePadding(),
    containerColor = ObsidianVoid,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    bottomBar = {
      NavigationBar(containerColor = HudDeepNavy) {
        NavigationBarItem(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = "Assistant") },
          label = { Text("Assistant", maxLines = 1) },
          colors =
            NavigationBarItemDefaults.colors(
              selectedIconColor = ArcCyan,
              selectedTextColor = ArcCyan,
              indicatorColor = ArcCyanDim,
              unselectedIconColor = HudTextSecondary,
              unselectedTextColor = HudTextSecondary,
            ),
        )
        NavigationBarItem(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          icon = { Icon(Icons.Rounded.Devices, contentDescription = "Device Hub") },
          label = { Text("Device Hub", maxLines = 1) },
          colors =
            NavigationBarItemDefaults.colors(
              selectedIconColor = ArcCyan,
              selectedTextColor = ArcCyan,
              indicatorColor = ArcCyanDim,
              unselectedIconColor = HudTextSecondary,
              unselectedTextColor = HudTextSecondary,
            ),
        )
        NavigationBarItem(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          icon = { Icon(Icons.Rounded.Tune, contentDescription = "Settings") },
          label = { Text("Settings", maxLines = 1) },
          colors =
            NavigationBarItemDefaults.colors(
              selectedIconColor = ArcCyan,
              selectedTextColor = ArcCyan,
              indicatorColor = ArcCyanDim,
              unselectedIconColor = HudTextSecondary,
              unselectedTextColor = HudTextSecondary,
            ),
        )
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      when (selectedTab) {
        0 ->
          AssistantScreen(
            messages = messages,
            orbState = orbState,
            rmsLevel = rmsLevel,
            partialTranscript = partialTranscript,
            language = preferences.language,
            wakeWordEnabled = preferences.wakeWordEnabled,
            statusBanner = statusBanner,
            pendingSms = pendingSms,
            decodeSources = { json -> viewModel.geminiRepo.decodeSources(json) },
            onOrbClick = {
              if (!PermissionHelper.hasRecordAudio(context)) {
                permissionLauncher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO))
              } else {
                viewModel.onMicOrbClick()
              }
            },
            onSendMessage = { viewModel.sendUserMessage(it) },
            onSelectLanguage = { viewModel.setLanguage(it) },
            onClearChat = { viewModel.clearChatHistory() },
            onDismissBanner = { viewModel.dismissStatusBanner() },
            onConfirmSms = { recipient, body -> viewModel.confirmAndSendPendingSms(recipient, body) },
            onDismissSms = { viewModel.dismissPendingSms() },
          )
        1 ->
          DeviceHubScreen(
            contacts = contacts,
            smsInbox = smsInbox,
            installedApps = installedApps,
            isFlashlightOn = isFlashlightOn,
            volumePercent = volumePercent,
            hasCallAndContactsPermission =
              PermissionHelper.hasCallPermission(context) &&
                PermissionHelper.hasContactsPermission(context),
            hasSmsPermission = PermissionHelper.hasReadSmsPermission(context),
            draftedReplies = draftedReplies,
            draftingSmsId = draftingSmsId,
            onRequestPermissions = {
              permissionLauncher.launch(PermissionHelper.coreAssistantPermissions())
            },
            onRefresh = { viewModel.refreshDeviceData() },
            onToggleFlashlight = { viewModel.toggleFlashlight() },
            onVolumeChange = { viewModel.setVolume(it) },
            onOpenSettingsPanel = { viewModel.openSettingsPanel(it) },
            onOpenApp = { viewModel.openInstalledApp(it) },
            onMakeCall = { viewModel.makeCall(it) },
            onEndCall = { viewModel.endActiveCall() },
            onGenerateSmsReply = { viewModel.generateAiReplyForSms(it) },
            onUpdateDraftReply = { id, text -> viewModel.updateDraftedSmsReply(id, text) },
            onSendSmsReply = { target, body, id -> viewModel.sendDirectSms(target, body, id) },
          )
        2 ->
          SettingsScreen(
            preferences = preferences,
            serviceRunning = serviceRunning,
            permissionGroups = permissionGroups,
            onSelectLanguage = { viewModel.setLanguage(it) },
            onToggleWakeWord = { enabled ->
              if (enabled && !PermissionHelper.hasRecordAudio(context)) {
                permissionLauncher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO))
              }
              viewModel.setWakeWordEnabled(enabled)
            },
            onToggleBackgroundService = { enabled ->
              if (enabled && !PermissionHelper.hasNotificationsPermission(context)) {
                permissionLauncher.launch(PermissionHelper.coreAssistantPermissions())
              }
              viewModel.setBackgroundServiceEnabled(enabled)
            },
            onToggleAutoSpeak = { viewModel.setAutoSpeakEnabled(it) },
            onSpeechRateChange = { viewModel.setSpeechRate(it) },
            onSpeechPitchChange = { viewModel.setSpeechPitch(it) },
            onToggleConfirmSms = { viewModel.setConfirmBeforeSendingSms(it) },
            onTestVoice = { viewModel.testVoiceResponse() },
            onRequestPermissions = { perms -> permissionLauncher.launch(perms.toTypedArray()) },
            onOpenAppPermissionsSettings = { viewModel.openSettingsPanel("app") },
            onOpenBatterySettings = { viewModel.openSettingsPanel("battery") },
          )
      }
    }
  }
}
