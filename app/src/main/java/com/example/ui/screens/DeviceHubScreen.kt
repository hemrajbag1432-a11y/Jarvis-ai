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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.device.ContactInfo
import com.example.device.InstalledAppInfo
import com.example.device.SmsMessageItem
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudDeepNavy
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.ObsidianVoid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceHubScreen(
  contacts: List<ContactInfo>,
  smsInbox: List<SmsMessageItem>,
  installedApps: List<InstalledAppInfo>,
  isFlashlightOn: Boolean,
  volumePercent: Int,
  hasCallAndContactsPermission: Boolean,
  hasSmsPermission: Boolean,
  draftedReplies: Map<String, String>,
  draftingSmsId: String?,
  onRequestPermissions: () -> Unit,
  onRefresh: () -> Unit,
  onToggleFlashlight: () -> Unit,
  onVolumeChange: (Int) -> Unit,
  onOpenSettingsPanel: (String) -> Unit,
  onOpenApp: (String) -> Unit,
  onMakeCall: (String) -> Unit,
  onEndCall: () -> Unit,
  onGenerateSmsReply: (SmsMessageItem) -> Unit,
  onUpdateDraftReply: (String, String) -> Unit,
  onSendSmsReply: (String, String, String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedSection by remember { mutableIntStateOf(0) } // 0=Controls, 1=Calls, 2=Messages

  Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(HudDeepNavy)
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text("Device Hub", style = MaterialTheme.typography.titleLarge, color = HudTextPrimary)
        Text(
          "Smartphone Controls, Calling & Messaging",
          style = MaterialTheme.typography.bodyMedium,
          color = HudTextSecondary,
        )
      }
      IconButton(onClick = onRefresh) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = "Refresh device data",
          tint = ArcCyan,
        )
      }
    }

    // Segmented selector
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp)
          .background(HudSurface, RoundedCornerShape(12.dp))
          .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      listOf("Controls", "Calls", "Messages").forEachIndexed { index, title ->
        val active = selectedSection == index
        Surface(
          onClick = { selectedSection = index },
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(9.dp),
          color = if (active) ArcCyan else HudSurface,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) ObsidianVoid else HudTextSecondary,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(vertical = 10.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1,
          )
        }
      }
    }

    when (selectedSection) {
      0 ->
        ControlsTab(
          installedApps = installedApps,
          isFlashlightOn = isFlashlightOn,
          volumePercent = volumePercent,
          onToggleFlashlight = onToggleFlashlight,
          onVolumeChange = onVolumeChange,
          onOpenSettingsPanel = onOpenSettingsPanel,
          onOpenApp = onOpenApp,
        )
      1 ->
        CallsTab(
          contacts = contacts,
          hasPermission = hasCallAndContactsPermission,
          onRequestPermissions = onRequestPermissions,
          onMakeCall = onMakeCall,
          onEndCall = onEndCall,
        )
      2 ->
        MessagesTab(
          smsInbox = smsInbox,
          hasPermission = hasSmsPermission,
          draftedReplies = draftedReplies,
          draftingSmsId = draftingSmsId,
          onRequestPermissions = onRequestPermissions,
          onGenerateReply = onGenerateSmsReply,
          onUpdateDraft = onUpdateDraftReply,
          onSendReply = onSendSmsReply,
        )
    }
  }
}

@Composable
private fun ControlsTab(
  installedApps: List<InstalledAppInfo>,
  isFlashlightOn: Boolean,
  volumePercent: Int,
  onToggleFlashlight: () -> Unit,
  onVolumeChange: (Int) -> Unit,
  onOpenSettingsPanel: (String) -> Unit,
  onOpenApp: (String) -> Unit,
) {
  var appQuery by remember { mutableStateOf("") }
  val filteredApps =
    remember(installedApps, appQuery) {
      if (appQuery.isBlank()) installedApps
      else installedApps.filter { it.label.contains(appQuery.trim(), ignoreCase = true) }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        color = HudSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HudBorder),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text("Quick Hardware & Settings", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ControlActionButton(
              icon = if (isFlashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
              label = if (isFlashlightOn) "Torch On" else "Torch Off",
              active = isFlashlightOn,
              onClick = onToggleFlashlight,
              modifier = Modifier.weight(1f),
            )
            ControlActionButton(
              icon = Icons.Rounded.Wifi,
              label = "Wi-Fi",
              active = false,
              onClick = { onOpenSettingsPanel("wifi") },
              modifier = Modifier.weight(1f),
            )
            ControlActionButton(
              icon = Icons.Rounded.Bluetooth,
              label = "Bluetooth",
              active = false,
              onClick = { onOpenSettingsPanel("bluetooth") },
              modifier = Modifier.weight(1f),
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ControlActionButton(
              icon = Icons.Rounded.BrightnessHigh,
              label = "Display",
              active = false,
              onClick = { onOpenSettingsPanel("display") },
              modifier = Modifier.weight(1f),
            )
            ControlActionButton(
              icon = Icons.Rounded.BatteryChargingFull,
              label = "Battery",
              active = false,
              onClick = { onOpenSettingsPanel("battery") },
              modifier = Modifier.weight(1f),
            )
            ControlActionButton(
              icon = Icons.Rounded.Settings,
              label = "System",
              active = false,
              onClick = { onOpenSettingsPanel("general") },
              modifier = Modifier.weight(1f),
            )
          }

          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Media Volume", style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
            Text("$volumePercent%", style = MaterialTheme.typography.labelLarge, color = ArcCyan)
          }
          Slider(
            value = volumePercent.toFloat(),
            onValueChange = { onVolumeChange(it.toInt()) },
            valueRange = 0f..100f,
            colors =
              SliderDefaults.colors(
                thumbColor = ArcCyan,
                activeTrackColor = ArcCyan,
                inactiveTrackColor = HudBorder,
              ),
          )
        }
      }
    }

    item {
      Text(
        text = "Launch Installed Apps (${filteredApps.size})",
        style = MaterialTheme.typography.titleMedium,
        color = HudTextPrimary,
      )
      Spacer(modifier = Modifier.height(8.dp))
      OutlinedTextField(
        value = appQuery,
        onValueChange = { appQuery = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search apps on your phone...", color = HudTextMuted) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ArcCyan,
            unfocusedBorderColor = HudBorder,
            focusedContainerColor = HudSurface,
            unfocusedContainerColor = HudSurface,
            focusedTextColor = HudTextPrimary,
            unfocusedTextColor = HudTextPrimary,
          ),
      )
    }

    items(filteredApps.take(40), key = { it.packageName }) { app ->
      Surface(
        modifier = Modifier.fillMaxWidth().clickable { onOpenApp(app.label) },
        color = HudSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudBorder),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
            Text(
              app.packageName,
              style = MaterialTheme.typography.labelSmall,
              color = HudTextMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            imageVector = Icons.Rounded.Launch,
            contentDescription = "Open ${app.label}",
            tint = ArcCyan,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ControlActionButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.height(74.dp),
    shape = RoundedCornerShape(12.dp),
    color = if (active) ArcCyan else HudSurfaceElevated,
    border = BorderStroke(1.dp, if (active) ArcCyan else HudBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) ObsidianVoid else ArcCyan,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (active) ObsidianVoid else HudTextPrimary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun CallsTab(
  contacts: List<ContactInfo>,
  hasPermission: Boolean,
  onRequestPermissions: () -> Unit,
  onMakeCall: (String) -> Unit,
  onEndCall: () -> Unit,
) {
  var dialInput by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        color = HudSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HudBorder),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text("Voice & Quick Dialer", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = dialInput,
            onValueChange = { dialInput = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter phone number or contact name...", color = HudTextMuted) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ArcCyan,
                unfocusedBorderColor = HudBorder,
                focusedTextColor = HudTextPrimary,
                unfocusedTextColor = HudTextPrimary,
              ),
          )
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { if (dialInput.isNotBlank()) onMakeCall(dialInput) },
              modifier = Modifier.weight(1f).height(46.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = ObsidianVoid),
            ) {
              Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Call", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
              onClick = onEndCall,
              modifier = Modifier.weight(1f).height(46.dp),
              border = BorderStroke(1.dp, CrimsonAlert),
            ) {
              Icon(
                Icons.Rounded.CallEnd,
                contentDescription = null,
                tint = CrimsonAlert,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("End Call", color = CrimsonAlert)
            }
          }
        }
      }
    }

    if (!hasPermission) {
      item {
        PermissionPromptCard(
          title = "Calling & Contacts Permission Needed",
          description = "Allow Baby AI to read contacts and place or end phone calls when you ask.",
          onGrantClick = onRequestPermissions,
        )
      }
    } else if (contacts.isEmpty()) {
      item {
        Text(
          text = "No contacts found on this device.",
          style = MaterialTheme.typography.bodyMedium,
          color = HudTextSecondary,
        )
      }
    } else {
      item {
        Text("Contacts (${contacts.size})", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
      }
      items(contacts, key = { "${it.name}_${it.phoneNumber}" }) { contact ->
        Surface(
          color = HudSurface,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, HudBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(contact.name, style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
              Text(contact.phoneNumber, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
            }
            IconButton(onClick = { onMakeCall(contact.phoneNumber) }) {
              Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = "Call ${contact.name}",
                tint = ArcCyan,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MessagesTab(
  smsInbox: List<SmsMessageItem>,
  hasPermission: Boolean,
  draftedReplies: Map<String, String>,
  draftingSmsId: String?,
  onRequestPermissions: () -> Unit,
  onGenerateReply: (SmsMessageItem) -> Unit,
  onUpdateDraft: (String, String) -> Unit,
  onSendReply: (String, String, String?) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (!hasPermission) {
      item {
        PermissionPromptCard(
          title = "SMS Permission Needed",
          description = "Allow Baby AI to read incoming SMS messages and help compose or send replies.",
          onGrantClick = onRequestPermissions,
        )
      }
    } else if (smsInbox.isEmpty()) {
      item {
        Text(
          text = "No recent SMS messages found in your inbox.",
          style = MaterialTheme.typography.bodyMedium,
          color = HudTextSecondary,
        )
      }
    } else {
      items(smsInbox, key = { it.id }) { sms ->
        val draft = draftedReplies[sms.id]
        val isDrafting = draftingSmsId == sms.id
        val timeText =
          remember(sms.timestampMs) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(sms.timestampMs))
          }

        Surface(
          color = HudSurface,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, HudBorder),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = sms.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = ArcCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Text(timeText, style = MaterialTheme.typography.labelSmall, color = HudTextMuted)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(sms.body, style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
            Spacer(modifier = Modifier.height(10.dp))

            if (draft == null) {
              OutlinedButton(
                onClick = { onGenerateReply(sms) },
                enabled = !isDrafting,
                border = BorderStroke(1.dp, ArcCyan),
              ) {
                if (isDrafting) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = ArcCyan,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Generating reply...", color = ArcCyan)
                } else {
                  Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = ArcCyan,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("AI Draft Reply", color = ArcCyan)
                }
              }
            } else {
              OutlinedTextField(
                value = draft,
                onValueChange = { onUpdateDraft(sms.id, it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("AI Reply Draft", color = ArcCyan) },
                colors =
                  OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArcCyan,
                    unfocusedBorderColor = HudBorder,
                    focusedTextColor = HudTextPrimary,
                    unfocusedTextColor = HudTextPrimary,
                  ),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedButton(
                  onClick = { onGenerateReply(sms) },
                  modifier = Modifier.weight(1f),
                  border = BorderStroke(1.dp, HudBorder),
                ) {
                  Text("Regenerate", color = HudTextPrimary)
                }
                Button(
                  onClick = { onSendReply(sms.sender, draft, sms.id) },
                  modifier = Modifier.weight(1f),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = ArcCyan,
                      contentColor = ObsidianVoid,
                    ),
                ) {
                  Text("Send SMS", fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionPromptCard(
  title: String,
  description: String,
  onGrantClick: () -> Unit,
) {
  Surface(
    color = HudSurfaceElevated,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, ArcGold.copy(alpha = 0.65f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = ArcGold)
      Spacer(modifier = Modifier.height(6.dp))
      Text(description, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
      Spacer(modifier = Modifier.height(12.dp))
      Button(
        onClick = onGrantClick,
        colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = ObsidianVoid),
      ) {
        Text("Grant Permissions", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}
