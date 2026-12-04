import { useMemo } from 'react';
import type { StyleProp, ViewStyle } from 'react-native';
import NativeChatScreen from './ChatScreenNativeComponent';
import type { ChatMessage } from './messages';

/** What the long-press menu can pick, other than delete and select, which the screen handles. */
export type MenuAction = 'reply' | 'copy' | 'save' | 'edit' | 'pin' | 'forward';

export type ChatScreenProps = {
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

  onBack?: () => void;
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

  /** Required in practice: the native screen has no intrinsic size, so without a sizing style it
   *  is 0 x 0 and blank. */
  style?: StyleProp<ViewStyle>;
  testID?: string;
};

export function ChatScreen({
  messages,
  onBack,
  onLoadMore,
  onOpenMedia,
  onRetry,
  onJumpTo,
  onCardAction,
  onReact,
  onMenuAction,
  onDelete,
  ...rest
}: ChatScreenProps) {
  const json = useMemo(() => JSON.stringify(messages), [messages]);
  return (
    <NativeChatScreen
      {...rest}
      messages={json}
      onBack={onBack && (() => onBack())}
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
    />
  );
}
