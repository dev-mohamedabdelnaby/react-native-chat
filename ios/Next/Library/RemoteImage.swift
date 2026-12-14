import Observation
import SwiftUI
import UIKit

/// A photo in a message: a URI from JS, or a picture picked on this device that is still waiting
/// for its message to come back from JS.
@available(iOS 18, *)
struct MessageImage: Equatable {
    let url: URL?
    var local: UIImage? = nil
    /// Pixel size from JS, so the bubble has its shape before the picture loads.
    var size: CGSize? = nil

    /// The picture if it is already in memory, for menus, quotes and copying.
    var uiImage: UIImage? { local ?? url.flatMap(ImageLoader.shared.cached) }
}

/// Loads message photos: files from disk, remote ones through `URLCache.shared` (which
/// `clearChatCache()` empties), and keeps decoded pictures in memory while the app runs.
@available(iOS 18, *)
@Observable
final class ImageLoader {
    static let shared = ImageLoader()
    /// Sizes of loaded pictures. Observed, so a bubble that had to guess its shape re-lays out
    /// (and the list re-measures) when its photo arrives.
    private(set) var sizes: [URL: CGSize] = [:]
    @ObservationIgnored private let memory = NSCache<NSURL, UIImage>()
    @ObservationIgnored private var inFlight: [URL: Task<UIImage?, Never>] = [:]

    func cached(_ url: URL) -> UIImage? { memory.object(forKey: url as NSURL) }

    /// A picture this device just wrote to `url`, so its bubble shows it without reading it back.
    func remember(_ image: UIImage, for url: URL) {
        memory.setObject(image, forKey: url as NSURL)
        sizes[url] = image.size
    }

    func load(_ url: URL) async -> UIImage? {
        if let image = cached(url) { return image }
        if let task = inFlight[url] { return await task.value }
        let task = Task<UIImage?, Never>.detached(priority: .userInitiated) {
            let data: Data?
            if url.isFileURL {
                data = try? Data(contentsOf: url)
            } else {
                let request = URLRequest(url: url, cachePolicy: .returnCacheDataElseLoad)
                data = try? await URLSession.shared.data(for: request).0
            }
            return data.flatMap(UIImage.init(data:))?.preparingForDisplay()
        }
        inFlight[url] = task
        let image = await task.value
        inFlight[url] = nil
        if let image { remember(image, for: url) }
        return image
    }
}

/// A message photo, filled into its frame. Grey while loading; a retry button when it failed.
@available(iOS 18, *)
struct MessageImageView: View {
    let image: MessageImage
    @State private var loaded: UIImage?
    @State private var failed = false
    @State private var attempt = 0

    var body: some View {
        Group {
            if let picture = image.local ?? loaded {
                Image(uiImage: picture).resizable().scaledToFill()
            } else if failed {
                Button("Retry", systemImage: "arrow.clockwise") {
                    failed = false
                    attempt += 1
                }
                .labelStyle(.iconOnly)
                .font(.title3.weight(.semibold))
                .foregroundStyle(.white)
                .padding(12)
                .background(.black.opacity(0.45), in: .circle)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color.gray.opacity(0.25))
            } else {
                Color.gray.opacity(0.25)
            }
        }
        .task(id: TaskKey(url: image.url, attempt: attempt)) {
            guard image.local == nil, let url = image.url else { return }
            loaded = ImageLoader.shared.cached(url)
            guard loaded == nil else { return }
            loaded = await ImageLoader.shared.load(url)
            failed = loaded == nil && !Task.isCancelled
        }
    }

    private struct TaskKey: Equatable {
        let url: URL?
        let attempt: Int
    }
}
