package com.labayhhealthcare.nativechat.glass.catalog.glass

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The page behind the glass when a screen gives none. The engine's catalog drew a bundled photo
 * here; the library ships no photos, and the chat always passes its own backdrop.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) = PlainBackdrop(modifier, MaterialTheme.colorScheme.surface)
