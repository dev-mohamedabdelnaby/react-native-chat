#import "RNChatCache.h"

@implementation RNChatCache

RCT_EXPORT_MODULE(ChatCache)

- (void)clear:(RCTPromiseResolveBlock)resolve reject:(RCTPromiseRejectBlock)reject
{
  // File deletion off the JS thread; a big voice-note cache takes a moment.
  dispatch_async(dispatch_get_global_queue(QOS_CLASS_UTILITY, 0), ^{
    NSURL *caches = [NSFileManager.defaultManager URLsForDirectory:NSCachesDirectory
                                                         inDomains:NSUserDomainMask].firstObject;
    NSURL *folder = [caches URLByAppendingPathComponent:@"nativechat" isDirectory:YES];
    NSError *error = nil;
    if ([NSFileManager.defaultManager fileExistsAtPath:folder.path] &&
        ![NSFileManager.defaultManager removeItemAtURL:folder error:&error]) {
      reject(@"E_CLEAR_CACHE", error.localizedDescription, error);
      return;
    }
    // The bubbles' images come through AsyncImage, which keeps them in the shared URL cache. It
    // is the app's too, so this also empties the app's HTTP cache: right for a sign-out.
    [NSURLCache.sharedURLCache removeAllCachedResponses];
    resolve(nil);
  });
}

- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:
    (const facebook::react::ObjCTurboModule::InitParams &)params
{
  return std::make_shared<facebook::react::NativeChatCacheSpecJSI>(params);
}

@end
