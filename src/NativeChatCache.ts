import { TurboModuleRegistry, type TurboModule } from 'react-native';

export interface Spec extends TurboModule {
  /** Deletes everything the chat screens saved on the device. */
  clear(): Promise<void>;
}

// `get`, not `getEnforcing`: importing the package must not throw where the module is absent (Jest).
export default TurboModuleRegistry.get<Spec>('ChatCache');
