import { hsv, isLight, mix, toHsv } from '../theme/color';
import { wallpaperGradient } from '../theme/palette';
import {
  initialSettings,
  settingsActions,
  settingsReducer,
} from '../store/settingsSlice';

describe('colour math', () => {
  it('mixes like the native apps', () => {
    expect(mix('#000000', '#FFFFFF', 0.5)).toBe('#808080');
    expect(isLight('#F2F2F2')).toBe(true);
    expect(isLight('#1F1433')).toBe(false);
    expect(hsv(...toHsv('#0A84FF'))).toBe('#0A84FF');
    // A picked wallpaper is drawn as picked, in light mode too.
    expect(wallpaperGradient('custom', '#1F1433', 'light')[0]).toBe('#1F1433');
    expect(wallpaperGradient('midnight', '#331A59', 'dark')).toEqual([
      '#1F1433',
      '#000000',
    ]);
  });
});

describe('settings', () => {
  it('keeps dark and light colours apart', () => {
    const state = settingsReducer(
      initialSettings,
      settingsActions.colorChanged({
        scheme: 'light',
        key: 'outgoingBubble',
        value: '#0A84FF',
      })
    );
    expect(state.colors.light.outgoingBubble).toBe('#0A84FF');
    expect(state.colors.dark.outgoingBubble).toBe(
      initialSettings.colors.dark.outgoingBubble
    );
  });

  it('lays an older save over the defaults', () => {
    const state = settingsReducer(
      initialSettings,
      settingsActions.hydrated({
        theme: 'light',
        colors: { dark: { wallpaper: 'rose' } },
      } as never)
    );
    expect(state.theme).toBe('light');
    expect(state.colors.dark.wallpaper).toBe('rose');
    expect(state.colors.dark.outgoingBubble).toBe(
      initialSettings.colors.dark.outgoingBubble
    );
    expect(state.android).toEqual(initialSettings.android);
  });
});
