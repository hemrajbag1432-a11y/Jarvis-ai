package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AssistantLanguage
import com.example.data.local.UserPreferences
import com.example.device.PermissionGroupStatus
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcGold
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudDeepNavy
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.ObsidianVoid

@Composable
fun SettingsScreen(
  preferences: UserPreferences,
  serviceRunning: Boolean,
  permissionGroups: List<PermissionGroupStatus>,
  onSelectLanguage: (AssistantLanguage) -> Unit,
  onToggleWakeWord: (Boolean) -> Unit,
  onToggleBackgroundService: (Boolean) -> Unit,
  onToggleAutoSpeak: (Boolean) -> Unit,
  onSpeechRateChange: (Float) -> Unit,
  onSpeechPitchChange: (Float) -> Unit,
  onToggleConfirmSms: (Boolean) -> Unit,
  onTestVoice: () -> Unit,
  onRequestPermissions: (List<String>) -> Unit,
  onOpenAppPermissionsSettings: () -> Unit,
  onOpenBatterySettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(HudDeepNavy)
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text("Settings", style = MaterialTheme.typography.titleLarge, color = HudTextPrimary)
        Text(
          "Voice, Languages, Background Service & Permissions",
          style = MaterialTheme.typography.bodyMedium,
          color = HudTextSecondary,
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Language Card
      item {
        SectionCard(title = "Language Support") {
          Text(
            text = "Choose how Baby AI listens and speaks (English, Hindi, or Sambalpuri).",
            style = MaterialTheme.typography.bodyMedium,
            color = HudTextSecondary,
          )
          Spacer(modifier = Modifier.height(8.dp))
          AssistantLanguage.entries.forEach { lang ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onSelectLanguage(lang) }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = preferences.language == lang,
                onClick = { onSelectLanguage(lang) },
                colors =
                  RadioButtonDefaults.colors(
                    selectedColor = ArcCyan,
                    unselectedColor = HudTextSecondary,
                  ),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = lang.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = HudTextPrimary,
              )
            }
          }
        }
      }

      // Voice & Wake Word Card
      item {
        SectionCard(title = "Voice & Wake Word") {
          SettingSwitchRow(
            title = "\"Hey Baby\" Wake Word",
            subtitle = "Listen continuously for \"Hey Baby\" while Baby AI is active.",
            checked = preferences.wakeWordEnabled,
            onCheckedChange = onToggleWakeWord,
          )
          Spacer(modifier = Modifier.height(10.dp))
          SettingSwitchRow(
            title = "Speak AI Replies Aloud",
            subtitle = "Automatically read responses using natural Android TTS voice.",
            checked = preferences.autoSpeakEnabled,
            onCheckedChange = onToggleAutoSpeak,
          )
          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Voice Speed", style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
            Text(
              String.format("%.2fx", preferences.speechRate),
              style = MaterialTheme.typography.labelLarge,
              color = ArcCyan,
            )
          }
          Slider(
            value = preferences.speechRate,
            onValueChange = onSpeechRateChange,
            valueRange = 0.7f..1.4f,
            colors =
              SliderDefaults.colors(
                thumbColor = ArcCyan,
                activeTrackColor = ArcCyan,
                inactiveTrackColor = HudBorder,
              ),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Voice Pitch", style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
            Text(
              String.format("%.2fx", preferences.speechPitch),
              style = MaterialTheme.typography.labelLarge,
              color = ArcCyan,
            )
          }
          Slider(
            value = preferences.speechPitch,
            onValueChange = onSpeechPitchChange,
            valueRange = 0.75f..1.3f,
            colors =
              SliderDefaults.colors(
                thumbColor = ArcCyan,
                activeTrackColor = ArcCyan,
                inactiveTrackColor = HudBorder,
              ),
          )

          Spacer(modifier = Modifier.height(6.dp))
          OutlinedButton(
            onClick = onTestVoice,
            border = BorderStroke(1.dp, ArcCyan),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = ArcCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Test Voice Response", color = ArcCyan)
          }
        }
      }

      // Background Service & Safety Card
      item {
        SectionCard(title = "Background Service & Safety") {
          SettingSwitchRow(
            title = "Run Background Service",
            subtitle =
              if (serviceRunning) "Active foreground notification keeps Baby AI accessible when minimized."
              else "Keep a persistent quick-listen notification when minimized.",
            checked = serviceRunning || preferences.backgroundServiceEnabled,
            onCheckedChange = onToggleBackgroundService,
          )
          Spacer(modifier = Modifier.height(10.dp))
          SettingSwitchRow(
            title = "Confirm Before Sending SMS",
            subtitle = "Show an editable confirmation box before dispatching text messages.",
            checked = preferences.confirmBeforeSendingSms,
            onCheckedChange = onToggleConfirmSms,
          )
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = onOpenBatterySettings,
            border = BorderStroke(1.dp, HudBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Battery Optimization Settings", color = HudTextPrimary)
          }
        }
      }

      // Permissions Card
      item {
        SectionCard(title = "Android Permissions") {
          Text(
            text = "Grant only what you want Baby AI to access. You can review or revoke permissions anytime.",
            style = MaterialTheme.typography.bodyMedium,
            color = HudTextSecondary,
          )
          Spacer(modifier = Modifier.height(10.dp))

          permissionGroups.forEach { group ->
            Surface(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              color = HudSurfaceElevated,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, HudBorder),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector =
                        if (group.isGranted) Icons.Rounded.CheckCircle
                        else Icons.Rounded.WarningAmber,
                      contentDescription = null,
                      tint = if (group.isGranted) EmeraldOk else ArcGold,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = group.title,
                      style = MaterialTheme.typography.titleMedium,
                      color = HudTextPrimary,
                    )
                  }
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = group.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSecondary,
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (group.isGranted) {
                  Text(
                    text = "Granted",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldOk,
                  )
                } else {
                  Button(
                    onClick = { onRequestPermissions(group.permissions) },
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = ArcCyan,
                        contentColor = ObsidianVoid,
                      ),
                  ) {
                    Text("Allow", fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = onOpenAppPermissionsSettings,
            border = BorderStroke(1.dp, HudBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Open Android App Settings", color = HudTextPrimary)
          }
        }
      }

      // APK Build Info Card
      item {
        SectionCard(title = "APK Build & Security") {
          Text(
            text =
              "API keys are injected securely at build time from .env via the Secrets Gradle Plugin (never hardcoded in source). Build an installable APK with Android Studio (Build > Build APK(s)) or run ./gradlew assembleDebug in the project root.",
            style = MaterialTheme.typography.bodyMedium,
            color = HudTextSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun SectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  Surface(
    color = HudSurface,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, HudBorder),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = ArcCyan)
      Spacer(modifier = Modifier.height(10.dp))
      content()
    }
  }
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = ObsidianVoid,
          checkedTrackColor = ArcCyan,
          uncheckedThumbColor = HudTextSecondary,
          uncheckedTrackColor = HudSurfaceElevated,
          uncheckedBorderColor = HudBorder,
        ),
    )
  }
}
