# Putting the screen in React Navigation

The chat screen draws **its own header** — title, subtitle, avatar and back button. Two headers
stacked is the first thing that looks wrong, so hide the navigator's.

## native-stack

```tsx
import { useState } from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { NavigationContainer } from '@react-navigation/native';
import { ChatScreen, type ChatMessage } from '@native-dev-kit/react-native-chat';

type Stack = { Threads: undefined; Chat: { threadId: string; title: string } };

const Nav = createNativeStackNavigator<Stack>();

function ChatRoute({ route, navigation }) {
  const [messages, setMessages] = useState<ChatMessage[]>([]);

  return (
    <ChatScreen
      style={{ flex: 1 }}
      title={route.params.title}
      subtitle="online"
      messages={messages}
      onBack={() => navigation.goBack()}
      onDelete={(ids) => setMessages((all) => all.filter((m) => !ids.includes(m.id)))}
    />
  );
}

export function App() {
  return (
    <NavigationContainer>
      <Nav.Navigator>
        <Nav.Screen name="Threads" component={Threads} />
        <Nav.Screen
          name="Chat"
          component={ChatRoute}
          options={{ headerShown: false }}
        />
      </Nav.Navigator>
    </NavigationContainer>
  );
}
```

Three things make this work:

1. **`headerShown: false`** on the chat route.
2. **`style={{ flex: 1 }}`** on `ChatScreen`. The navigator gives the route a full-size view, but
   the native screen still has no intrinsic size of its own.
3. **`onBack` → `navigation.goBack()`**. The header's back button is the screen's, not the
   navigator's; without this handler it does nothing.

## Safe areas

The two platforms differ, and the difference is in the native code:

- **Android** pads for the status bar itself (`statusBarsPadding()` on the screen's root). Add
  nothing. React Native's own `SafeAreaView` is a no-op on Android anyway.
- **iOS** does not. With `headerShown: false` the route's content runs under the status bar, so
  the inset has to come from outside — a `SafeAreaView` around `ChatScreen` (what the example
  app does), `useSafeAreaInsets()`, or the route's `contentStyle`.

The bottom is yours on both: if you put a composer below the screen, lay it out as a sibling and
give `ChatScreen` the remaining space.

## The hardware back button on Android

The screen registers its own back handlers for its internal state — the media cover, selection
mode — and routes them ahead of React Native's. When none of them is active, the back key passes
through to your navigator as usual, so `goBack` behaves normally. See
[android.md](android.md#the-back-key) if you are debugging a back press that goes somewhere
unexpected.

## Where the thread lives

In your state, not in the native screen. Pushing a route on top keeps this one mounted, so
nothing is lost; but a route that is popped and pushed again starts from an empty screen unless
the messages outlive it. Lift them to a store if they must survive leaving the route.
