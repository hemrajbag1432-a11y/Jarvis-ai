package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.OrbState
import com.example.data.local.AssistantLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.remote.GroundingSource
import com.example.data.remote.PendingSmsConfirmation
import com.example.ui.components.ArcReactorOrb
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanDim
import com.example.ui.theme.ArcCyanSoft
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
fun AssistantScreen(
  messages: List<ChatMessageEntity>,
  orbState: OrbState,
  rmsLevel: Float,
  partialTranscript: String,
  language: AssistantLanguage,
  wakeWordEnabled: Boolean,
  statusBanner: String?,
  pendingSms: PendingSmsConfirmation?,
  decodeSources: (String?) -> List<GroundingSource>,
  onOrbClick: () -> Unit,
  onSendMessage: (String) -> Unit,
  onSelectLanguage: (AssistantLanguage) -> Unit,
  onClearChat: () -> Unit,
  onDismissBanner: () -> Unit,
  onConfirmSms: (String, String) -> Unit,
  onDismissSms: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var inputText by remember { mutableStateOf("") }
  var languageMenuOpen by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  Column(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
    // Compact Top Bar
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(HudDeepNavy)
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(
          text = "Baby AI",
          style = MaterialTheme.typography.titleLarge,
          color = HudTextPrimary,
        )
        Text(
          text =
            when (orbState) {
              OrbState.LISTENING -> "Listening to voice command"
              OrbState.THINKING -> "Processing request"
              OrbState.SPEAKING -> "Speaking reply"
              OrbState.WAKE_STANDBY -> "Wake word \"Hey Baby\" active"
              OrbState.IDLE -> "Ready · ${language.nativeLabel}"
            },
          style = MaterialTheme.typography.bodyMedium,
          color = if (orbState == OrbState.THINKING) ArcGold else ArcCyanSoft,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
          OutlinedButton(
            onClick = { languageMenuOpen = true },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, HudBorder),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Language,
              contentDescription = "Select language",
              tint = ArcCyan,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = language.nativeLabel,
              style = MaterialTheme.typography.labelLarge,
              color = HudTextPrimary,
              maxLines = 1,
            )
          }
          DropdownMenu(
            expanded = languageMenuOpen,
            onDismissRequest = { languageMenuOpen = false },
            modifier = Modifier.background(HudSurfaceElevated),
          ) {
            AssistantLanguage.entries.forEach { option ->
              DropdownMenuItem(
                text = {
                  Text(
                    text = option.displayName,
                    color = if (option == language) ArcCyan else HudTextPrimary,
                  )
                },
                onClick = {
                  onSelectLanguage(option)
                  languageMenuOpen = false
                },
              )
            }
          }
        }

        if (messages.isNotEmpty()) {
          IconButton(onClick = onClearChat) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Clear conversation",
              tint = HudTextSecondary,
            )
          }
        }
      }
    }

    // Optional transient status banner
    AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
      Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        color = HudSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudBorder),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = statusBanner.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = HudTextPrimary,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismissBanner, modifier = Modifier.size(32.dp)) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Dismiss",
              tint = HudTextSecondary,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }

    // Main Content: Either Hero Jarvis HUD (empty chat) or Compact HUD + Chat Stream
    if (messages.isEmpty()) {
      Column(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        ArcReactorOrb(
          orbState = orbState,
          rmsLevel = rmsLevel,
          onClick = onOrbClick,
          orbSize = 188.dp,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
          text =
            when {
              partialTranscript.isNotBlank() -> "\"$partialTranscript\""
              orbState == OrbState.LISTENING -> "Listening... speak your command"
              orbState == OrbState.THINKING -> "Thinking & checking tools..."
              orbState == OrbState.SPEAKING -> "Speaking — tap orb to stop"
              wakeWordEnabled -> "Say \"Hey Baby\" or tap the orb"
              else -> "Tap the orb or type a command below"
            },
          style = MaterialTheme.typography.titleMedium,
          color = if (partialTranscript.isNotBlank()) ArcCyan else HudTextPrimary,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "English · हिन्दी · ସମ୍ବଲପୁରୀ",
          style = MaterialTheme.typography.bodyMedium,
          color = HudTextSecondary,
        )

        Spacer(modifier = Modifier.height(22.dp))

        QuickCommandStrip(language = language, onSelectPrompt = onSendMessage)
      }
    } else {
      // Compact active Arc Reactor strip above conversation
      Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        color = HudSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HudBorder),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ArcReactorOrb(
            orbState = orbState,
            rmsLevel = rmsLevel,
            onClick = onOrbClick,
            orbSize = 64.dp,
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                when {
                  partialTranscript.isNotBlank() -> partialTranscript
                  orbState == OrbState.LISTENING -> "Listening now..."
                  orbState == OrbState.THINKING -> "Baby AI is thinking..."
                  orbState == OrbState.SPEAKING -> "Speaking response..."
                  wakeWordEnabled -> "Listening for \"Hey Baby\""
                  else -> "Tap the orb to speak"
                },
              style = MaterialTheme.typography.titleMedium,
              color = HudTextPrimary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Calls, SMS, Apps, Settings & Web Search",
              style = MaterialTheme.typography.bodyMedium,
              color = HudTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(messages, key = { it.id }) { msg ->
          ChatBubble(
            message = msg,
            sources = decodeSources(msg.sourcesJson),
          )
        }
      }
    }

    // Pending SMS Confirmation Card (if Gemini drafted an SMS)
    if (pendingSms != null) {
      var editableBody by remember(pendingSms) { mutableStateOf(pendingSms.message) }
      Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        color = HudSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ArcCyan),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text(
            text = "Confirm SMS to ${pendingSms.recipient}",
            style = MaterialTheme.typography.titleMedium,
            color = ArcCyan,
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = editableBody,
            onValueChange = { editableBody = it },
            modifier = Modifier.fillMaxWidth(),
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
            horizontalArrangement = Arrangement.End,
          ) {
            TextButton(onClick = onDismissSms) {
              Text("Cancel", color = HudTextSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = { onConfirmSms(pendingSms.recipient, editableBody) },
              colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = ObsidianVoid),
            ) {
              Text("Send SMS", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }

    // Bottom Thumb-Zone Input Dock
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(HudDeepNavy)
          .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        value = inputText,
        onValueChange = { inputText = it },
        modifier = Modifier.weight(1f),
        placeholder = {
          Text(
            text =
              when (language) {
                AssistantLanguage.HINDI -> "बेबी एआई से पूछें..."
                AssistantLanguage.SAMBALPURI -> "Baby AI ke puchha..."
                else -> "Ask Baby AI or give a command..."
              },
            color = HudTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions =
          KeyboardActions(
            onSend = {
              if (inputText.isNotBlank()) {
                onSendMessage(inputText)
                inputText = ""
              }
            }
          ),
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

      Spacer(modifier = Modifier.width(8.dp))

      if (inputText.isNotBlank()) {
        Surface(
          onClick = {
            onSendMessage(inputText)
            inputText = ""
          },
          shape = CircleShape,
          color = ArcCyan,
          modifier = Modifier.size(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = "Send",
              tint = ObsidianVoid,
            )
          }
        }
        Spacer(modifier = Modifier.width(6.dp))
      }

      Surface(
        onClick = onOrbClick,
        shape = CircleShape,
        color =
          when (orbState) {
            OrbState.LISTENING -> ArcCyan
            OrbState.SPEAKING -> ArcGold
            else -> HudSurfaceElevated
          },
        border = BorderStroke(1.5.dp, if (orbState == OrbState.SPEAKING) ArcGold else ArcCyan),
        modifier = Modifier.size(50.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector =
              when (orbState) {
                OrbState.LISTENING -> Icons.Rounded.GraphicEq
                OrbState.SPEAKING -> Icons.Rounded.Stop
                else -> Icons.Rounded.Mic
              },
            contentDescription = "Voice microphone",
            tint =
              when (orbState) {
                OrbState.LISTENING, OrbState.SPEAKING -> ObsidianVoid
                else -> ArcCyan
              },
          )
        }
      }
    }
  }
}

@Composable
private fun QuickCommandStrip(
  language: AssistantLanguage,
  onSelectPrompt: (String) -> Unit,
) {
  val prompts =
    when (language) {
      AssistantLanguage.HINDI ->
        listOf(
          "आज के ताज़ा समाचार बताओ",
          "मेरे आखिरी मैसेज पढ़ो",
          "फ्लैशलाइट चालू करो",
          "यूट्यूब खोलो",
        )
      AssistantLanguage.SAMBALPURI ->
        listOf(
          "Johar! Aji ra khabar kaha",
          "Mor last SMS padhi suna",
          "Torch jalaa",
          "YouTube khola",
        )
      else ->
        listOf(
          "Latest world news today",
          "Read my recent SMS",
          "Turn on flashlight",
          "Open YouTube",
        )
    }

  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    prompts.forEach { prompt ->
      Surface(
        modifier = Modifier.clickable { onSelectPrompt(prompt) },
        color = HudSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudBorder),
      ) {
        Text(
          text = prompt,
          style = MaterialTheme.typography.bodyMedium,
          color = HudTextPrimary,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun ChatBubble(
  message: ChatMessageEntity,
  sources: List<GroundingSource>,
) {
  val isUser = message.role == "user"
  val uriHandler = LocalUriHandler.current
  val timeText =
    remember(message.timestampMs) {
      SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestampMs))
    }

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 320.dp),
      color =
        when {
          message.isError -> CrimsonAlert.copy(alpha = 0.16f)
          isUser -> ArcCyanDim
          else -> HudSurface
        },
      shape =
        RoundedCornerShape(
          topStart = 16.dp,
          topEnd = 16.dp,
          bottomStart = if (isUser) 16.dp else 4.dp,
          bottomEnd = if (isUser) 4.dp else 16.dp,
        ),
      border =
        BorderStroke(
          1.dp,
          when {
            message.isError -> CrimsonAlert
            isUser -> ArcCyanSoft.copy(alpha = 0.45f)
            else -> HudBorder
          },
        ),
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        if (!message.actionLabel.isNullOrBlank()) {
          Text(
            text = message.actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = ArcCyan,
            modifier = Modifier.padding(bottom = 4.dp),
          )
        }

        Text(
          text = message.content,
          style = MaterialTheme.typography.bodyLarge,
          color = HudTextPrimary,
        )

        if (sources.isNotEmpty()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Web Sources",
            style = MaterialTheme.typography.labelLarge,
            color = ArcCyanSoft,
          )
          Spacer(modifier = Modifier.height(4.dp))
          sources.take(4).forEach { source ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    try {
                      uriHandler.openUri(source.url)
                    } catch (_: Exception) {}
                  }
                  .padding(vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                tint = ArcCyan,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = source.title,
                style = MaterialTheme.typography.bodyMedium,
                color = ArcCyanSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = timeText,
          style = MaterialTheme.typography.labelSmall,
          color = HudTextMuted,
        )
      }
    }
  }
}
