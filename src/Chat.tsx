import {
  useCallback,
  useEffect,
  useImperativeHandle,
  useMemo,
  useReducer,
  useRef,
  type Ref,
} from 'react';
import type { ChatBackend, ChatOperation } from './backend';
import {
  ChatScreen,
  type ChatScreenHandle,
  type ChatScreenProps,
  type MenuAction,
} from './ChatScreen';
import {
  chatReducer,
  defaultDayLabel,
  initialChatState,
  optimisticRows,
  toggleReaction,
  withDays,
} from './chatState';
import type { ChatMessage, OutgoingMessage } from './messages';

/**
 * Everything `<Chat>` can be told to do, through its `ref`: the screen's own commands, and the
 * thread's for the things your app learns about outside the backend's events.
 */
export type ChatHandle = ChatScreenHandle & {
  /** Sends as if the user had: shown at once, then `backend.send`. */
  send(message: OutgoingMessage | string): Promise<void>;
  /** Adds rows, or replaces the ones with the same `id`: a push that came another way. */
  receive(messages: ChatMessage | ChatMessage[]): void;
  remove(messageIds: string[]): void;
  /** Shows or hides the other side's typing bubble. */
  setTyping(typing: boolean): void;
  /** Loads the newest page again, replacing the thread. */
  reload(): Promise<void>;
  loadOlder(): Promise<void>;
  /** The thread as shown, oldest first. */
  getMessages(): ChatMessage[];
};

export type ChatProps = Omit<
  ChatScreenProps,
  | 'ref'
  | 'messages'
  | 'typing'
  | 'onSend'
  | 'onEdit'
  | 'onTyping'
  | 'onDelete'
  | 'onReact'
  | 'onLoadMore'
  | 'onRetry'
  | 'loading'
  | 'hasMore'
> & {
  ref?: Ref<ChatHandle>;
  backend: ChatBackend;
  /** The day pills' text; default "Today", "Yesterday", then the date. Unused when the backend sends `day` rows. */
  dayLabel?: (at: number) => string;
  /** A backend call failed; the screen has already undone what it showed. */
  onError?: (error: unknown, operation: ChatOperation) => void;
  /** The rest of the menu (`copy`, `save`, `forward`…). `pin` is handled; `reply` and `edit` too when the composer is on. */
  onMenuAction?: (messageId: string, action: MenuAction) => void;
};

/**
 * The whole chat: the native screen plus the thread's bookkeeping, run against your [backend].
 * Sending shows the rows at once and swaps in the server's; reactions, pins, edits and deletes
 * show at once and are undone if the backend refuses them; older pages load as the reader
 * scrolls up; pushed events land as they come. `composer` is on unless you turn it off.
 */
export function Chat({
  ref,
  backend,
  dayLabel = defaultDayLabel,
  onError,
  onMenuAction,
  composer = true,
  ...screen
}: ChatProps) {
  const [state, dispatch] = useReducer(chatReducer, initialChatState);
  const screenRef = useRef<ChatScreenHandle>(null);
  // The latest of each, for the callbacks below to read without re-subscribing.
  const latest = useRef({ state, backend, onError });
  latest.current = { state, backend, onError };
  // What each `sending` row went out as, so a failed one can be sent again.
  const outgoing = useRef(
    new Map<string, { message: OutgoingMessage; ids: string[] }>()
  );
  const nextLocalId = useRef(0);

  const fail = useCallback((error: unknown, operation: ChatOperation) => {
    latest.current.onError?.(error, operation);
  }, []);

  const reload = useCallback(async () => {
    try {
      const page = await latest.current.backend.load();
      dispatch({
        type: 'loaded',
        messages: page.messages,
        hasMore: page.hasMore,
      });
    } catch (error) {
      // Stop the placeholders: the thread shows what it has (nothing, the first time).
      const { messages, hasMore } = latest.current.state;
      dispatch({ type: 'loaded', messages, hasMore });
      fail(error, 'load');
    }
  }, [fail]);

  const loadOlder = useCallback(async () => {
    const { state: s, backend: b } = latest.current;
    const oldest = s.messages.find(
      (m) => m.kind !== 'day' && m.kind !== 'system'
    );
    if (!b.loadOlder || !s.hasMore || s.loadingOlder || !oldest) return;
    dispatch({ type: 'loadingOlder', loading: true });
    try {
      const page = await b.loadOlder(oldest.id);
      dispatch({
        type: 'prepended',
        messages: page.messages,
        hasMore: page.hasMore,
      });
    } catch (error) {
      dispatch({ type: 'loadingOlder', loading: false });
      fail(error, 'loadOlder');
    }
  }, [fail]);

  const deliver = useCallback(
    async (message: OutgoingMessage, ids: string[]) => {
      ids.forEach((id) => outgoing.current.set(id, { message, ids }));
      try {
        const stored = await latest.current.backend.send(message);
        ids.forEach((id) => outgoing.current.delete(id));
        dispatch({ type: 'confirmed', localIds: ids, messages: stored });
      } catch (error) {
        ids.forEach((id) =>
          dispatch({
            type: 'changed',
            id,
            change: (m) => ('mine' in m ? { ...m, receipt: 'failed' } : m),
          })
        );
        fail(error, 'send');
      }
    },
    [fail]
  );

  const send = useCallback(
    async (input: OutgoingMessage | string) => {
      const message: OutgoingMessage =
        typeof input === 'string' ? { text: input, attachments: [] } : input;
      const replied = message.replyToId
        ? latest.current.state.messages.find((m) => m.id === message.replyToId)
        : undefined;
      const rows = optimisticRows(
        message,
        Date.now(),
        () => `local-${nextLocalId.current++}`
      ).map((row) =>
        'replyTo' in row && row.replyTo && replied
          ? { ...row, replyTo: replyRef(replied) }
          : row
      );
      if (rows.length === 0) return;
      dispatch({ type: 'upserted', messages: rows });
      await deliver(
        message,
        rows.map((r) => r.id)
      );
    },
    [deliver]
  );

  /** Shows [change] now, and takes it back if [store] fails. */
  const optimistic = useCallback(
    async (
      id: string,
      change: (m: ChatMessage) => ChatMessage,
      store: (() => Promise<unknown>) | undefined,
      operation: ChatOperation
    ) => {
      const before = latest.current.state.messages.find((m) => m.id === id);
      if (!before) return;
      dispatch({ type: 'changed', id, change });
      if (!store) return;
      try {
        await store();
      } catch (error) {
        dispatch({ type: 'changed', id, change: () => before });
        fail(error, operation);
      }
    },
    [fail]
  );

  // Once per mount, whatever `backend` object each render passes: an inline `{ load, send }` must
  // not reload on every render. Another thread is another mount: `key={threadId}`.
  useEffect(() => {
    reload();
    const unsubscribe = latest.current.backend.subscribe?.((event) => {
      switch (event.type) {
        case 'message':
          dispatch({ type: 'upserted', messages: [event.message] });
          break;
        case 'delete':
          dispatch({ type: 'removed', ids: event.messageIds });
          break;
        case 'typing':
          dispatch({ type: 'typing', typing: event.typing });
          break;
      }
    });
    return () => unsubscribe?.();
  }, [reload]);

  useImperativeHandle(
    ref,
    () => ({
      scrollToBottom: (animated) => screenRef.current?.scrollToBottom(animated),
      scrollToMessage: (id) => screenRef.current?.scrollToMessage(id),
      focusComposer: () => screenRef.current?.focusComposer(),
      dismissKeyboard: () => screenRef.current?.dismissKeyboard(),
      setDraft: (text) => screenRef.current?.setDraft(text),
      send,
      receive: (messages) =>
        dispatch({
          type: 'upserted',
          messages: Array.isArray(messages) ? messages : [messages],
        }),
      remove: (ids) => dispatch({ type: 'removed', ids }),
      setTyping: (typing) => dispatch({ type: 'typing', typing }),
      reload,
      loadOlder,
      getMessages: () => latest.current.state.messages,
    }),
    [send, reload, loadOlder]
  );

  const shown = useMemo(
    () => withDays(state.messages, dayLabel),
    [state.messages, dayLabel]
  );

  return (
    <ChatScreen
      {...screen}
      ref={screenRef}
      composer={composer}
      messages={shown}
      typing={state.typing}
      loading={!state.loaded}
      hasMore={state.hasMore}
      onSend={send}
      onTyping={(typing) => latest.current.backend.setTyping?.(typing)}
      onLoadMore={loadOlder}
      onRetry={(id) => {
        const pending = outgoing.current.get(id);
        if (!pending) return;
        pending.ids.forEach((rowId) =>
          dispatch({
            type: 'changed',
            id: rowId,
            change: (m) => ('mine' in m ? { ...m, receipt: 'sending' } : m),
          })
        );
        deliver(pending.message, pending.ids);
      }}
      onEdit={(id, text) =>
        optimistic(
          id,
          (m) =>
            m.kind === 'text'
              ? { ...m, text, edited: true }
              : 'caption' in m
                ? { ...m, caption: text, edited: true }
                : m,
          backend.edit &&
            (async () => {
              const stored = await backend.edit!(id, text);
              if (stored) dispatch({ type: 'upserted', messages: [stored] });
            }),
          'edit'
        )
      }
      onReact={(id, emoji) => {
        const message = latest.current.state.messages.find((m) => m.id === id);
        if (!message || !('mine' in message)) return;
        const { reactions, mine } = toggleReaction(message, emoji);
        optimistic(
          id,
          (m) => ('mine' in m ? { ...m, reactions } : m),
          backend.setReaction && (() => backend.setReaction!(id, mine)),
          'setReaction'
        );
      }}
      onMenuAction={(id, action) => {
        if (action === 'pin') {
          const message = latest.current.state.messages.find(
            (m) => m.id === id
          );
          const pinned = !!message && 'mine' in message && !message.pinned;
          optimistic(
            id,
            (m) => ('mine' in m ? { ...m, pinned } : m),
            backend.setPinned && (() => backend.setPinned!(id, pinned)),
            'setPinned'
          );
        }
        onMenuAction?.(id, action);
      }}
      // The dust has finished: the rows go, then the backend is told. A refused delete puts
      // them back where they were.
      onDelete={async (ids, forEveryone) => {
        const before = latest.current.state.messages;
        const removed = before.filter((m) => ids.includes(m.id));
        dispatch({ type: 'removed', ids });
        ids.forEach((id) => outgoing.current.delete(id));
        if (!backend.delete) return;
        try {
          await backend.delete(ids, forEveryone);
        } catch (error) {
          dispatch({ type: 'restored', messages: removed, before });
          fail(error, 'delete');
        }
      }}
    />
  );
}

/** A quote of [message], for the reply bar of a row the user sends. */
function replyRef(message: ChatMessage) {
  const preview =
    message.kind === 'text'
      ? message.text
      : message.kind === 'image'
        ? message.caption || 'Photo'
        : message.kind === 'video'
          ? message.caption || 'Video'
          : message.kind === 'album'
            ? message.caption || 'Album'
            : message.kind === 'voice'
              ? 'Voice message'
              : message.kind === 'file'
                ? message.name
                : message.kind === 'card'
                  ? message.title
                  : message.kind === 'deleted' || message.kind === 'system'
                    ? message.text
                    : message.label;
  const senderLabel =
    'mine' in message
      ? message.mine
        ? 'You'
        : message.senderLabel
      : undefined;
  return { id: message.id, senderLabel, preview };
}
