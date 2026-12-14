# Troubleshooting

## `Unable to resolve module @native-dev-kit/react-native-chat`

Metro is serving a stale cache — most often after the package was added, moved or renamed.
Restart it with `npx react-native start --reset-cache`.

## The screen is blank

**No sizing style.** The native view has no intrinsic size, so without one it is 0 × 0:

```tsx
<ChatScreen style={{ flex: 1 }} … />
```

This is the single most common report. Check it before anything else.

**The New Architecture is off.** This is a Fabric component. Set `newArchEnabled=true` in
`android/gradle.properties`, and make sure your iOS pods were installed with the New
Architecture on. On the old architecture the view never mounts.

**`messages` is empty or failed to parse.** The thread travels as a JSON string. A value that is
not serialisable — a `Date`, a function, `undefined` in a required field — can leave the native
side with nothing to draw.

## Rows jump, or the insert/delete animation does not play

**`id` is not stable.** Row identity keys off `id`. Generating ids during render (`Math.random()`,
an index, a fresh uuid each time) re-creates the rows every update, so the list has nothing to
animate between.

**A new array every render.** `messages={[...]}` written inline re-serialises on every render.
Hold it in state or memoise it.

## Deleted messages stay on screen

`onDelete` is not handled, or does not remove the ids. The screen plays the dissolve and then
reports which ids went; the rows remain until **you** drop them from `messages`. That is
deliberate — it is what keeps the thread from jumping while the animation is still running.

```tsx
onDelete={(ids) => setMessages((all) => all.filter((m) => !ids.includes(m.id)))}
```

## Copy, save, reply, pin or forward do nothing

They are reported, not performed. The library never acts on the thread — handle `onMenuAction`
and do the work in your app.

The same is true of `onReact`: picking an emoji does not change the `reactions` array by itself.

## Reactions reappear or double up

You are appending without checking `mine`. The library only reports the pick; deciding that an
emoji already marked `mine: true` means the user is taking it back is your app's.

## Tapping a photo does nothing

There is no built-in full-screen viewer. Handle `onOpenMedia` and open your own.

## The delete effect looks like particles, not dust (iOS)

The Metal shader did not make it into the app. It ships in a resource bundle precisely to survive
static linkage — check that `ReactNativeChat.bundle` is in the built app. See
[ios.md](ios.md#the-delete-animation).

## The Android build fails on the Compose compiler

`kotlinVersion` is missing from your root `ext`, or does not match your app's Kotlin. The Compose
compiler plugin must be the same version as the Kotlin compiler. See
[android.md](android.md#what-it-needs).

## `pod install` fails, or `run-ios` dies on `Encoding::CompatibilityError`

CocoaPods needs a UTF-8 locale, and neither your shell nor `react-native run-ios` sets one for
it:

```sh
cd ios && LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8 pod install
LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8 npx react-native run-ios
```

The giveaway is `Unicode Normalization not appropriate for ASCII-8BIT` in the Ruby backtrace.

## Two headers

The screen draws its own. Set `headerShown: false` on the route — see
[react-navigation.md](react-navigation.md).

## The delete animation crawls

`slowMotion` is above 1. It is a development aid; ship with `1` (or leave it out).

## PDFs and documents do not show in the Files tab (Android)

The app does not declare `MANAGE_EXTERNAL_STORAGE`, so the tab only offers "Browse Files". See
[android.md](android.md#documents-in-the-files-tab).

## Known limits

- **The composer is opt-in.** Pass `composer` for the native input bar (Android and iOS 18+);
  otherwise lay yours out as a sibling.
- **No media viewer, no audio playback of your own choosing** — `onOpenMedia` is where your
  screen takes over.
- **No children, no styling API.** It is a native screen; nothing inside it is a React view.
- **Expo is not supported**, and neither is the old architecture.
- **`senderId`** and **`pinned`** are in the TypeScript type but read by neither platform today.
- **`width` / `height`** on images and album items are used on iOS only.
