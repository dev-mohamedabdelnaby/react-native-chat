package com.labayhhealthcare.nativechat.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageTest {

  @Test
  fun `an empty prop is an empty thread`() {
    assertTrue(ChatMessage.parse("").isEmpty())
  }

  @Test
  fun `malformed JSON is an empty thread, not a crash`() {
    assertTrue(ChatMessage.parse("{nope").isEmpty())
    assertTrue(ChatMessage.parse("{\"id\":\"a\"}").isEmpty())
  }

  @Test
  fun `a bad row is dropped and the rest are kept`() {
    val rows = ChatMessage.parse(
      """
      [
        {"id":"a","at":1,"kind":"text","mine":true,"text":"kept"},
        {"at":2,"kind":"text","text":"no id"},
        {"id":"c","at":3,"kind":"carrier-pigeon","text":"unknown kind"},
        {"id":"d","at":4,"kind":"day","label":"Today"}
      ]
      """.trimIndent()
    )
    assertEquals(listOf("a", "d"), rows.map { it.id })
  }

  @Test
  fun `a day row takes its text from label, not text`() {
    val row = ChatMessage.parse("""[{"id":"d","kind":"day","label":"Today"}]""").single()
    assertEquals("Today", row.text)
  }

  @Test
  fun `optional fields fall back instead of dropping the row`() {
    val row = ChatMessage.parse("""[{"id":"a","kind":"text"}]""").single()
    assertEquals(0.0, row.at, 0.0)
    assertEquals(false, row.mine)
    assertEquals("", row.text)
  }

  @Test
  fun `every kind the JS union declares is accepted`() {
    val json = ChatMessage.Kind.entries.joinToString(",", "[", "]") {
      """{"id":"${it.js}","kind":"${it.js}"}"""
    }
    assertEquals(ChatMessage.Kind.entries.size, ChatMessage.parse(json).size)
  }
}
