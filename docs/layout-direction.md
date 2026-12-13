# Right-to-left

```tsx
<ChatScreen style={{ flex: 1 }} layoutDirection="rtl" messages={messages} />
```

`layoutDirection` takes `'system'` (the default), `'ltr'` or `'rtl'`, and flips the whole native
screen: the header's back button, which side the outgoing bubbles sit on, the reply quote's bar,
the long-press menu's alignment.

## What `'system'` follows

Not the device locale directly — **React Native's own direction**, so the chat screen and your
React Native screens always agree.

- **Android**: `I18nUtil.isRTL(context)`, the same source `I18nManager` reads. If your app calls
  `I18nManager.forceRTL(true)`, the screen follows.
- **iOS**: SwiftUI's inherited `\.layoutDirection` for the hosting view.

So in an app that is already RTL you usually need nothing. Pass `'rtl'` explicitly only when one
thread should be laid out against the app's direction.

## Text is not mirrored

Direction is layout, not content. Arabic text in a `text` message renders right-to-left because
the text engine says so, whatever `layoutDirection` is; an English message inside an RTL screen
still reads left to right inside its bubble. Bidirectional runs are handled by the platform.

## What is yours to localise

The library ships no copy of its own beyond control labels. Everything the user reads comes from
your data and is yours to translate:

- `title` and `subtitle` — including the presence wording ("online", "typing…")
- `label` on a `day` message — the library does not format dates
- `text` on a `system` message
- `text` on a `deleted` tombstone
- `preview` and `senderLabel` on a `replyTo`
- `title`, `lines` and the action `label`s on a `card`

## Checking it

Flip the whole app rather than only the prop — an app that is RTL everywhere else is the case
that matters:

```tsx
import { I18nManager } from 'react-native';
I18nManager.forceRTL(true); // then restart the app
```

Android needs a full restart after `forceRTL`, not a reload.
