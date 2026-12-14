# `<Chat>`: the chat that runs itself

`ChatScreen` draws a thread you keep. `<Chat>` keeps it for you: give it your backend, and it
loads, pages, sends, edits, deletes, pins and reacts on its own, showing every change at once and
undoing it if the backend refuses. Your app talks to it through methods on a `ref`.

```tsx
import { useRef } from 'react';
import { Chat, type ChatBackend, type ChatHandle } from '@native-dev-kit/react-native-chat';

const backend: ChatBackend = {
  load: () => api.get(`/threads/${threadId}/messages`),
  loadOlder: (beforeId) => api.get(`/threads/${threadId}/messages?before=${beforeId}`),
  send: (message) => api.send(threadId, message), // uploads the files, returns the stored rows
  delete: (ids, forEveryone) => api.delete(threadId, ids, forEveryone),
  subscribe: (listener) => socket.on(threadId, listener), // returns the unsubscribe
};

function ThreadScreen() {
  const chat = useRef<ChatHandle>(null);
  return <Chat ref={chat} style={{ flex: 1 }} title="Ahmed" backend={backend} />;
}
```

`<Chat>` loads and subscribes once, when it mounts; passing a new backend object on a later
render changes nothing, so an inline `backend={{ load, send }}` is fine. To open another thread,
mount another chat: `<Chat key={threadId} … />`.

## The backend

Only `load` and `send` are required. Leave out what your server cannot do: the action still shows
on screen but is not stored.

| Method | Returns | Called when |
|---|---|---|
| `load()` | `{ messages, hasMore }` | The chat opens, and on `reload()`. The newest page, oldest first. |
| `loadOlder(beforeId)` | `{ messages, hasMore }` | The reader reaches the top while `hasMore` is true. |
| `send(message)` | `ChatMessage[]` | The user sends. Attachments carry local `uri`s: upload them, store the message, return the rows as stored. They replace the rows shown while sending. |
| `edit(id, text)` | `ChatMessage` or nothing | The user saves an edit. |
| `delete(ids, forEveryone)` | — | The dust animation has finished. |
| `setPinned(id, pinned)` | — | Pin or Unpin in the menu. |
| `setReaction(id, emoji \| null)` | — | A reaction was picked; null takes the user's one reaction off. |
| `setTyping(typing)` | — | The user's draft became non-empty, or emptied. |
| `subscribe(listener)` | unsubscribe | Once, while the chat is mounted. |

`subscribe` delivers what the server pushes:

- `{ type: 'message', message }`: a new row, or a new version of one already there (same `id`):
  an edit, a receipt, a reaction from the other side.
- `{ type: 'delete', messageIds }`
- `{ type: 'typing', typing }`: the other side's typing bubble.

A pushed copy of a row the user just sent is not shown twice, whichever arrives first.

## What it does on its own

- **Send:** the rows appear at once with a clock, then turn into the stored rows. A failed send
  turns red with Retry, which sends it again.
- **Edit, pin, react, delete:** shown at once; a rejected call puts the row back and calls
  `onError(error, operation)`.
- **Day pills** between days, unless your rows already include `day` rows. `dayLabel` changes
  their text.
- **Reply quotes** are filled in from the row being replied to.

`<Chat>` takes every `ChatScreen` prop except the thread and its events, and turns `composer` on
by default. `onMenuAction` still reports `copy`, `save` and `forward`, which are yours.

## The `ref` methods

| Method | Does |
|---|---|
| `send(message \| text)` | Sends as if the user had. |
| `receive(rows)` | Adds rows, or replaces those with the same `id`: for pushes that reach your app another way. |
| `remove(ids)` | Takes rows out without the animation and without calling the backend. |
| `setTyping(typing)` | Shows or hides the other side's typing bubble. |
| `reload()` | Loads the newest page again. |
| `loadOlder()` | Loads the previous page. |
| `getMessages()` | The thread as shown, oldest first. |
| `scrollToBottom(animated?)` | Native: scrolls to the newest row. |
| `scrollToMessage(id)` | Native: scrolls to a loaded row; nothing if it is not loaded. |
| `focusComposer()` | Native: focuses the message field and raises the keyboard. |
| `dismissKeyboard()` | Native: lowers the keyboard. |
| `setDraft(text)` | Native: replaces the text in the message field. |

`ChatScreen` has the five native ones on its own `ref`, as `ChatScreenHandle`.

**The composer on iOS needs iOS 18.** On iOS 18+ the screen has the composer, the header's call
button and ⋯ menu, and the loading placeholders, as on Android, except editing: iOS has no Edit
in the menu yet, so `onEdit` fires on Android only. On iOS 16–17 it is the earlier
screen: no composer, so `focusComposer` and `setDraft` do nothing and sending works only through
`ref.send(…)`. Everything else here works on both.

## Signing out

```ts
import { clearChatCache } from '@native-dev-kit/react-native-chat';

async function signOut() {
  await clearChatCache();
  // …then your own sign-out
}
```

`clearChatCache()` deletes everything the chat saved on the device: downloaded voice notes, the
user's recordings, camera photos not yet sent, and cached images. It does not touch your backend or
your app's storage. A chat still mounted keeps working and downloads again what it needs, so
unmount the chat screens first if the next user should not see them.

What it clears besides the library's own folder:

- **Android:** the memory and disk caches of Coil's shared image loader, which draws the bubbles'
  images. If your app also uses that loader, its images go too.
- **iOS:** the shared `URLCache`, which the bubbles' images load through. It is your app's HTTP
  cache too, so that empties as well.

## For tests and demos

`createMockBackend({ messages, pageSize, latency, reply })` keeps a thread in memory: it answers
every send after a short typing bubble and marks the sent rows read. The example app runs on it.
