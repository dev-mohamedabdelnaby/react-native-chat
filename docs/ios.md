# iOS

## What it needs

- iOS 16.0 or later (`platform :ios, '16.0'` in your Podfile, and the same deployment target on
  the app target).
- React Native 0.88 with the New Architecture on.
- Swift 5 mode. The pod sets `SWIFT_DEFAULT_ACTOR_ISOLATION = MainActor` and
  `SWIFT_APPROACHABLE_CONCURRENCY = YES` on itself.

## Usage strings

The composer (iOS 18+) asks for the camera, the microphone and the photo library. iOS ends the app
the moment it asks without a reason in `Info.plist`, so add all three:

```xml
<key>NSCameraUsageDescription</key>
<string>Take photos to send in the chat.</string>
<key>NSMicrophoneUsageDescription</key>
<string>Record voice messages.</string>
<key>NSPhotoLibraryUsageDescription</key>
<string>Send photos and videos from your library.</string>
```

## Installing

```sh
cd ios && LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8 pod install
```

CocoaPods needs a UTF-8 locale; without it `pod install` fails on the podspec. Autolinking adds
the pod, named `ReactNativeChat`.

The same holds for `npx react-native run-ios`, which runs `pod install` for you without setting
the locale itself:

```sh
LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8 npx react-native run-ios
```

Without it the run fails with `Unicode Normalization not appropriate for ASCII-8BIT`, which reads
like a bug in the library and is not one.

## How it is built

`ios/RNChatScreen.mm` is the Fabric component. It owns a `ChatScreenHost` (`ios/Host/`), a
`UIView` that holds a `UIHostingController` around `ChatScreenRoot` (`ios/Chat/`). Props are
observable state on a model, so setting a prop updates the mounted SwiftUI screen rather than
rebuilding it.

`messages` arrives as **one JSON string**. React Native's codegen carries only flat scalars, so
the thread travels serialised and is parsed and diffed by `id` on the native side. The same is
true in reverse for `onDelete`, whose `messageIds` is a JSON array.

## The delete animation

Deleting a message dissolves it into dust. The effect is a Metal shader, `ios/Chat/Effects/Dust.metal`.

The podspec ships it in a **resource bundle**:

```ruby
s.resource_bundles = { "ReactNativeChat" => ["ios/**/*.metal"] }
```

That is deliberate. Under static linkage the pod's framework is not embedded in the app, so a
compiled `default.metallib` inside the framework goes missing at runtime and the effect silently
falls back to plain particles. A resource bundle is copied into the app either way. If you see
particles instead of a dissolve, check that the bundle made it into the built app.

To watch the animation frame by frame while developing, raise `slowMotion` (1…20).

## Fields iOS reads that Android does not

`width` and `height` on an `image` message and on an `AlbumItem` are used on iOS to reserve the
bubble's box before the image loads. Android sizes from the decoded image and ignores them.
Supplying them is harmless either way.

## Checking it

Build Release before judging performance or the shader:

```sh
npx react-native run-ios --mode Release
```

Debug builds pull JavaScript from Metro on 8081 — make sure the Metro running there is this
app's.
