import NativeChatColorPicker from './NativeChatColorPicker';

export type PickColorOptions = {
  /** The colour the picker starts on, `#RRGGBB`. */
  initial: string;
  /** Shown at the top of the picker. */
  title: string;
  /** Draw the picker dark; pass the app's own mode, which may differ from the system's. */
  dark: boolean;
};

/**
 * Opens the native colour picker: the system's on iOS, a Material sheet with a hue and
 * saturation/brightness picker on Android, which has no system one. Resolves with the colour the
 * picker shows when it is closed, `#RRGGBB`: the start colour when nothing was changed.
 */
export function pickColor({
  initial,
  title,
  dark,
}: PickColorOptions): Promise<string> {
  if (!NativeChatColorPicker) {
    return Promise.reject(
      new Error(
        'ChatColorPicker native module not found: rebuild the app after installing the library.'
      )
    );
  }
  return NativeChatColorPicker.pick(initial, title, dark);
}
