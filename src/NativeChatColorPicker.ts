import { TurboModuleRegistry, type TurboModule } from 'react-native';

export interface Spec extends TurboModule {
  /** Opens the platform's colour picker; resolves with the colour picked as `#RRGGBB`. */
  pick(initial: string, title: string, dark: boolean): Promise<string>;
}

// `get`, not `getEnforcing`: importing the package must not throw where the module is absent (Jest).
export default TurboModuleRegistry.get<Spec>('ChatColorPicker');
