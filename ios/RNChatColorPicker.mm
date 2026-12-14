#import "RNChatColorPicker.h"

#import <React/RCTUtils.h>
#import <UIKit/UIKit.h>

static UIColor *ColorFromHex(NSString *hex)
{
  unsigned int rgb = 0;
  [[NSScanner scannerWithString:[hex stringByReplacingOccurrencesOfString:@"#" withString:@""]] scanHexInt:&rgb];
  return [UIColor colorWithRed:((rgb >> 16) & 0xFF) / 255.0
                         green:((rgb >> 8) & 0xFF) / 255.0
                          blue:(rgb & 0xFF) / 255.0
                         alpha:1];
}

static NSString *HexFromColor(UIColor *color)
{
  // The picker works in Display P3; the app's colours are sRGB.
  CGColorSpaceRef srgb = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
  CGColorRef matched = CGColorCreateCopyByMatchingToColorSpace(srgb, kCGRenderingIntentDefault, color.CGColor, NULL);
  CGColorSpaceRelease(srgb);
  const CGFloat *c = CGColorGetComponents(matched);
  size_t n = CGColorGetNumberOfComponents(matched);
  auto channel = [&](size_t i) { return (int)lround(fmin(fmax(c[n >= 3 ? i : 0], 0), 1) * 255); };
  NSString *hex = [NSString stringWithFormat:@"#%02X%02X%02X", channel(0), channel(1), channel(2)];
  CGColorRelease(matched);
  return hex;
}

@interface RNChatColorPicker () <UIColorPickerViewControllerDelegate, UIAdaptivePresentationControllerDelegate>
@end

@implementation RNChatColorPicker {
  RCTPromiseResolveBlock _resolve;
}

RCT_EXPORT_MODULE(ChatColorPicker)

- (void)pick:(NSString *)initial
       title:(NSString *)title
        dark:(BOOL)dark
     resolve:(RCTPromiseResolveBlock)resolve
      reject:(RCTPromiseRejectBlock)reject
{
  dispatch_async(dispatch_get_main_queue(), ^{
    UIViewController *top = RCTPresentedViewController();
    if (top == nil || self->_resolve != nil) {
      resolve(initial);
      return;
    }
    UIColorPickerViewController *picker = [UIColorPickerViewController new];
    picker.supportsAlpha = NO;
    picker.selectedColor = ColorFromHex(initial);
    picker.title = title;
    picker.delegate = self;
    picker.overrideUserInterfaceStyle = dark ? UIUserInterfaceStyleDark : UIUserInterfaceStyleLight;
    picker.modalPresentationStyle = UIModalPresentationPageSheet;
    picker.sheetPresentationController.detents = @[
      UISheetPresentationControllerDetent.mediumDetent, UISheetPresentationControllerDetent.largeDetent
    ];
    // A swipe down closes it without `colorPickerViewControllerDidFinish`.
    picker.presentationController.delegate = self;
    self->_resolve = resolve;
    [top presentViewController:picker animated:YES completion:nil];
  });
}

- (void)finish:(UIColorPickerViewController *)picker
{
  RCTPromiseResolveBlock resolve = _resolve;
  _resolve = nil;
  if (resolve != nil) {
    resolve(HexFromColor(picker.selectedColor));
  }
}

- (void)colorPickerViewControllerDidFinish:(UIColorPickerViewController *)picker
{
  [self finish:picker];
}

- (void)presentationControllerDidDismiss:(UIPresentationController *)presentationController
{
  [self finish:(UIColorPickerViewController *)presentationController.presentedViewController];
}

- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:
    (const facebook::react::ObjCTurboModule::InitParams &)params
{
  return std::make_shared<facebook::react::NativeChatColorPickerSpecJSI>(params);
}

@end
