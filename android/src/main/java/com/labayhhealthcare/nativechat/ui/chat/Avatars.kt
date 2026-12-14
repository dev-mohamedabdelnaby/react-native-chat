package com.labayhhealthcare.nativechat.ui.chat

import com.labayhhealthcare.nativechat.settings.LocalAppearance
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.labayhhealthcare.nativechat.model.ChatColors
import com.labayhhealthcare.nativechat.model.Contact
import com.labayhhealthcare.nativechat.ui.AppDialog
import com.labayhhealthcare.nativechat.ui.AppIconButton
import com.labayhhealthcare.nativechat.ui.AppPlainBackdrop
import com.labayhhealthcare.nativechat.ui.AppDialogAction
import com.labayhhealthcare.nativechat.ui.AppScreen
import com.labayhhealthcare.nativechat.ui.appIcon

/** A contact's circle, badged when the chat is a group so people and groups read apart at a glance. */
@Composable
internal fun Avatar(contact: Contact, size: Dp = 34.dp) {
    Box {
        InitialsAvatar(contact.initials, LocalAppearance.current.avatarColor ?: contact.color, size)
        if (contact.isGroup) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(size * 0.42f)
                    .background(MaterialTheme.colorScheme.background, CircleShape)
                    .padding(1.5.dp)
                    .background(Color.Gray, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Groups, null, Modifier.size(size * 0.26f), tint = Color.White)
            }
        }
    }
}

/** A coloured circle with initials, as iOS draws it: a gradient from the colour to a lighter tone. */
@Composable
internal fun InitialsAvatar(initials: String, color: Color, size: Dp = 34.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(color, lerp(color, Color.Black, 0.18f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            color = Color.White,
            fontSize = (size.value * 0.38f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
