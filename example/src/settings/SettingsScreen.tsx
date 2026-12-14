import { useCallback } from 'react';
import {
  Platform,
  Pressable,
  ScrollView,
  StatusBar,
  StyleSheet,
  Switch,
  Text,
  View,
} from 'react-native';
import type {
  ChatWallpaper,
  FrostedPart,
} from '@native-dev-kit/react-native-chat';
import { useAppDispatch, useAppSelector } from '../store/hooks';
import {
  settingsActions as actions,
  type SchemeColors,
  type SettingsState,
} from '../store/settingsSlice';
import {
  AVATAR_COLORS,
  GLASS_TINTS,
  INCOMING_BUBBLES,
  OUTGOING_BUBBLES,
  PIN_COLORS,
  TEXT_COLORS,
  type Scheme,
} from '../theme/palette';
import { useScheme } from '../theme/useChatTheme';
import { Row, Section, Segmented, Swatches, surface } from './controls';
import { Preview, WallpaperGrid } from './Appearance';

const FROSTED_PARTS: { part: FrostedPart; title: string }[] = [
  { part: 'topBar', title: 'Top bar' },
  { part: 'dropMenu', title: 'Drop menu' },
  { part: 'contextMenu', title: 'Context menu' },
  { part: 'sheet', title: 'Sheet' },
  { part: 'composer', title: 'Composer' },
  { part: 'pinnedBanner', title: 'Pinned banner' },
  { part: 'dateChip', title: 'Date chip' },
];
const GLOW = [
  { value: 0.2, label: 'Soft' },
  { value: 0.35, label: 'Medium' },
  { value: 0.7, label: 'Strong' },
];

/**
 * The native apps' Chat Settings. Colour choices go to the mode on screen: pick dark colours in
 * dark mode and light ones in light mode, and each mode keeps its own.
 */
export function SettingsScreen({ onClose }: { onClose: () => void }) {
  const dispatch = useAppDispatch();
  const scheme = useScheme();
  const settings = useAppSelector((state) => state.settings);
  const colors = settings.colors[scheme];
  const c = surface(scheme);

  const setOutgoing = useColorSetter(scheme, 'outgoingBubble');
  const setIncoming = useColorSetter(scheme, 'incomingBubble');
  const setPin = useColorSetter(scheme, 'pinColor');
  const setAvatar = useColorSetter(scheme, 'avatarColor');
  const setOutgoingText = useColorSetter(scheme, 'outgoingText');
  const setIncomingText = useColorSetter(scheme, 'incomingText');
  const setHeaderText = useColorSetter(scheme, 'headerText');
  const setPinText = useColorSetter(scheme, 'pinText');
  const selectWallpaper = useCallback(
    (wallpaper: ChatWallpaper) =>
      dispatch(
        actions.colorChanged({ scheme, key: 'wallpaper', value: wallpaper })
      ),
    [dispatch, scheme]
  );
  const pickCustomWallpaper = useCallback(
    (color: string | null) =>
      color && dispatch(actions.customWallpaperPicked({ scheme, color })),
    [dispatch, scheme]
  );
  const android = (patch: Partial<SettingsState['android']>) =>
    dispatch(actions.androidChanged(patch));
  const modeName = scheme === 'dark' ? 'Dark' : 'Light';

  return (
    <View style={[styles.page, { backgroundColor: c.page }]}>
      <View style={styles.bar}>
        <Text style={[styles.barTitle, { color: c.text }]}>Chat Settings</Text>
        <Pressable
          accessibilityRole="button"
          onPress={onClose}
          hitSlop={12}
          style={styles.done}
        >
          <Text style={styles.doneText}>Done</Text>
        </Pressable>
      </View>
      <ScrollView contentContainerStyle={styles.content}>
        <Section title="General" colors={c}>
          <Row title="Theme" colors={c}>
            <Segmented
              colors={c}
              value={settings.theme}
              onChange={(v) => dispatch(actions.themeChanged(v))}
              options={[
                { value: 'system', label: 'System' },
                { value: 'light', label: 'Light' },
                { value: 'dark', label: 'Dark' },
              ]}
            />
          </Row>
          <Row title="Layout direction" colors={c}>
            <Segmented
              colors={c}
              value={settings.layoutDirection}
              onChange={(v) => dispatch(actions.layoutDirectionChanged(v))}
              options={[
                { value: 'system', label: 'System' },
                { value: 'ltr', label: 'Left to right' },
                { value: 'rtl', label: 'Right to left' },
              ]}
            />
          </Row>
          <Row title="Style" colors={c}>
            <Segmented
              colors={c}
              value={settings.chatStyle}
              onChange={(v) => dispatch(actions.chatStyleChanged(v))}
              options={[
                { value: 'glass', label: 'Glass' },
                { value: 'material', label: 'Material' },
              ]}
            />
          </Row>
          <Row title="Blur Under Composer" colors={c} inline last>
            <Switch
              value={settings.composerBlur}
              onValueChange={(on) => {
                dispatch(actions.composerBlurChanged(on));
              }}
            />
          </Row>
        </Section>

        <Section
          colors={c}
          footer={`These colours are ${modeName} mode's. Switch the theme to pick the other mode's; each keeps its own.`}
        >
          <Preview colors={colors} scheme={scheme} />
        </Section>

        <Section title="Chat Background" colors={c}>
          <WallpaperGrid
            colors={colors}
            scheme={scheme}
            surface={c}
            onSelect={selectWallpaper}
          />
          <Row title="Custom Color" colors={c} inline last>
            <Swatches
              colors={[]}
              customTitle="Chat Background"
              initial={colors.wallpaperColor}
              value={
                colors.wallpaper === 'custom' ? colors.wallpaperColor : null
              }
              onChange={pickCustomWallpaper}
              surfaceColors={c}
            />
          </Row>
        </Section>

        <Section title="Bubbles" colors={c}>
          <Row title="Your Messages" colors={c}>
            <Swatches
              colors={OUTGOING_BUBBLES[scheme]}
              customTitle="Your Messages"
              value={colors.outgoingBubble}
              onChange={setOutgoing}
              surfaceColors={c}
            />
          </Row>
          <Row title="Their Messages" colors={c} last>
            <Swatches
              colors={INCOMING_BUBBLES[scheme]}
              customTitle="Their Messages"
              value={colors.incomingBubble}
              onChange={setIncoming}
              surfaceColors={c}
            />
          </Row>
        </Section>

        <Section title="Accents" colors={c}>
          <Row title="Pinned Message" colors={c}>
            <Swatches
              colors={PIN_COLORS}
              customTitle="Pinned Message"
              value={colors.pinColor}
              onChange={setPin}
              surfaceColors={c}
            />
          </Row>
          <Row title="Avatar" colors={c} last>
            <Swatches
              colors={AVATAR_COLORS}
              customTitle="Avatar"
              value={colors.avatarColor}
              onChange={setAvatar}
              surfaceColors={c}
            />
          </Row>
        </Section>

        <Section
          title="Text"
          colors={c}
          footer="Auto follows what the text sits on: light text on a dark colour, dark text on a light one."
        >
          {(
            [
              ['Your Messages', colors.outgoingText, setOutgoingText],
              ['Their Messages', colors.incomingText, setIncomingText],
              ['Header', colors.headerText, setHeaderText],
              ['Pinned Message', colors.pinText, setPinText],
            ] as const
          ).map(([title, value, onChange], index, rows) => (
            <Row
              key={title}
              title={title}
              colors={c}
              last={index === rows.length - 1}
            >
              <Swatches
                colors={TEXT_COLORS}
                customTitle={`${title} Text`}
                value={value}
                onChange={onChange}
                surfaceColors={c}
              />
            </Row>
          ))}
        </Section>

        <Section
          title="Gallery"
          colors={c}
          footer="Choose what the attachment gallery shows and whether you can pick one item or several."
        >
          <Row title="Show" colors={c}>
            <Segmented
              colors={c}
              value={settings.gallery.filter}
              onChange={(filter) =>
                dispatch(actions.galleryChanged({ filter }))
              }
              options={[
                { value: 'photosAndVideos', label: 'Photos & Videos' },
                { value: 'photos', label: 'Photos Only' },
              ]}
            />
          </Row>
          <Row title="Selection" colors={c} last>
            <Segmented
              colors={c}
              value={settings.gallery.selection}
              onChange={(selection) =>
                dispatch(actions.galleryChanged({ selection }))
              }
              options={[
                { value: 'multiple', label: 'Multiple' },
                { value: 'single', label: 'Single' },
              ]}
            />
          </Row>
        </Section>

        {Platform.OS === 'android' ? (
          <Section title="Glass" colors={c}>
            <Row title="Controls" colors={c}>
              <Segmented
                colors={c}
                value={settings.android.controlShape}
                onChange={(controlShape) => android({ controlShape })}
                options={[
                  { value: 'pill', label: 'Pill' },
                  { value: 'labeled', label: 'Labeled' },
                  { value: 'glow', label: 'Glow' },
                ]}
              />
            </Row>
            {settings.android.controlShape === 'glow' ? (
              <Row title="Glow" colors={c}>
                <Segmented
                  colors={c}
                  value={settings.android.glowIntensity}
                  onChange={(glowIntensity) => android({ glowIntensity })}
                  options={GLOW}
                />
              </Row>
            ) : null}
            <Row title="Opaque" colors={c} inline>
              <Switch
                value={settings.android.glassOpaque}
                onValueChange={(glassOpaque) => {
                  android({ glassOpaque });
                }}
              />
            </Row>
            <Row title="Tint" colors={c} last>
              <Swatches
                colors={GLASS_TINTS}
                noneLabel="None"
                value={settings.android.glassTint}
                onChange={(glassTint) => android({ glassTint })}
                surfaceColors={c}
              />
            </Row>
          </Section>
        ) : null}

        {Platform.OS === 'android' && settings.chatStyle === 'material' ? (
          <Section title="Frost These Parts" colors={c}>
            {FROSTED_PARTS.map(({ part, title }, index) => (
              <Row
                key={part}
                title={title}
                colors={c}
                inline
                last={index === FROSTED_PARTS.length - 1}
              >
                <Switch
                  value={settings.android.frostedParts.includes(part)}
                  onValueChange={() => {
                    dispatch(actions.frostToggled(part));
                  }}
                />
              </Row>
            ))}
          </Section>
        ) : null}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  // Android draws the sheet under the status and navigation bars; iOS's page sheet starts below them.
  page: {
    flex: 1,
    paddingTop: Platform.OS === 'android' ? StatusBar.currentHeight : 0,
  },
  bar: { height: 56, alignItems: 'center', justifyContent: 'center' },
  barTitle: { fontSize: 17, fontWeight: '600' },
  done: { position: 'absolute', end: 16 },
  doneText: { color: '#BF5AF2', fontSize: 17, fontWeight: '600' },
  content: {
    padding: 16,
    gap: 24,
    paddingBottom: Platform.OS === 'android' ? 72 : 48,
  },
});

/** A stable setter for one colour of the mode on screen, so memoised swatch rows skip re-renders. */
function useColorSetter<K extends Exclude<keyof SchemeColors, 'wallpaper'>>(
  scheme: Scheme,
  key: K
) {
  const dispatch = useAppDispatch();
  return useCallback(
    // Only the text rows offer null (Auto), and only their keys take it.
    (value: string | null) =>
      dispatch(
        actions.colorChanged({ scheme, key, value: value as SchemeColors[K] })
      ),
    [dispatch, scheme, key]
  );
}
