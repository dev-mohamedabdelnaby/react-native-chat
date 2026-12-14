import { createSlice, type PayloadAction } from '@reduxjs/toolkit';
import type {
  ChatWallpaper,
  FrostedPart,
} from '@native-dev-kit/react-native-chat';
import {
  AVATAR_COLORS,
  INCOMING_BUBBLES,
  OUTGOING_BUBBLES,
  PIN_COLORS,
  type Scheme,
} from '../theme/palette';

/** One mode's colours. Dark and light each keep their own, so a pick in one never touches the other. */
export type SchemeColors = {
  wallpaper: ChatWallpaper;
  /** The `custom` wallpaper's colour. */
  wallpaperColor: string;
  outgoingBubble: string;
  incomingBubble: string;
  /** The pinned bar's accent. */
  pinColor: string;
  /** The header avatar's circle. */
  avatarColor: string;
  /** Text colours; null is Auto: light on a dark colour, dark on a light one. */
  outgoingText: string | null;
  incomingText: string | null;
  headerText: string | null;
  pinText: string | null;
};

export type SettingsState = {
  theme: 'system' | Scheme;
  layoutDirection: 'system' | 'ltr' | 'rtl';
  chatStyle: 'glass' | 'material';
  /** The soft blur behind the composer. */
  composerBlur: boolean;
  colors: Record<Scheme, SchemeColors>;
  gallery: {
    filter: 'photosAndVideos' | 'photos';
    selection: 'multiple' | 'single';
  };
  /** Options only the Android screen draws. */
  android: {
    controlShape: 'pill' | 'labeled' | 'glow';
    glowIntensity: number;
    glassOpaque: boolean;
    glassTint: string | null;
    frostedParts: FrostedPart[];
  };
};

const colorsFor = (scheme: Scheme): SchemeColors => ({
  wallpaper: 'midnight',
  wallpaperColor: scheme === 'dark' ? '#331A59' : '#EDE7F6',
  outgoingBubble: OUTGOING_BUBBLES[scheme][0]!,
  incomingBubble: INCOMING_BUBBLES[scheme][0]!,
  pinColor: PIN_COLORS[0]!,
  avatarColor: AVATAR_COLORS[0]!,
  outgoingText: null,
  incomingText: null,
  headerText: null,
  pinText: null,
});

export const initialSettings: SettingsState = {
  theme: 'system',
  layoutDirection: 'system',
  chatStyle: 'glass',
  composerBlur: true,
  colors: { dark: colorsFor('dark'), light: colorsFor('light') },
  gallery: { filter: 'photosAndVideos', selection: 'multiple' },
  android: {
    controlShape: 'pill',
    glowIntensity: 0.35,
    glassOpaque: false,
    glassTint: null,
    frostedParts: [],
  },
};

type ColorKey = keyof SchemeColors;

const settingsSlice = createSlice({
  name: 'settings',
  initialState: initialSettings,
  reducers: {
    /** What was saved last time, laid over the defaults so settings added since keep theirs. */
    hydrated: (state, { payload }: PayloadAction<Partial<SettingsState>>) => ({
      ...state,
      ...payload,
      colors: {
        dark: { ...state.colors.dark, ...payload.colors?.dark },
        light: { ...state.colors.light, ...payload.colors?.light },
      },
      gallery: { ...state.gallery, ...payload.gallery },
      android: { ...state.android, ...payload.android },
    }),
    themeChanged: (
      state,
      { payload }: PayloadAction<SettingsState['theme']>
    ) => {
      state.theme = payload;
    },
    layoutDirectionChanged: (
      state,
      { payload }: PayloadAction<SettingsState['layoutDirection']>
    ) => {
      state.layoutDirection = payload;
    },
    chatStyleChanged: (
      state,
      { payload }: PayloadAction<SettingsState['chatStyle']>
    ) => {
      state.chatStyle = payload;
    },
    composerBlurChanged: (state, { payload }: PayloadAction<boolean>) => {
      state.composerBlur = payload;
    },
    /** One colour of one mode. */
    colorChanged: <K extends ColorKey>(
      state: SettingsState,
      {
        payload,
      }: PayloadAction<{ scheme: Scheme; key: K; value: SchemeColors[K] }>
    ) => {
      state.colors[payload.scheme][payload.key] = payload.value;
    },
    /** Picking a custom colour also switches to the custom wallpaper, as the native apps do. */
    customWallpaperPicked: (
      state,
      { payload }: PayloadAction<{ scheme: Scheme; color: string }>
    ) => {
      state.colors[payload.scheme].wallpaperColor = payload.color;
      state.colors[payload.scheme].wallpaper = 'custom';
    },
    galleryChanged: (
      state,
      { payload }: PayloadAction<Partial<SettingsState['gallery']>>
    ) => {
      Object.assign(state.gallery, payload);
    },
    androidChanged: (
      state,
      { payload }: PayloadAction<Partial<SettingsState['android']>>
    ) => {
      Object.assign(state.android, payload);
    },
    frostToggled: (state, { payload }: PayloadAction<FrostedPart>) => {
      const parts = state.android.frostedParts;
      state.android.frostedParts = parts.includes(payload)
        ? parts.filter((p) => p !== payload)
        : [...parts, payload];
    },
  },
});

export const settingsActions = settingsSlice.actions;
export const settingsReducer = settingsSlice.reducer;
