package com.labayhhealthcare.nativechat.settings

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** What the attachment gallery shows, as the iOS setting. */
internal enum class GalleryFilter(val title: String) { PhotosOnly("Photos Only"), PhotosAndVideos("Photos & Videos") }

/** One tap sends one item, or tiles toggle into a numbered selection. */
internal enum class GallerySelection(val title: String) { Single("Single"), Multiple("Multiple") }

/**
 * The chat's own glass surfaces. Each can be frosted on its own — a plain blur with no liquid
 * lens — inside an otherwise Material app.
 */
internal enum class GlassPart(val title: String) {
    TopBar("Top bar buttons"),
    DropMenu("\u22ef menu"),
    ContextMenu("Long-press menu"),
    Sheet("Bottom sheets"),
    Composer("Chat input"),
    PinnedBanner("Pinned bar"),
    DateChip("Date chip"),
}

/** Built-in chat wallpapers, as on iOS. */
internal enum class ChatBackgroundPreset(val title: String) {
    Midnight("Midnight"),
    Ocean("Ocean"),
    Sunset("Sunset"),
    Forest("Forest"),
    Graphite("Graphite"),
    Rose("Rose"),
    Custom("Custom"),
    ;

    /** Top-to-bottom gradient. Custom derives its pair from the picked colour instead. */
    val colors: List<Color>
        get() = when (this) {
            Midnight -> listOf(Color(0.12f, 0.08f, 0.2f), Color.Black)
            Ocean -> listOf(Color(0.03f, 0.18f, 0.3f), Color(0.01f, 0.05f, 0.1f))
            Sunset -> listOf(Color(0.35f, 0.12f, 0.15f), Color(0.1f, 0.03f, 0.08f))
            Forest -> listOf(Color(0.05f, 0.2f, 0.14f), Color(0.01f, 0.06f, 0.04f))
            Graphite -> listOf(Color(0.18f, 0.18f, 0.18f), Color(0.04f, 0.04f, 0.04f))
            Rose -> listOf(Color(0.3f, 0.08f, 0.22f), Color(0.08f, 0.02f, 0.07f))
            Custom -> listOf(Color.Black, Color.Black)
        }
}

/**
 * The chat's own look, separate from the engine's settings: wallpaper and bubble colours.
 *
 * A bubble colour is a *base*. Dark mode uses it as it is with white text; light mode uses a
 * soft tint of it with near-black text, so one picked colour works in both.
 */
@Immutable
internal data class ChatAppearance(
    val backgroundPreset: ChatBackgroundPreset = ChatBackgroundPreset.Midnight,
    val customBackground: Color = Color(0.2f, 0.1f, 0.35f),
    val outgoingBubble: Color = OutgoingBubbleColors[0],
    val incomingBubble: Color = IncomingBubbleColors[0],
    /** The pinned bar's accent; null keeps the built-in violet. */
    val pinColor: Color? = null,
    /** The header avatar's circle; null keeps the contact's colour. */
    val avatarColor: Color? = null,
    /** Text colours from the app; null follows what the text sits on. */
    val outgoingText: Color? = null,
    val incomingText: Color? = null,
    val headerText: Color? = null,
    val pinText: Color? = null,
    /** A soft blur behind the composer, where the chat scrolls under it. */
    val composerBlur: Boolean = true,
    /**
     * Which colours came from the app: those are drawn exactly as given, in light mode too, with
     * text that reads on them. The built-in ones keep the native look (soft tints in light mode).
     */
    val outgoingGiven: Boolean = false,
    val incomingGiven: Boolean = false,
    val wallpaperGiven: Boolean = false,
    /** What the attachment gallery lists. */
    val galleryFilter: GalleryFilter = GalleryFilter.PhotosAndVideos,
    /** Whether the gallery picks one item or several. */
    val gallerySelection: GallerySelection = GallerySelection.Multiple,
    /** The parts drawn as frosted glass while the rest of the app stays Material. */
    val frosted: Set<GlassPart> = emptySet(),
) {
    fun withFrost(part: GlassPart, on: Boolean): ChatAppearance =
        copy(frosted = if (on) frosted + part else frosted - part)

    /** The wallpaper gradient. Presets are dark; in light mode they become soft tints of the same hue. */
    fun backgroundColors(dark: Boolean): List<Color> = colorsFor(backgroundPreset, dark)

    fun colorsFor(preset: ChatBackgroundPreset, dark: Boolean): List<Color> {
        if (preset == ChatBackgroundPreset.Custom && wallpaperGiven) {
            // As given in either mode: a dark colour fades to black, a light one only deepens a little.
            return listOf(customBackground, lerp(customBackground, Color.Black, if (customBackground.luminance() < 0.4f) 0.75f else 0.12f))
        }
        val colors = if (preset == ChatBackgroundPreset.Custom) {
            listOf(customBackground, lerp(customBackground, Color.Black, 0.75f))
        } else {
            preset.colors
        }
        if (dark) return colors
        return listOf(lerp(colors[0], Color.White, 0.8f), lerp(colors[0], Color.White, 0.93f))
    }

    private fun base(outgoing: Boolean) = if (outgoing) outgoingBubble else incomingBubble
    private fun given(outgoing: Boolean) = if (outgoing) outgoingGiven else incomingGiven

    /** The bubble's fill for the current mode. */
    fun bubbleColor(outgoing: Boolean, dark: Boolean): Color {
        val base = base(outgoing)
        if (dark || given(outgoing)) return base
        return lerp(base, Color.White, if (outgoing) 0.72f else 0.86f)
    }

    /** Whether the bubble is light enough to need dark text: by its colour when the app gave it, else by the mode. */
    private fun onLight(outgoing: Boolean, dark: Boolean): Boolean =
        if (given(outgoing)) base(outgoing).luminance() > 0.5f else !dark

    /** Text and icons on the bubble. */
    fun ink(outgoing: Boolean, dark: Boolean): Color =
        (if (outgoing) outgoingText else incomingText)
            ?: if (onLight(outgoing, dark)) Color(0.1f, 0.1f, 0.1f) else Color.White

    /** The header's title: given, or white over a dark wallpaper and near-black over a light one. */
    fun headerInk(dark: Boolean): Color =
        headerText ?: if (colorsFor(backgroundPreset, dark)[0].luminance() > 0.5f) Color(0.1f, 0.1f, 0.1f) else Color.White

    /** Reply quotes and the sender's name inside a bubble: a strong version of its colour. */
    fun accent(outgoing: Boolean, dark: Boolean): Color = when {
        onLight(outgoing, dark) -> lerp(base(outgoing), Color.Black, 0.25f)
        outgoing -> Color.White
        else -> Color(0.78f, 0.65f, 1f)
    }

    companion object {
        val OutgoingBubbleColors = listOf(
            Color(0xFFAF52DE), Color(0xFF0A84FF), Color(0xFF30B0C7),
            Color(0xFF34C759), Color(0xFFFF9500), Color(0xFFFF2D55),
        )
        val IncomingBubbleColors = listOf(
            Color(0.22f, 0.22f, 0.22f),
            Color(0.2f, 0.24f, 0.3f),
            Color(0.12f, 0.18f, 0.36f),
            Color(0.28f, 0.16f, 0.32f),
            Color(0.12f, 0.26f, 0.2f),
            Color(0.3f, 0.22f, 0.16f),
        )
    }
}

internal val LocalAppearance = staticCompositionLocalOf { ChatAppearance() }
