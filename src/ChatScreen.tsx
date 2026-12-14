import {
  useImperativeHandle,
  useMemo,
  useRef,
  type ComponentRef,
  type Ref,
} from 'react';
import type { ColorValue, StyleProp, ViewStyle } from 'react-native';
import NativeChatScreen, { Commands } from './ChatScreenNativeComponent';
import type { ChatMessage, OutgoingMessage } from './messages';

/** What the long-press menu can pick, other than delete and select, which the screen handles. */
export type MenuAction = 'reply' | 'copy' | 'save' | 'edit' | 'pin' | 'forward';

/** The screen's own commands, through a `ref`: what is the screen's, not the data's. */
export type ChatScreenHandle = {
  scrollToBottom(animated?: boolean): void;
  /** Scrolls the message into view and flashes it; nothing if it is not loaded. */
  scrollToMessage(messageId: string): void;
  focusComposer(): void;
  dismissKeyboard(): void;
  /** Puts text in the composer's field, replacing what is there. */
  setDraft(text: string): void;
};

export type ChatWallpaper =
  | 'midnight'
  | 'ocean'
  | 'sunset'
  | 'forest'
  | 'graphite'
  | 'rose'
  /** A gradient from `wallpaperColor`, the same in both modes: a dark colour fades to black, a
   *  light one only deepens a little. */
  | 'custom';

export type HeaderMenuItem = {
  id: string;
  title: string;
  /** An SF Symbol name, drawn on both platforms: 'magnifyingglass', 'bell.slash', 'trash'… */
  icon?: string;
  destructive?: boolean;
};

export type FrostedPart =
  | 'topBar'
  | 'dropMenu'
  | 'contextMenu'
  | 'sheet'
  | 'composer'
  | 'pinnedBanner'
  | 'dateChip';

export type ChatScreenProps = {
  ref?: Ref<ChatScreenHandle>;
  messages: ChatMessage[];
  title?: string;
  /** The presence line under the title: "online", "last seen recently", "typing…". */
  subtitle?: string;
  avatar?: string;
  appearance?: 'system' | 'light' | 'dark';
  layoutDirection?: 'system' | 'ltr' | 'rtl';
  /** Multiplies the delete animation's duration so it can be watched frame by frame. 1 is
   *  normal; the native side clamps it to 1...20. A development aid, not something to ship on. */
  slowMotion?: number;
  /** Draw the native composer under the thread: text, voice recording and attachments. Off by
   *  default, so an app with its own input bar keeps it. */
  composer?: boolean;
  /** The composer's empty-field hint. Default 'Message'. */
  placeholder?: string;
  /** The other side is typing: a typing bubble at the end of the thread, scrolled into view
   *  when the user is at the bottom. */
  typing?: boolean;
  /** The screen's surfaces: 'glass' (default; frosted glass on Android) or 'material'. */
  chatStyle?: 'glass' | 'material';
  /** The built-in wallpaper behind the thread. Default 'midnight'. */
  wallpaper?: ChatWallpaper;
  /** Android, Glass style: how the header's and composer's buttons are drawn. Default 'pill'. */
  controlShape?: 'pill' | 'labeled' | 'glow';
  /** Android, `controlShape: 'glow'`: 0 (none) to 1 (strongest). */
  glowIntensity?: number;
  /** Android, Glass style: solid glass instead of see-through. Default false. */
  glassOpaque?: boolean;
  /**
   * A soft blur behind the composer, down through the bottom inset, where the chat scrolls under
   * it: iOS 26's bottom scroll edge, and the same on Android. Default true.
   */
  composerBlur?: boolean;
  /** Android, Glass style: a colour washed into the glass. Default none. */
  glassTint?: ColorValue;
  /** The colour of the `'custom'` wallpaper. */
  wallpaperColor?: ColorValue;
  /** Your bubbles' colour, drawn exactly as given in light and dark mode. */
  outgoingBubbleColor?: ColorValue;
  /** The other side's bubbles' colour, read the same way. */
  incomingBubbleColor?: ColorValue;
  /** The pinned bar's accent: its title and the pin marks. Default a soft violet. */
  pinColor?: ColorValue;
  /** The header avatar's circle when there is no `avatar` picture. Default purple. */
  avatarColor?: ColorValue;
  /**
   * Text colours, used as given. Left out, each follows what it sits on: white on a dark colour,
   * near-black on a light one. The bubbles' time, ticks and reply quotes follow their text.
   */
  outgoingTextColor?: ColorValue;
  incomingTextColor?: ColorValue;
  /**
   * The header's title and subtitle; left out, by the wallpaper's lightness (on Android's Material
   * top bar, a solid surface, the theme's text colour).
   */
  headerTextColor?: ColorValue;
  /** The pinned bar's message line. */
  pinTextColor?: ColorValue;
  /** With `chatStyle: 'material'`, the parts drawn as frosted glass anyway. */
  frostedParts?: FrostedPart[];
  /** What the attachment gallery lists. Default 'photosAndVideos'. */
  galleryFilter?: 'photosAndVideos' | 'photos';
  /** Whether the gallery picks several items or one. Default 'multiple'. */
  gallerySelection?: 'multiple' | 'single';

  onBack?: () => void;
  /** The header's avatar was tapped: the native apps open the chat's settings from it. */
  onAvatarPress?: () => void;
  /** The header's call button. Without it the button says calls are not available yet. */
  onCall?: () => void;
  /** Your options in the header's ⋯ menu; the menu shows only when there are some. */
  headerMenu?: HeaderMenuItem[];
  /** A `headerMenu` option was picked. */
  onHeaderAction?: (actionId: string) => void;
  /** The first page is not in yet: placeholder bubbles. `<Chat>` sets it. */
  loading?: boolean;
  /** Older messages exist: placeholder bubbles above the oldest while they load. `<Chat>` sets it. */
  hasMore?: boolean;
  /** Older messages should be prepended to `messages`. */
  onLoadMore?: () => void;
  onOpenMedia?: (messageId: string) => void;
  onRetry?: (messageId: string) => void;
  onJumpTo?: (messageId: string) => void;
  onCardAction?: (messageId: string, actionId: string) => void;
  onReact?: (messageId: string, emoji: string) => void;
  /** Reply, copy, save, edit, pin or forward was picked in the long-press menu. */
  onMenuAction?: (messageId: string, action: MenuAction) => void;
  /** The dust animation has finished. Drop these ids from `messages`; the rows are still on
   *  screen until you do, which is what keeps the thread from jumping mid-animation. */
  onDelete?: (messageIds: string[], forEveryone: boolean) => void;
  /** The composer sent a message. Add it to `messages` (with `receipt: 'sending'`) and upload
   *  its attachments; the library keeps nothing once this fires. */
  onSend?: (message: OutgoingMessage) => void;
  /** The user picked Edit, changed the text and saved it. Replace the text and set `edited`. */
  onEdit?: (messageId: string, text: string) => void;
  /** The draft became non-empty (true), or emptied or was sent (false): send presence with it. */
  onTyping?: (typing: boolean) => void;

  /** Required in practice: the native screen has no intrinsic size, so without a sizing style it
   *  is 0 x 0 and blank. */
  style?: StyleProp<ViewStyle>;
  testID?: string;
};

export function ChatScreen({
  messages,
  onBack,
  onAvatarPress,
  onCall,
  onHeaderAction,
  onLoadMore,
  onOpenMedia,
  onRetry,
  onJumpTo,
  onCardAction,
  onReact,
  onMenuAction,
  onDelete,
  onSend,
  onEdit,
  onTyping,
  ref,
  ...rest
}: ChatScreenProps) {
  const json = useMemo(() => JSON.stringify(messages), [messages]);
  const native = useRef<ComponentRef<typeof NativeChatScreen>>(null);
  useImperativeHandle(ref, () => {
    // A command before mount, or after unmount, has no screen to go to.
    const run = (
      command: (view: ComponentRef<typeof NativeChatScreen>) => void
    ) => {
      if (native.current) command(native.current);
    };
    return {
      scrollToBottom: (animated = true) =>
        run((v) => Commands.scrollToBottom(v, animated)),
      scrollToMessage: (id) => run((v) => Commands.scrollToMessage(v, id)),
      focusComposer: () => run((v) => Commands.focusComposer(v)),
      dismissKeyboard: () => run((v) => Commands.dismissKeyboard(v)),
      setDraft: (text) => run((v) => Commands.setDraft(v, text)),
    };
  }, []);
  return (
    <NativeChatScreen
      {...rest}
      ref={native}
      messages={json}
      onBack={onBack && (() => onBack())}
      onAvatarPress={onAvatarPress && (() => onAvatarPress())}
      callEnabled={!!onCall}
      onCall={onCall && (() => onCall())}
      onHeaderAction={
        onHeaderAction && ((e) => onHeaderAction(e.nativeEvent.actionId))
      }
      onLoadMore={onLoadMore && (() => onLoadMore())}
      onOpenMedia={onOpenMedia && ((e) => onOpenMedia(e.nativeEvent.messageId))}
      onRetry={onRetry && ((e) => onRetry(e.nativeEvent.messageId))}
      onJumpTo={onJumpTo && ((e) => onJumpTo(e.nativeEvent.messageId))}
      onCardAction={
        onCardAction &&
        ((e) => onCardAction(e.nativeEvent.messageId, e.nativeEvent.actionId))
      }
      onReact={
        onReact &&
        ((e) => onReact(e.nativeEvent.messageId, e.nativeEvent.emoji))
      }
      onMenuAction={
        onMenuAction &&
        ((e) =>
          onMenuAction(
            e.nativeEvent.messageId,
            e.nativeEvent.action as MenuAction
          ))
      }
      onDelete={
        onDelete &&
        ((e) =>
          onDelete(
            JSON.parse(e.nativeEvent.messageIds),
            e.nativeEvent.forEveryone
          ))
      }
      onSend={
        onSend &&
        ((e) => onSend(JSON.parse(e.nativeEvent.message) as OutgoingMessage))
      }
      onEdit={
        onEdit && ((e) => onEdit(e.nativeEvent.messageId, e.nativeEvent.text))
      }
      onTyping={onTyping && ((e) => onTyping(e.nativeEvent.typing))}
    />
  );
}
