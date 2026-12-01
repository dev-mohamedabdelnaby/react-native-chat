import { useMemo } from 'react';
import type { StyleProp, ViewStyle } from 'react-native';
import NativeChatScreen from './ChatScreenNativeComponent';
import type { ChatMessage } from './messages';

export type ChatScreenProps = {
  messages: ChatMessage[];
  title?: string;
  /** The presence line under the title: "online", "last seen recently", "typing…". */
  subtitle?: string;
  avatar?: string;
  appearance?: 'system' | 'light' | 'dark';
  layoutDirection?: 'system' | 'ltr' | 'rtl';

  onBack?: () => void;
  /** Older messages should be prepended to `messages`. */
  onLoadMore?: () => void;
  onOpenMedia?: (messageId: string) => void;
  onRetry?: (messageId: string) => void;
  onJumpTo?: (messageId: string) => void;
  onCardAction?: (messageId: string, actionId: string) => void;
  onReact?: (messageId: string, emoji: string) => void;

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
    />
  );
}
