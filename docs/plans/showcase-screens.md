# Plan: the showcase chats become the library's screens

Branch `feat/showcase-screens`. Sources: the Android showcase (`~/Developer/android`, `:app` +
`:glass`) and the iOS showcase (`~/Developer/ios/chat`). Decided with the owner (2026-12-13):

- The library takes the showcase look and behaviour on both platforms: glass/frost, the
  long-press menu, floating pin bar, sticky day pill, voice playback with resume, typing bubble,
  auto-scroll.
- An **optional native composer** (`composer` prop): text, reply bar, edit, voice recording,
  attachments. It reports through `onSend` / `onEdit` / `onTyping`; the app owns upload, storage
  and the server. Still no network beyond loading the URIs the app passes (images, voice audio).
- iOS floor stays 16.0: the system glass on 26+, a blurred material below.

## Shared contract (done: `src/`)

New props `composer`, `placeholder`, `typing`; `pinned` on a message is now drawn (pin bar).
New events `onSend(OutgoingMessage)`, `onEdit(id, text)`, `onTyping(bool)`. The message JSON and
both parsers stay the source of truth: the showcase UIs are ported onto `ChatMessage`, not the
other way round.

## Android

- `:glass` vendored into `android/src/main/java/com/labayhhealthcare/nativechat/glass/`
  (repackaged: an app may also ship the liquid-glass RN library under the original package).
  Kyant's Apache-2.0 backdrop code keeps its headers; `NOTICE` names it.
- Showcase `ui/chat`, `voice`, `ui/attachments` ported into `chat/`, `voice/`, `attachments/`.
  The view model goes; props are the data. Voice audio resolves from the message `uri`
  (downloaded once into the cache, keyed by message id).
- New deps: media3-exoplayer, lifecycle-process, camerax, androidsvg; `-Xcontext-parameters`.

## iOS

- Decided 2026-12-14: the showcase screen is **iOS 18+ only** (it is built on iOS 18 scroll APIs
  and `@Observable`). iOS 16–17 keep the earlier screen, with no composer; the pod still installs
  on 16. `ChatScreenHost` picks the screen with `#available(iOS 18, *)` behind one `@objc` API.
- Showcase `Features/Chat`, `Services/Audio`, `Services/Media`, `Features/Attachments` copied into
  `ios/Next/`, every declaration `@available(iOS 18, *)`. Its server-backed `ChatModel` is replaced
  by one fed from the props that sends each change to JS (`Next/Library/ChatModel.swift`); photos
  load from their URIs; voice audio is downloaded once into `Caches/nativechat/voice`.
- Glass goes through `chatGlass(in:)`: Liquid Glass on 26+ with the `glass` style, a material on
  18–25 and with `material`.
- Not ported yet on iOS: editing a sent message (the showcase has none), `frostedParts`.
- Usage strings documented in `docs/ios.md` as the app's job.

## Then

Example app uses `composer`; docs set updated together (README, USAGE, docs/, CONTEXT, llms.txt,
skills/); Release builds on both platforms.
