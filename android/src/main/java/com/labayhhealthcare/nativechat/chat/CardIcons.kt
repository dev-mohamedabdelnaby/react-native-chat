package com.labayhhealthcare.nativechat.chat

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The `icon` prop is an SF Symbol name on both platforms, so one map in the app works everywhere.
 * An unmapped name falls back to a neutral glyph rather than drawing nothing.
 */
internal fun cardIcon(sfSymbol: String): ImageVector = when (sfSymbol) {
  "calendar", "calendar.badge.clock" -> Icons.Filled.CalendarMonth
  "doc", "doc.text", "doc.fill" -> Icons.Filled.Description
  "pills", "cross.case" -> Icons.Filled.LocalPharmacy
  "creditcard", "banknote" -> Icons.Filled.Payments
  "person", "person.crop.circle" -> Icons.Filled.Person
  "phone", "phone.fill" -> Icons.Filled.Phone
  "video", "video.fill" -> Icons.Filled.Videocam
  "chart.bar", "list.bullet" -> Icons.Filled.Poll
  "checkmark.circle", "checkmark.seal" -> Icons.Filled.CheckCircle
  "exclamationmark.triangle" -> Icons.Filled.Warning
  "xmark.octagon" -> Icons.Filled.Error
  else -> Icons.Filled.Info
}
