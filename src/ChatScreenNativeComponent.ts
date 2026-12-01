import {
  codegenNativeComponent,
  type CodegenTypes,
  type ViewProps,
} from 'react-native';

export interface NativeProps extends ViewProps {
  /** The thread as JSON. Codegen carries only flat scalars, so the array travels as one string
   *  and is diffed natively by `id`. */
  messages?: CodegenTypes.WithDefault<string, ''>;
  title?: CodegenTypes.WithDefault<string, ''>;
  appearance?: CodegenTypes.WithDefault<string, 'system'>;

  onBack?: CodegenTypes.DirectEventHandler<null>;
}

export default codegenNativeComponent<NativeProps>('ChatScreen');
