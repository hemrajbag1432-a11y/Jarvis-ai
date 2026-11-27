package com.example.data.local

enum class AssistantLanguage(
  val code: String,
  val displayName: String,
  val nativeLabel: String,
  val speechLocaleTag: String,
  val ttsLocaleTag: String,
) {
  AUTO(
    code = "auto",
    displayName = "Auto (EN / HI / SBP)",
    nativeLabel = "Auto",
    speechLocaleTag = "en-IN",
    ttsLocaleTag = "en-IN",
  ),
  ENGLISH(
    code = "en",
    displayName = "English",
    nativeLabel = "English",
    speechLocaleTag = "en-IN",
    ttsLocaleTag = "en-IN",
  ),
  HINDI(
    code = "hi",
    displayName = "Hindi (हिन्दी)",
    nativeLabel = "हिन्दी",
    speechLocaleTag = "hi-IN",
    ttsLocaleTag = "hi-IN",
  ),
  SAMBALPURI(
    code = "sbp",
    displayName = "Sambalpuri (ସମ୍ବଲପୁରୀ)",
    nativeLabel = "ସମ୍ବଲପୁରୀ",
    speechLocaleTag = "hi-IN",
    ttsLocaleTag = "or-IN",
  );

  companion object {
    fun fromCode(code: String?): AssistantLanguage =
      entries.firstOrNull { it.code == code } ?: AUTO
  }
}
