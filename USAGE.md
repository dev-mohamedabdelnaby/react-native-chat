# Using @native-dev-kit/react-native-chat

## The idea in one minute

You hand the library a thread. It draws a whole native chat screen from it — header, bubbles,
long-press menu, reactions, media, the delete animation, and optionally the composer — and tells
you what the user did.

```
your state  ──messages──▶  ChatScreen  ──native──▶  SwiftUI / Compose
     ▲                                                     │
     └──────── events (onSend, onDelete, onReact, …) ──────┘
```

Nothing inside the screen is a React view, so there is no render prop and no children. What you
control is the data and the props below. That is the trade: you give up composition and get a
screen that scrolls, animates and long-presses like a native app.

## Before you start

Three things decide whether it works at all:

1. **New Architecture on.** This is a Fabric component. On the old architecture it will not
   render.
2. **A sizing style.** `style={{ flex: 1 }}`. The native view has no intrinsic size; without one
   it is 0 × 0 and the screen is blank. This is the most common "nothing shows" report.
3. **Stable `id`s.** Row identity keys off `id`. Regenerating ids on each render kills the insert
   and delete animations and can make the list jump.

And one about platforms: **Android and iOS 18+** get the full screen — the composer, the glass,
the colours, the header menu. **iOS 16–17** get the original screen: the thread, the header, the
long-press menu, reactions and the delete animation, without the composer.

Before the composer asks for the camera, the microphone or the photos, add the usage strings on
iOS ([docs/ios.md](docs/ios.md#usage-strings)); on Android the library declares its permissions
itself ([docs/android.md](docs/android.md#permissions)).

## Two components: pick one

```tsx
import { Chat, ChatScreen } from '@native-dev-kit/react-native-chat';
```

- **`<ChatScreen>`: you keep the thread.** It draws `messages` and reports events; you update
  `messages`. Everything below is about it.
- **`<Chat>`: it keeps the thread for you**, against a backend you pass (load, page, send, edit,
  delete, pin, react, realtime events). It renders a `ChatScreen` and takes the same look props.
  Read [docs/backend.md](docs/backend.md). If you have a backend, start there: it is less code.

## The thread

### `messages: ChatMessage[]`

The whole loaded thread, oldest first. Serialised to JSON on change and diffed natively by `id`,
so keep the array referentially stable — hold it in state or memoise it, rather than rebuilding it
inline on every render.

Every kind and field: [docs/messages.md](docs/messages.md).

### `loading`, `hasMore`, `onLoadMore()`

`loading` shows placeholder bubbles while the first page is on its way. `hasMore` keeps a loader
above the oldest row while older messages exist.

`onLoadMore` fires when the user scrolls up to that loader and the list comes to rest there.
Prepend the older page to `messages`, and set `hasMore` false once there is nothing older.

The screen asks **once per scroll**: after a page lands it waits until the user scrolls up to the
loader again. The page goes in above what they are reading **without moving it** — the new rows
take the loader's place, and the user carries on scrolling themselves.

```tsx
const [loadingOlder, setLoadingOlder] = useState(false);

const loadMore = async () => {
  if (loadingOlder || !hasMore) return; // it can fire again before your fetch returns
  setLoadingOlder(true);
  const page = await api.page(messages[0]?.id); // { messages, hasMore }
  setMessages((all) => [...page.messages, ...all]);
  setHasMore(page.hasMore);
  setLoadingOlder(false);
};
```

### `typing`

The other side is typing: a typing bubble at the end of the thread, scrolled into view when the
user is at the bottom. The header's presence line is yours to set (`subtitle`).

## The header

### `title`, `subtitle`, `avatar`

`subtitle` is the presence line — `"online"`, `"last seen recently"`, `"typing…"`; it is a plain
string, so the wording and the language are yours. `avatar` is a URI; an empty one falls back to
the title's initials on an `avatarColor` circle.

### `onBack()`, `onAvatarPress()`, `onCall()`

The back button, the avatar (the native apps open the chat's settings from it) and the call
button. Without `onCall` the call button tells the user calls are not available yet.

### `headerMenu`, `onHeaderAction(actionId)`

Your options in the header's ⋯ menu. The menu shows only when there are some. `icon` is an SF
Symbol name, drawn on both platforms (Android maps it to Material).

```tsx
<ChatScreen
  style={{ flex: 1 }}
  title="Ahmed Mahmoud"
  subtitle="online"
  avatar="https://example.com/a.jpg"
  messages={messages}
  onBack={() => navigation.goBack()}
  onAvatarPress={() => navigation.navigate('ChatSettings')}
  onCall={() => startCall()}
  headerMenu={[
    { id: 'search', title: 'Search', icon: 'magnifyingglass' },
    { id: 'mute', title: 'Mute', icon: 'bell.slash' },
    { id: 'clear', title: 'Clear Chat', icon: 'trash', destructive: true },
  ]}
  onHeaderAction={(id) => {
    if (id === 'clear') setMessages([]);
  }}
/>
```

## The composer (Android and iOS 18+)

### `composer`, `placeholder`

`composer` draws the native input bar under the thread: text, voice recording (hold the mic),
photos and videos from the gallery or the camera, and files. It is off by default, so an app with
its own input bar keeps it. `placeholder` is the empty field's hint (default `'Message'`).

### `onSend(message: OutgoingMessage)`

The user sent. The library keeps nothing once this fires: show the message (with `receipt:
'sending'`), upload its attachments, then replace it with what your server stored.

```ts
type OutgoingMessage = {
  text: string;
  replyToId?: string; // the user picked Reply first
  attachments: OutgoingAttachment[]; // image | video | file | voice, each with a local `uri`
};
```

A voice note recorded with nothing else waiting goes out alone: `text` is `''` and `attachments`
holds the one `voice`, with its `duration` and `waveform` (pass the waveform back on the `voice`
message). Attachment `uri`s are local files (`file://`, or a content URI on Android): uploading
them is yours. `<Chat>` does all of this for you, one row per attachment and several photos as an
album.

```tsx
const send = (message: OutgoingMessage) => {
  const id = `local-${Date.now()}`;
  const replyTo = message.replyToId
    ? { id: message.replyToId, preview: previewOf(message.replyToId) }
    : undefined;
  // Text only here; map each attachment to its kind the same way.
  setMessages((all) => [
    ...all,
    { id, at: Date.now(), kind: 'text', mine: true, text: message.text, receipt: 'sending', replyTo },
  ]);
  api.send(message).then(
    (stored) => setMessages((all) => all.map((m) => (m.id === id ? stored : m))),
    () =>
      setMessages((all) =>
        all.map((m) => (m.id === id && m.kind === 'text' ? { ...m, receipt: 'failed' } : m))
      )
  );
};
```

A failed message gets a retry button; its tap is `onRetry(messageId)`.

### `onEdit(messageId, text)`

With the composer on, Edit in the long-press menu puts the message back in the field. When the
user saves, this fires: replace the text and set `edited: true`.

### `onTyping(typing)`

The draft became non-empty (`true`), or was emptied or sent (`false`). Send your presence
("typing…") with it.

### `composerBlur`

A soft blur behind the composer, down through the bottom inset, so the thread fades under the bar
instead of being cut: iOS 26's own bottom scroll edge, a fading material on iOS 18–25 and the same
frost on Android. Default `true`; pass `false` for a clear bar.

### `galleryFilter`, `gallerySelection`

What the attachment gallery lists (`'photosAndVideos'` or `'photos'`) and whether it picks several
items or one (`'multiple'` or `'single'`). The defaults are the first of each.

## The look

### `appearance: 'system' | 'light' | 'dark'`

Light or dark, or follow the device. Default `'system'`.

### `chatStyle: 'glass' | 'material'`

The screen's surfaces. `'glass'` (default) is Liquid Glass on iOS 26+, a blur before it, and
frosted glass on Android. `'material'` is plain Material surfaces on Android, with an opaque top
bar.

### `wallpaper`, `wallpaperColor`

The built-in wallpaper behind the thread: `'midnight'` (default), `'ocean'`, `'sunset'`,
`'forest'`, `'graphite'` or `'rose'`, dark gradients that become soft tints in light mode. Or
`'custom'`: a gradient from `wallpaperColor`, the same in both modes — a dark colour fades to
black, a light one only deepens a little.

### Colours

Every colour prop is drawn exactly as you give it, in light and in dark mode: pick a dark bubble
in light mode and it stays dark.

| Prop | What it colours |
|---|---|
| `outgoingBubbleColor`, `incomingBubbleColor` | The bubbles. |
| `pinColor` | The pinned bar's title and the pin marks. |
| `avatarColor` | The header avatar's circle when there is no `avatar` picture. |
| `wallpaperColor` | The `'custom'` wallpaper. |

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

### Android glass options

In the Glass style on Android:

| Prop | |
|---|---|
| `controlShape` | How the header's and composer's buttons are drawn: `'pill'` (default), `'labeled'` or `'glow'`. |
| `glowIntensity` | With `'glow'`: 0 (none) to 1 (strongest). |
| `glassOpaque` | Solid glass instead of see-through. |
| `glassTint` | A colour washed into the glass. |

And in the Material style, `frostedParts` draws chosen parts as frosted glass anyway:
`'topBar'`, `'dropMenu'`, `'contextMenu'`, `'sheet'`, `'composer'`, `'pinnedBanner'`,
`'dateChip'`.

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

### `layoutDirection: 'system' | 'ltr' | 'rtl'`

See [docs/layout-direction.md](docs/layout-direction.md).

## What the user does to messages

### `onDelete(messageIds: string[], forEveryone: boolean)`

**The one you cannot skip.** The user deleted one or more messages; the dust animation has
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

### `onMenuAction(messageId, action)`

The long-press menu. `action` is one of `'reply' | 'copy' | 'save' | 'edit' | 'pin' | 'forward'`
— the `MenuAction` type. Delete and select are the screen's own and arrive as `onDelete`. The
event always fires; what the screen already did itself:

| Action | Done by the screen | Yours |
|---|---|---|
| `reply` | With the composer: opens the reply bar; the reply arrives in `onSend` as `replyToId`. | Without the composer: your own reply UI. |
| `edit` | With the composer: puts the text in the field; the result arrives in `onEdit`. | Without the composer: your own edit UI. |
| `copy` | iOS 18+: copies the text, or the photo. | Android: write the clipboard. |
| `pin` | — | Set `pinned` on the message. Pinned messages show in the bar at the top; tapping it walks through them. |
| `save`, `forward` | — | Yours entirely. |

```tsx
onMenuAction={(id, action) => {
  if (action === 'pin') {
    setMessages((all) =>
      all.map((m) => (m.id === id && 'mine' in m ? { ...m, pinned: !m.pinned } : m))
    );
  }
}}
```

### `onReact(messageId, emoji)`

A reaction was picked from the long-press menu. Updating that message's `reactions` array is
yours, including deciding that an emoji already marked `mine` means the user is taking it back.

### `onJumpTo(messageId)`

A reply quote, or the pinned bar, points at a message that is **not loaded**. Load the page around
it, then call `scrollToMessage(messageId)` on the ref. A message that is loaded the screen scrolls
to and flashes by itself, without this event.

### `onOpenMedia(messageId)`

A photo, video, album or file was tapped. The screens open photos and videos in their own
full-screen viewer (zoom, swipe down to close), and local files in a preview; the event still
fires for photos on Android, and for a remote file on iOS, which is yours to download and open.

### `onRetry(messageId)`

Retry was tapped on a message whose `receipt` is `'failed'`.

### `onCardAction(messageId, actionId)`

A button on a `card` message. `actionId` is the `id` you put on that `CardAction`; the library
never interprets it.

## Driving the screen: the `ref`

```tsx
const chat = useRef<ChatScreenHandle>(null);

<ChatScreen ref={chat} style={{ flex: 1 }} messages={messages} />;

chat.current?.scrollToBottom(); // animated by default; pass false to jump
chat.current?.scrollToMessage('m42'); // scrolls it into view and flashes it, if it is loaded
chat.current?.focusComposer();
chat.current?.dismissKeyboard();
chat.current?.setDraft('Hello'); // replaces what is in the field
```

## Sign-out: `clearChatCache()`

The screens keep recordings and sent pictures on the device. Call `clearChatCache()` when the
user signs out; it returns a promise. See [docs/backend.md](docs/backend.md).

## A complete screen

```tsx
import { useRef, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import {
  ChatScreen,
  type ChatMessage,
  type ChatScreenHandle,
  type MenuAction,
  type OutgoingMessage,
} from '@native-dev-kit/react-native-chat';

export function Thread({ onClose }: { onClose: () => void }) {
  const chat = useRef<ChatScreenHandle>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [hasMore, setHasMore] = useState(true);
  const [loadingOlder, setLoadingOlder] = useState(false);

  const loadMore = async () => {
    if (loadingOlder || !hasMore) return;
    setLoadingOlder(true);
    const page = await api.page(messages[0]?.id);
    setMessages((all) => [...page.messages, ...all]);
    setHasMore(page.hasMore);
    setLoadingOlder(false);
  };

  const send = (message: OutgoingMessage) => {
    const id = `local-${Date.now()}`;
    setMessages((all) => [
      ...all,
      { id, at: Date.now(), kind: 'text', mine: true, text: message.text, receipt: 'sending' },
    ]);
    api.send(message).then((stored) =>
      setMessages((all) => all.map((m) => (m.id === id ? stored : m)))
    );
  };

  const menu = (id: string, action: MenuAction) => {
    if (action === 'pin') api.togglePin(id);
  };

  return (
    <View style={styles.fill}>
      <ChatScreen
        ref={chat}
        style={styles.fill}
        title="Ahmed Mahmoud"
        subtitle="online"
        messages={messages}
        hasMore={hasMore}
        composer
        onSend={send}
        onEdit={(id, text) =>
          setMessages((all) =>
            all.map((m) => (m.id === id && m.kind === 'text' ? { ...m, text, edited: true } : m))
          )
        }
        onTyping={(typing) => api.setTyping(typing)}
        onBack={onClose}
        onLoadMore={loadMore}
        onMenuAction={menu}
        onReact={(id, emoji) => api.react(id, emoji)}
        onRetry={(id) => api.retry(id)}
        onJumpTo={async (id) => {
          setMessages(await api.around(id));
          chat.current?.scrollToMessage(id);
        }}
        onCardAction={(id, actionId) => api.card(id, actionId)}
        onDelete={(ids, forEveryone) => {
          setMessages((all) => all.filter((m) => !ids.includes(m.id)));
          api.delete(ids, forEveryone);
        }}
      />
    </View>
  );
}

const styles = StyleSheet.create({ fill: { flex: 1 } });
```

The screen draws edge to edge and keeps its own content out of the system bars, so it needs no
`SafeAreaView` around it.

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
  icon: 'calendar', // an SF Symbol name; Android maps it to Material
  tone: 'info', // neutral | info | warning | danger
  lines: ['Tomorrow, 6:00 PM', 'Video session, 45 minutes'],
  actions: [
    { id: 'open', label: 'Open appointment', style: 'primary' },
    { id: 'cancel', label: 'Cancel', style: 'danger' },
  ],
};
```

Keep them short. Anything with real interaction should be a card whose button opens your own
React Native screen through `onCardAction`.

## Development aids

### `slowMotion: number`

Multiplies the delete animation's duration so you can watch it frame by frame. `1` is normal
speed and the native side clamps the value to 1…20. Shipping with it above 1 leaves users staring
at a dissolving message.

## When something looks wrong

Start at [docs/troubleshooting.md](docs/troubleshooting.md). The two that account for most
reports: no sizing style, and the New Architecture off.
