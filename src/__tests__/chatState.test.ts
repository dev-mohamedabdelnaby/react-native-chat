import {
  chatReducer,
  initialChatState,
  optimisticRows,
  toggleReaction,
  withDays,
} from '../chatState';
import type { ChatMessage } from '../messages';

const text = (id: string, at = 1): ChatMessage => ({
  id,
  at,
  kind: 'text',
  mine: true,
  text: id,
});

it('swaps the sending rows for the stored ones in place, without doubling a pushed copy', () => {
  let s = chatReducer(initialChatState, {
    type: 'loaded',
    messages: [text('a')],
    hasMore: false,
  });
  s = chatReducer(s, {
    type: 'upserted',
    messages: [text('local-0'), text('b')],
  });
  // The realtime event got here first.
  s = chatReducer(s, { type: 'upserted', messages: [text('srv-1')] });
  s = chatReducer(s, {
    type: 'confirmed',
    localIds: ['local-0'],
    messages: [text('srv-1')],
  });
  expect(s.messages.map((m) => m.id)).toEqual(['a', 'srv-1', 'b']);
});

it('prepends an older page and drops rows it already has', () => {
  let s = chatReducer(initialChatState, {
    type: 'loaded',
    messages: [text('c')],
    hasMore: true,
  });
  s = chatReducer(s, {
    type: 'prepended',
    messages: [text('a'), text('c')],
    hasMore: false,
  });
  expect(s.messages.map((m) => m.id)).toEqual(['a', 'c']);
  expect(s.hasMore).toBe(false);
});

it('puts the text on the first attachment, and on its own row after a voice note', () => {
  let n = 0;
  const ids = () => `l${n++}`;
  const photo = optimisticRows(
    { text: 'hi', attachments: [{ kind: 'image', uri: 'file:///p.jpg' }] },
    5,
    ids
  );
  expect(photo).toMatchObject([
    { kind: 'image', caption: 'hi', receipt: 'sending' },
  ]);
  const voice = optimisticRows(
    {
      text: 'hi',
      attachments: [
        { kind: 'voice', uri: 'file:///v.m4a', duration: 2, waveform: [] },
      ],
    },
    5,
    ids
  );
  expect(voice.map((m) => m.kind)).toEqual(['voice', 'text']);
});

it('moves the one reaction, and takes it back on a second tap', () => {
  const m: ChatMessage = {
    ...(text('a') as Extract<ChatMessage, { kind: 'text' }>),
    reactions: [{ emoji: '👍', count: 2, mine: true }],
  };
  expect(toggleReaction(m, '❤️')).toEqual({
    reactions: [
      { emoji: '👍', count: 1, mine: false },
      { emoji: '❤️', count: 1, mine: true },
    ],
    mine: '❤️',
  });
  expect(toggleReaction(m, '👍')).toEqual({
    reactions: [{ emoji: '👍', count: 1, mine: false }],
    mine: null,
  });
});

it('adds a day row at each new day, unless the backend sends its own', () => {
  const day = 86_400_000;
  const rows = withDays(
    [text('a', 0), text('b', 1000), text('c', day * 2)],
    (at) => `d${at}`
  );
  expect(rows.map((m) => m.kind)).toEqual([
    'day',
    'text',
    'text',
    'day',
    'text',
  ]);
  const own: ChatMessage[] = [
    { id: 'x', at: 0, kind: 'day', label: 'Mine' },
    text('a'),
  ];
  expect(withDays(own, () => 'no')).toBe(own);
});

it('puts refused deletes back where they stood, keeping rows that arrived meanwhile', () => {
  const before = [text('a'), text('b'), text('c'), text('d')];
  let s = chatReducer(initialChatState, {
    type: 'loaded',
    messages: before,
    hasMore: false,
  });
  s = chatReducer(s, { type: 'removed', ids: ['b', 'd'] });
  s = chatReducer(s, { type: 'upserted', messages: [text('new')] });
  s = chatReducer(s, {
    type: 'restored',
    messages: [before[1]!, before[3]!],
    before,
  });
  expect(s.messages.map((m) => m.id)).toEqual(['a', 'b', 'c', 'd', 'new']);
});

it('drops a confirmed send whose sending rows were deleted', () => {
  let s = chatReducer(initialChatState, {
    type: 'loaded',
    messages: [text('a')],
    hasMore: false,
  });
  s = chatReducer(s, {
    type: 'confirmed',
    localIds: ['gone'],
    messages: [text('srv')],
  });
  expect(s.messages.map((m) => m.id)).toEqual(['a']);
});

it('sends several photos as one album, with the text as its caption', () => {
  let n = 0;
  const rows = optimisticRows(
    {
      text: 'trip',
      attachments: [
        { kind: 'image', uri: 'file:///a.jpg' },
        { kind: 'image', uri: 'file:///b.jpg' },
        { kind: 'file', uri: 'file:///c.pdf', name: 'c.pdf', size: 1 },
      ],
    },
    5,
    () => `l${n++}`
  );
  expect(rows).toMatchObject([
    {
      kind: 'album',
      caption: 'trip',
      items: [{ uri: 'file:///a.jpg' }, { uri: 'file:///b.jpg' }],
    },
    { kind: 'file', name: 'c.pdf' },
  ]);
});
