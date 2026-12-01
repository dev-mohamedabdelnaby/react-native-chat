import { useMemo } from 'react';
import type { StyleProp, ViewStyle } from 'react-native';
import NativeChatScreen from './ChatScreenNativeComponent';
import type { ChatMessage } from './messages';

export type ChatScreenProps = {
  messages: ChatMessage[];
  title?: string;
  appearance?: 'system' | 'light' | 'dark';
  onBack?: () => void;
  /** Required in practice: the native screen has no intrinsic size, so without a sizing style it
   *  is 0 x 0 and blank. */
  style?: StyleProp<ViewStyle>;
  testID?: string;
};

export function ChatScreen({ messages, onBack, ...rest }: ChatScreenProps) {
  const json = useMemo(() => JSON.stringify(messages), [messages]);
  return (
    <NativeChatScreen
      {...rest}
      messages={json}
      onBack={onBack && (() => onBack())}
    />
  );
}
