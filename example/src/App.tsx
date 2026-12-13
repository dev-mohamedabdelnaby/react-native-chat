import { useState } from 'react';
import { SafeAreaView, StatusBar, StyleSheet } from 'react-native';
import {
  ChatScreen,
  type ChatMessage,
} from '@native-dev-kit/react-native-chat';

const MIN = 60_000;
const now = Date.now();
const at = (minutesAgo: number) => now - minutesAgo * MIN;

const WAVE = Array.from(
  { length: 34 },
  (_, i) => 0.25 + 0.7 * Math.abs(Math.sin(i * 0.7))
);

// Shaped like a real consultant-v2 thread: plain messages plus the domain cards that used to be
// their own React components.
const MESSAGES: ChatMessage[] = [
  { id: 'day-1', at: at(600), kind: 'day', label: 'Today' },
  {
    id: 'sys-1',
    at: at(599),
    kind: 'system',
    text: 'Messages are end-to-end encrypted',
  },
  {
    id: 'm1',
    at: at(240),
    kind: 'text',
    mine: false,
    text: 'مساء الخير دكتور، حابب أسأل عن الجلسة',
  },
  {
    id: 'm2',
    at: at(238),
    kind: 'text',
    mine: false,
    text: 'هل نقدر نأجلها لبكرة؟',
  },
  {
    id: 'm3',
    at: at(230),
    kind: 'text',
    mine: true,
    text: 'أهلاً بك. تمام، نقدر نأجلها.',
    receipt: 'read',
  },
  {
    id: 'm4',
    at: at(220),
    kind: 'card',
    mine: true,
    title: 'Appointment rescheduled',
    icon: 'calendar',
    tone: 'info',
    lines: ['Tomorrow, 6:00 PM', 'Video session, 45 minutes'],
    actions: [
      { id: 'open', label: 'Open appointment', style: 'primary' },
      { id: 'cancel', label: 'Cancel', style: 'danger' },
    ],
    receipt: 'read',
  },
  {
    id: 'm5',
    at: at(120),
    kind: 'voice',
    mine: false,
    uri: 'https://example.com/v.m4a',
    duration: 23,
    waveform: WAVE,
  },
  {
    id: 'm6',
    at: at(90),
    kind: 'image',
    mine: false,
    uri: 'https://picsum.photos/seed/labayh/600/600',
    caption: 'التقرير اللي طلبته',
  },
  {
    id: 'm7',
    at: at(80),
    kind: 'file',
    mine: true,
    uri: 'https://example.com/report.pdf',
    name: 'session-report-oct.pdf',
    size: 428_000,
    receipt: 'delivered',
    replyTo: { id: 'm6', senderLabel: 'Ahmed', preview: 'التقرير اللي طلبته' },
  },
  {
    id: 'm8',
    at: at(40),
    kind: 'video',
    mine: false,
    uri: 'https://example.com/clip.mp4',
    poster: 'https://picsum.photos/seed/clip/600/600',
    duration: 94,
    reactions: [
      { emoji: '❤️', count: 2, mine: true },
      { emoji: '👍', count: 1 },
    ],
  },
  // A URL that will never load: the bubble must offer a retry, not spin forever.
  {
    id: 'm9',
    at: at(20),
    kind: 'image',
    mine: true,
    uri: 'https://picsum.photos/this-path-does-not-exist.jpg',
    receipt: 'sent',
  },
  {
    id: 'm10',
    at: at(10),
    kind: 'deleted',
    mine: true,
    text: 'This message was deleted',
  },
  {
    id: 'm11',
    at: at(2),
    kind: 'text',
    mine: true,
    text: 'تمام، شكراً',
    receipt: 'sending',
    edited: true,
  },
];

export default function App() {
  const [messages, setMessages] = useState(MESSAGES);

  return (
    <SafeAreaView style={styles.container}>
      <StatusBar barStyle="default" />
      <ChatScreen
        style={styles.chat}
        appearance="dark"
        // Dial this up to watch the delete animation frame by frame; 1 is normal speed.
        slowMotion={1}
        title="Ahmed Mahmoud"
        subtitle="online"
        messages={messages}
        onMenuAction={(id, action) => console.log('menu', action, id)}
        // The dust has already finished when this fires, so dropping the rows here is what
        // closes the gap.
        onDelete={(ids, forEveryone) => {
          console.log('delete', ids, 'forEveryone', forEveryone);
          setMessages((current) => current.filter((m) => !ids.includes(m.id)));
        }}
        onBack={() => console.log('back')}
        onLoadMore={() => console.log('load more')}
        onOpenMedia={(id) => console.log('open media', id)}
        onRetry={(id) => console.log('retry', id)}
        onJumpTo={(id) => console.log('jump to', id)}
        onCardAction={(id, action) => console.log('card action', id, action)}
        onReact={(id, emoji) => console.log('react', id, emoji)}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  chat: { flex: 1 },
});
