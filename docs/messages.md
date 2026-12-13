# The message schema

`messages` is the whole thread, oldest first. Every entry is a `ChatMessage`: a discriminated
union on `kind`.

The array is serialised to JSON once per change and diffed natively by `id`. Two consequences
you cannot design around:

- **`id` must be stable and unique.** Row identity, and therefore the insert and delete
  animations, key off it.
- **Keep the array referentially stable.** A new array of identical objects re-serialises on
  every render. Hold it in state, or memoise it.

## Fields every message has

| Field | Type | Notes |
|---|---|---|
| `id` | `string` | Stable, unique within the thread. |
| `at` | `number` | Milliseconds since the epoch, as `Date.now()` gives it. |
| `kind` | see below | Which shape the rest of the object takes. |

## Fields every *sent* message has

These apply to every kind except `day` and `system`, which are thread furniture rather than
messages.

| Field | Type | Notes |
|---|---|---|
| `mine` | `boolean` | Required. Outgoing bubbles sit at the end of the row. |
| `senderLabel` | `string?` | The name shown above a bubble in a group thread. |
| `receipt` | `'sending' \| 'sent' \| 'delivered' \| 'read' \| 'failed'` | `failed` is what puts Retry on the bubble, which fires `onRetry`. |
| `edited` | `boolean?` | Draws the "edited" marker. |
| `pinned` | `boolean?` | **Reserved.** Neither platform draws it today. |
| `progress` | `number?` | Upload or download progress, 0…1. Omit once the message is settled. |
| `replyTo` | `ReplyRef?` | The quote drawn above the bubble. |
| `reactions` | `Reaction[]?` | |
| `senderId` | `string?` | **Reserved.** Neither platform reads it today. |

Pinning itself works: `pin` comes back through `onMenuAction` and the app acts on it. It is only
the `pinned` marker on the bubble that no platform draws yet.

### `ReplyRef`

```ts
{ id: string; senderLabel?: string; preview: string }
```

`preview` is one line: the original's text, or a word for its kind ("Photo", "Voice"). **Your app
supplies it** — the library never looks the original up, which is what lets a reply to a message
outside the loaded window still render. Tapping the quote fires `onJumpTo` with `replyTo.id`.

### `Reaction`

```ts
{ emoji: string; count: number; mine?: boolean }
```

`mine` draws it selected. Picking one fires `onReact`; updating the counts is your app's job.

## The kinds

### `text`

```ts
{ kind: 'text', text: string }
```

### `image`

```ts
{ kind: 'image', uri: string, width?: number, height?: number, caption?: string }
```

`width` and `height` are **read on iOS only** — they let the bubble reserve the right box before
the image loads. Android sizes from the decoded image. A `uri` that never loads shows a retry
affordance rather than spinning forever.

### `video`

```ts
{ kind: 'video', uri: string, poster?: string, duration: number, caption?: string }
```

`duration` is in seconds. Tapping fires `onOpenMedia`; playback itself is your app's screen.

### `album`

```ts
{ kind: 'album', items: AlbumItem[], caption?: string }

AlbumItem = { uri: string; kind: 'image' | 'video'; width?: number; height?: number; duration?: number }
```

`width` and `height` on an item are iOS-only, as above.

### `voice`

```ts
{ kind: 'voice', uri: string, duration: number, waveform: number[], played?: boolean }
```

`waveform` is one amplitude per bar, each 0…1. The native waveform draws exactly these values —
it does not decode the audio, so the array is yours to produce.

### `file`

```ts
{ kind: 'file', uri: string, name: string, size: number, mime?: string }
```

`size` is in bytes.

### `card`

The escape hatch for domain messages — an appointment, a prescription, a transfer request — that
cannot be a React component inside a native screen.

```ts
{
  kind: 'card',
  title: string,
  icon?: string,
  lines?: string[],
  actions?: CardAction[],
  tone?: 'neutral' | 'info' | 'warning' | 'danger',
}

CardAction = { id: string; label: string; style?: 'default' | 'primary' | 'danger' }
```

`icon` is an **SF Symbol name**; Android maps it to its Material counterpart. A button fires
`onCardAction(messageId, action.id)` — the library never acts on it itself. Keep cards short:
anything heavier should be a card whose action opens your own screen.

### `deleted`

```ts
{ kind: 'deleted', text: string }
```

The tombstone left in place of a removed message. You supply the wording.

### `day` and `system`

```ts
{ kind: 'day', label: string }
{ kind: 'system', text: string }
```

Thread furniture: a date separator and a centred notice. Neither takes `mine` or any of the sent
fields, and neither can be long-pressed.

## What is exported

```ts
import {
  ChatScreen,
  type ChatScreenProps,
  type MenuAction,
  type ChatMessage,
  type AlbumItem,
  type Receipt,
} from '@labayh-healthcare/native-chat';
```

`ReplyRef`, `Reaction`, `CardAction` and `ChatMessageKind` exist in the source but are **not
exported** from the package entry point. Reach them through `ChatMessage` — for example
`Extract<ChatMessage, { kind: 'card' }>['actions']` — or add them to `src/index.tsx` if your app
needs them by name.
