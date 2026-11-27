package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.AssistantLanguage
import com.example.data.local.ChatMessageEntity
import com.example.device.DeviceControlManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PendingSmsConfirmation(
  val recipient: String,
  val message: String,
)

data class AssistantTurnResult(
  val replyText: String,
  val sources: List<GroundingSource> = emptyList(),
  val executedActions: List<String> = emptyList(),
  val pendingSms: PendingSmsConfirmation? = null,
  val isError: Boolean = false,
)

class GeminiRepository(
  private val apiService: GeminiApiService,
  private val deviceControl: DeviceControlManager,
  private val moshi: Moshi,
) {
  private val sourcesAdapter =
    moshi.adapter<List<GroundingSource>>(
      Types.newParameterizedType(List::class.java, GroundingSource::class.java)
    )

  fun encodeSources(sources: List<GroundingSource>): String? {
    if (sources.isEmpty()) return null
    return sourcesAdapter.toJson(sources)
  }

  fun decodeSources(json: String?): List<GroundingSource> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      sourcesAdapter.fromJson(json).orEmpty()
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun hasValidApiKey(): Boolean {
    val key = BuildConfig.GEMINI_API_KEY.trim()
    return key.isNotBlank() && key != "MY_GEMINI_API_KEY" && !key.startsWith("YOUR_")
  }

  suspend fun sendTurn(
    userMessage: String,
    history: List<ChatMessageEntity>,
    language: AssistantLanguage,
    confirmBeforeSendingSms: Boolean,
  ): AssistantTurnResult {
    if (!hasValidApiKey()) {
      return AssistantTurnResult(
        replyText =
          "Gemini API key is not configured yet. Please set GEMINI_API_KEY in AI Studio Settings > Secrets (or local .env) and rebuild the APK.",
        isError = true,
      )
    }

    val apiKey = BuildConfig.GEMINI_API_KEY.trim()
    val systemPrompt = buildSystemInstruction(language)
    val conversation = buildInitialContents(history, userMessage)
    val tools = buildTools(includeGoogleSearch = true, includeFunctions = true)
    val toolConfig = mapOf("includeServerSideToolInvocations" to true)

    val executedActions = mutableListOf<String>()
    val collectedSources = linkedMapOf<String, GroundingSource>()
    var pendingSms: PendingSmsConfirmation? = null

    var currentContents = conversation.toMutableList()
    var useHybridTools = true

    for (step in 0 until 4) {
      val requestTools =
        if (useHybridTools) tools
        else buildTools(includeGoogleSearch = false, includeFunctions = true)
      val requestToolConfig = if (useHybridTools) toolConfig else null

      var response =
        executeWithRetry {
          apiService.generateContent(
            model = GeminiApiService.MODEL_NAME,
            apiKey = apiKey,
            request =
              GeminiRequest(
                contents = currentContents,
                systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemPrompt))),
                tools = requestTools,
                toolConfig = requestToolConfig,
              ),
          )
        }

      // Fallback cleanly if hybrid built-in + custom tools isn't accepted by an upstream route
      if (response.code() == 400 && useHybridTools) {
        useHybridTools = false
        val searchFirstHint = looksLikePureWebQuery(userMessage)
        val fallbackTools =
          if (searchFirstHint) buildTools(includeGoogleSearch = true, includeFunctions = false)
          else buildTools(includeGoogleSearch = false, includeFunctions = true)
        response =
          executeWithRetry {
            apiService.generateContent(
              model = GeminiApiService.MODEL_NAME,
              apiKey = apiKey,
              request =
                GeminiRequest(
                  contents = currentContents,
                  systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemPrompt))),
                  tools = fallbackTools,
                  toolConfig = null,
                ),
            )
          }
      }

      if (!response.isSuccessful) {
        val errMsg = response.errorBody()?.string()?.take(240) ?: "HTTP ${response.code()}"
        return AssistantTurnResult(
          replyText = formatApiError(response.code(), errMsg),
          isError = true,
        )
      }

      val body = response.body()
      val candidate = body?.candidates?.firstOrNull()
      candidate?.groundingMetadata?.groundingChunks?.forEach { chunk ->
        val uri = chunk.web?.uri
        if (!uri.isNullOrBlank()) {
          val title = chunk.web.title?.takeIf { it.isNotBlank() } ?: uri
          collectedSources[uri] = GroundingSource(title = title, url = uri)
        }
      }

      val modelContent = candidate?.content
      val parts = modelContent?.parts.orEmpty()
      val functionCalls = parts.mapNotNull { it.functionCall }

      if (functionCalls.isEmpty()) {
        val replyText =
          parts.mapNotNull { it.text }.joinToString("\n").trim().ifBlank {
            if (executedActions.isNotEmpty()) executedActions.joinToString(". ")
            else "Done."
          }
        return AssistantTurnResult(
          replyText = replyText,
          sources = collectedSources.values.toList(),
          executedActions = executedActions,
          pendingSms = pendingSms,
        )
      }

      // Preserve exact model turn (including thoughtSignature / tool calls)
      currentContents.add(
        GeminiContent(
          role = modelContent?.role ?: "model",
          parts = parts,
        )
      )

      val functionResponseParts = mutableListOf<GeminiPart>()
      for (call in functionCalls) {
        val outcome = executeToolCall(call, confirmBeforeSendingSms)
        outcome.actionBadge?.let { executedActions.add(it) }
        if (outcome.pendingSms != null) {
          pendingSms = outcome.pendingSms
        }
        functionResponseParts.add(
          GeminiPart(
            functionResponse =
              GeminiFunctionResponse(
                id = call.id,
                name = call.name,
                response = outcome.payload,
              )
          )
        )
      }

      currentContents.add(GeminiContent(role = "user", parts = functionResponseParts))
    }

    return AssistantTurnResult(
      replyText =
        executedActions.takeIf { it.isNotEmpty() }?.joinToString(". ")
          ?: "Action completed.",
      sources = collectedSources.values.toList(),
      executedActions = executedActions,
      pendingSms = pendingSms,
    )
  }

  suspend fun generateSmsReply(
    senderName: String,
    incomingBody: String,
    language: AssistantLanguage,
  ): String {
    if (!hasValidApiKey()) {
      return "Unable to generate AI reply: GEMINI_API_KEY is not configured."
    }
    val langInstruction =
      when (language) {
        AssistantLanguage.HINDI -> "Reply naturally in Hindi."
        AssistantLanguage.SAMBALPURI -> "Reply naturally in Sambalpuri (Kosli)."
        AssistantLanguage.ENGLISH -> "Reply naturally in English."
        AssistantLanguage.AUTO ->
          "Match the language of the incoming SMS (English, Hindi, or Sambalpuri)."
      }
    val prompt =
      """
      Draft a concise, natural, polite SMS reply (1-2 sentences max, plain text only, no quotes) to this incoming message.
      Sender: $senderName
      Incoming message: "$incomingBody"
      $langInstruction
      """
        .trimIndent()

    return try {
      val response =
        apiService.generateContent(
          model = GeminiApiService.MODEL_NAME,
          apiKey = BuildConfig.GEMINI_API_KEY.trim(),
          request =
            GeminiRequest(
              contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(text = prompt))))
            ),
        )
      if (response.isSuccessful) {
        response.body()
          ?.candidates
          ?.firstOrNull()
          ?.content
          ?.parts
          ?.mapNotNull { it.text }
          ?.joinToString(" ")
          ?.trim()
          ?.ifBlank { "Got it, thanks!" } ?: "Got it, thanks!"
      } else {
        "Thanks for your message, I will get back to you shortly."
      }
    } catch (_: Exception) {
      "Thanks for your message, I will get back to you shortly."
    }
  }

  private data class ToolOutcome(
    val payload: Map<String, Any?>,
    val actionBadge: String? = null,
    val pendingSms: PendingSmsConfirmation? = null,
  )

  private fun executeToolCall(
    call: GeminiFunctionCall,
    confirmBeforeSendingSms: Boolean,
  ): ToolOutcome {
    val args = call.args.orEmpty()
    return when (call.name) {
      "make_phone_call" -> {
        val target = args["contact_or_number"]?.toString().orEmpty()
        val result = deviceControl.makePhoneCall(target)
        ToolOutcome(
          payload =
            mapOf(
              "success" to result.success,
              "message" to result.summary,
              "requiresPermission" to result.requiresPermission,
            ),
          actionBadge = if (result.success) result.summary else null,
        )
      }
      "end_phone_call" -> {
        val result = deviceControl.endPhoneCall()
        ToolOutcome(
          payload =
            mapOf(
              "success" to result.success,
              "message" to result.summary,
              "requiresPermission" to result.requiresPermission,
            ),
          actionBadge = if (result.success) result.summary else null,
        )
      }
      "read_sms_messages" -> {
        val limit = (args["limit"] as? Number)?.toInt()?.coerceIn(1, 15) ?: 5
        val messages = deviceControl.readRecentSms(limit)
        if (messages.isEmpty()) {
          ToolOutcome(
            payload =
              mapOf(
                "count" to 0,
                "note" to
                  "No SMS messages returned (either inbox is empty or READ_SMS permission has not been granted yet).",
              )
          )
        } else {
          val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
          val list =
            messages.map { sms ->
              mapOf(
                "sender" to sms.displayName,
                "number" to sms.sender,
                "body" to sms.body,
                "time" to fmt.format(Date(sms.timestampMs)),
              )
            }
          ToolOutcome(
            payload = mapOf("count" to list.size, "messages" to list),
            actionBadge = "Read ${list.size} SMS messages",
          )
        }
      }
      "draft_or_send_sms" -> {
        val recipient = args["recipient"]?.toString().orEmpty()
        val msg = args["message"]?.toString().orEmpty()
        val sendNow = (args["send_immediately"] as? Boolean) ?: false
        if (sendNow && !confirmBeforeSendingSms) {
          val result = deviceControl.sendSms(recipient, msg)
          ToolOutcome(
            payload = mapOf("success" to result.success, "message" to result.summary),
            actionBadge = if (result.success) result.summary else null,
          )
        } else {
          ToolOutcome(
            payload =
              mapOf(
                "status" to "pending_confirmation",
                "recipient" to recipient,
                "drafted_message" to msg,
                "note" to "Prepared SMS draft and asked user to confirm sending in the UI.",
              ),
            actionBadge = "SMS draft prepared for $recipient",
            pendingSms = PendingSmsConfirmation(recipient = recipient, message = msg),
          )
        }
      }
      "open_app" -> {
        val appName = args["app_name"]?.toString().orEmpty()
        val result = deviceControl.openAppByName(appName)
        ToolOutcome(
          payload = mapOf("success" to result.success, "message" to result.summary),
          actionBadge = if (result.success) result.summary else null,
        )
      }
      "control_device_setting" -> {
        val action = args["action"]?.toString().orEmpty().lowercase()
        val value = (args["value"] as? Number)?.toInt() ?: 50
        val result =
          when (action) {
            "flashlight_on" -> deviceControl.toggleFlashlight(true)
            "flashlight_off" -> deviceControl.toggleFlashlight(false)
            "volume_up" -> deviceControl.adjustVolume("up")
            "volume_down" -> deviceControl.adjustVolume("down")
            "volume_mute" -> deviceControl.adjustVolume("mute")
            "volume_unmute" -> deviceControl.adjustVolume("unmute")
            "set_volume" -> deviceControl.setVolumePercent(value)
            "set_brightness" -> deviceControl.setBrightnessPercent(value)
            "open_wifi_settings" -> deviceControl.openSystemSettingsPanel("wifi")
            "open_bluetooth_settings" -> deviceControl.openSystemSettingsPanel("bluetooth")
            "open_display_settings" -> deviceControl.openSystemSettingsPanel("display")
            "open_battery_settings" -> deviceControl.openSystemSettingsPanel("battery")
            else -> deviceControl.openSystemSettingsPanel(action.ifBlank { "general" })
          }
        ToolOutcome(
          payload = mapOf("success" to result.success, "message" to result.summary),
          actionBadge = if (result.success) result.summary else null,
        )
      }
      "set_alarm_or_timer" -> {
        val kind = args["kind"]?.toString()?.lowercase() ?: "alarm"
        val label = args["label"]?.toString()
        val result =
          if (kind == "timer") {
            val seconds = (args["seconds"] as? Number)?.toInt() ?: 60
            deviceControl.setTimer(seconds, label)
          } else {
            val hour = (args["hour"] as? Number)?.toInt() ?: 7
            val minute = (args["minute"] as? Number)?.toInt() ?: 0
            deviceControl.setAlarm(hour, minute, label)
          }
        ToolOutcome(
          payload = mapOf("success" to result.success, "message" to result.summary),
          actionBadge = if (result.success) result.summary else null,
        )
      }
      "search_contacts" -> {
        val query = args["query"]?.toString().orEmpty()
        val matches = deviceControl.findContactByName(query).take(8)
        ToolOutcome(
          payload =
            mapOf(
              "count" to matches.size,
              "contacts" to matches.map { mapOf("name" to it.name, "number" to it.phoneNumber) },
            )
        )
      }
      else ->
        ToolOutcome(payload = mapOf("success" to false, "message" to "Unknown tool: ${call.name}"))
    }
  }

  private suspend fun <T> executeWithRetry(
    block: suspend () -> retrofit2.Response<T>
  ): retrofit2.Response<T> {
    var attempt = 0
    var delayMs = 700L
    while (true) {
      val res = block()
      if (res.code() != 429 && res.code() < 500 || attempt >= 2) {
        return res
      }
      kotlinx.coroutines.delay(delayMs)
      delayMs *= 2
      attempt++
    }
  }

  private fun buildInitialContents(
    history: List<ChatMessageEntity>,
    latestUserMessage: String,
  ): List<GeminiContent> {
    val recent =
      history
        .filter { !it.isError && (it.role == "user" || it.role == "assistant") }
        .takeLast(12)
        .map { msg ->
          GeminiContent(
            role = if (msg.role == "user") "user" else "model",
            parts = listOf(GeminiPart(text = msg.content)),
          )
        }
    return recent +
      GeminiContent(role = "user", parts = listOf(GeminiPart(text = latestUserMessage)))
  }

  private fun buildSystemInstruction(language: AssistantLanguage): String {
    val now = SimpleDateFormat("EEEE, dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
    val langRule =
      when (language) {
        AssistantLanguage.ENGLISH ->
          "Always respond in clear, natural English."
        AssistantLanguage.HINDI ->
          "Always respond in natural conversational Hindi (Devanagari script, or Hinglish if the user writes in Hinglish)."
        AssistantLanguage.SAMBALPURI ->
          """
          Always respond in authentic Sambalpuri (Kosli, Western Odisha dialect).
          Use warm, natural Sambalpuri phrasing such as "Johar!", "Kaena helaa?", "Bhal achhe", "Muinn Baby AI aen", "Kari deuchhen".
          Write in clear Odia script or Romanized Sambalpuri matching how the user wrote, keeping sentences easy to speak aloud.
          """
            .trimIndent()
        AssistantLanguage.AUTO ->
          """
          Automatically detect the user's language (English, Hindi, or Sambalpuri/Kosli) and respond in the exact same language and script style.
          If the user speaks or writes Sambalpuri (e.g., "Johar", "kaena karuchha", "kenta achha", "sambalpuri re kaha"), reply authentically in Sambalpuri!
          """
            .trimIndent()
      }

    return """
      You are Baby AI, a sleek, intelligent, Iron Man J.A.R.V.I.S.-inspired personal Android AI assistant.
      Current local date and time: $now.

      Core behavior:
      - Be crisp, helpful, warm, and voice-friendly (2–4 concise sentences unless the user asks for detailed explanations).
      - Avoid robotic jargon or markdown clutter when speaking-friendly prose works better.
      - Use Google Search whenever asked about current news, weather, live scores, prices, recent events, or real-time facts.
      - Use your Android device tools when the user asks to call someone, end a call, read or reply to SMS messages, open an app, toggle flashlight, adjust volume or brightness, open phone settings, or set an alarm/timer.
      - Never claim you executed a device action unless the tool actually returned success = true. If a permission is missing, politely let the user know which permission to enable.
      - $langRule
      """
      .trimIndent()
  }

  private fun looksLikePureWebQuery(text: String): Boolean {
    val lower = text.lowercase()
    val deviceKeywords =
      listOf("call", "dial", "hang up", "end call", "sms", "message", "open ", "launch ", "torch", "flashlight", "volume", "brightness", "alarm", "timer", "wifi", "bluetooth", "settings", "कॉल", "मैसेज", "खोलो", "टॉर्च", "अलार्म")
    return deviceKeywords.none { lower.contains(it) }
  }

  private fun buildTools(
    includeGoogleSearch: Boolean,
    includeFunctions: Boolean,
  ): List<Map<String, Any>> {
    val list = mutableListOf<Map<String, Any>>()
    if (includeGoogleSearch) {
      list.add(mapOf("google_search" to emptyMap<String, Any>()))
    }
    if (includeFunctions) {
      list.add(
        mapOf(
          "function_declarations" to
            listOf(
              mapOf(
                "name" to "make_phone_call",
                "description" to "Make a phone call to a contact name or phone number.",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to
                      mapOf(
                        "contact_or_number" to
                          mapOf(
                            "type" to "STRING",
                            "description" to "Contact display name (e.g. Mom, Rahul) or phone number.",
                          )
                      ),
                    "required" to listOf("contact_or_number"),
                  ),
              ),
              mapOf(
                "name" to "end_phone_call",
                "description" to "End the currently active phone call.",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to emptyMap<String, Any>(),
                  ),
              ),
              mapOf(
                "name" to "read_sms_messages",
                "description" to "Read recent incoming SMS messages from the user's inbox.",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to
                      mapOf(
                        "limit" to
                          mapOf(
                            "type" to "INTEGER",
                            "description" to "Number of recent messages to read (1 to 10).",
                          )
                      ),
                  ),
              ),
              mapOf(
                "name" to "draft_or_send_sms",
                "description" to "Prepare an SMS draft or send an SMS reply to a contact or phone number.",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to
                      mapOf(
                        "recipient" to
                          mapOf(
                            "type" to "STRING",
                            "description" to "Recipient contact name or phone number.",
                          ),
                        "message" to
                          mapOf("type" to "STRING", "description" to "Text message body."),
                        "send_immediately" to
                          mapOf(
                            "type" to "BOOLEAN",
                            "description" to "True if the user explicitly asked to send right away.",
                          ),
                      ),
                    "required" to listOf("recipient", "message"),
                  ),
              ),
              mapOf(
                "name" to "open_app",
                "description" to "Open an installed Android app by name (e.g. YouTube, WhatsApp, Camera, Chrome).",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to
                      mapOf(
                        "app_name" to
                          mapOf("type" to "STRING", "description" to "App name to open.")
                      ),
                    "required" to listOf("app_name"),
                  ),
              ),
              mapOf(
                "name" to "control_device_setting",
                "description" to
                  "Control Android device features like flashlight, volume, brightness, or open system settings.",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to
                      mapOf(
                        "action" to
                          mapOf(
                            "type" to "STRING",
                            "description" to
                              "One of: flashlight_on, flashlight_off, volume_up, volume_down, volume_mute, volume_unmute, set_volume, set_brightness, open_wifi_settings, open_bluetooth_settings, open_display_settings, open_battery_settings, open_settings",
                          ),
                        "value" to
                          mapOf(
                            "type" to "INTEGER",
                            "description" to "Percentage value (0-100) for set_volume or set_brightness.",
                          ),
                      ),
                    "required" to listOf("action"),
                  ),
              ),
              mapOf(
                "name" to "set_alarm_or_timer",
                "description" to "Set an alarm at a specific time or a countdown timer.",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to
                      mapOf(
                        "kind" to
                          mapOf("type" to "STRING", "description" to "Either 'alarm' or 'timer'."),
                        "hour" to
                          mapOf("type" to "INTEGER", "description" to "Hour (0-23) for alarm."),
                        "minute" to
                          mapOf("type" to "INTEGER", "description" to "Minute (0-59) for alarm."),
                        "seconds" to
                          mapOf("type" to "INTEGER", "description" to "Duration in seconds for timer."),
                        "label" to
                          mapOf("type" to "STRING", "description" to "Optional alarm or timer label."),
                      ),
                    "required" to listOf("kind"),
                  ),
              ),
              mapOf(
                "name" to "search_contacts",
                "description" to "Search the user's phone contacts by name or number.",
                "parameters" to
                  mapOf(
                    "type" to "OBJECT",
                    "properties" to
                      mapOf(
                        "query" to
                          mapOf("type" to "STRING", "description" to "Contact name or digits.")
                      ),
                    "required" to listOf("query"),
                  ),
              ),
            )
        )
      )
    }
    return list
  }

  private fun formatApiError(code: Int, detail: String): String {
    return when (code) {
      400, 403 ->
        "Gemini API returned error $code. Please verify your GEMINI_API_KEY in Settings > Secrets and rebuild ($detail)."
      429 ->
        "Gemini API quota limit reached (429). Please wait a moment and try again."
      else -> "Couldn't reach Baby AI right now ($code): $detail"
    }
  }
}
