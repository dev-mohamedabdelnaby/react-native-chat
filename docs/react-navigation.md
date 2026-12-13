# Putting the screen in React Navigation

The chat screen draws **its own header** — title, subtitle, avatar and back button. Two headers
stacked is the first thing that looks wrong, so hide the navigator's.

## native-stack

```tsx
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { NavigationContainer } from '@react-navigation/native';
import { ChatScreen, type ChatMessage } from '@labayh-healthcare/native-chat';

type Stack = { Threads: undefined; Chat: { threadId: string } };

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

The native screen handles its own top inset for the header. Do not wrap it in a `SafeAreaView`
that adds a second top inset, or the header sits too low. In the example app the `SafeAreaView`
is there because the example has no navigator at all.

The bottom is yours: if you put a composer below the screen, lay that out as a sibling and give
`ChatScreen` the remaining space.

## The hardware back button on Android

The screen registers its own back handlers for its internal state — the media cover, selection
mode — and routes them ahead of React Native's. When none of them is active, the back key passes
through to your navigator as usual, so `goBack` behaves normally. See
[android.md](android.md#the-back-key) if you are debugging a back press that goes somewhere
unexpected.

## Keeping the thread while navigating away

The messages live in your state, not in the native screen. Pushing another route and coming back
re-mounts the screen and replays `messages` — scroll position is not preserved across an unmount,
so lift the thread to a store if you need it to survive.
