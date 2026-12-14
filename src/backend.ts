import type { ChatMessage, OutgoingMessage } from './messages';

/** One page of the thread, oldest first. */
export type ChatPage = {
  messages: ChatMessage[];
  /** Older messages exist before this page. */
  hasMore: boolean;
};

/** What the server pushes while the chat is open: another device, the other side, a moderator. */
export type ChatBackendEvent =
  /** A new row, or a new version of one already there (same `id`): an edit, a receipt, a reaction. */
  | { type: 'message'; message: ChatMessage }
  | { type: 'delete'; messageIds: string[] }
  /** The other side started or stopped typing. */
  | { type: 'typing'; typing: boolean };

/**
 * Your server, as `<Chat>` uses it. `<Chat>` keeps the thread, shows each change at once and
 * calls these to make it real; a call that fails is undone on screen (a send turns `failed`, with
 * a retry). Only `load` and `send` are required: without the rest, the matching action is still
 * shown on screen but never stored.
 */
export type ChatBackend = {
  /** The newest page, when the chat opens and on `reload()`. */
  load(): Promise<ChatPage>;
  /** The page before [beforeId], the oldest row loaded. */
  loadOlder?(beforeId: string): Promise<ChatPage>;
  /**
   * Uploads the attachments (their `uri`s are local files) and stores the message. Returns the
   * rows as the server keeps them; they replace the ones shown while sending.
   */
  send(message: OutgoingMessage): Promise<ChatMessage[]>;
  /** Returns the edited row, or nothing to keep the text as shown. */
  edit?(messageId: string, text: string): Promise<ChatMessage | void>;
  delete?(messageIds: string[], forEveryone: boolean): Promise<void>;
  setPinned?(messageId: string, pinned: boolean): Promise<void>;
  /** The user's one reaction on the message: an emoji, or null for none. */
  setReaction?(messageId: string, emoji: string | null): Promise<void>;
  /** The user's presence: their draft became non-empty, or emptied. */
  setTyping?(typing: boolean): void;
  /** Starts pushing events to [listener]; returns what stops them. */
  subscribe?(listener: (event: ChatBackendEvent) => void): () => void;
};

/** Which backend call a failure came from, for `onError`. */
export type ChatOperation =
  | 'load'
  | 'loadOlder'
  | 'send'
  | 'edit'
  | 'delete'
  | 'setPinned'
  | 'setReaction';
