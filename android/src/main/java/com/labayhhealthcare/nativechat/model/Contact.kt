package com.labayhhealthcare.nativechat.model

import androidx.compose.ui.graphics.Color

/** iOS system colours, so the two apps' avatars and names match. */
object ChatColors {
    val Purple = Color(0xFFAF52DE)
    val Blue = Color(0xFF0A84FF)
    val Pink = Color(0xFFFF2D55)
    val Orange = Color(0xFFFF9500)
    val Mint = Color(0xFF00C7BE)
    val Cyan = Color(0xFF32ADE6)
    val Yellow = Color(0xFFFFCC00)
    val Green = Color(0xFF34C759)
}

/** Someone in a group chat. */
data class ChatMember(val name: String, val color: Color) {
    /** Up to two initials: "Omar Adel" -> "OA". */
    val initials: String = name.split(" ").take(2).mapNotNull { it.firstOrNull() }
        .joinToString("").uppercase()
}

/** Who the chat is with: the `title` and `avatar` props. A group when incoming rows carry `senderLabel`. */
internal data class Contact(
    val name: String,
    val avatarUri: String = "",
    val isGroup: Boolean = false,
) {
    /** Up to two initials: "Omar Adel" -> "OA". */
    val initials: String = name.split(" ").filter { it.isNotEmpty() }.take(2)
        .mapNotNull { it.firstOrNull() }.joinToString("").uppercase()
    val color: Color get() = ChatColors.Purple

    /** A group member's colour and initials, picked from their name so they stay the same. */
    fun member(name: String): ChatMember = ChatMember(name, MemberColors[Math.floorMod(name.hashCode(), MemberColors.size)])

    private companion object {
        val MemberColors = listOf(ChatColors.Pink, ChatColors.Orange, ChatColors.Mint, ChatColors.Cyan, ChatColors.Yellow, ChatColors.Green, ChatColors.Blue)
    }
}
