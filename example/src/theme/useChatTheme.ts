import { useMemo } from 'react';
import { useColorScheme } from 'react-native';
import type { ChatProps } from '@native-dev-kit/react-native-chat';
import { useAppSelector } from '../store/hooks';
import type { Scheme } from './palette';

/** The mode on screen now: the saved choice, or the system's. */
export function useScheme(): Scheme {
  const system = useColorScheme();
  const theme = useAppSelector((state) => state.settings.theme);
  return theme === 'system' ? (system === 'light' ? 'light' : 'dark') : theme;
}

/** The look part of `<Chat>`'s props, from the settings: the screen itself never changes. */
export function useChatLook() {
  const scheme = useScheme();
  const settings = useAppSelector((state) => state.settings);

  return useMemo(() => {
    const colors = settings.colors[scheme];
    const look = {
      appearance: scheme,
      layoutDirection: settings.layoutDirection,
      chatStyle: settings.chatStyle,
      composerBlur: settings.composerBlur,
      wallpaper: colors.wallpaper,
      wallpaperColor: colors.wallpaperColor,
      outgoingBubbleColor: colors.outgoingBubble,
      incomingBubbleColor: colors.incomingBubble,
      pinColor: colors.pinColor,
      avatarColor: colors.avatarColor,
      outgoingTextColor: colors.outgoingText ?? undefined,
      incomingTextColor: colors.incomingText ?? undefined,
      headerTextColor: colors.headerText ?? undefined,
      pinTextColor: colors.pinText ?? undefined,
      galleryFilter: settings.gallery.filter,
      gallerySelection: settings.gallery.selection,
      controlShape: settings.android.controlShape,
      glowIntensity: settings.android.glowIntensity,
      glassOpaque: settings.android.glassOpaque,
      glassTint: settings.android.glassTint ?? undefined,
      frostedParts: settings.android.frostedParts,
    } satisfies Partial<ChatProps>;
    return look;
  }, [settings, scheme]);
}
