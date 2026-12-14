import { memo, type ReactNode } from 'react';
import {
  Image,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { pickColor } from '@native-dev-kit/react-native-chat';
import { isLight, mix, sameColor } from '../theme/color';
import type { Scheme } from '../theme/palette';

/** The settings' own colours: an iOS grouped list in either mode. */
const SURFACES = {
  dark: {
    dark: true,
    page: '#000000',
    card: '#1C1C1E',
    text: '#FFFFFF',
    muted: '#8E8E93',
    line: '#38383A',
    fill: '#2C2C2E',
  },
  light: {
    dark: false,
    page: '#F2F2F7',
    card: '#FFFFFF',
    text: '#000000',
    muted: '#6C6C70',
    line: '#D1D1D6',
    fill: '#E5E5EA',
  },
};
export type Surface = (typeof SURFACES)['dark'];
/** One object per mode, so memoised rows see the same props until the mode changes. */
export const surface = (scheme: Scheme): Surface => SURFACES[scheme];

export function Section({
  title,
  footer,
  colors,
  children,
}: {
  title?: string;
  footer?: string;
  colors: Surface;
  children: ReactNode;
}) {
  return (
    <View style={styles.section}>
      {title ? (
        <Text style={[styles.header, { color: colors.muted }]}>{title}</Text>
      ) : null}
      <View style={[styles.card, { backgroundColor: colors.card }]}>
        {children}
      </View>
      {footer ? (
        <Text style={[styles.footer, { color: colors.muted }]}>{footer}</Text>
      ) : null}
    </View>
  );
}

/** A row with a title over (or beside) its control, and a hairline under it unless it is last. */
export function Row({
  title,
  colors,
  inline,
  last,
  children,
}: {
  title: string;
  colors: Surface;
  inline?: boolean;
  last?: boolean;
  children: ReactNode;
}) {
  return (
    <View
      style={[
        styles.row,
        inline && styles.inline,
        !last && {
          borderBottomColor: colors.line,
          borderBottomWidth: StyleSheet.hairlineWidth,
        },
      ]}
    >
      <Text style={[styles.title, { color: colors.text }]}>{title}</Text>
      {children}
    </View>
  );
}

type Option<T> = { value: T; label: string };

export function Segmented<T extends string | number>({
  options,
  value,
  onChange,
  colors,
}: {
  options: Option<T>[];
  value: T;
  onChange: (value: T) => void;
  colors: Surface;
}) {
  return (
    <View
      style={[styles.segmented, { backgroundColor: colors.fill }]}
      accessibilityRole="tablist"
    >
      {options.map((option) => {
        const selected = option.value === value;
        return (
          <Pressable
            key={String(option.value)}
            accessibilityRole="tab"
            accessibilityState={{ selected }}
            onPress={() => onChange(option.value)}
            style={[
              styles.segment,
              selected && { backgroundColor: colors.card },
            ]}
          >
            <Text
              style={[
                styles.segmentText,
                { color: colors.text },
                selected && styles.bold,
              ]}
            >
              {option.label}
            </Text>
          </Pressable>
        );
      })}
    </View>
  );
}

const IOS = Platform.OS === 'ios';

/**
 * Colour dots as each platform's settings draw them, plus the colour well that opens the
 * system's colour picker for any other colour. A null colour is Auto, or None with `noneLabel`.
 */
export const Swatches = memo(function SwatchRow({
  colors: choices,
  customTitle,
  noneLabel = 'Auto',
  initial,
  value,
  onChange,
  surfaceColors,
}: {
  colors: (string | null)[];
  /** The picker's title; none hides the colour well. */
  customTitle?: string;
  noneLabel?: 'Auto' | 'None';
  /** Where the picker starts when no colour of its own is picked. */
  initial?: string;
  value: string | null;
  onChange: (color: string | null) => void;
  surfaceColors: Surface;
}) {
  const isCustom = value !== null && !choices.some((c) => sameColor(c, value));
  const pick = () =>
    pickColor({
      initial: value ?? initial ?? '#FFFFFF',
      title: customTitle!,
      dark: surfaceColors.dark,
    }).then((color) => {
      if (!sameColor(color, value)) onChange(color);
    }, console.warn);

  return (
    <View style={styles.swatches}>
      {choices.map((color, index) => (
        <Dot
          key={color ?? 'none'}
          color={color}
          selected={color === null ? value === null : sameColor(color, value)}
          label={color === null ? noneLabel : `Colour ${index + 1}`}
          surface={surfaceColors}
          onPress={() => onChange(color)}
        />
      ))}
      {customTitle ? (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={`${customTitle}: any colour`}
          accessibilityState={{ selected: isCustom }}
          hitSlop={6}
          onPress={pick}
          style={styles.well}
        >
          <Image source={require('./color-well.png')} style={styles.wellRing} />
          <View
            style={[styles.wellInner, isCustom && { backgroundColor: value! }]}
          />
        </Pressable>
      ) : null}
    </View>
  );
});

const DOT = 32;

/**
 * iOS: a gradient-filled circle with a ring around it when picked. Android (the showcase's
 * `Swatch`): a ring of the text colour with the fill inset in it.
 */
function Dot({
  color,
  selected,
  label,
  surface: s,
  onPress,
}: {
  color: string | null;
  selected: boolean;
  label: string;
  surface: Surface;
  onPress: () => void;
}) {
  const fill =
    color === null
      ? label === 'Auto'
        ? styles.auto
        : { borderWidth: 1, borderColor: s.muted }
      : IOS
        ? {
            experimental_backgroundImage: `linear-gradient(${mix(color, '#FFFFFF', 0.18)}, ${color})`,
          }
        : { backgroundColor: color };
  // A dot the card's own colour (white on light, near-black on dark) needs an edge to be seen.
  const edge = color !== null && isLight(color) !== s.dark ? styles.edge : null;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityState={{ selected }}
      hitSlop={4}
      onPress={onPress}
      style={[
        IOS ? styles.iosRing : styles.androidRing,
        { borderColor: selected ? s.text : 'transparent' },
      ]}
    >
      <View
        style={[styles.fill, fill, edge, edge && { borderColor: s.line }]}
      />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  section: { gap: 8 },
  header: { fontSize: 17, fontWeight: '700', marginStart: 16 },
  footer: { fontSize: 13, marginHorizontal: 16 },
  card: { borderRadius: 24, overflow: 'hidden' },
  row: {
    paddingHorizontal: 16,
    paddingVertical: 12,
    gap: 10,
    marginHorizontal: 0,
  },
  inline: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  title: { fontSize: 17 },
  segmented: { flexDirection: 'row', borderRadius: 18, padding: 3 },
  segment: {
    flex: 1,
    paddingVertical: 7,
    borderRadius: 15,
    alignItems: 'center',
  },
  segmentText: { fontSize: 14 },
  bold: { fontWeight: '600' },
  swatches: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 10,
  },
  // The ring sits 4pt outside the 32pt dot, as SwiftUI's `strokeBorder` with `padding(-4)`.
  iosRing: {
    width: DOT + 8,
    height: DOT + 8,
    margin: -4,
    borderRadius: DOT,
    borderWidth: 2.5,
    padding: 1.5,
  },
  androidRing: {
    width: DOT,
    height: DOT,
    borderRadius: DOT,
    borderWidth: 2,
    padding: 2,
  },
  fill: { flex: 1, borderRadius: DOT },
  // Half light, half dark: the text picks whichever reads.
  auto: {
    borderWidth: 1,
    borderColor: '#8E8E93',
    experimental_backgroundImage:
      'linear-gradient(135deg, #FFFFFF 50%, #1C1C1E 50%)',
  },
  well: {
    marginStart: 'auto',
    width: DOT,
    height: DOT,
    padding: 6,
  },
  wellRing: { position: 'absolute', width: DOT, height: DOT },
  wellInner: { flex: 1, borderRadius: DOT },
  edge: { borderWidth: StyleSheet.hairlineWidth * 2 },
});
