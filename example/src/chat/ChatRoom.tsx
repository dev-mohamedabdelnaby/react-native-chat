import { useState } from 'react';
import { StyleSheet } from 'react-native';
import {
  Chat,
  clearChatCache,
  createMockBackend,
  type HeaderMenuItem,
} from '@native-dev-kit/react-native-chat';
import { useChatLook } from '../theme/useChatTheme';
import { THREAD } from './thread';

const HEADER_MENU: HeaderMenuItem[] = [
  { id: 'search', title: 'Search', icon: 'magnifyingglass' },
  { id: 'mute', title: 'Mute', icon: 'bell.slash' },
  { id: 'clear', title: 'Clear Chat', icon: 'trash', destructive: true },
];

/**
 * The native chat, filling the window: it draws its own wallpaper under the status and home
 * bars and keeps its header and composer clear of them, so no safe-area view goes around it.
 */
export function ChatRoom({ onOpenSettings }: { onOpenSettings: () => void }) {
  // Your server goes here: anything with `load` and `send`, and whichever of the rest it has.
  // 25 rows a page, so the first scroll up already loads the day before.
  const [backend] = useState(() =>
    createMockBackend({ messages: THREAD, pageSize: 25 })
  );
  const look = useChatLook();

  return (
    <Chat
      style={StyleSheet.absoluteFill}
      backend={backend}
      {...look}
      title="Ahmed Mahmoud"
      subtitle="online"
      headerMenu={HEADER_MENU}
      // As in the native apps, the avatar opens the chat's settings.
      onAvatarPress={onOpenSettings}
      // The example has no sign-in: back stands in for signing out, which deletes everything
      // the chat saved on the device (downloaded and recorded voice notes, photos, images).
      onBack={() =>
        clearChatCache().then(() => console.log('chat cache cleared'))
      }
      onHeaderAction={(id) => console.log('header action', id)}
      onError={(error, operation) => console.warn(operation, error)}
      onMenuAction={(id, action) => console.log('menu', action, id)}
      onOpenMedia={(id) => console.log('open media', id)}
      onCardAction={(id, action) => console.log('card action', id, action)}
    />
  );
}
