package com.labayhhealthcare.nativechat.ui.chat

import com.labayhhealthcare.nativechat.chat.ChatMessage
import com.labayhhealthcare.nativechat.model.DeliveryStatus
import com.labayhhealthcare.nativechat.model.PendingAttachment
import com.labayhhealthcare.nativechat.model.VoiceNote
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRowsTest {
  private val thread = ChatMessage.parse(
    """[
      {"id":"d","at":1,"kind":"day","label":"Today"},
      {"id":"s","at":2,"kind":"system","text":"Encrypted"},
      {"id":"a","at":3,"kind":"text","mine":true,"text":"hi","receipt":"delivered","pinned":true,"edited":true},
      {"id":"b","at":4,"kind":"voice","mine":false,"uri":"https://x/v.m4a","duration":2.5,"waveform":[0.5,1]}
    ]""",
  )

  @Test fun rowsAreNewestFirstForTheReversedList() {
    assertEquals(listOf("b", "a", "s", "d"), chatRows(thread).map { it.key })
    assertTrue(chatRows(thread)[3] is ChatRow.Day)
    assertTrue(chatRows(thread)[2] is ChatRow.System)
  }

  @Test fun aRowKeepsWhatThePropSaid() {
    val mine = (chatRows(thread)[1] as ChatRow.Item).message
    assertEquals(DeliveryStatus.Delivered, mine.status)
    assertTrue(mine.pinned)
    assertTrue(mine.edited)
    val voice = (chatRows(thread)[0] as ChatRow.Item).message.voices.single()
    assertEquals(VoiceNote("b", "https://x/v.m4a", 2500, listOf(0.5f, 1f)), voice)
  }

  @Test fun onSendCarriesTheOutgoingMessageShape() {
    val note = VoiceNote("n", "file:///r/n.m4a", 1500, listOf(0.25f))
    val json = JSONObject(outgoingJson("", listOf(PendingAttachment.Voice(note)), "a"))
    assertEquals("", json.getString("text"))
    assertEquals("a", json.getString("replyToId"))
    val item = json.getJSONArray("attachments").getJSONObject(0)
    assertEquals("voice", item.getString("kind"))
    assertEquals("file:///r/n.m4a", item.getString("uri"))
    assertEquals(1.5, item.getDouble("duration"), 0.0)
    assertEquals(0.25, item.getJSONArray("waveform").getDouble(0), 0.0)
  }

  @Test fun noReplyMeansNoReplyToId() {
    assertFalse(JSONObject(outgoingJson("hey", emptyList(), null)).has("replyToId"))
  }

  @Test fun anAlbumVideoKeepsItsKindAndLength() {
    val album = ChatMessage.parse(
      """[{"id":"al","at":1,"kind":"album","mine":true,"items":[
        {"uri":"https://x/p.jpg","kind":"image"},
        {"uri":"https://x/v.mp4","kind":"video","duration":7.5}]}]""",
    )
    val tiles = (chatRows(album).single() as ChatRow.Item).message.album
    assertFalse(tiles[0].isVideo)
    assertTrue(tiles[1].isVideo)
    assertEquals(7500L, tiles[1].durationMs)
  }
}
