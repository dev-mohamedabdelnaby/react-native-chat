#import <RNChatViewSpec/RNChatViewSpec.h>

/// `clearChatCache()`: deletes `Library/Caches/nativechat` and empties the shared URL cache.
@interface RNChatCache : NSObject <NativeChatCacheSpec>
@end
