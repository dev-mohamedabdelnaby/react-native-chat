# Using @native-dev-kit/react-native-chat

## The idea in one minute

You hand the library a thread. It draws a whole native chat screen from it and tells you what the
user did.

```
your state  ──messages──▶  ChatScreen  ──native──▶  SwiftUI / Compose
     ▲                                                     │
     └──────────────── events (onDelete, onReact, …) ───────┘
```

Nothing inside the screen is a React view, so there is no styling API, no render prop and no
children. What you control is the data and the handful of props below. That is the trade: you
give up composition and get a screen that scrolls, animates and long-presses like a native app.

## Before you start

Three things decide whether it works at all:

1. **New Architecture on.** This is a Fabric component. On the old architecture it will not
   render.
2. **A sizing style.** `style={{ flex: 1 }}`. The native view has no intrinsic size; without one
   it is 0 × 0 and the screen is blank. This is the most common "nothing shows" report.
3. **Stable `id`s.** Row identity keys off `id`. Regenerating ids on each render kills the insert
   and delete animations and can make the list jump.

## The component

```tsx
import { ChatScreen } from '@native-dev-kit/react-native-chat';
```

It is the only component the package exports. Types alongside it: `ChatScreenProps`,
`MenuAction`, `ChatMessage`, `AlbumItem`, `Receipt`.

## Props

### `messages: ChatMessage[]`

The whole thread, oldest first. Serialised to JSON on change and diffed natively by `id`, so keep
the array referentially stable — hold it in state or memoise it, rather than rebuilding it inline
on every render.

Every kind and field: [docs/messages.md](docs/messages.md).

### `title`, `subtitle`, `avatar`

The header. `subtitle` is the presence line — `"online"`, `"last seen recently"`, `"typing…"`;
it is a plain string, so the wording and the language are yours. `avatar` is a URI; an empty one
falls back to initials taken from `title`.

```tsx
<ChatScreen
  style={{ flex: 1 }}
  title="Ahmed Mahmoud"
  subtitle="typing…"
  avatar="https://example.com/a.jpg"
  messages={messages}
/>
```

### `appearance: 'system' | 'light' | 'dark'`

Light or dark, or follow the device. Default `'system'`.

### `layoutDirection: 'system' | 'ltr' | 'rtl'`

See [docs/layout-direction.md](docs/layout-direction.md).

### `slowMotion: number`

Multiplies the delete animation's duration so you can watch it frame by frame. `1` is normal
speed and the native side clamps the value to 1…20. **A development aid.** Shipping with it
above 1 leaves users staring at a dissolving message.

### `style`

Required in practice. See rule 2 above.

### The composer: `composer`, `placeholder`, `composerBlur`

`composer` draws the native input bar under the thread (text, voice recording, attachments); it
is off by default, so an app with its own input bar keeps it. What the user sends arrives in
`onSend`. `composerBlur` (default `true`) puts a soft blur behind it, down through the bottom
inset, so the thread fades under the bar instead of being cut: iOS 26's own bottom scroll edge, a
fading material on iOS 18–25 and the same frost on Android. Pass `false` for a clear bar.

### Colours

Every colour prop is drawn exactly as you give it, in light and in dark mode: pick a dark bubble
in light mode and it stays dark. The full list is in the README's props table
(`wallpaperColor`, `outgoingBubbleColor`, `incomingBubbleColor`, `pinColor`, `avatarColor`).

Text colours are optional. Left out, a text follows what it sits on: light text on a dark bubble
or wallpaper, dark on a light one. Given, it is used as is:

```tsx
<ChatScreen
  style={{ flex: 1 }}
  title="Ahmed"
  messages={messages}
  outgoingTextColor="#FFFFFF" // your bubbles' text, with its time, ticks and reply quotes
  incomingTextColor="#1C1C1E" // theirs
  headerTextColor="#FFD60A" // the title and the presence line
  pinTextColor="#64D2FF" // the pinned bar's message line
/>
```

On Android's Material top bar, a solid surface, the header's text follows the theme rather than
the wallpaper when `headerTextColor` is left out.

### A colour picker for your settings screen: `pickColor()`

```tsx
import { pickColor } from '@native-dev-kit/react-native-chat';

async function chooseBubbleColor(current: string) {
  const color = await pickColor({ initial: current, title: 'Your Messages', dark: false });
  return color; // '#RRGGBB'
}
```

It opens the platform's own picker (`UIColorPickerViewController` on iOS, a Material sheet on
Android) in light or dark to match `dark`, and resolves with the colour picked as `#RRGGBB`, or
with `initial` when the user closes it without changing anything.

## Events

All optional, all plain callbacks. The library acts on none of them itself — it reports, your app
decides.

### `onDelete(messageIds: string[], forEveryone: boolean)`

**The one you cannot skip.** The user deleted one or more messages; the dissolve animation has
already finished when this fires. The rows are still on screen, and they stay there until you
drop the ids from `messages` — which is exactly what stops the thread jumping while the animation
is still running.

```tsx
onDelete={(ids, forEveryone) => {
  setMessages((all) => all.filter((m) => !ids.includes(m.id)));
  if (forEveryone) api.deleteForEveryone(ids);
}}
```

Leave it out and deleted messages never leave the thread.

### `onLoadMore()`

The user scrolled up to the loader above the oldest row and the list came to rest there. Prepend
older messages to `messages`, and keep `hasMore` true while there are more.

The screen asks once per scroll: after a page lands it waits until the user scrolls up to the
loader again, and the page goes in above what they are reading without moving it, so the new rows
take the loader's place.

```tsx
onLoadMore={async () => {
  if (loading || reachedStart) return;
  const older = await api.page(messages[0]?.id);
  setMessages((all) => [...older, ...all]);
}}
```

Guard it: it can fire again before your fetch returns.

### `onMenuAction(messageId, action)`

The long-press menu. `action` is one of `'reply' | 'copy' | 'save' | 'edit' | 'pin' | 'forward'`
— the `MenuAction` type. Delete and select are handled by the screen itself and arrive as
`onDelete`.

```tsx
onMenuAction={(id, action) => {
  switch (action) {
    case 'reply': setReplyTo(messages.find((m) => m.id === id)); break;
    case 'pin': api.togglePin(id); break;
    // copy, save, edit, forward…
  }
}}
```

Note that `copy` and `save` are reported, not performed: the clipboard write and the download are
your app's.

### `onReact(messageId, emoji)`

A reaction was picked from the long-press menu. The library reports the pick and nothing more —
updating that message's `reactions` array is yours, including deciding that an emoji already
marked `mine` means the user is taking it back.

### `onJumpTo(messageId)`

A reply quote was tapped. The id is `replyTo.id`. If it is inside the loaded window, scroll to
it; if not, load around it.

### `onOpenMedia(messageId)`

A photo, video or album was tapped. The library has no full-screen viewer — open your own.

### `onRetry(messageId)`

Retry was tapped on a message whose `receipt` is `'failed'`.

### `onCardAction(messageId, actionId)`

A button on a `card` message. `actionId` is the `id` you put on that `CardAction`; the library
never interprets it.

### `onBack()`

The header's back button. Usually `navigation.goBack`.

## A complete screen

```tsx
import { useCallback, useState } from 'react';
import { SafeAreaView, StyleSheet } from 'react-native';
import {
  ChatScreen,
  type ChatMessage,
  type MenuAction,
} from '@native-dev-kit/react-native-chat';

export function Thread({ onClose }: { onClose: () => void }) {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [loading, setLoading] = useState(false);

  const loadMore = useCallback(async () => {
    if (loading) return;
    setLoading(true);
    const older = await api.page(messages[0]?.id);
    setMessages((all) => [...older, ...all]);
    setLoading(false);
  }, [loading, messages]);

  const menu = useCallback((id: string, action: MenuAction) => {
    if (action === 'pin') api.togglePin(id);
  }, []);

  return (
    <SafeAreaView style={styles.fill}>
      <ChatScreen
        style={styles.fill}
        title="Ahmed Mahmoud"
        subtitle="online"
        appearance="system"
        messages={messages}
        onBack={onClose}
        onLoadMore={loadMore}
        onMenuAction={menu}
        onReact={(id, emoji) => api.react(id, emoji)}
        onRetry={(id) => api.send(id)}
        onOpenMedia={(id) => openViewer(id)}
        onJumpTo={(id) => api.loadAround(id)}
        onCardAction={(id, actionId) => handleCard(id, actionId)}
        onDelete={(ids, forEveryone) => {
          setMessages((all) => all.filter((m) => !ids.includes(m.id)));
          api.delete(ids, forEveryone);
        }}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({ fill: { flex: 1 } });
```

## Domain messages: the `card` kind

A native screen cannot host a React component, so a message that is really a small UI — an
appointment, a prescription, a transfer request — is described as data instead and drawn
natively.

```tsx
const card: ChatMessage = {
  id: 'appt-7',
  at: Date.now(),
  kind: 'card',
  mine: true,
  title: 'Appointment rescheduled',
  icon: 'calendar',              // an SF Symbol name; Android maps it to Material
  tone: 'info',                  // neutral | info | warning | danger
  lines: ['Tomorrow, 6:00 PM', 'Video session, 45 minutes'],
  actions: [
    { id: 'open', label: 'Open appointment', style: 'primary' },
    { id: 'cancel', label: 'Cancel', style: 'danger' },
  ],
};
```

Keep them short. Anything with real interaction should be a card whose button opens your own
React Native screen through `onCardAction`.

## When something looks wrong

Start at [docs/troubleshooting.md](docs/troubleshooting.md). The two that account for most
reports: no sizing style, and the New Architecture off.
