#import "RNChatScreen.h"

#import <React/RCTConversions.h>

#import <react/renderer/components/RNChatViewSpec/ComponentDescriptors.h>
#import <react/renderer/components/RNChatViewSpec/Props.h>
#import <react/renderer/components/RNChatViewSpec/RCTComponentViewHelpers.h>

using namespace facebook::react;

@implementation RNChatScreen {
  UIView * _view;
}

+ (ComponentDescriptorProvider)componentDescriptorProvider
{
  return concreteComponentDescriptorProvider<ChatScreenComponentDescriptor>();
}

- (instancetype)initWithFrame:(CGRect)frame
{
  if (self = [super initWithFrame:frame]) {
    static const auto defaultProps = std::make_shared<const ChatScreenProps>();
    _props = defaultProps;

    _view = [[UIView alloc] init];

    self.contentView = _view;
  }

  return self;
}

- (void)updateProps:(Props::Shared const &)props oldProps:(Props::Shared const &)oldProps
{
  const auto &oldViewProps = *std::static_pointer_cast<ChatScreenProps const>(_props);
  const auto &newViewProps = *std::static_pointer_cast<ChatScreenProps const>(props);

  if (oldViewProps.color != newViewProps.color) {
    [_view setBackgroundColor: RCTUIColorFromSharedColor(newViewProps.color)];
  }

  [super updateProps:props oldProps:oldProps];
}

@end
