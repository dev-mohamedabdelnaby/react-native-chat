import type { ChatMessage, OutgoingMessage, Receipt } from './messages';

/** The thread as the controller keeps it: the backend's rows plus the ones still on their way. */
export type ChatState = {
  messages: ChatMessage[];
  hasMore: boolean;
  loaded: boolean;
  loadingOlder: boolean;
  typing: boolean;
};

export const initialChatState: ChatState = {
  messages: [],
  hasMore: false,
  loaded: false,
  loadingOlder: false,
  typing: false,
};

export type ChatStateAction =
  | { type: 'loaded'; messages: ChatMessage[]; hasMore: boolean }
  | { type: 'prepended'; messages: ChatMessage[]; hasMore: boolean }
  | { type: 'loadingOlder'; loading: boolean }
  /** New rows at the end; a row whose id is already there replaces it in place. */
  | { type: 'upserted'; messages: ChatMessage[] }
  /** The rows sent as [localIds] came back from the backend as [messages]. */
  | { type: 'confirmed'; localIds: string[]; messages: ChatMessage[] }
  | { type: 'changed'; id: string; change: (m: ChatMessage) => ChatMessage }
  | { type: 'removed'; ids: string[] }
  /** [messages] were removed from the thread [before] was; they go back where they stood. */
  | { type: 'restored'; messages: ChatMessage[]; before: ChatMessage[] }
  | { type: 'typing'; typing: boolean };

export function chatReducer(
  state: ChatState,
  action: ChatStateAction
): ChatState {
  switch (action.type) {
    case 'loaded':
      return {
        ...state,
        messages: action.messages,
        hasMore: action.hasMore,
        loaded: true,
      };
    case 'prepended': {
      const known = new Set(state.messages.map((m) => m.id));
      const older = action.messages.filter((m) => !known.has(m.id));
      return {
        ...state,
        messages: [...older, ...state.messages],
        hasMore: action.hasMore,
        loadingOlder: false,
      };
    }
    case 'loadingOlder':
      return { ...state, loadingOlder: action.loading };
    case 'upserted':
      return { ...state, messages: upsert(state.messages, action.messages) };
    case 'confirmed': {
      const local = new Set(action.localIds);
      const at = state.messages.findIndex((m) => local.has(m.id));
      const confirmedIds = new Set(action.messages.map((m) => m.id));
      // A realtime event may have delivered the stored rows first: they are not added twice.
      const rest = state.messages.filter(
        (m) => !local.has(m.id) && !confirmedIds.has(m.id)
      );
      // shortcut: rows deleted while still sending are dropped here, but the server keeps them,
      // since its ids were unknown when the delete went out. Upgrade: delete them on confirm.
      if (at < 0) return { ...state, messages: rest };
      const index = Math.min(at, rest.length);
      return {
        ...state,
        messages: [
          ...rest.slice(0, index),
          ...action.messages,
          ...rest.slice(index),
        ],
      };
    }
    case 'changed':
      return {
        ...state,
        messages: state.messages.map((m) =>
          m.id === action.id ? action.change(m) : m
        ),
      };
    case 'removed': {
      const ids = new Set(action.ids);
      return {
        ...state,
        messages: state.messages.filter((m) => !ids.has(m.id)),
      };
    }
    case 'restored': {
      const messages = [...state.messages];
      for (const row of action.messages) {
        if (messages.some((m) => m.id === row.id)) continue;
        // After the nearest row that stood before it and is still here; first if none is.
        const earlier = action.before
          .slice(0, action.before.indexOf(row))
          .reverse();
        const anchor = earlier.find((m) => messages.some((x) => x.id === m.id));
        const at = anchor
          ? messages.findIndex((m) => m.id === anchor.id) + 1
          : 0;
        messages.splice(at, 0, row);
      }
      return { ...state, messages };
    }
    case 'typing':
      return { ...state, typing: action.typing };
  }
}

function upsert(
  messages: ChatMessage[],
  incoming: ChatMessage[]
): ChatMessage[] {
  const byId = new Map(incoming.map((m) => [m.id, m]));
  const next = messages.map((m) => {
    const replacement = byId.get(m.id);
    if (replacement) byId.delete(m.id);
    return replacement ?? m;
  });
  return [...next, ...byId.values()];
}

/**
 * What the screen shows the moment the user sends: one row per attachment, the text as the first
 * one's caption (a file or a voice note takes none, so the text then goes as its own row), all
 * `sending` until the backend answers.
 */
export function optimisticRows(
  message: OutgoingMessage,
  now: number,
  makeId: () => string
): ChatMessage[] {
  const base = { at: now, mine: true, receipt: 'sending' as Receipt };
  const reply = message.replyToId
    ? { replyTo: { id: message.replyToId, preview: '' } }
    : {};
  let caption: string | undefined = message.text || undefined;
  const take = () => {
    const c = caption;
    caption = undefined;
    return c;
  };
  // Several photos go as one album, as the native screens send them; the rest one row each.
  const images = message.attachments.filter((a) => a.kind === 'image');
  const album: ChatMessage[] =
    images.length > 1
      ? [
          {
            ...base,
            ...reply,
            id: makeId(),
            kind: 'album',
            items: images.map((a) => ({
              uri: a.uri,
              kind: 'image' as const,
              width: a.width,
              height: a.height,
            })),
            caption: take(),
          },
        ]
      : [];
  const single = album.length
    ? message.attachments.filter((a) => a.kind !== 'image')
    : message.attachments;
  const rows: ChatMessage[] = album;
  const each: ChatMessage[] = single.map((a) => {
    const id = makeId();
    switch (a.kind) {
      case 'image':
        return {
          ...base,
          ...reply,
          id,
          kind: 'image',
          uri: a.uri,
          width: a.width,
          height: a.height,
          caption: take(),
        };
      case 'video':
        return {
          ...base,
          ...reply,
          id,
          kind: 'video',
          uri: a.uri,
          duration: a.duration,
          caption: take(),
        };
      case 'file':
        return {
          ...base,
          ...reply,
          id,
          kind: 'file',
          uri: a.uri,
          name: a.name,
          size: a.size,
          mime: a.mime,
        };
      case 'voice':
        return {
          ...base,
          ...reply,
          id,
          kind: 'voice',
          uri: a.uri,
          duration: a.duration,
          waveform: a.waveform,
        };
    }
  });
  rows.push(...each);
  const text = take();
  if (text) rows.push({ ...base, ...reply, id: makeId(), kind: 'text', text });
  return rows;
}

/**
 * The reaction change a tap on [emoji] makes: the user's one reaction moves to it, or comes off
 * when it already was it. Returns the new reactions and what the backend should store (null: none).
 */
export function toggleReaction(
  message: ChatMessage,
  emoji: string
): {
  reactions: NonNullable<Extract<ChatMessage, { mine: boolean }>['reactions']>;
  mine: string | null;
} {
  const current = 'reactions' in message ? (message.reactions ?? []) : [];
  const previous = current.find((r) => r.mine)?.emoji;
  const takingBack = previous === emoji;
  let reactions = current
    .map((r) => (r.mine ? { ...r, count: r.count - 1, mine: false } : r))
    .filter((r) => r.count > 0);
  if (!takingBack) {
    const existing = reactions.find((r) => r.emoji === emoji);
    reactions = existing
      ? reactions.map((r) =>
          r.emoji === emoji ? { ...r, count: r.count + 1, mine: true } : r
        )
      : [...reactions, { emoji, count: 1, mine: true }];
  }
  return { reactions, mine: takingBack ? null : emoji };
}

/** Day rows between the messages, for a backend that sends none: "Today", "Yesterday", a date. */
export function withDays(
  messages: ChatMessage[],
  label: (at: number) => string
): ChatMessage[] {
  if (messages.some((m) => m.kind === 'day')) return messages;
  const rows: ChatMessage[] = [];
  let lastDay = '';
  for (const m of messages) {
    const day = dayKey(m.at);
    if (day !== lastDay) {
      rows.push({
        id: `day-${day}`,
        at: m.at,
        kind: 'day',
        label: label(m.at),
      });
      lastDay = day;
    }
    rows.push(m);
  }
  return rows;
}

function dayKey(at: number): string {
  const d = new Date(at);
  return `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`;
}

export function defaultDayLabel(at: number, now: number = Date.now()): string {
  const day = new Date(at);
  day.setHours(0, 0, 0, 0);
  const today = new Date(now);
  today.setHours(0, 0, 0, 0);
  const days = Math.round((today.getTime() - day.getTime()) / 86_400_000);
  if (days === 0) return 'Today';
  if (days === 1) return 'Yesterday';
  return day.toLocaleDateString(undefined, {
    day: 'numeric',
    month: 'long',
    ...(day.getFullYear() === today.getFullYear() ? {} : { year: 'numeric' }),
  });
}
