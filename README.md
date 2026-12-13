# @labayh-healthcare/native-chat

A Telegram-style chat screen, drawn natively: a SwiftUI screen on iOS, a Jetpack Compose screen
on Android. One React component, `ChatScreen`, renders the whole thread — header, bubbles,
long-press menu, reactions, media, the delete animation — from an array of messages.

It is a **native screen, not a set of primitives**. You pass data and get events back; you do not
pass children, and React Native views cannot be placed inside it.

```tsx
import { ChatScreen, type ChatMessage } from '@labayh-healthcare/native-chat';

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

The package is **not published to npm yet** and this repository is private, so install it from
git with an account that has access:

```sh
npm install git+ssh://git@github.com/dev-mohamedabdelnaby/react-native-chat.git
```

In a monorepo, point at a local checkout instead. Autolinking picks up the native code; there is
nothing to register by hand. Then set the two platform floors — see
[docs/getting-started.md](docs/getting-started.md).

## Quick start

```tsx
import { useState } from 'react';
import { SafeAreaView, StyleSheet } from 'react-native';
import { ChatScreen, type ChatMessage } from '@labayh-healthcare/native-chat';

const INITIAL: ChatMessage[] = [
  { id: 'd1', at: Date.now(), kind: 'day', label: 'Today' },
  { id: 'm1', at: Date.now(), kind: 'text', mine: false, text: 'Can we move the session?' },
  { id: 'm2', at: Date.now(), kind: 'text', mine: true, text: 'Sure.', receipt: 'read' },
];

export default function App() {
  const [messages, setMessages] = useState(INITIAL);

  return (
    <SafeAreaView style={styles.fill}>
      <ChatScreen
        style={styles.fill}
        title="Ahmed Mahmoud"
        subtitle="online"
        messages={messages}
        onBack={() => console.log('back')}
        // The dust animation has already finished when this fires. Dropping the ids here is
        // what closes the gap; until you do, the rows stay on screen.
        onDelete={(ids) => setMessages((all) => all.filter((m) => !ids.includes(m.id)))}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({ fill: { flex: 1 } });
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
| `slowMotion` | `number` | `1` | Multiplies the delete animation's duration, clamped natively to 1…20. A development aid; do not ship with it above 1. |
| `style` | `StyleProp<ViewStyle>` | — | Required in practice; see rule 1. |
| `testID` | `string` | — | |

## Events

| Event | Arguments | When |
|---|---|---|
| `onBack` | — | The header's back button was tapped. |
| `onLoadMore` | — | The top of the loaded window came into view. Prepend older messages. |
| `onOpenMedia` | `(messageId)` | A photo, video or album was tapped. |
| `onRetry` | `(messageId)` | Retry was tapped on a failed message. |
| `onJumpTo` | `(messageId)` | A reply quote was tapped; scroll to the original. |
| `onCardAction` | `(messageId, actionId)` | A button on a `card` message was tapped. |
| `onReact` | `(messageId, emoji)` | A reaction was picked. |
| `onMenuAction` | `(messageId, action)` | `reply`, `copy`, `save`, `edit`, `pin` or `forward`. |
| `onDelete` | `(messageIds, forEveryone)` | The dust animation finished. Drop these ids. |

Every event is optional, but an event you do not handle is a feature the user cannot finish —
`onDelete` above all: without it, deleted rows never leave the thread.

## Message kinds

`text`, `image`, `video`, `album`, `voice`, `file`, `card`, `deleted`, `day`, `system`.

`card` is the escape hatch for domain messages — a prescription, a transfer request, an
appointment — that cannot be a React component inside a native screen. It draws a title, an icon,
lines of text and buttons from data, and its buttons come back through `onCardAction`.

Each kind, field by field: [docs/messages.md](docs/messages.md).

## Docs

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
