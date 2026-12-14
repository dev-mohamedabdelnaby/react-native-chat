import type * as React from 'react';
import {
  codegenNativeCommands,
  codegenNativeComponent,
  type CodegenTypes,
  type ColorValue,
  type HostComponent,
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
  /** Draw the native composer under the thread. Off, the app draws its own input. */
  composer?: CodegenTypes.WithDefault<boolean, false>;
  placeholder?: CodegenTypes.WithDefault<string, 'Message'>;
  /** The other side is typing: a typing bubble at the end of the thread. */
  typing?: CodegenTypes.WithDefault<boolean, false>;
  /** The app handles calls (onCall is set); otherwise the call button says they are not available. */
  callEnabled?: CodegenTypes.WithDefault<boolean, false>;
  /** The app's options in the header's ⋯ menu. `icon` is an SF Symbol name. */
  headerMenu?: ReadonlyArray<
    Readonly<{
      id: string;
      title: string;
      icon?: string;
      destructive?: boolean;
    }>
  >;
  /** The first page is not in yet: placeholder bubbles. */
  loading?: CodegenTypes.WithDefault<boolean, false>;
  /** Older messages exist: placeholder bubbles above the oldest while they load. */
  hasMore?: CodegenTypes.WithDefault<boolean, false>;
  /** 'glass' (frosted on Android) or 'material'. */
  chatStyle?: CodegenTypes.WithDefault<string, 'glass'>;
  controlShape?: CodegenTypes.WithDefault<string, 'pill'>;
  /** Below 0 keeps the engine's default. */
  glowIntensity?: CodegenTypes.WithDefault<CodegenTypes.Float, -1>;
  glassOpaque?: CodegenTypes.WithDefault<boolean, false>;
  composerBlur?: CodegenTypes.WithDefault<boolean, true>;
  glassTint?: ColorValue;
  /** A built-in wallpaper: midnight, ocean, sunset, forest, graphite or rose. */
  wallpaper?: CodegenTypes.WithDefault<string, 'midnight'>;
  wallpaperColor?: ColorValue;
  outgoingBubbleColor?: ColorValue;
  incomingBubbleColor?: ColorValue;
  pinColor?: ColorValue;
  avatarColor?: ColorValue;
  outgoingTextColor?: ColorValue;
  incomingTextColor?: ColorValue;
  headerTextColor?: ColorValue;
  pinTextColor?: ColorValue;
  /** With 'material': the parts drawn as frosted glass anyway. */
  frostedParts?: ReadonlyArray<string>;
  /** 'photosAndVideos' or 'photos': what the attachment gallery lists. */
  galleryFilter?: CodegenTypes.WithDefault<string, 'photosAndVideos'>;
  /** 'multiple' or 'single': how many items the gallery picks at once. */
  gallerySelection?: CodegenTypes.WithDefault<string, 'multiple'>;

  onBack?: CodegenTypes.DirectEventHandler<null>;
  /** The header's avatar was tapped. */
  onAvatarPress?: CodegenTypes.DirectEventHandler<null>;
  onCall?: CodegenTypes.DirectEventHandler<null>;
  onHeaderAction?: CodegenTypes.DirectEventHandler<
    Readonly<{ actionId: string }>
  >;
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
  /** The composer sent a message. `message` is an `OutgoingMessage` as JSON. */
  onSend?: CodegenTypes.DirectEventHandler<Readonly<{ message: string }>>;
  /** The composer saved an edit to a message the user picked Edit on. */
  onEdit?: CodegenTypes.DirectEventHandler<
    Readonly<{ messageId: string; text: string }>
  >;
  /** The draft became non-empty (true), or emptied or was sent (false). */
  onTyping?: CodegenTypes.DirectEventHandler<Readonly<{ typing: boolean }>>;
}

type ChatScreenComponent = HostComponent<NativeProps>;

/** What JS can tell the mounted screen to do: the things that are the screen's, not the data's. */
interface NativeCommands {
  scrollToBottom: (
    viewRef: React.ComponentRef<ChatScreenComponent>,
    animated: boolean
  ) => void;
  /** Scrolls the message into view and flashes it; nothing if it is not loaded. */
  scrollToMessage: (
    viewRef: React.ComponentRef<ChatScreenComponent>,
    messageId: string
  ) => void;
  focusComposer: (viewRef: React.ComponentRef<ChatScreenComponent>) => void;
  dismissKeyboard: (viewRef: React.ComponentRef<ChatScreenComponent>) => void;
  /** Puts text in the composer's field, replacing what is there. */
  setDraft: (
    viewRef: React.ComponentRef<ChatScreenComponent>,
    text: string
  ) => void;
}

export const Commands = codegenNativeCommands<NativeCommands>({
  supportedCommands: [
    'scrollToBottom',
    'scrollToMessage',
    'focusComposer',
    'dismissKeyboard',
    'setDraft',
  ],
});

export default codegenNativeComponent<NativeProps>(
  'ChatScreen'
) as ChatScreenComponent;
