import Foundation
import SwiftUI
import UIKit

/// The chat screen in a `UIHostingController`. The props are observable state, so a prop change
/// updates the mounted screen. `RNChatScreen.mm` sets the props and forwards the events.
///
/// Ported from `LiquidGlassScreenHost` in @native-dev-kit/react-native-liquid-glass: the view
/// controller attachment, the window style stack and the colour conversion are the same problems
/// in both libraries, and the comments record why each of them is not the obvious thing.
@objc public final class ChatScreenHost: UIView {
  @objc public var onBack: (() -> Void)?
  @objc public var onLoadMore: (() -> Void)?
  @objc public var onOpenMedia: ((String) -> Void)?
  @objc public var onRetry: ((String) -> Void)?
  @objc public var onJumpTo: ((String) -> Void)?
  @objc public var onCardAction: ((String, String) -> Void)?
  @objc public var onReact: ((String, String) -> Void)?
  /// `messageIds` is a JSON array: codegen carries only flat scalars.
  @objc public var onDelete: ((String, Bool) -> Void)?
  @objc public var onMenuAction: ((String, String) -> Void)?

  private let model = ChatScreenModel()
  private lazy var controller = UIHostingController(rootView: ChatScreenRoot(model: model, host: self))

  /// The `messages` prop: a JSON array of rows. Codegen carries only flat scalars, so the thread
  /// travels as one string and is diffed here by `id`.
  @objc public var messagesJSON: String = "" {
    didSet {
      guard messagesJSON != oldValue else { return }
      model.messages = ChatMessage.parse(messagesJSON)
    }
  }

  /// The title shown in the chat header.
  @objc public var title: String {
    get { model.title }
    set { model.title = newValue }
  }

  /// The presence line under the title.
  @objc public var subtitle: String {
    get { model.subtitle }
    set { model.subtitle = newValue }
  }

  /// A URI for the header avatar; `''` falls back to the title's initials.
  @objc public var avatarUri: String {
    get { model.avatarUri }
    set { model.avatarUri = newValue }
  }

  /// Multiplies the delete animation's duration, for watching it frame by frame.
  @objc public var slowMotion: Double {
    get { model.slowMotion }
    set { model.slowMotion = min(max(newValue, 1), 20) }
  }

  /// `'system' | 'ltr' | 'rtl'`.
  @objc public var layoutDirection: String = "system" {
    didSet {
      model.direction = switch layoutDirection {
      case "ltr": LayoutDirection.leftToRight
      case "rtl": LayoutDirection.rightToLeft
      default: nil
      }
    }
  }

  /// `ids` goes over as a JSON array; codegen carries only flat scalars.
  func delete(_ ids: [String], forEveryone: Bool) {
    guard let data = try? JSONSerialization.data(withJSONObject: ids),
          let json = String(data: data, encoding: .utf8)
    else { return }
    onDelete?(json, forEveryone)
  }

  func menuAction(_ messageId: String, _ action: String) {
    onMenuAction?(messageId, action)
  }

  /// Routes what a bubble asks for to the JS event for it.
  func handle(_ action: ChatAction) {
    switch action {
    case .loadMore: onLoadMore?()
    case .back: onBack?()
    case let .openMedia(id): onOpenMedia?(id)
    case let .retry(id): onRetry?(id)
    case let .jumpTo(id): onJumpTo?(id)
    case let .card(messageId, actionId): onCardAction?(messageId, actionId)
    case let .react(messageId, emoji): onReact?(messageId, emoji)
    // Handled inside the SwiftUI tree; they never reach the host.
    case .longPress, .toggleSelected: break
    }
  }

  /// `'system' | 'light' | 'dark'`.
  @objc public var appearance: String = "system" {
    didSet {
      model.colorScheme = switch appearance {
      case "light": .light
      case "dark": .dark
      default: nil
      }
      applyAppearance()
    }
  }

  public override init(frame: CGRect) {
    super.init(frame: frame)
    controller.view.frame = bounds
    controller.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
    addSubview(controller.view)
  }

  @available(*, unavailable)
  required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

  // A child of the React view controller while on screen (and from mount, see
  // attachToViewController()), so the screen can present the attachment sheet, the camera, the
  // context menu and alerts. Added before the view enters the window when the view controller is
  // already reachable, so the controller gets its appear callbacks.
  public override func willMove(toWindow newWindow: UIWindow?) {
    super.willMove(toWindow: newWindow)
    guard newWindow !== window else { return }
    if newWindow == nil {
      if controller.parent != nil { controller.willMove(toParent: nil) }
    } else {
      addControllerToParent()
    }
  }

  public override func didMoveToWindow() {
    super.didMoveToWindow()
    // Leaving the window keeps the style request: a full-screen cover or a native-stack push
    // takes a screen out of the window while it is still mounted.
    guard let window else {
      if controller.parent != nil { controller.removeFromParent() }
      return
    }
    if styledWindow !== window {
      releaseWindowStyle()
      styledWindow = window
      applyAppearance()
    }
    // When this view itself was just added, its superview (and so the view controller) was not
    // reachable yet in willMove(toWindow:).
    addControllerToParent()
    if let parent = controller.parent { controller.didMove(toParent: parent) }
  }

  /// After each React mount (from `RNChatScreen.mm`): a child added only when native-stack puts
  /// the pushed screen in the window misses the safe area the push hands out first, so the header
  /// sits under the status bar until the push ends. Mounted before the push starts, it is a child
  /// in time.
  @objc public func attachToViewController() {
    if window == nil { addControllerToParent() }
  }

  /// Unmounted outside a window: the child added by `attachToViewController()` leaves its parent.
  @objc public func detachFromViewController() {
    guard window == nil, controller.parent != nil else { return }
    controller.willMove(toParent: nil)
    controller.removeFromParent()
  }

  private func addControllerToParent() {
    guard controller.parent == nil,
          let parent = sequence(first: self as UIResponder, next: { $0.next })
            .first(where: { $0 is UIViewController }) as? UIViewController
    else { return }
    parent.addChild(controller)
  }

  /// The window this screen asks a style of: the first window it entered, until it leaves the
  /// React tree or enters another window.
  private weak var styledWindow: UIWindow?

  // `preferredColorScheme` does not reach the window from a child hosting controller, so the host
  // sets the window's style itself; `'system'` leaves the window to the app.
  private func applyAppearance() {
    guard let styledWindow else { return }
    if let scheme = model.colorScheme {
      WindowStyle.claim(self, UIUserInterfaceStyle(scheme), in: styledWindow)
    } else {
      WindowStyle.release(self, in: styledWindow)
    }
  }

  /// The screen left the React tree (`RNChatScreen` left its superview or was torn down): its
  /// window style request ends.
  @objc public func releaseWindowStyle() {
    if let styledWindow { WindowStyle.release(self, in: styledWindow) }
    styledWindow = nil
  }

  /// `'#RRGGBBAA'` (a dynamic colour as in light mode), as the events send colours; `''` for none.
  @objc public static func rgba(_ color: UIColor?) -> String { rgba(color, in: .light) }

  /// `'#RRGGBBAA'` of the colour as in `style`; `''` for none.
  static func rgba(_ color: UIColor?, in style: UIUserInterfaceStyle) -> String {
    guard let color = color?.resolvedColor(with: UITraitCollection(userInterfaceStyle: style)) else { return "" }
    var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
    color.getRed(&r, green: &g, blue: &b, alpha: &a)
    return "#" + [r, g, b, a].map { String(format: "%02X", Int((min(max($0, 0), 1) * 255).rounded())) }.joined()
  }
}

/// The props, as SwiftUI state. `ObservableObject` rather than `@Observable`, which is iOS 17+
/// while this library's floor is 16.
final class ChatScreenModel: ObservableObject {
  @Published var messages: [ChatMessage] = []
  @Published var title = ""
  @Published var subtitle = ""
  @Published var avatarUri = ""
  @Published var colorScheme: ColorScheme?
  /// nil follows the system (and React Native's own direction above this view).
  @Published var direction: LayoutDirection?
  @Published var slowMotion: Double = 1
}

/// The window styles mounted screens ask for. The latest request wins; when no screen asks any
/// more, the window gets back the style it had before (an app's own `Appearance.setColorScheme`).
enum WindowStyle {
  private final class Requests {
    weak var window: UIWindow?
    let original: UIUserInterfaceStyle
    // shortcut: one saved scene style per window; two styled windows in one scene released out of
    // order can leave the scene styled. Save it per scene if an app needs that.
    let sceneOriginal: UIUserInterfaceStyle?
    var stack: [(host: ObjectIdentifier, style: UIUserInterfaceStyle)] = []

    init(_ window: UIWindow) {
      self.window = window
      original = window.overrideUserInterfaceStyle
      sceneOriginal = WindowStyle.sceneStyle(of: window)
    }
  }

  // React Native Screens answers the status bar style ('auto') from `UITraitCollection.current`,
  // which outside trait callbacks is the window scene's style, not the window's: the scene takes
  // the style too, or the status bar keeps the system's.
  private static func write(_ style: UIUserInterfaceStyle, scene sceneStyle: UIUserInterfaceStyle?, to window: UIWindow) {
    // Trait overrides are iOS 17+. On 16 only the window takes the style, so a screen that forces
    // an appearance can leave the status bar in the system's style under react-native-screens.
    if #available(iOS 17.0, *) {
      window.windowScene?.traitOverrides.userInterfaceStyleOverride = sceneStyle
    }
    window.overrideUserInterfaceStyle = style
  }

  /// The scene's overridden style, nil below iOS 17 or when nothing overrides it.
  fileprivate static func sceneStyle(of window: UIWindow) -> UIUserInterfaceStyle? {
    guard #available(iOS 17.0, *) else { return nil }
    return window.windowScene?.traitOverrides.userInterfaceStyleOverride
  }

  /// Weak windows: a window closed with screens still in it is dropped, not inherited by a new one.
  private static var all: [Requests] = []

  static func claim(_ host: AnyObject, _ style: UIUserInterfaceStyle, in window: UIWindow) {
    all.removeAll { $0.window == nil }
    let requests: Requests
    if let existing = all.first(where: { $0.window === window }) {
      requests = existing
    } else {
      requests = Requests(window)
      all.append(requests)
    }
    let id = ObjectIdentifier(host)
    // The same style again (every props update sets it) keeps this screen's place.
    if requests.stack.contains(where: { $0.host == id && $0.style == style }) { return }
    requests.stack.removeAll { $0.host == id }
    requests.stack.append((id, style))
    write(style, scene: style, to: window)
  }

  static func release(_ host: AnyObject, in window: UIWindow) {
    guard let requests = all.first(where: { $0.window === window }),
          requests.stack.contains(where: { $0.host == ObjectIdentifier(host) })
    else { return }
    requests.stack.removeAll { $0.host == ObjectIdentifier(host) }
    if let style = requests.stack.last?.style {
      write(style, scene: style, to: window)
    } else {
      write(requests.original, scene: requests.sceneOriginal, to: window)
    }
    if requests.stack.isEmpty { all.removeAll { $0 === requests } }
  }
}

@available(iOS 17.0, *)
extension UITraitOverrides {
  /// The overridden style, nil for none (setting nil removes it).
  var userInterfaceStyleOverride: UIUserInterfaceStyle? {
    get { contains(UITraitUserInterfaceStyle.self) ? userInterfaceStyle : nil }
    set {
      if let newValue { userInterfaceStyle = newValue } else { remove(UITraitUserInterfaceStyle.self) }
    }
  }
}
