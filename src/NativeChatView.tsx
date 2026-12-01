import type { ColorValue, ViewProps } from 'react-native';

type Props = ViewProps & {
  color?: ColorValue;
};

export function NativeChatView(_props: Props): never {
  throw new Error(
    "'@labayh-healthcare/native-chat' is only supported on native platforms."
  );
}
