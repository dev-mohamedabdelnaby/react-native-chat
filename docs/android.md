# Android

## What it needs

In your app's `android/build.gradle`:

```groovy
buildscript {
    ext {
        minSdkVersion = 24
        compileSdkVersion = 37
        kotlinVersion = "2.2.0"
    }
}
```

- **`compileSdkVersion 37`.** The screens use the Compose BOM `2026.09.00`, which needs it.
- **`kotlinVersion` in `ext`.** The library applies the Kotlin Compose compiler plugin at *your*
  Kotlin version — the compiler plugin and the Kotlin compiler must match exactly. Failing that
  key it reads the `android.kotlinVersion` gradle property, and failing both it falls back to
  `2.2.0`, which breaks the build when your app is on something else.
- `newArchEnabled=true` in `android/gradle.properties`.

Every version the library uses can be overridden the same way: put `composeBomVersion`,
`materialIconsExtendedVersion`, `activityComposeVersion`, `navigationEventVersion`,
`lifecycleVersion` or `coilVersion` in `ext` and yours wins.

## What it pulls in

| Dependency | Why |
|---|---|
| Compose BOM, ui, foundation, material3 | the screen itself |
| `material-icons-extended` | the `icon` field on a `card` is keyed by SF Symbol name, so the whole Material set has to be reachable |
| `activity-compose`, `navigationevent-compose` | mounting, and routing the back key |
| `lifecycle-runtime-ktx` | the host's own lifecycle owner |
| Coil 3 (`coil-compose`, `coil-network-okhttp`) | loading and caching bubble images |

The library's namespace is `com.labayhhealthcare.nativechat`.

## How it is built

`ChatScreenView.kt` and `ChatScreenManager.kt` are the Fabric view and manager;
`host/ComposeHost.kt` mounts the Compose tree inside the React Native view hierarchy, with
`host/ChatLifecycleOwner.kt` giving it a lifecycle of its own.

`messages` arrives as **one JSON string** — codegen carries only flat scalars — and is parsed in
`chat/ChatMessage.kt` and diffed by `id`. `onDelete`'s `messageIds` goes back the same way.

## The back key

React Native's activity takes every back press to pop its native-stack, and its callback can sit
above any `BackHandler` a Compose screen registers. `host/BackRouter.kt` works around that: the
screen's own handlers (the media cover, the search field, the selection mode) register on a
private dispatcher, and one overlay-priority handler on the activity's dispatcher forwards the
back key to them while any is enabled. With none enabled the back key carries on to React
Native, so your navigator still works.

You do not configure this. It matters when you are debugging a back press that seems to go to the
wrong place.

## System bars

`host/SystemBarIcons.kt` keeps one window setting shared between mounted screens: the latest
request wins, and when the last screen unmounts the window gets its own value back. A value your
app wrote since — a `StatusBar` style, say — is treated as the app's and is not overwritten.

## Fields Android ignores

`width` and `height` on an `image` message or an `AlbumItem` are iOS-only hints. Android sizes
from the decoded image.

## Checking it

```sh
npx react-native run-android --mode release
```

Release matters here: Compose in a Debug build is materially slower, and judging scroll
smoothness on Debug will mislead you.

Unit tests for the message parser live in `android/src/test/`; they use the real `org.json`,
because `android.jar`'s version is a stub under unit tests.
