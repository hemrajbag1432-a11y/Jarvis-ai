package com.example

import com.example.data.local.AssistantLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun assistantLanguage_resolvesCodesCorrectly() {
    assertEquals(AssistantLanguage.ENGLISH, AssistantLanguage.fromCode("en"))
    assertEquals(AssistantLanguage.HINDI, AssistantLanguage.fromCode("hi"))
    assertEquals(AssistantLanguage.SAMBALPURI, AssistantLanguage.fromCode("sbp"))
    assertEquals(AssistantLanguage.AUTO, AssistantLanguage.fromCode(null))
  }
}
