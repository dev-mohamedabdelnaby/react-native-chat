import type { ChatMessage } from '@native-dev-kit/react-native-chat';

const MIN = 60_000;
const now = Date.now();
const at = (minutesAgo: number) => now - minutesAgo * MIN;

const WAVE = Array.from(
  { length: 34 },
  (_, i) => 0.25 + 0.7 * Math.abs(Math.sin(i * 0.7))
);

// Shaped like a real consultant-v2 thread: plain messages plus the domain cards that used to be
// their own React components.
const TODAY: ChatMessage[] = [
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
    pinned: true,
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

const LINES: [mine: boolean, text: string][] = [
  [false, 'صباح الخير دكتور'],
  [true, 'صباح النور، أخبارك إيه النهارده؟'],
  [false, 'أحسن الحمد لله، النوم بقى أفضل'],
  [true, 'ممتاز. كمّل على نفس الروتين'],
  [false, 'هل أقدر أزوّد المشي لساعة؟'],
  [true, 'آه، بس بالتدريج على مدار أسبوع'],
  [false, 'Got it, thanks!'],
  [true, 'Let me know how the week goes.'],
  [false, 'I logged everything in the app'],
  [true, 'Perfect, I can see it 👍'],
];

const dayLabel = (time: number) =>
  new Date(time).toLocaleDateString(undefined, {
    weekday: 'long',
    month: 'short',
    day: 'numeric',
  });

/** Six days before today, a conversation each day: enough that scrolling up pages through it. */
function history(days: number, perDay: number): ChatMessage[] {
  const rows: ChatMessage[] = [];
  for (let day = days; day >= 1; day--) {
    const start = now - day * 24 * 60 * MIN + 9 * 60 * MIN;
    rows.push({
      id: `day-${day}`,
      at: start - MIN,
      kind: 'day',
      label: dayLabel(start),
    });
    for (let i = 0; i < perDay; i++) {
      const [mine, text] = LINES[(day * 3 + i) % LINES.length]!;
      rows.push({
        id: `h${day}-${i}`,
        at: start + i * 17 * MIN,
        kind: 'text',
        mine,
        text,
        ...(mine ? { receipt: 'read' as const } : {}),
      });
    }
  }
  return rows;
}

/** The whole thread, oldest first: the backend serves it a page at a time. */
export const THREAD: ChatMessage[] = [...history(6, 24), ...TODAY];
