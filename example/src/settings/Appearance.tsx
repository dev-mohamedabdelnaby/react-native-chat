import { memo } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import type { ChatWallpaper } from '@native-dev-kit/react-native-chat';
import {
  WALLPAPERS,
  bubbleInk,
  wallpaperGradient,
  type Scheme,
} from '../theme/palette';
import type { SchemeColors } from '../store/settingsSlice';
import type { Surface } from './controls';

const gradient = ([top, bottom]: [string, string]) =>
  `linear-gradient(to bottom, ${top}, ${bottom})`;

/** Two bubbles on the wallpaper, drawn with the colours the chat will use. */
export const Preview = memo(function Preview({
  colors,
  scheme,
}: {
  colors: SchemeColors;
  scheme: Scheme;
}) {
  return (
    <View
      style={[
        styles.preview,
        {
          experimental_backgroundImage: gradient(
            wallpaperGradient(colors.wallpaper, colors.wallpaperColor, scheme)
          ),
        },
      ]}
    >
      <View
        style={[
          styles.bubble,
          styles.theirs,
          { backgroundColor: colors.incomingBubble },
        ]}
      >
        <Text
          style={[
            styles.bubbleText,
            { color: colors.incomingText ?? bubbleInk(colors.incomingBubble) },
          ]}
        >
          Good morning! ☀️
        </Text>
      </View>
      <View
        style={[
          styles.bubble,
          styles.mine,
          { backgroundColor: colors.outgoingBubble },
        ]}
      >
        <Text
          style={[
            styles.bubbleText,
            { color: colors.outgoingText ?? bubbleInk(colors.outgoingBubble) },
          ]}
        >
          Morning! Loving the new background 😍
        </Text>
      </View>
    </View>
  );
});

const TILES: { id: ChatWallpaper; title: string }[] = [
  ...WALLPAPERS,
  { id: 'custom', title: 'Custom' },
];

export const WallpaperGrid = memo(function WallpaperGrid({
  colors,
  scheme,
  surface,
  onSelect,
}: {
  colors: SchemeColors;
  scheme: Scheme;
  surface: Surface;
  onSelect: (wallpaper: ChatWallpaper) => void;
}) {
  return (
    <View style={styles.grid}>
      {TILES.map(({ id, title }) => {
        const selected = colors.wallpaper === id;
        return (
          <Pressable
            key={id}
            accessibilityRole="button"
            accessibilityLabel={title}
            accessibilityState={{ selected }}
            onPress={() => onSelect(id)}
            style={styles.tile}
          >
            <View
              style={[
                styles.swatch,
                {
                  experimental_backgroundImage: gradient(
                    wallpaperGradient(id, colors.wallpaperColor, scheme)
                  ),
                  borderColor: selected ? '#BF5AF2' : 'rgba(128,128,128,0.25)',
                  borderWidth: selected ? 3 : 1,
                },
              ]}
            >
              {id === 'custom' ? <Text style={styles.palette}>🎨</Text> : null}
              {selected ? <Text style={styles.check}>✓</Text> : null}
            </View>
            <Text
              style={[
                styles.tileTitle,
                { color: selected ? surface.text : surface.muted },
              ]}
            >
              {title}
            </Text>
          </Pressable>
        );
      })}
    </View>
  );
});

const styles = StyleSheet.create({
  preview: { padding: 16, gap: 8 },
  bubble: {
    maxWidth: '80%',
    borderRadius: 18,
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  theirs: { alignSelf: 'flex-start' },
  mine: { alignSelf: 'flex-end' },
  bubbleText: { fontSize: 16 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 12, padding: 16 },
  tile: { width: '22%', gap: 6, alignItems: 'center' },
  swatch: {
    alignSelf: 'stretch',
    height: 90,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
  },
  palette: { fontSize: 20 },
  check: {
    position: 'absolute',
    end: 6,
    bottom: 6,
    color: '#FFFFFF',
    backgroundColor: '#BF5AF2',
    width: 22,
    height: 22,
    borderRadius: 11,
    textAlign: 'center',
    lineHeight: 22,
    fontWeight: '700',
    overflow: 'hidden',
  },
  tileTitle: { fontSize: 12 },
});
