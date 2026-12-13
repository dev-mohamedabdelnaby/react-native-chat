---
name: react-native-chat
description: Use when adding a native chat screen to a React Native app, or when working with @labayh-healthcare/native-chat (ChatScreen, ChatMessage, MenuAction, onDelete, card messages). Covers install, iOS 16 / Android compileSdk 37 setup, the message schema, the React Navigation recipe, right-to-left, and the rules that avoid blank screens, dead delete animations and rows that never disappear.
---

# React Native native chat screen

`@labayh-healthcare/native-chat` ships **one whole native screen**, `ChatScreen` — SwiftUI on
iOS, Jetpack Compose on Android. It is not a set of chat building blocks: there is no `Bubble` or
`MessageList`, the screen takes no children, and nothing inside it is a React view.

The full reference is `CONTEXT.md` in the package
(`node_modules/@labayh-healthcare/native-chat/CONTEXT.md`). Read it before writing code. To
explain a prop or event to the user, use `USAGE.md` next to it.

## Check first

- Bare React Native CLI app, React Native 0.88, New Architecture on. Expo and the old
  architecture are not supported: stop and tell the user.
- iOS 16.0+. Android minSdk 24 with compileSdk 37.
- The package is not on npm and the repository is private — the user needs git access to install
  it.

## Install

1. `npm install git+ssh://git@github.com/dev-mohamedabdelnaby/react-native-chat.git`, or depend
   on a local checkout in a monorepo.
2. iOS: `platform :ios, '16.0'` in `ios/Podfile`, then
   `cd ios && LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8 pod install`.
3. Android: in `android/build.gradle` `ext`, set `compileSdkVersion = 37`,
   `minSdkVersion = 24` or higher, and **`kotlinVersion`** — the library applies the Compose
   compiler plugin at that version and it must match the app's Kotlin.
4. For navigation: `@react-navigation/native`, `@react-navigation/native-stack`,
   `react-native-screens`, `react-native-safe-area-context`.

## Use

1. Hold the thread in state: `const [messages, setMessages] = useState<ChatMessage[]>([])`.
2. Render it with a sizing style:

   ```tsx
   <ChatScreen
     style={{ flex: 1 }}
     title={name}
     subtitle="online"
     messages={messages}
     onBack={navigation.goBack}
     onDelete={(ids) => setMessages((all) => all.filter((m) => !ids.includes(m.id)))}
   />
   ```

3. `headerShown: false` on the route — the screen draws its own header.
4. Add the events the app needs: `onLoadMore` (prepend older messages), `onMenuAction`
   (`reply | copy | save | edit | pin | forward`), `onReact`, `onJumpTo`, `onOpenMedia`,
   `onRetry`, `onCardAction`.
5. For a domain message (an appointment, a prescription, a transfer), use a `card` message rather
   than reaching for a React component — the screen cannot host one. Its buttons come back
   through `onCardAction`.

## Rules

- `style={{ flex: 1 }}` or the screen is 0 × 0 and blank. This is the most common failure.
- `id` must be stable and unique within the thread; row identity, and therefore the insert and
  delete animations, key off it. Never generate ids during render.
- Keep `messages` referentially stable — state or `useMemo`, never an inline array — because it
  is serialised to JSON on every change.
- `onDelete` fires **after** the dissolve animation. The rows stay until the app drops the ids.
  Without the handler, deleted messages never leave the thread.
- The library reports, it never acts: `copy`, `save`, `pin`, `forward` and reactions are all the
  app's to perform. There is no composer and no media viewer either.
- `slowMotion` (1…20) is a development aid for watching the delete animation. Never ship above 1.
- `width` / `height` on an `image` or `AlbumItem` are read on iOS only. `senderId` and `pinned` are read by
  neither platform.
- `replyTo.preview` is supplied by the app; the library never looks the original up.
- `day.label`, `system.text`, `deleted.text`, `subtitle` and every card string are the app's to
  localise. The library formats no dates.

## Verify

- Build Release before judging scrolling or the iOS dust shader
  (`--mode Release` / `--mode release`).
- If the screen is blank, check the sizing style first, then the New Architecture.
- If the animations do not play, check that ids are stable.
- If deleted rows stay, check `onDelete`.
