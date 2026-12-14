export type Receipt = 'sending' | 'sent' | 'delivered' | 'read' | 'failed';

type Common = {
  /** Stable and unique within the thread. Native list identity keys off it, which is what makes
   *  insert and delete animate; a changing id re-creates the row and loses the animation. */
  id: string;
  /** Milliseconds since the epoch, as `Date.now()` gives it. */
  at: number;
};

type Sent = Common & {
  mine: boolean;
  senderId?: string;
  senderLabel?: string;
  receipt?: Receipt;
  edited?: boolean;
  /** Shown in the floating pin bar at the top; tapping it scrolls to the message. */
  pinned?: boolean;
  /** Upload or download progress, 0..1. Omit when the message is settled. */
  progress?: number;
  replyTo?: ReplyRef;
  reactions?: Reaction[];
};

/** The quoted message shown above a reply. The app supplies the preview; the library does not
 *  look the original up, so a reply to a message outside the loaded window still renders. */
export type ReplyRef = {
  id: string;
  senderLabel?: string;
  /** One line of preview text: the original's text, or a word for its kind ("Photo", "Voice"). */
  preview: string;
};

export type Reaction = {
  emoji: string;
  count: number;
  /** This user reacted with it, so it draws selected. */
  mine?: boolean;
};

export type AlbumItem = {
  uri: string;
  kind: 'image' | 'video';
  width?: number;
  height?: number;
  duration?: number;
};

/** One button on a `card`. `id` comes back in `onCardAction`; the library never acts on it. */
export type CardAction = {
  id: string;
  label: string;
  style?: 'default' | 'primary' | 'danger';
};

export type ChatMessage =
  | (Sent & { kind: 'text'; text: string })
  | (Sent & {
      kind: 'image';
      uri: string;
      width?: number;
      height?: number;
      caption?: string;
    })
  | (Sent & {
      kind: 'video';
      uri: string;
      poster?: string;
      duration: number;
      caption?: string;
    })
  | (Sent & { kind: 'album'; items: AlbumItem[]; caption?: string })
  | (Sent & {
      kind: 'voice';
      uri: string;
      duration: number;
      /** One amplitude per bar, 0..1. The native waveform draws exactly these. */
      waveform: number[];
      played?: boolean;
    })
  | (Sent & {
      kind: 'file';
      uri: string;
      name: string;
      size: number;
      mime?: string;
    })
  /** An app-specific message drawn natively from data: the escape hatch for domain messages
   *  (a prescription, a transfer request, a vote) that cannot be a React component inside a
   *  native screen. Heavier ones should be a short card whose action opens the app's own screen. */
  | (Sent & {
      kind: 'card';
      title: string;
      /** An SF Symbol name; Android maps it to its Material counterpart. */
      icon?: string;
      lines?: string[];
      actions?: CardAction[];
      tone?: 'neutral' | 'info' | 'warning' | 'danger';
    })
  | (Sent & { kind: 'deleted'; text: string })
  | (Common & { kind: 'day'; label: string })
  | (Common & { kind: 'system'; text: string });

export type ChatMessageKind = ChatMessage['kind'];

/** One thing the composer sends with a message: a picked photo, video or file, or a recording.
 *  `uri` is a local file (`file://` or a content URI on Android); uploading it is the app's job. */
export type OutgoingAttachment =
  | { kind: 'image'; uri: string; width?: number; height?: number }
  | {
      kind: 'video';
      uri: string;
      /** Seconds. */
      duration: number;
      width?: number;
      height?: number;
    }
  | { kind: 'file'; uri: string; name: string; size: number; mime?: string }
  | {
      kind: 'voice';
      uri: string;
      /** Seconds. */
      duration: number;
      /** One amplitude per bar, 0..1: pass it back as the `voice` message's `waveform`. */
      waveform: number[];
    };

/** What the native composer hands to `onSend`. A recording made with nothing waiting goes out
 *  alone: `text` is '' and `attachments` holds the one voice note. */
export type OutgoingMessage = {
  text: string;
  /** The message the reply bar quoted, when the user picked Reply first. */
  replyToId?: string;
  attachments: OutgoingAttachment[];
};
