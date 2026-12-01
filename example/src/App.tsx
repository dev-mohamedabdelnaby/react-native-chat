import { SafeAreaView, StyleSheet } from 'react-native';
import { ChatScreen, type ChatMessage } from '@labayh-healthcare/native-chat';

const DAY = 86_400_000;
const now = Date.now();

const MESSAGES: ChatMessage[] = [
  { id: 'd1', at: now - DAY, kind: 'day', label: 'Today' },
  {
    id: '1',
    at: now - 300_000,
    kind: 'text',
    mine: false,
    text: 'Hello from the other side',
  },
  {
    id: '2',
    at: now - 240_000,
    kind: 'text',
    mine: true,
    text: 'Rendered by SwiftUI / Compose',
  },
  {
    id: '3',
    at: now - 60_000,
    kind: 'text',
    mine: true,
    text: 'No React Native views here',
  },
];

export default function App() {
  return (
    <SafeAreaView style={styles.container}>
      <ChatScreen
        style={styles.chat}
        title="Second Number"
        messages={MESSAGES}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  chat: { flex: 1 },
});
