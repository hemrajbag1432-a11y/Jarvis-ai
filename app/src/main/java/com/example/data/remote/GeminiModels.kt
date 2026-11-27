package com.example.data.remote

import com.squareup.moshi.Json

data class GroundingSource(
  val title: String,
  val url: String,
)

data class GeminiRequest(
  val contents: List<GeminiContent>,
  @Json(name = "system_instruction") val systemInstruction: GeminiContent? = null,
  val tools: List<Map<String, Any>>? = null,
  @Json(name = "tool_config") val toolConfig: Map<String, Any>? = null,
)

data class GeminiContent(
  val role: String? = null,
  val parts: List<GeminiPart>,
)

data class GeminiPart(
  val text: String? = null,
  val functionCall: GeminiFunctionCall? = null,
  val functionResponse: GeminiFunctionResponse? = null,
  val thoughtSignature: String? = null,
)

data class GeminiFunctionCall(
  val id: String? = null,
  val name: String,
  val args: Map<String, Any?>? = null,
)

data class GeminiFunctionResponse(
  val id: String? = null,
  val name: String,
  val response: Map<String, Any?>,
)

data class GeminiResponse(
  val candidates: List<GeminiCandidate>? = null,
  val error: GeminiApiError? = null,
)

data class GeminiCandidate(
  val content: GeminiContent? = null,
  val groundingMetadata: GroundingMetadata? = null,
)

data class GroundingMetadata(
  val groundingChunks: List<GroundingChunk>? = null,
)

data class GroundingChunk(
  val web: WebChunk? = null,
)

data class WebChunk(
  val uri: String? = null,
  val title: String? = null,
)

data class GeminiApiError(
  val code: Int? = null,
  val message: String? = null,
  val status: String? = null,
)
