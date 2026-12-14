# @native-dev-kit/react-native-chat

A Telegram-style chat screen, drawn natively: a SwiftUI screen on iOS, a Jetpack Compose screen
on Android. One React component, `ChatScreen`, renders the whole thread — header, bubbles,
long-press menu, reactions, media, the delete animation, and a composer for text, voice notes,
photos and files — from an array of messages. Or let `<Chat>` run the thread against your
backend.

<table>
<tr><th>iOS 26, light</th><th>iOS 26, dark</th><th>Android, glass</th></tr>
<tr>
<td><img src="docs/assets/ios-light.png" width="240" alt="iOS chat in light mode: a pinned message, a file reply, a video with a reaction, a failed upload with retry and a deleted message, over the Liquid Glass header and composer"></td>
<td><img src="docs/assets/ios-dark.png" width="240" alt="iOS chat in dark mode: an appointment card, a voice note and a photo with a caption, with the floating day and the blur under the composer"></td>
<td><img src="docs/assets/android-glass-dark.png" width="240" alt="Android chat with frosted glass: right-to-left text, a pinned message, an appointment card and a voice note"></td>
</tr>
</table>

<table>
<tr><th>The long-press menu</th></tr>
<tr><td><img src="docs/assets/ios-menu.png" width="240" alt="Long-pressing a voice note: a row of reactions above it and Reply, Pin, Forward, Delete and Select below"></td></tr>
</table>

It is a **native screen, not a set of primitives**. You pass data and get events back; you do not
pass children, and React Native views cannot be placed inside it.

```tsx
import { ChatScreen, type ChatMessage } from '@native-dev-kit/react-native-chat';

const messages: ChatMessage[] = [
  { id: 'd1', at: Date.now(), kind: 'day', label: 'Today' },
  { id: 'm1', at: Date.now(), kind: 'text', mine: false, text: 'Hello' },
];

<ChatScreen style={{ flex: 1 }} title="Ahmed" messages={messages} />;
```

## Requirements

- React Native 0.88 with the **New Architecture on**. This is a Fabric component; the old
  architecture is not supported.
- A bare React Native CLI app. Expo is not supported.
- iOS 16.0 or later.
- Android 7.0 (API 24) or later, built with `compileSdk 37`. The Compose screens use the Compose
  BOM `2026.09.00`, which needs that toolchain.

## Install

```sh
npm install @native-dev-kit/react-native-chat
```

In a monorepo, point at a local checkout instead. Autolinking picks up the native code; there is
nothing to register by hand. Then set the two platform floors — see
[docs/getting-started.md](docs/getting-started.md).

On Android the attachment sheet's Files tab offers "Browse Files" (the system picker) to every app.
To also list every PDF, document and archive on the device, as the native apps do, declare
`android.permission.MANAGE_EXTERNAL_STORAGE` in your app's manifest; the tab then offers to turn
on "All files access". Play allows it only for apps whose core purpose needs it, so the library
does not declare it for you.

## Quick start

```tsx
import { useState } from 'react';
import { StyleSheet } from 'react-native';
import { ChatScreen, type ChatMessage } from '@native-dev-kit/react-native-chat';

const INITIAL: ChatMessage[] = [
  { id: 'd1', at: Date.now(), kind: 'day', label: 'Today' },
  { id: 'm1', at: Date.now(), kind: 'text', mine: false, text: 'Can we move the session?' },
  { id: 'm2', at: Date.now(), kind: 'text', mine: true, text: 'Sure.', receipt: 'read' },
];

export default function App() {
  const [messages, setMessages] = useState(INITIAL);

  // Edge to edge: the screen keeps its header and composer clear of the system bars itself.
  return (
    <ChatScreen
      style={styles.fill}
      title="Ahmed Mahmoud"
      subtitle="online"
      messages={messages}
      composer
      onSend={(message) =>
        setMessages((all) => [
          ...all,
          { id: `m${Date.now()}`, at: Date.now(), kind: 'text', mine: true, text: message.text },
        ])
      }
      onBack={() => console.log('back')}
      // The dust animation has already finished when this fires. Dropping the ids here is
      // what closes the gap; until you do, the rows stay on screen.
      onDelete={(ids) => setMessages((all) => all.filter((m) => !ids.includes(m.id)))}
    />
  );
}

const styles = StyleSheet.create({ fill: { flex: 1 } });
```

## Or let it run the chat: `<Chat>`

Pass your backend instead of a thread, and `<Chat>` loads, pages, sends, edits, deletes, pins and
reacts by itself, showing each change at once and undoing what the backend refuses. Your app
drives it through `ref` methods (`send`, `receive`, `scrollToMessage`, `focusComposer`…), and
`clearChatCache()` wipes what it saved on the device at sign-out. See
[docs/backend.md](docs/backend.md).

For a settings screen of your own, `pickColor({ initial, title, dark })` opens the native colour
picker (the system's on iOS, a Material sheet on Android) and resolves with the colour picked,
`#RRGGBB`.

```tsx
<Chat style={{ flex: 1 }} title="Ahmed" backend={{ load, send }} />
```

## The three rules

1. **Give it a size.** The native screen has no intrinsic size. Without `style={{ flex: 1 }}` (or
   any sizing style) it is 0 × 0 and blank.
2. **`id` is stable and unique.** The native lists key their identity off it, which is what makes
   insert and delete animate. A changing id re-creates the row and loses the animation.
3. **You own the data.** The library never mutates the thread. Deleting, replying, pinning and
   retrying all come back as events; what happens next is your app's call.

## Props

| Prop | Type | Default | Notes |
|---|---|---|---|
| `messages` | `ChatMessage[]` | — | The whole thread, oldest first. See [docs/messages.md](docs/messages.md). |
| `title` | `string` | `''` | The header title. |
| `subtitle` | `string` | `''` | The presence line: `"online"`, `"last seen recently"`, `"typing…"`. |
| `avatar` | `string` | `''` | A URI. Empty falls back to the title's initials. |
| `appearance` | `'system' \| 'light' \| 'dark'` | `'system'` | |
| `layoutDirection` | `'system' \| 'ltr' \| 'rtl'` | `'system'` | See [docs/layout-direction.md](docs/layout-direction.md). |
| `chatStyle` | `'glass' \| 'material'` | `'glass'` | The screen's surfaces. Glass is frosted on Android, Liquid Glass on iOS 26+ and a blurred material on iOS 18–25. Android and iOS 18+. |
| `controlShape` | `'pill' \| 'labeled' \| 'glow'` | `'pill'` | How the header's and composer's buttons are drawn in the Glass style. Android only. |
| `glowIntensity` | `number` (0–1) | the engine's | The glow of `controlShape: 'glow'`. Android only. |
| `glassOpaque` | `boolean` | `false` | Solid glass instead of see-through, in the Glass style. Android only. |
| `glassTint` | `ColorValue` | none | A colour washed into the glass, in the Glass style. Android only. |
| `wallpaper` | `'midnight' \| 'ocean' \| 'sunset' \| 'forest' \| 'graphite' \| 'rose' \| 'custom'` | `'midnight'` | `'custom'` draws `wallpaperColor`. Android and iOS 18+. |
| `wallpaperColor` | `ColorValue` | a dark violet | The `'custom'` wallpaper, drawn as given in either mode: a dark colour fades to black, a light one deepens slightly. Android and iOS 18+. |
| `outgoingBubbleColor`, `incomingBubbleColor` | `ColorValue` | built-in | Drawn exactly as given, in light and dark mode; the text on it is white or near-black by its lightness. Without them, the built-in colours are tinted in light mode as the native apps do. Pass a value per mode to theme each. Android and iOS 18+. |
| `composerBlur` | `boolean` | `true` | A soft blur behind the composer, down through the bottom inset: iOS 26's bottom scroll edge, the same frost on Android in either style. Android and iOS 18+. |
| `pinColor` | `ColorValue` | a soft violet | The pinned bar's title and pin marks, used as given. Android and iOS 18+. |
| `avatarColor` | `ColorValue` | purple | The header avatar's circle when there is no `avatar` picture, used as given. Android and iOS 18+. |
| `outgoingTextColor`, `incomingTextColor` | `ColorValue` | auto | The bubbles' text, used as given; their time, ticks and reply quotes follow it. Left out: white on a dark bubble, near-black on a light one. Android and iOS 18+. |
| `headerTextColor` | `ColorValue` | auto | The header's title and subtitle. Left out: by the wallpaper's lightness; on Android's Material top bar, a solid surface, the theme's text colour. Android and iOS 18+. |
| `pinTextColor` | `ColorValue` | the theme's text | The pinned bar's message line. Android and iOS 18+. |
| `frostedParts` | `FrostedPart[]` | `[]` | With `'material'`: parts drawn as frosted glass anyway. Android only. |
| `headerMenu` | `HeaderMenuItem[]` | `[]` | Your options in the header's ⋯ menu: `{id, title, icon?, destructive?}`, `icon` an SF Symbol name. The ⋯ shows only when there are some. Android and iOS 18+. |
| `loading`, `hasMore` | `boolean` | `false` | Placeholder bubbles while the first page loads, and above the oldest row while older ones can still load. `<Chat>` sets both. Android and iOS 18+. |
| `galleryFilter`, `gallerySelection` | `'photosAndVideos' \| 'photos'`, `'multiple' \| 'single'` | both first | The composer's gallery. |
| `slowMotion` | `number` | `1` | Multiplies the delete animation's duration, clamped natively to 1…20. A development aid; do not ship with it above 1. |
| `style` | `StyleProp<ViewStyle>` | — | Required in practice; see rule 1. |
| `testID` | `string` | — | |

## Events

| Event | Arguments | When |
|---|---|---|
| `onBack` | — | The header's back button was tapped. |
| `onSend` | `(message: OutgoingMessage)` | The composer sent: `{ text, replyToId?, attachments }`, attachments with local `uri`s. Show it as `sending`, upload, replace. |
| `onEdit` | `(messageId, text)` | The user edited a message in the composer and saved. Replace the text, set `edited`. |
| `onTyping` | `(typing)` | The draft became non-empty, or emptied or was sent: send your presence. |
| `onLoadMore` | — | The user scrolled up to the loader and the list came to rest. Prepend older messages; the screen keeps the reader's place and asks once per scroll. |
| `onOpenMedia` | `(messageId)` | A photo, video, album or file was tapped. The screens open photos and videos in their own full-screen viewer (zoom, swipe down to close) and local files in a preview; a remote file is yours to open. |
| `onAvatarPress` | — | The header's avatar was tapped; the native apps open the chat's settings from it. |
| `onCall` | — | The header's call button was tapped. Without it the button says calls are not available yet. Android and iOS 18+. |
| `onHeaderAction` | `(actionId)` | A `headerMenu` option was picked. |
| `onRetry` | `(messageId)` | Retry was tapped on a failed message. |
| `onJumpTo` | `(messageId)` | A reply quote or the pinned bar points at a message that is not loaded: load around it, then `ref.scrollToMessage(id)`. A loaded one the screen scrolls to itself. |
| `onCardAction` | `(messageId, actionId)` | A button on a `card` message was tapped. |
| `onReact` | `(messageId, emoji)` | A reaction was picked. |
| `onMenuAction` | `(messageId, action)` | `reply`, `copy`, `save`, `edit`, `pin` or `forward`. |
| `onDelete` | `(messageIds, forEveryone)` | The dust animation finished. Drop these ids. |

Every event is optional, but an event you do not handle is a feature the user cannot finish —
`onDelete` above all: without it, deleted rows never leave the thread.

Through a `ref` (`ChatScreenHandle`): `scrollToBottom(animated?)`, `scrollToMessage(id)`,
`focusComposer()`, `dismissKeyboard()`, `setDraft(text)`. Each prop and event, with what the
screen does by itself and what is yours: [USAGE.md](USAGE.md).

## Message kinds

`text`, `image`, `video`, `album`, `voice`, `file`, `card`, `deleted`, `day`, `system`.

`card` is the escape hatch for domain messages — a prescription, a transfer request, an
appointment — that cannot be a React component inside a native screen. It draws a title, an icon,
lines of text and buttons from data, and its buttons come back through `onCardAction`.

Each kind, field by field: [docs/messages.md](docs/messages.md).

## Docs

- [docs/backend.md](docs/backend.md) — `<Chat>`, the backend it calls, its `ref` methods, `clearChatCache()`

- [docs/getting-started.md](docs/getting-started.md) — install and the platform setup
- [USAGE.md](USAGE.md) — the whole API with working examples
- [docs/messages.md](docs/messages.md) — the message schema
- [docs/ios.md](docs/ios.md), [docs/android.md](docs/android.md) — what each platform needs
- [docs/react-navigation.md](docs/react-navigation.md) — putting the screen in a stack
- [docs/layout-direction.md](docs/layout-direction.md) — right-to-left
- [docs/troubleshooting.md](docs/troubleshooting.md) — known limits and what to check first

## Run the example

```sh
yarn
yarn example start
yarn example ios       # or: yarn example android
```

## For coding agents

[AGENTS.md](AGENTS.md) points at [CONTEXT.md](CONTEXT.md), which carries the exact API, the data
flow and every known gotcha in one file. There is also a skill at
[skills/react-native-chat/SKILL.md](skills/react-native-chat/SKILL.md).

## Contributing

- [Development workflow](CONTRIBUTING.md#development-workflow)
- [Sending a pull request](CONTRIBUTING.md#sending-a-pull-request)
- [Code of conduct](CODE_OF_CONDUCT.md)

## License

MIT

The Android glass engine includes code from
[AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant, Apache-2.0
([LICENSE-AndroidLiquidGlass](LICENSE-AndroidLiquidGlass)), and follows the lens shader of
[Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android) by pandadog, MIT
([LICENSE-Liquid-Glass-Android](LICENSE-Liquid-Glass-Android)). Each such file says so at its top.
