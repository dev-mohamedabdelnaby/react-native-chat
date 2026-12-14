import type { ChatBackend, ChatBackendEvent } from './backend';
import { optimisticRows } from './chatState';
import type { ChatMessage } from './messages';

export type MockBackendOptions = {
  /** The thread it starts with, oldest first. */
  messages?: ChatMessage[];
  /** Rows per page. Default 20. */
  pageSize?: number;
  /** Delay of every call, in ms. Default 400. */
  latency?: number;
  /** After each send, the other side types and answers with this. null: no answer. Default an echo. */
  reply?: ((sent: ChatMessage[]) => string) | null;
};

/**
 * A backend that keeps the thread in memory, as the showcase apps' `MockChatAPI` does: for a demo,
 * a screenshot or a test before the real server exists. Attachments keep their local `uri`.
 */
export function createMockBackend(
  options: MockBackendOptions = {}
): ChatBackend {
  const { pageSize = 20, latency = 400 } = options;
  const reply =
    options.reply === undefined
      ? (sent: ChatMessage[]) => {
          const text = sent.find((m) => m.kind === 'text');
          return text && text.kind === 'text'
            ? `You said: ${text.text}`
            : 'Got it 👍';
        }
      : options.reply;
  let thread = [...(options.messages ?? [])];
  let nextId = 0;
  const listeners = new Set<(event: ChatBackendEvent) => void>();
  const emit = (event: ChatBackendEvent) => listeners.forEach((l) => l(event));
  const wait = () =>
    new Promise<void>((resolve) => setTimeout(resolve, latency));
  const page = (end: number) => ({
    messages: thread.slice(Math.max(0, end - pageSize), end),
    hasMore: end - pageSize > 0,
  });
  const change = (id: string, f: (m: ChatMessage) => ChatMessage) => {
    thread = thread.map((m) => (m.id === id ? f(m) : m));
  };

  return {
    async load() {
      await wait();
      return page(thread.length);
    },
    async loadOlder(beforeId) {
      await wait();
      const index = thread.findIndex((m) => m.id === beforeId);
      return index < 0 ? { messages: [], hasMore: false } : page(index);
    },
    async send(message) {
      await wait();
      const stored = optimisticRows(
        message,
        Date.now(),
        () => `mock-${nextId++}`
      ).map((m) => ('mine' in m ? { ...m, receipt: 'delivered' as const } : m));
      thread.push(...stored);
      if (reply) {
        setTimeout(() => emit({ type: 'typing', typing: true }), latency);
        setTimeout(() => {
          const answer: ChatMessage = {
            id: `mock-${nextId++}`,
            at: Date.now(),
            kind: 'text',
            mine: false,
            text: reply(stored),
          };
          thread.push(answer);
          emit({ type: 'typing', typing: false });
          emit({ type: 'message', message: answer });
          // The other side has read what was sent.
          stored.forEach((m) => {
            change(m.id, (row) =>
              'mine' in row ? { ...row, receipt: 'read' } : row
            );
            const read = thread.find((row) => row.id === m.id);
            if (read) emit({ type: 'message', message: read });
          });
        }, latency * 4);
      }
      return stored;
    },
    async edit(messageId, text) {
      await wait();
      change(messageId, (m) =>
        m.kind === 'text' ? { ...m, text, edited: true } : m
      );
    },
    async delete(messageIds) {
      await wait();
      thread = thread.filter((m) => !messageIds.includes(m.id));
    },
    async setPinned(messageId, pinned) {
      await wait();
      change(messageId, (m) => ('mine' in m ? { ...m, pinned } : m));
    },
    async setReaction(messageId, emoji) {
      await wait();
      change(messageId, (m) =>
        'mine' in m
          ? { ...m, reactions: emoji ? [{ emoji, count: 1, mine: true }] : [] }
          : m
      );
    },
    setTyping() {},
    subscribe(listener) {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
  };
}
