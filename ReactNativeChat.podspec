require "json"

package = JSON.parse(File.read(File.join(__dir__, "package.json")))

Pod::Spec.new do |s|
  s.name         = "ReactNativeChat"
  s.version      = package["version"]
  s.summary      = package["description"]
  s.homepage     = package["homepage"]
  s.license      = package["license"]
  s.authors      = package["author"]

  s.platforms    = { :ios => "16.0" }
  s.swift_version = "5.0"
  s.source       = { :git => "https://github.com/dev-mohamedabdelnaby/react-native-chat.git", :tag => "v#{s.version}" }

  s.source_files = "ios/**/*.{h,m,mm,swift,cpp,metal}"
  s.private_header_files = "ios/**/*.h"
  s.exclude_files = "ios/Tests/**/*"

  # The dissolve shader. Under static linkage the pod's framework is not embedded in the app, so
  # its compiled default.metallib goes missing and the effect silently falls back to particles.
  # A resource bundle is copied into the app either way.
  s.resource_bundles = { "ReactNativeChat" => ["ios/**/*.metal"] }

  # Set before install_modules_dependencies, which merges its settings into it.
  s.pod_target_xcconfig = {
    "SWIFT_DEFAULT_ACTOR_ISOLATION" => "MainActor",
    "SWIFT_APPROACHABLE_CONCURRENCY" => "YES",
  }

  install_modules_dependencies(s)
end
