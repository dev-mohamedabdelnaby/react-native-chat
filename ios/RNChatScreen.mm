#import "RNChatScreen.h"

#import <React/RCTMountingTransactionObserving.h>

#import <react/renderer/components/RNChatViewSpec/ComponentDescriptors.h>
#import <react/renderer/components/RNChatViewSpec/EventEmitters.h>
#import <react/renderer/components/RNChatViewSpec/Props.h>

#if __has_include(<ReactNativeChat/ReactNativeChat-Swift.h>)
#import <ReactNativeChat/ReactNativeChat-Swift.h>
#else
#import "ReactNativeChat-Swift.h"
#endif

using namespace facebook::react;

static NSString *RNChatScreenString(const std::string &value)
{
  return [NSString stringWithUTF8String:value.c_str()];
}

@interface RNChatScreen () <RCTMountingTransactionObserving>
@end

@implementation RNChatScreen {
  ChatScreenHost *_host;
}

+ (ComponentDescriptorProvider)componentDescriptorProvider
{
  return concreteComponentDescriptorProvider<ChatScreenComponentDescriptor>();
}

// A recycled view would show the previous thread's native state (scroll position, open sheets,
// a half-written draft).
+ (BOOL)shouldBeRecycled
{
  return NO;
}

- (instancetype)initWithFrame:(CGRect)frame
{
  if (self = [super initWithFrame:frame]) {
    static const auto defaultProps = std::make_shared<const ChatScreenProps>();
    _props = defaultProps;

    _host = [[ChatScreenHost alloc] initWithFrame:self.bounds];
    _host.autoresizingMask = UIViewAutoresizingFlexibleWidth | UIViewAutoresizingFlexibleHeight;
    __weak RNChatScreen *weakSelf = self;

    // Each handler resolves the emitter at call time: the view is created before React attaches
    // one, and a torn-down view must not emit.
#define RNChatScreenEmitter(VAR)                                                              \
  RNChatScreen *strongSelf = weakSelf;                                                        \
  if (!strongSelf || !strongSelf->_eventEmitter) return;                                      \
  const auto VAR = std::static_pointer_cast<const ChatScreenEventEmitter>(strongSelf->_eventEmitter);

    _host.onBack = ^{
      RNChatScreenEmitter(emitter)
      emitter->onBack(ChatScreenEventEmitter::OnBack{});
    };
    _host.onLoadMore = ^{
      RNChatScreenEmitter(emitter)
      emitter->onLoadMore(ChatScreenEventEmitter::OnLoadMore{});
    };
    _host.onOpenMedia = ^(NSString *messageId) {
      RNChatScreenEmitter(emitter)
      emitter->onOpenMedia({.messageId = messageId.UTF8String});
    };
    _host.onRetry = ^(NSString *messageId) {
      RNChatScreenEmitter(emitter)
      emitter->onRetry({.messageId = messageId.UTF8String});
    };
    _host.onJumpTo = ^(NSString *messageId) {
      RNChatScreenEmitter(emitter)
      emitter->onJumpTo({.messageId = messageId.UTF8String});
    };
    _host.onCardAction = ^(NSString *messageId, NSString *actionId) {
      RNChatScreenEmitter(emitter)
      emitter->onCardAction({.messageId = messageId.UTF8String, .actionId = actionId.UTF8String});
    };
    _host.onReact = ^(NSString *messageId, NSString *emoji) {
      RNChatScreenEmitter(emitter)
      emitter->onReact({.messageId = messageId.UTF8String, .emoji = emoji.UTF8String});
    };
    _host.onMenuAction = ^(NSString *messageId, NSString *action) {
      RNChatScreenEmitter(emitter)
      emitter->onMenuAction({.messageId = messageId.UTF8String, .action = action.UTF8String});
    };
    _host.onDelete = ^(NSString *messageIds, BOOL forEveryone) {
      RNChatScreenEmitter(emitter)
      emitter->onDelete({.messageIds = messageIds.UTF8String, .forEveryone = (bool)forEveryone});
    };
#undef RNChatScreenEmitter
    [self addSubview:_host];
  }
  return self;
}

- (void)updateProps:(Props::Shared const &)props oldProps:(Props::Shared const &)oldProps
{
  const auto &p = *std::static_pointer_cast<ChatScreenProps const>(props);

  _host.messagesJSON = RNChatScreenString(p.messages);
  _host.title = RNChatScreenString(p.title);
  _host.subtitle = RNChatScreenString(p.subtitle);
  _host.avatarUri = RNChatScreenString(p.avatar);
  _host.appearance = RNChatScreenString(p.appearance);
  _host.layoutDirection = RNChatScreenString(p.layoutDirection);
  _host.slowMotion = p.slowMotion;

  [super updateProps:props oldProps:oldProps];
}

// The window style is the screen's while it is in the React tree, not only while it is in the
// window: unmounting removes this view from its superview, then invalidates it (no recycling).
- (void)willMoveToSuperview:(UIView *)newSuperview
{
  [super willMoveToSuperview:newSuperview];
  if (!newSuperview) {
    [_host releaseWindowStyle];
    [_host detachFromViewController];
  }
}

// Every transaction: native-stack pushes a screen asynchronously after the transaction that
// mounted it, so the hosting controller becomes a child of the screen's view controller first.
- (void)mountingTransactionDidMount:(const MountingTransaction &)transaction
               withSurfaceTelemetry:(const SurfaceTelemetry &)surfaceTelemetry
{
  [_host attachToViewController];
}

- (void)invalidate
{
  [_host releaseWindowStyle];
  [super invalidate];
}

@end
