/** Small colour math for the settings previews. Colours are `#RRGGBB` strings throughout. */

const channels = (hex: string) =>
  [1, 3, 5].map((start) => parseInt(hex.slice(start, start + 2), 16));

const toHex = (rgb: readonly number[]) =>
  '#' +
  rgb
    .map((c) => Math.round(c).toString(16).padStart(2, '0'))
    .join('')
    .toUpperCase();

/** `a` moved towards `b` by `t` (0–1), as SwiftUI's `mix(with:by:)` and Compose's `lerp` do. */
export function mix(a: string, b: string, t: number): string {
  const x = channels(a);
  const y = channels(b);
  return toHex(x.map((c, i) => c + (y[i]! - c) * t));
}

/** HSV (hue in degrees, saturation and value 0–1) to hex. */
export function hsv(hue: number, saturation: number, value: number): string {
  const f = (n: number) => {
    const k = (n + hue / 60) % 6;
    return value - value * saturation * Math.max(0, Math.min(k, 4 - k, 1));
  };
  return toHex([f(5) * 255, f(3) * 255, f(1) * 255]);
}

export const sameColor = (a: string | null, b: string | null) =>
  a?.toUpperCase() === b?.toUpperCase();

/** Relative luminance above one half: light enough to need dark text, as the native screens decide. */
export function isLight(hex: string): boolean {
  const linear = (c: number) => {
    const v = c / 255;
    return v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4;
  };
  const [r, g, b] = channels(hex).map(linear) as [number, number, number];
  return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.5;
}

/** Hex to HSV: hue in degrees, saturation and value 0–1. */
export function toHsv(hex: string): [number, number, number] {
  const [r, g, b] = channels(hex).map((c) => c / 255) as [
    number,
    number,
    number,
  ];
  const max = Math.max(r, g, b);
  const delta = max - Math.min(r, g, b);
  let hue = 0;
  if (delta > 0) {
    if (max === r) hue = ((g - b) / delta) % 6;
    else if (max === g) hue = (b - r) / delta + 2;
    else hue = (r - g) / delta + 4;
  }
  return [(hue * 60 + 360) % 360, max === 0 ? 0 : delta / max, max];
}
