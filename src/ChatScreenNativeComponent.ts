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
  /** Multiplies the delete animation's duration, for watching it frame by frame. 1 is normal. */
  slowMotion?: CodegenTypes.WithDefault<CodegenTypes.Float, 1>;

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
  /** Reply, copy, save, edit, pin or forward was picked in the long-press menu. */
  onMenuAction?: CodegenTypes.DirectEventHandler<
    Readonly<{ messageId: string; action: string }>
  >;
  /** The dust animation has finished: the app should now drop these ids from `messages`.
   *  `messageIds` is a JSON array, since codegen carries only flat scalars. */
  onDelete?: CodegenTypes.DirectEventHandler<
    Readonly<{ messageIds: string; forEveryone: boolean }>
  >;
}

export default codegenNativeComponent<NativeProps>('ChatScreen');
