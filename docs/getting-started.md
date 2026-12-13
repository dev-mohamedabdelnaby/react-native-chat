# Getting started

## What you get

One component, `ChatScreen`. It is a whole native screen: on iOS a SwiftUI view, on Android a
Jetpack Compose view. It draws the header, the thread, bubbles for ten message kinds, the
long-press menu, reactions, the reply quote, and the dissolve animation when a message is
deleted. You do not pass children, and React Native views cannot be placed inside it.

Everything the user does comes back as an event. The library never changes your data.

## Requirements

- React Native 0.88 (the verified version) with the **New Architecture on**. This is a Fabric
  component; the old architecture is not supported.
- A bare React Native CLI app. Expo is not supported.
- iOS 16.0 or later.
- Android 7.0 (API 24) or later, `compileSdk 37`. The Compose screens use the Compose BOM
  `2026.09.00`, which needs that toolchain.

## 1. Install the package

The package is not on npm yet, and this repository is private. Install it from git with an
account that has access:

```sh
npm install git+ssh://git@github.com/dev-mohamedabdelnaby/react-native-chat.git
```

In a monorepo, depend on a local checkout instead. Autolinking adds the native code; there is
nothing to register by hand.

## 2. iOS

1. In `ios/Podfile`, make sure the platform is at least iOS 16:

   ```ruby
   platform :ios, '16.0'
   ```

2. Install the pods. CocoaPods needs a UTF-8 locale:

   ```sh
   cd ios && LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8 pod install
   ```

3. Set the app target's deployment target to 16.0 in Xcode if it is lower.

The pod is `ReactNativeChat` (Swift and Objective-C++, Swift 5 mode). It ships a Metal shader for
the delete effect inside a resource bundle. More: [ios.md](ios.md).

## 3. Android

In `android/build.gradle`:

```groovy
buildscript {
    ext {
        minSdkVersion = 24
        compileSdkVersion = 37
        targetSdkVersion = 36
        kotlinVersion = "2.2.0"
    }
}
```

The library applies the Kotlin Compose compiler plugin at your app's `kotlinVersion`, so that key
must be set in `ext` — if it is missing the library falls back to `2.2.0`, and a mismatch with
your app's Kotlin fails the build. Run with `newArchEnabled=true` in `android/gradle.properties`.

The library brings Compose (Material 3, material-icons-extended, activity-compose),
navigationevent-compose for the back key, lifecycle-runtime-ktx, and Coil 3 for bubble images.
More: [android.md](android.md).

## 4. Show the screen

Every screen needs a size. The component has no default style, so pass `style={{ flex: 1 }}` or
any style that gives it one — without that it is 0 × 0 and blank.

```tsx
import { ChatScreen, type ChatMessage } from '@labayh-healthcare/native-chat';

const MESSAGES: ChatMessage[] = [
  { id: 'd1', at: Date.now(), kind: 'day', label: 'Today' },
  { id: 'm1', at: Date.now(), kind: 'text', mine: false, text: 'Hello' },
];

export function Thread({ onClose }: { onClose: () => void }) {
  return (
    <ChatScreen
      style={{ flex: 1 }}
      title="Ahmed"
      subtitle="online"
      messages={MESSAGES}
      onBack={onClose}
    />
  );
}
```

## 5. Handle the events you need

At the very least handle `onDelete`: the native screen plays the dissolve animation and then
tells you which ids went. Until you drop them from `messages`, the rows stay on screen — that is
deliberate, it is what stops the thread jumping mid-animation.

```tsx
onDelete={(ids) => setMessages((all) => all.filter((m) => !ids.includes(m.id)))}
```

Then `onLoadMore` for paging, `onMenuAction` for reply/copy/save/edit/pin/forward,
`onCardAction` for your own card buttons, and `onOpenMedia` for a full-screen viewer. The full
list is in [../USAGE.md](../USAGE.md).

## 6. Put it in your navigator

The screen draws its own header and back button, so hide the navigator's. See
[react-navigation.md](react-navigation.md).

## 7. Run it

```sh
npx react-native run-ios
npx react-native run-android
```

Debug builds load JavaScript from Metro on port 8081 — make sure the Metro there is this app's.
To check on a device without Metro, build Release (`--mode Release` on iOS, `--mode release` on
Android).

## Next

- [../USAGE.md](../USAGE.md) — the whole API with working examples
- [messages.md](messages.md) — every message kind, field by field
- [ios.md](ios.md), [android.md](android.md), [layout-direction.md](layout-direction.md)
- [troubleshooting.md](troubleshooting.md) — known limits
