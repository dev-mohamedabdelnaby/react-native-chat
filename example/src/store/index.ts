import AsyncStorage from '@react-native-async-storage/async-storage';
import { configureStore, createListenerMiddleware } from '@reduxjs/toolkit';
import {
  settingsActions,
  settingsReducer,
  type SettingsState,
} from './settingsSlice';

/** Bump when a saved shape can no longer be read as the current one; older saves are dropped. */
const STORAGE_KEY = 'chat-settings/v2';

const persistence = createListenerMiddleware();

export const store = configureStore({
  reducer: { settings: settingsReducer },
  middleware: (getDefault) => getDefault().prepend(persistence.middleware),
});

export type RootState = ReturnType<typeof store.getState>;
export type AppDispatch = typeof store.dispatch;

// Saves after the last of a burst of changes (tapping through swatches), not on each one.
persistence.startListening.withTypes<RootState, AppDispatch>()({
  predicate: (action, current, previous) =>
    current.settings !== previous.settings &&
    !settingsActions.hydrated.match(action),
  effect: async (_, api) => {
    api.cancelActiveListeners();
    await api.delay(300);
    const { settings } = api.getState();
    await AsyncStorage.setItem(STORAGE_KEY, JSON.stringify(settings)).catch(
      (error) => console.warn('Saving the chat settings failed', error)
    );
  },
});

/** Loads what was saved, if anything. A missing or unreadable save keeps the defaults. */
export async function restoreSettings(): Promise<void> {
  try {
    const saved = await AsyncStorage.getItem(STORAGE_KEY);
    if (!saved) return;
    const parsed: unknown = JSON.parse(saved);
    if (parsed && typeof parsed === 'object') {
      store.dispatch(
        settingsActions.hydrated(parsed as Partial<SettingsState>)
      );
    }
  } catch (error) {
    console.warn('Reading the chat settings failed; using the defaults', error);
  }
}
