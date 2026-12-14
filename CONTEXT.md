# CONTEXT: @native-dev-kit/react-native-chat (for agents)

Everything an agent needs to use this library correctly, in one file. Exact names, exact types,
the data flow, and the mistakes that are easy to make.

## 1. What the library is

One React component, `ChatScreen`, that renders a **whole native chat screen**: a SwiftUI view on
iOS, a Jetpack Compose view on Android. It draws the header, the thread, bubbles for ten message
kinds, the long-press menu, reactions, the reply quote, and a dissolve animation on delete.

It is not a set of primitives. No children, no render props, no styling API, no React Native view
can live inside it. The app supplies data and receives events; the library changes nothing.

## 2. Repository map

| Path | What |
|---|---|
| `src/index.tsx` | the entry point: `ChatScreen` and the exported types |
| `src/ChatScreen.tsx` | `ChatScreenProps`, `MenuAction`, and the event unwrapping |
| `src/messages.ts` | the `ChatMessage` union and its helper types |
| `src/ChatScreenNativeComponent.ts` | the codegen spec (`NativeProps`) |
| `ios/RNChatScreen.mm` | the Fabric component |
| `ios/Host/ChatScreenHost.swift` | the `UIView` + `UIHostingController` bridge |
| `ios/Chat/` | the SwiftUI screen: `ChatScreenRoot`, `List/`, `Menu/`, `Model/`, `Effects/` |
| `android/.../ChatScreenView.kt`, `ChatScreenManager.kt` | the Fabric view and manager |
| `android/.../host/` | Compose mounting, lifecycle, back routing, system bars |
| `android/.../chat/` | the Compose screen and the JSON parser |
| `example/` | a React Native CLI app with a representative thread |

## 3. Public API (exact)

```ts
import {
  Chat, // the thread kept for you, against a ChatBackend (src/Chat.tsx)
  ChatScreen, // the thread you keep (src/ChatScreen.tsx)
  createMockBackend, // in-memory backend for demos and tests (src/mockBackend.ts)
  clearChatCache, // sign-out: deletes what the screens saved (src/cache.ts → ChatCache TurboModule)
  pickColor, // the system colour picker, for a settings screen (src/colorPicker.ts → ChatColorPicker TurboModule)
  type ChatProps,
  type ChatHandle, // <Chat>'s ref: data methods + the native commands
  type ChatScreenProps,
  type ChatScreenHandle, // <ChatScreen>'s ref: scrollToBottom, scrollToMessage, focusComposer, dismissKeyboard, setDraft
  type ChatBackend,
  type ChatBackendEvent,
  type ChatPage,
  type ChatOperation,
  type MockBackendOptions,
  type MenuAction,
  type ChatMessage,
  type AlbumItem,
  type Receipt,
  type OutgoingMessage,
  type OutgoingAttachment,
} from '@native-dev-kit/react-native-chat';
```

`<Chat>` is JS only: its bookkeeping (optimistic rows, paging, rollback) is the pure reducer in
`src/chatState.ts`, and it renders `ChatScreen`. A backend holds functions, which cannot cross to
native, so the native screens never see it. The `ref` commands are codegen `Commands` in
`src/ChatScreenNativeComponent.ts`: Android routes them through `ChatScreenManager` to a
`Flow<ChatCommand>` the Compose screen collects; iOS through `RNChatScreen.mm`'s
`handleCommand` to `ChatScreenHost`. See [docs/backend.md](docs/backend.md).

`ReplyRef`, `Reaction`, `CardAction` and `ChatMessageKind` exist in `src/messages.ts` but are
**not exported** from the entry point.

### `ChatScreenProps`

```ts
type ChatScreenProps = {
  messages: ChatMessage[];
  title?: string;                                   // default ''
  subtitle?: string;                                // default ''
  avatar?: string;                                  // default '' → initials from title
  appearance?: 'system' | 'light' | 'dark';         // default 'system'
  layoutDirection?: 'system' | 'ltr' | 'rtl';       // default 'system'
  slowMotion?: number;                              // default 1, clamped natively to 1…20

  onBack?: () => void;
  onLoadMore?: () => void;
  onOpenMedia?: (messageId: string) => void;
  onRetry?: (messageId: string) => void;
  onJumpTo?: (messageId: string) => void;
  onCardAction?: (messageId: string, actionId: string) => void;
  onReact?: (messageId: string, emoji: string) => void;
  onMenuAction?: (messageId: string, action: MenuAction) => void;
  onDelete?: (messageIds: string[], forEveryone: boolean) => void;

  style?: StyleProp<ViewStyle>;                     // required in practice
  testID?: string;
};

type MenuAction = 'reply' | 'copy' | 'save' | 'edit' | 'pin' | 'forward';
type Receipt = 'sending' | 'sent' | 'delivered' | 'read' | 'failed';
```

### `ChatMessage`

Common to all: `id: string`, `at: number` (ms since epoch), `kind`.

Common to all but `day` and `system`: `mine: boolean`, and optionally `senderId`, `senderLabel`,
`receipt`, `edited`, `progress` (0…1), `replyTo`, `reactions`. (`senderId` and `pinned` are in
the type but read by neither platform.)

```ts
{ kind: 'text';    text: string }
{ kind: 'image';   uri: string; width?: number; height?: number; caption?: string }
{ kind: 'video';   uri: string; poster?: string; duration: number; caption?: string }
{ kind: 'album';   items: AlbumItem[]; caption?: string }
{ kind: 'voice';   uri: string; duration: number; waveform: number[]; played?: boolean }
{ kind: 'file';    uri: string; name: string; size: number; mime?: string }
{ kind: 'card';    title: string; icon?: string; lines?: string[];
                   actions?: CardAction[]; tone?: 'neutral'|'info'|'warning'|'danger' }
{ kind: 'deleted'; text: string }
{ kind: 'day';     label: string }     // no `mine`, no sent fields
{ kind: 'system';  text: string }      // no `mine`, no sent fields

AlbumItem  = { uri: string; kind: 'image'|'video'; width?: number; height?: number; duration?: number }
ReplyRef   = { id: string; senderLabel?: string; preview: string }
Reaction   = { emoji: string; count: number; mine?: boolean }
CardAction = { id: string; label: string; style?: 'default'|'primary'|'danger' }
```

## 4. Data flow: JS → native → JS

**Props.** React Native codegen carries only flat scalars, so `messages` is `JSON.stringify`'d in
`ChatScreen.tsx` (memoised on the array) and travels as **one string**. Both platforms parse it
and diff by `id`. Every other prop is a plain scalar.

**Events.** Direct event handlers. `ChatScreen.tsx` unwraps `e.nativeEvent` so your callbacks get
plain arguments. `onDelete` is the exception in reverse: its `messageIds` arrives as a JSON array
string and is `JSON.parse`'d before your handler sees it.

## 5. The rules an app must follow

1. `style={{ flex: 1 }}`, or any sizing style. The native view has no intrinsic size; without one
   the screen is 0 × 0 and blank.
2. `id` stable and unique within the thread. Row identity keys off it: changing ids re-create the
   rows and kill the insert and delete animations.
3. Keep `messages` referentially stable — state or `useMemo`, never a fresh array inline — or it
   re-serialises on every render.
4. Handle `onDelete`. The animation has finished when it fires; the rows stay until you drop the
   ids. Nothing else removes them.
5. `headerShown: false` on the route. The screen draws its own header.
6. `onBack` → `navigation.goBack()`. The header's back button is the screen's, not the
   navigator's.

## 6. React Navigation recipe (native-stack)

```tsx
<Nav.Screen name="Chat" component={ChatRoute} options={{ headerShown: false }} />
```

and inside `ChatRoute`, `ChatScreen` with `style={{ flex: 1 }}` and `onBack={navigation.goBack}`.
Top inset: Android pads for the status bar itself (`statusBarsPadding()` on the screen's root),
iOS does not — on iOS the inset comes from a `SafeAreaView`, `useSafeAreaInsets()` or the route's
`contentStyle`. A composer, if you have one, is a sibling below the screen.

## 7. Platform floors

| | |
|---|---|
| React Native | 0.88, New Architecture **on** (Fabric). The old architecture is unsupported. |
| iOS | 16.0+, Swift 5. Pod `ReactNativeChat`. |
| Android | minSdk 24, compileSdk 37, Compose BOM `2026.09.00`. `kotlinVersion` must be in the app's root `ext`. |
| Expo | not supported |

## 8. Platform differences that reach the API

- `width` / `height` on `image` and on an `AlbumItem` are read **on iOS only** (to reserve the
  box before the image loads). Android sizes from the decoded image.
- `senderId` and `pinned` are read by **neither** platform today. Treat them as reserved;
  `pin` still arrives through `onMenuAction`, it is only the marker that is not drawn.
- The iOS delete effect is a Metal shader shipped in a resource bundle; under static linkage a
  framework-embedded `metallib` would go missing and the effect would fall back to particles.
- Android routes the back key through its own dispatcher so the screen's internal handlers win
  over React Native's; with none active, the key reaches your navigator as usual.
- Android applies its own status-bar padding; iOS does not (see section 6).

## 9. What the library does NOT do

No full-screen media viewer. No clipboard write, no file download — the
menu reports, your app performs. `ChatScreen` does no reaction bookkeeping, no date formatting (`day.label` is your string) and
no lookup of a `replyTo` original (you supply the `preview`); `<Chat>` does all three. No network of any kind
beyond loading the image URIs you pass.

## 10. Never do

- Do not put children inside `ChatScreen`, or expect to style anything inside it.
- Do not mutate `messages` in place; replace the array.
- Do not generate `id` during render.
- Do not ship with `slowMotion` above 1.
- Do not use absolute `raw.githubusercontent.com` URLs in the docs — relative paths survive a
  fork or a branch rename, and those do not.
- Do not document a field as working on both platforms without checking both parsers
  (`ios/Chat/Model/ChatMessage.swift`, `android/.../chat/ChatMessage.kt`).

## 11. Build and verify

```sh
yarn && yarn lint && yarn typecheck && yarn test
yarn example ios          # or android
```

Judge performance and the iOS shader on Release builds only.

## 12. Docs map

| File | For |
|---|---|
| [README.md](README.md) | the overview, props and events at a glance |
| [USAGE.md](USAGE.md) | the whole API with working examples |
| [docs/getting-started.md](docs/getting-started.md) | install and platform setup |
| [docs/backend.md](docs/backend.md) | `<Chat>`, the backend, the `ref` methods, `clearChatCache()` |
| [docs/messages.md](docs/messages.md) | the message schema, field by field |
| [docs/ios.md](docs/ios.md) / [docs/android.md](docs/android.md) | per-platform setup and internals |
| [docs/react-navigation.md](docs/react-navigation.md) | putting the screen in a stack |
| [docs/layout-direction.md](docs/layout-direction.md) | right-to-left |
| [docs/troubleshooting.md](docs/troubleshooting.md) | symptoms and causes |
| [AGENTS.md](AGENTS.md) | working on this repository |
