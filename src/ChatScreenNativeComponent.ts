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
  /** The presence line under the title: "online", "last seen recently", "typing…". */
  subtitle?: CodegenTypes.WithDefault<string, ''>;
  /** A URI for the header avatar; '' falls back to the title's initials. */
  avatar?: CodegenTypes.WithDefault<string, ''>;
  appearance?: CodegenTypes.WithDefault<string, 'system'>;
  layoutDirection?: CodegenTypes.WithDefault<string, 'system'>;

  onBack?: CodegenTypes.DirectEventHandler<null>;
  /** The top of the loaded window came into view: the app should prepend older messages. */
  onLoadMore?: CodegenTypes.DirectEventHandler<null>;
  onOpenMedia?: CodegenTypes.DirectEventHandler<
    Readonly<{ messageId: string }>
  >;
  onRetry?: CodegenTypes.DirectEventHandler<Readonly<{ messageId: string }>>;
  onJumpTo?: CodegenTypes.DirectEventHandler<Readonly<{ messageId: string }>>;
  onCardAction?: CodegenTypes.DirectEventHandler<
    Readonly<{ messageId: string; actionId: string }>
  >;
  onReact?: CodegenTypes.DirectEventHandler<
    Readonly<{ messageId: string; emoji: string }>
  >;
}

export default codegenNativeComponent<NativeProps>('ChatScreen');
