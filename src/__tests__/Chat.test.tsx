import { act, render } from '@testing-library/react-native';
import { createRef } from 'react';
import { Chat, type ChatHandle } from '../Chat';
import type { ChatBackend } from '../backend';
import { createMockBackend } from '../mockBackend';
import type { ChatMessage } from '../messages';

const hello: ChatMessage = {
  id: 'h',
  at: 1,
  kind: 'text',
  mine: false,
  text: 'hello',
};
const thread = (chat: { props: Record<string, any> }) =>
  (JSON.parse(chat.props.messages) as ChatMessage[]).filter(
    (m) => m.kind !== 'day'
  );

beforeEach(() => jest.useFakeTimers());
afterEach(() => jest.useRealTimers());

async function mount(backend: ChatBackend) {
  const ref = createRef<ChatHandle>();
  const screen = await render(
    <Chat ref={ref} testID="chat" style={{ flex: 1 }} backend={backend} />
  );
  await act(async () => {
    await jest.runOnlyPendingTimersAsync();
  });
  return { ref, chat: () => screen.getByTestId('chat') };
}

it('loads the thread and turns the composer on', async () => {
  const { chat } = await mount(
    createMockBackend({ messages: [hello], latency: 10 })
  );
  expect(thread(chat()).map((m) => m.id)).toEqual(['h']);
  expect(chat().props.composer).toBe(true);
});

it('shows a send at once, then the stored row, then the pushed answer', async () => {
  const { chat } = await mount(
    createMockBackend({ messages: [hello], latency: 10 })
  );
  await act(async () => {
    chat().props.onSend({
      nativeEvent: { message: JSON.stringify({ text: 'yo', attachments: [] }) },
    });
  });
  expect(thread(chat()).at(-1)).toMatchObject({
    text: 'yo',
    receipt: 'sending',
  });
  await act(async () => {
    await jest.advanceTimersByTimeAsync(10);
  });
  expect(thread(chat()).at(-1)).toMatchObject({
    id: 'mock-0',
    receipt: 'delivered',
  });
  await act(async () => {
    await jest.advanceTimersByTimeAsync(40);
  });
  expect(thread(chat()).at(-1)).toMatchObject({
    mine: false,
    text: 'You said: yo',
  });
  expect(thread(chat()).find((m) => m.id === 'mock-0')).toMatchObject({
    receipt: 'read',
  });
});

it('marks a refused send failed, and retries it', async () => {
  const backend = createMockBackend({
    messages: [hello],
    latency: 10,
    reply: null,
  });
  const send = backend.send;
  let refuse = true;
  backend.send = (m) =>
    refuse ? Promise.reject(new Error('offline')) : send(m);
  const onError = jest.fn();
  const ref = createRef<ChatHandle>();
  const screen = await render(
    <Chat
      ref={ref}
      testID="chat"
      style={{ flex: 1 }}
      backend={backend}
      onError={onError}
    />
  );
  await act(async () => {
    await jest.runOnlyPendingTimersAsync();
  });
  await act(async () => {
    await ref.current!.send('yo');
  });
  const failed = thread(screen.getByTestId('chat')).at(-1)!;
  expect(failed).toMatchObject({ receipt: 'failed' });
  expect(onError).toHaveBeenCalledWith(expect.any(Error), 'send');
  refuse = false;
  await act(async () => {
    screen
      .getByTestId('chat')
      .props.onRetry({ nativeEvent: { messageId: failed.id } });
    await jest.advanceTimersByTimeAsync(10);
  });
  expect(thread(screen.getByTestId('chat')).at(-1)).toMatchObject({
    receipt: 'delivered',
  });
});

it('takes back a pin the backend refuses', async () => {
  const backend = createMockBackend({ messages: [hello], latency: 10 });
  backend.setPinned = () =>
    new Promise((_, reject) => setTimeout(() => reject(new Error('no')), 10));
  const { chat } = await mount(backend);
  await act(async () => {
    chat().props.onMenuAction({
      nativeEvent: { messageId: 'h', action: 'pin' },
    });
  });
  expect(thread(chat())[0]).toMatchObject({ pinned: true });
  await act(async () => {
    await jest.runOnlyPendingTimersAsync();
  });
  expect(thread(chat())[0]).toEqual(hello);
});

it('receive and remove change the thread from the ref', async () => {
  const { ref, chat } = await mount(
    createMockBackend({ messages: [hello], latency: 10 })
  );
  await act(async () => {
    ref.current!.receive({ ...hello, id: 'x', text: 'pushed' });
  });
  expect(thread(chat()).map((m) => m.id)).toEqual(['h', 'x']);
  await act(async () => {
    ref.current!.remove(['h']);
  });
  expect(ref.current!.getMessages().map((m) => m.id)).toEqual(['x']);
});

it('loads once, though each render passes a new backend object', async () => {
  const mock = createMockBackend({ messages: [hello], latency: 10 });
  const load = jest.fn(mock.load);
  const screen = await render(
    <Chat testID="chat" style={{ flex: 1 }} backend={{ ...mock, load }} />
  );
  await act(async () => {
    await jest.advanceTimersByTimeAsync(100);
  });
  await screen.rerender(
    <Chat testID="chat" style={{ flex: 1 }} backend={{ ...mock, load }} />
  );
  await act(async () => {
    await jest.advanceTimersByTimeAsync(100);
  });
  expect(load).toHaveBeenCalledTimes(1);
  expect(thread(screen.getByTestId('chat')).map((m) => m.id)).toEqual(['h']);
});

it('stops loading when the first load fails', async () => {
  const backend = createMockBackend({ latency: 10 });
  backend.load = () => Promise.reject(new Error('offline'));
  const onError = jest.fn();
  const screen = await render(
    <Chat
      testID="chat"
      style={{ flex: 1 }}
      backend={backend}
      onError={onError}
    />
  );
  await act(async () => {
    await jest.runOnlyPendingTimersAsync();
  });
  expect(screen.getByTestId('chat').props.loading).toBe(false);
  expect(onError).toHaveBeenCalledWith(expect.any(Error), 'load');
});
