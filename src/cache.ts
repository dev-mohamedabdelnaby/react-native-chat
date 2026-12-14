import NativeChatCache from './NativeChatCache';

/**
 * Deletes everything the chat screens saved on this device: downloaded voice notes, the user's
 * recordings, camera photos waiting to be sent and the cached images. Call it on sign-out, so
 * nothing of one user is left for the next. Screens still mounted keep working: what they need
 * again is downloaded again.
 */
export function clearChatCache(): Promise<void> {
  if (!NativeChatCache) {
    return Promise.reject(
      new Error(
        'ChatCache native module not found: rebuild the app after installing the library.'
      )
    );
  }
  return NativeChatCache.clear();
}
