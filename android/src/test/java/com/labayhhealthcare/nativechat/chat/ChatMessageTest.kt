package com.labayhhealthcare.nativechat.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageTest {

  private fun one(json: String) = ChatMessage.parse("[$json]").singleOrNull()

  @Test
  fun `an empty prop is an empty thread`() {
    assertTrue(ChatMessage.parse("").isEmpty())
  }

  @Test
  fun `malformed JSON is an empty thread, not a crash`() {
    assertTrue(ChatMessage.parse("{nope").isEmpty())
    assertTrue(ChatMessage.parse("""{"id":"a"}""").isEmpty())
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
    val row = one("""{"id":"d","kind":"day","label":"Today"}""")!!
    assertEquals("Today", (row.payload as ChatMessage.Payload.Day).label)
  }

  @Test
  fun `a media row with no uri is dropped rather than drawn as an empty box`() {
    assertNull(one("""{"id":"a","kind":"image"}"""))
    assertNull(one("""{"id":"a","kind":"video","duration":3}"""))
    assertNull(one("""{"id":"a","kind":"voice","duration":3}"""))
  }

  @Test
  fun `a file row needs both a uri and a name`() {
    assertNull(one("""{"id":"a","kind":"file","uri":"u"}"""))
    assertNull(one("""{"id":"a","kind":"file","name":"n"}"""))
    assertEquals("n", (one("""{"id":"a","kind":"file","uri":"u","name":"n"}""")!!.payload
      as ChatMessage.Payload.File).name)
  }

  @Test
  fun `an album with no usable items is dropped`() {
    assertNull(one("""{"id":"a","kind":"album","items":[]}"""))
    assertNull(one("""{"id":"a","kind":"album","items":[{"kind":"image"}]}"""))
    val album = one("""{"id":"a","kind":"album","items":[{"uri":"u","kind":"video"}]}""")!!
    assertTrue((album.payload as ChatMessage.Payload.Album).items.single().isVideo)
  }

  @Test
  fun `a card needs a title, and an unknown tone or style falls back`() {
    assertNull(one("""{"id":"a","kind":"card"}"""))
    val card = one(
      """{"id":"a","kind":"card","title":"T","tone":"nonsense",
          "actions":[{"id":"go","label":"Go","style":"nonsense"},{"label":"no id"}]}"""
    )!!.payload as ChatMessage.Payload.Card
    assertEquals(Tone.NEUTRAL, card.tone)
    assertEquals(listOf("go"), card.actions.map { it.id })
    assertEquals(ActionStyle.DEFAULT, card.actions.single().style)
  }

  @Test
  fun `reactions without an emoji are dropped, and count defaults to one`() {
    val row = one(
      """{"id":"a","kind":"text","text":"t","reactions":[{"emoji":"❤️"},{"count":4}]}"""
    )!!
    assertEquals(1, row.reactions.size)
    assertEquals(1, row.reactions.single().count)
  }

  @Test
  fun `a reply without an id is dropped rather than drawing an empty quote`() {
    assertNull(one("""{"id":"a","kind":"text","text":"t","replyTo":{"preview":"p"}}""")!!.replyTo)
    assertEquals(
      "p",
      one("""{"id":"a","kind":"text","text":"t","replyTo":{"id":"b","preview":"p"}}""")!!.replyTo!!.preview
    )
  }

  @Test
  fun `optional fields fall back instead of dropping the row`() {
    val row = one("""{"id":"a","kind":"text"}""")!!
    assertEquals(0.0, row.at, 0.0)
    assertEquals(false, row.mine)
    assertNull(row.receipt)
    assertEquals("", (row.payload as ChatMessage.Payload.Text).text)
  }

  @Test
  fun `progress is null when absent, so a settled message draws no ring`() {
    assertNull(one("""{"id":"a","kind":"text","text":"t"}""")!!.progress)
    assertEquals(0.4, one("""{"id":"a","kind":"text","text":"t","progress":0.4}""")!!.progress!!, 1e-9)
  }
}
