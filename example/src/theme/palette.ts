import type { ChatWallpaper } from '@native-dev-kit/react-native-chat';
import { isLight, mix } from './color';

export type Scheme = 'light' | 'dark';

/** The native apps' wallpapers, top to bottom, as drawn in dark mode. */
export const WALLPAPERS: {
  id: Exclude<ChatWallpaper, 'custom'>;
  title: string;
  colors: [string, string];
}[] = [
  { id: 'midnight', title: 'Midnight', colors: ['#1F1433', '#000000'] },
  { id: 'ocean', title: 'Ocean', colors: ['#082E4C', '#030D1A'] },
  { id: 'sunset', title: 'Sunset', colors: ['#591F26', '#1A0814'] },
  { id: 'forest', title: 'Forest', colors: ['#0D3324', '#030F0A'] },
  { id: 'graphite', title: 'Graphite', colors: ['#2E2E2E', '#0A0A0A'] },
  { id: 'rose', title: 'Rose', colors: ['#4C1438', '#140512'] },
];

const VIVID = [
  '#AF52DE',
  '#0A84FF',
  '#30B0C7',
  '#34C759',
  '#FF9500',
  '#FF2D55',
];
const DEEP = ['#383838', '#333D4C', '#1F2E5C', '#472952', '#1F4233', '#4C3829'];

/**
 * Starting colours for each mode: the native apps' palette in dark mode and its light-mode
 * tints in light mode. Whatever is picked is drawn exactly as picked.
 */
export const OUTGOING_BUBBLES: Record<Scheme, string[]> = {
  dark: VIVID,
  light: VIVID.map((c) => mix(c, '#FFFFFF', 0.72)),
};
export const INCOMING_BUBBLES: Record<Scheme, string[]> = {
  dark: DEEP,
  light: DEEP.map((c) => mix(c, '#FFFFFF', 0.86)),
};

/** The pinned bar's accents and the avatar's circles; both are drawn as picked, in either mode. */
export const PIN_COLORS = [
  '#C7A6FF',
  '#0A84FF',
  '#30B0C7',
  '#34C759',
  '#FF9500',
  '#FF2D55',
];
export const AVATAR_COLORS = [
  '#AF52DE',
  '#0A84FF',
  '#30B0C7',
  '#34C759',
  '#FF9500',
  '#FF2D55',
];
/** Android's glass tints; `null` is no tint. */
export const GLASS_TINTS: (string | null)[] = [
  null,
  '#AF52DE',
  '#0A84FF',
  '#30B0C7',
  '#34C759',
  '#FF9500',
];

/**
 * The wallpaper the native screen draws. Presets are the native ones (soft tints in light
 * mode); a custom colour is drawn as picked in either mode.
 */
export function wallpaperGradient(
  wallpaper: ChatWallpaper,
  custom: string,
  scheme: Scheme
): [string, string] {
  if (wallpaper === 'custom') {
    return [custom, mix(custom, '#000000', isLight(custom) ? 0.12 : 0.75)];
  }
  const dark = WALLPAPERS.find((w) => w.id === wallpaper)!.colors;
  if (scheme === 'dark') return dark;
  return [mix(dark[0], '#FFFFFF', 0.8), mix(dark[0], '#FFFFFF', 0.93)];
}

/** Text on a bubble of this colour, as the native screen picks it. */
export const bubbleInk = (color: string) =>
  isLight(color) ? '#1A1A1A' : '#FFFFFF';

/** The header's text, as the native screen picks it: given, or by the wallpaper's lightness. */
export const headerInk = (
  colors: {
    wallpaper: ChatWallpaper;
    wallpaperColor: string;
    headerText: string | null;
  },
  scheme: Scheme
) =>
  colors.headerText ??
  bubbleInk(
    wallpaperGradient(colors.wallpaper, colors.wallpaperColor, scheme)[0]
  );

/** Text colours; the first, null, is Auto. */
export const TEXT_COLORS = [
  null,
  '#FFFFFF',
  '#1C1C1E',
  '#FFD60A',
  '#64D2FF',
  '#FF9F0A',
];
