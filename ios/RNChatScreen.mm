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
    _host.onBack = ^{
      RNChatScreen *strongSelf = weakSelf;
      if (strongSelf && strongSelf->_eventEmitter) {
        std::static_pointer_cast<const ChatScreenEventEmitter>(strongSelf->_eventEmitter)
            ->onBack(ChatScreenEventEmitter::OnBack{});
      }
    };
    [self addSubview:_host];
  }
  return self;
}

- (void)updateProps:(Props::Shared const &)props oldProps:(Props::Shared const &)oldProps
{
  const auto &p = *std::static_pointer_cast<ChatScreenProps const>(props);

  _host.messagesJSON = RNChatScreenString(p.messages);
  _host.title = RNChatScreenString(p.title);
  _host.appearance = RNChatScreenString(p.appearance);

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
