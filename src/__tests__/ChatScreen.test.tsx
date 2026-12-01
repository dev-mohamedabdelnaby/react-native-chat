import { render } from '@testing-library/react-native';
import { ChatScreen } from '../ChatScreen';
import type { ChatMessage } from '../messages';

const MESSAGES: ChatMessage[] = [
  { id: 'd', at: 1, kind: 'day', label: 'Today' },
  { id: 'a', at: 2, kind: 'text', mine: true, text: 'hi' },
];

it('serialises the thread into the one string prop codegen can carry', async () => {
  const { getByTestId } = await render(
    <ChatScreen testID="chat" style={{ flex: 1 }} messages={MESSAGES} />
  );
  expect(getByTestId('chat').props.messages).toBe(JSON.stringify(MESSAGES));
});

it('sends an empty array as an empty thread, not as no prop', async () => {
  const { getByTestId } = await render(
    <ChatScreen testID="chat" style={{ flex: 1 }} messages={[]} />
  );
  expect(getByTestId('chat').props.messages).toBe('[]');
});

it('passes the title through and leaves onBack unset when no handler is given', async () => {
  const { getByTestId } = await render(
    <ChatScreen
      testID="chat"
      style={{ flex: 1 }}
      messages={[]}
      title="Second Number"
    />
  );
  const props = getByTestId('chat').props;
  expect(props.title).toBe('Second Number');
  expect(props.onBack).toBeUndefined();
});
