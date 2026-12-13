# AGENTS.md

## Using this library in an app

Read [CONTEXT.md](CONTEXT.md) first: the exact API, the data flow, the rules, the React
Navigation recipe and every known gotcha. To explain the component to a user, use
[USAGE.md](USAGE.md). The human guides are in [docs/](docs) (on GitHub; not in the npm package).

The short version: one native screen, `ChatScreen`, no children and no primitives;
`style={{ flex: 1 }}` or it is 0 × 0; `headerShown: false` on the route, because the screen draws
its own header; `onBack` → `navigation.goBack`; `id` stable and unique or the animations die;
handle `onDelete` or deleted rows never leave the thread.

## Working on this repository

A Yarn 4 workspace: the library at the root, the example app in `example/` (React Native CLI,
New Architecture).

- `src/`: the JavaScript API. `index.tsx` (the entry point), `ChatScreen.tsx` (props and the
  event unwrapping), `messages.ts` (the `ChatMessage` union), `ChatScreenNativeComponent.ts`
  (the codegen spec).
- `ios/RNChatScreen.mm` and `ios/Host/ChatScreenHost.swift`: the Fabric host.
  `ios/Chat/`: the SwiftUI screen — `ChatScreenRoot`, `List/`, `Menu/`, `Model/`, `Effects/`
  (the dust shader).
- `android/src/main/java/com/labayhhealthcare/nativechat/`: `ChatScreenView.kt` and
  `ChatScreenManager.kt` (the Fabric view), `host/` (Compose mounting, back routing, system
  bars), `chat/` (the Compose screen and the JSON parser), `chat/effects/` (the dust).
- `android/src/test/`: JVM tests for the message parser.

Commands, from the repository root:

```sh
yarn                               # install
yarn lint && yarn typecheck && yarn test
yarn example start                 # Metro on 8081
yarn example ios
yarn example android
```

## Rules

- Commit messages follow Conventional Commits (commitlint runs in a hook). Do not use
  `--no-verify`.
- **Change docs with the code.** When a prop, event, message field, default, behaviour or
  platform floor changes, update `README.md`, `USAGE.md`, `docs/`, `CONTEXT.md`, `llms.txt` and
  `skills/react-native-chat/SKILL.md` in the same change.
- Every `ts`/`tsx` sample in `README.md`, `USAGE.md` and `docs/` must type-check against `src/`.
- **Document only what both platforms read.** A field in `messages.ts` that one side ignores is
  marked as such (`width`/`height` are iOS-only; `senderId` is read by neither). A field
  documented as working on both when it is not is worse than an undocumented one.
- **Images and doc cross-links are relative paths**, so they survive a fork, a branch rename and
  a reader browsing the repo offline; absolute `raw.githubusercontent.com` URLs do not.
  `llms.txt` is the one exception: by convention it carries absolute `github.com/.../blob/main/`
  links.
- `docs/` stays out of the npm package; `USAGE.md`, `CONTEXT.md`, `AGENTS.md`, `llms.txt` and
  `skills/` are in it (see `files` in `package.json`).
- Check on devices with Release builds. Compose in Debug is materially slower, and the iOS
  shader behaves differently under static linkage. Never leave another project's Metro on 8081.
- Read CONTEXT.md's "Never do" section before changing native code.

## Known repository inconsistency

`package.json`'s `repository`, `homepage` and `bugs`, and the podspec's `s.source`, point at
`Labayh-Healthcare/native-chat`. The repository actually lives at
`dev-mohamedabdelnaby/react-native-chat`. Left as it is deliberately — changing it is a release
decision, not a docs one.
