import { useEffect, useState } from 'react';
import { Modal, Platform, StatusBar, StyleSheet, View } from 'react-native';
import { Provider } from 'react-redux';
import { ChatRoom } from './chat/ChatRoom';
import { SettingsScreen } from './settings/SettingsScreen';
import { restoreSettings, store } from './store';
import { useAppSelector } from './store/hooks';
import { isLight } from './theme/color';
import { headerInk } from './theme/palette';
import { useScheme } from './theme/useChatTheme';

export default function App() {
  // The saved look is read before the first frame, so the chat never opens in the defaults
  // and then jumps to the user's colours.
  const [restored, setRestored] = useState(false);
  useEffect(() => {
    restoreSettings().finally(() => setRestored(true));
  }, []);

  return (
    <Provider store={store}>
      {restored ? <Root /> : <View style={styles.blank} />}
    </Provider>
  );
}

function Root() {
  const scheme = useScheme();
  const colors = useAppSelector((state) => state.settings.colors[scheme]);
  // Android's Material top bar is a solid surface: its icons follow the mode, not the wallpaper.
  const solidBar = useAppSelector(
    (state) =>
      Platform.OS === 'android' && state.settings.chatStyle === 'material'
  );
  const lightIcons = solidBar
    ? scheme === 'dark'
    : isLight(headerInk(colors, scheme));
  const [settingsOpen, setSettingsOpen] = useState(false);

  return (
    <View
      style={[
        styles.root,
        { backgroundColor: scheme === 'dark' ? '#000' : '#fff' },
      ]}
    >
      <StatusBar
        // The status bar sits over the header: its icons follow the header's text.
        barStyle={lightIcons ? 'light-content' : 'dark-content'}
      />
      <ChatRoom onOpenSettings={() => setSettingsOpen(true)} />
      <Modal
        visible={settingsOpen}
        animationType="slide"
        presentationStyle="pageSheet"
        onRequestClose={() => setSettingsOpen(false)}
      >
        <SettingsScreen onClose={() => setSettingsOpen(false)} />
      </Modal>
    </View>
  );
}

const styles = StyleSheet.create({
  blank: { flex: 1, backgroundColor: '#000' },
  root: { flex: 1 },
});
