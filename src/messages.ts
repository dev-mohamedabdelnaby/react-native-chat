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
  pinned?: boolean;
  /** Upload or download progress, 0..1. Omit when the message is settled. */
  progress?: number;
};

export type AlbumItem = {
  uri: string;
  kind: 'image' | 'video';
  width?: number;
  height?: number;
  duration?: number;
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
  | (Sent & { kind: 'deleted'; text: string })
  | (Common & { kind: 'day'; label: string })
  | (Common & { kind: 'system'; text: string });
