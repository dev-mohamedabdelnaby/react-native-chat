import Foundation

/// The showcase looked strings up in the language picked in its own settings. Inside an app the
/// system language applies, so this is `String(localized:)`.
@available(iOS 18, *)
func localized(_ resource: LocalizedStringResource) -> String {
    String(localized: resource)
}
