import AVKit
import Photos
import SwiftUI

/// Full-screen pager shown before sending: swipe between gallery items, toggle the
/// selection (in multi-select mode) and send.
///
/// Opens and closes with a shared-element ("hero") transition: the photo grows out of
/// its grid tile and shrinks back into the tile of whichever item is visible on close.
/// Present it without animation and on a clear background; it animates itself.
@available(iOS 18, *)
struct MediaPreview: View {
    let library: PhotoLibrary
    let initialID: String
    /// The tile's thumbnail, shown while the photo grows out of the tile.
    let initialThumbnail: UIImage?
    let allowsMultipleSelection: Bool
    @Binding var selection: [String]
    let maxSelection: Int
    let isSending: Bool
    /// Frame (window coordinates) of an item's grid tile, if it's on screen.
    var sourceFrame: (String) -> CGRect? = { _ in nil }
    /// Called with the asset IDs to send, in order.
    var onSend: ([String]) -> Void
    /// Called once the closing animation has finished; dismiss without animation.
    var onClose: () -> Void

    private enum Phase {
        case opening, open, closing
    }

    @State private var currentID: String?
    @State private var phase = Phase.opening
    /// Drives the hero: `false` at the tile, `true` full screen.
    @State private var isExpanded = false
    /// Images for the hero, keyed by asset ID.
    @State private var heroImages: [String: UIImage] = [:]

    private var visibleID: String { currentID ?? initialID }

    /// What "Send" sends: the selection when there is one, otherwise the visible item.
    private var idsToSend: [String] {
        allowsMultipleSelection && !selection.isEmpty ? selection : [visibleID]
    }

    var body: some View {
        ZStack {
            Color.black
                .opacity(isExpanded ? 1 : 0)
                .ignoresSafeArea()

            pager
                // The pager takes over once the hero has landed.
                .opacity(phase == .open ? 1 : 0)
                .allowsHitTesting(phase == .open)

            heroLayer
        }
        .overlay(alignment: .top) {
            topBar.opacity(isExpanded ? 1 : 0)
        }
        .overlay(alignment: .bottom) {
            sendButton.opacity(isExpanded ? 1 : 0)
        }
        .onAppear(perform: open)
        .task(id: visibleID) { await loadHeroImage(for: visibleID) }
        .sensoryFeedback(.selection, trigger: selection)
        .preferredColorScheme(.dark)
        .statusBarHidden(isExpanded)
    }

    private var pager: some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: 0) {
                ForEach(library.assets, id: \.localIdentifier) { asset in
                    PreviewPage(asset: asset, library: library, isVisible: asset.localIdentifier == visibleID)
                        .containerRelativeFrame([.horizontal, .vertical])
                        .id(asset.localIdentifier)
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $currentID)
        .scrollIndicators(.hidden)
        .ignoresSafeArea()
    }

    // MARK: - Hero transition

    /// The image flying between the grid tile and full screen.
    private var heroLayer: some View {
        GeometryReader { proxy in
            let id = phase == .closing ? visibleID : initialID
            if phase != .open,
               let image = heroImages[id] ?? (id == initialID ? initialThumbnail : nil),
               let asset = library.asset(with: id) {
                let full = Self.fittedRect(
                    aspectRatio: CGFloat(asset.pixelWidth) / max(CGFloat(asset.pixelHeight), 1),
                    in: CGRect(origin: .zero, size: proxy.size)
                )
                // A full-screen cover starts at the window origin, so window
                // coordinates are this view's coordinates. If the tile isn't on
                // screen, the hero simply fades in place.
                let tile = sourceFrame(id)
                let rect = isExpanded ? full : (tile ?? full)

                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(width: rect.width, height: rect.height)
                    .clipShape(.rect(cornerRadius: isExpanded ? 0 : 4))
                    .position(x: rect.midX, y: rect.midY)
                    .opacity(tile == nil && !isExpanded ? 0 : 1)
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
        // Window coordinates are physical; don't let RTL mirror the position.
        .environment(\.layoutDirection, .leftToRight)
    }

    private func open() {
        currentID = initialID
        if let initialThumbnail, heroImages[initialID] == nil {
            heroImages[initialID] = initialThumbnail
        }
        withAnimation(.spring(duration: 0.4, bounce: 0.12)) {
            isExpanded = true
        } completion: {
            phase = .open
        }
    }

    private func close() {
        guard phase == .open else { return }
        phase = .closing
        withAnimation(.spring(duration: 0.34, bounce: 0)) {
            isExpanded = false
        } completion: {
            onClose()
        }
    }

    /// Loads a screen-sized image of the visible item so closing can shrink it back.
    private func loadHeroImage(for id: String) async {
        guard heroImages[id] == nil || id == initialID, let asset = library.asset(with: id) else { return }
        if let image = await library.image(for: asset, targetSize: CGSize(width: 900, height: 900)) {
            heroImages[id] = image
        }
    }

    /// The largest rect with `aspectRatio` (width / height) that fits in `bounds`, centered.
    private static func fittedRect(aspectRatio: CGFloat, in bounds: CGRect) -> CGRect {
        guard aspectRatio > 0, bounds.width > 0, bounds.height > 0 else { return bounds }
        var size = CGSize(width: bounds.width, height: bounds.width / aspectRatio)
        if size.height > bounds.height {
            size = CGSize(width: bounds.height * aspectRatio, height: bounds.height)
        }
        return CGRect(
            x: bounds.midX - size.width / 2,
            y: bounds.midY - size.height / 2,
            width: size.width,
            height: size.height
        )
    }

    private var topBar: some View {
        HStack {
            Button("Close", systemImage: "xmark", action: close)
                .labelStyle(.iconOnly)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: 44, height: 44)
                .chatGlass(interactive: true, in: .circle)

            Spacer()

            if allowsMultipleSelection {
                let number = selection.firstIndex(of: visibleID).map { $0 + 1 }
                Button {
                    toggle(visibleID)
                } label: {
                    SelectionCircle(number: number, size: 30)
                        .frame(width: 44, height: 44)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(number == nil ? "Select" : "Deselect")
            }
        }
        .padding(.horizontal, 16)
        .animation(.snappy(duration: 0.2), value: selection)
    }

    /// Adds the selection (or the visible item) to the composer.
    private var sendButton: some View {
        HStack {
            Spacer()

            Button {
                onSend(idsToSend)
            } label: {
                ZStack {
                    if isSending {
                        ProgressView().tint(.white)
                    } else {
                        Image(systemName: "checkmark")
                            .font(.system(size: 20, weight: .bold))
                    }
                }
                .foregroundStyle(.white)
                .frame(width: 48, height: 48)
                .background(
                    LinearGradient(
                        colors: [Color(red: 0.68, green: 0.45, blue: 1), Color(red: 0.47, green: 0.22, blue: 0.96)],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    in: .circle
                )
                // How many items will be sent, when more than one.
                .overlay(alignment: .topTrailing) {
                    if idsToSend.count > 1 && !isSending {
                        Text("\(idsToSend.count)")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(.purple)
                            .frame(minWidth: 20, minHeight: 20)
                            .background(.white, in: .capsule)
                            .offset(x: 6, y: -6)
                    }
                }
            }
            .buttonStyle(PressableButtonStyle())
            .disabled(isSending)
            .accessibilityLabel(idsToSend.count > 1 ? "Add \(idsToSend.count) Items" : "Add 1 Item")
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
        .animation(.snappy(duration: 0.2), value: idsToSend.count)
    }

    private func toggle(_ id: String) {
        if let index = selection.firstIndex(of: id) {
            selection.remove(at: index)
        } else if selection.count < maxSelection {
            selection.append(id)
        }
    }
}

/// One page of the preview: a zoomable photo or a video player.
@available(iOS 18, *)
private struct PreviewPage: View {
    let asset: PHAsset
    let library: PhotoLibrary
    let isVisible: Bool

    @State private var image: UIImage?
    @State private var player: AVPlayer?

    var body: some View {
        ZStack {
            if asset.isVideo {
                if let player {
                    VideoPlayer(player: player)
                } else {
                    ProgressView()
                }
            } else if let image {
                ZoomableImage(image: image)
            } else {
                ProgressView()
            }
        }
        .task(id: asset.localIdentifier) {
            if asset.isVideo {
                if let item = await library.playerItem(for: asset) {
                    player = AVPlayer(playerItem: item)
                }
            } else {
                image = await library.image(
                    for: asset,
                    targetSize: CGSize(width: 1600, height: 1600),
                    contentMode: .aspectFit
                )
            }
        }
        // Stop a video when swiping away from it.
        .onChange(of: isVisible) { _, isVisible in
            if !isVisible { player?.pause() }
        }
        .onDisappear { player?.pause() }
    }
}

/// Image that can be pinch-zoomed, panned while zoomed, and double-tapped to toggle zoom.
@available(iOS 18, *)
struct ZoomableImage: View {
    let image: UIImage
    /// Lets the container disable its own gestures while the image is zoomed.
    var onZoomChange: (Bool) -> Void = { _ in }

    @State private var scale: CGFloat = 1
    @State private var baseScale: CGFloat = 1
    @State private var offset: CGSize = .zero
    @State private var baseOffset: CGSize = .zero

    private let maxScale: CGFloat = 4

    var body: some View {
        Image(uiImage: image)
            .resizable()
            .scaledToFit()
            .scaleEffect(scale)
            .offset(offset)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(.rect)
            .gesture(
                MagnifyGesture()
                    .onChanged { value in
                        scale = min(maxScale, max(1, baseScale * value.magnification))
                    }
                    .onEnded { _ in
                        baseScale = scale
                        if scale <= 1 { resetZoom() }
                    }
            )
            // Panning only while zoomed, so the pager can still be swiped at 1x.
            .simultaneousGesture(
                DragGesture()
                    .onChanged { value in
                        guard scale > 1 else { return }
                        offset = CGSize(
                            width: baseOffset.width + value.translation.width,
                            height: baseOffset.height + value.translation.height
                        )
                    }
                    .onEnded { _ in baseOffset = offset },
                isEnabled: scale > 1
            )
            .onTapGesture(count: 2) {
                withAnimation(.spring(duration: 0.3)) {
                    if scale > 1 {
                        resetZoom()
                    } else {
                        scale = 2.5
                        baseScale = 2.5
                    }
                }
            }
            .onChange(of: scale > 1) { _, isZoomed in onZoomChange(isZoomed) }
            .accessibilityAddTraits(.isImage)
    }

    private func resetZoom() {
        withAnimation(.spring(duration: 0.3)) {
            scale = 1
            baseScale = 1
            offset = .zero
            baseOffset = .zero
        }
    }
}

/// A message photo in the viewer: a spinner until it is in memory, then zoomable.
@available(iOS 18, *)
private struct LoadedZoomableImage: View {
    let image: MessageImage
    var onZoomChange: (Bool) -> Void
    @State private var loaded: UIImage?

    var body: some View {
        if let picture = image.uiImage ?? loaded {
            ZoomableImage(image: picture, onZoomChange: onZoomChange)
        } else {
            ProgressView()
                .tint(.white)
                .task {
                    if let url = image.url { loaded = await ImageLoader.shared.load(url) }
                }
        }
    }
}

/// Full-screen viewer for a photo in the chat: pinch to zoom, swipe down to close.
@available(iOS 18, *)
struct ChatImageViewer: View {
    let message: Message
    /// The photo that was tapped; swipe sideways for the rest of the album.
    var startIndex = 0

    @Environment(\.dismiss) private var dismiss
    @State private var index: Int?
    @State private var dragOffset: CGFloat = 0
    @State private var isZoomed = false

    /// How far a downward swipe has to go before it closes the viewer.
    private let dismissDistance: CGFloat = 120

    var body: some View {
        ZStack {
            Color.black
                .opacity(1 - min(1, abs(dragOffset) / 400))
                .ignoresSafeArea()

            ScrollView(.horizontal) {
                LazyHStack(spacing: 0) {
                    ForEach(message.images.indices, id: \.self) { index in
                        LoadedZoomableImage(image: message.images[index]) { isZoomed = $0 }
                            .containerRelativeFrame([.horizontal, .vertical])
                            .id(index)
                    }
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.paging)
            .scrollPosition(id: $index)
            .scrollIndicators(.hidden)
            .scrollDisabled(isZoomed || message.images.count < 2)
            .offset(y: dragOffset)
            .ignoresSafeArea()
        }
        .onAppear { index = startIndex }
        .overlay(alignment: .top) { topBar.opacity(dragOffset == 0 ? 1 : 0) }
        .overlay(alignment: .bottom) { caption.opacity(dragOffset == 0 ? 1 : 0) }
        .simultaneousGesture(
            DragGesture(minimumDistance: 20)
                .onChanged { value in
                    // Only vertical swipes dismiss; horizontal drags are left to the image.
                    guard abs(value.translation.height) > abs(value.translation.width) else { return }
                    dragOffset = value.translation.height
                }
                .onEnded { value in
                    if abs(value.translation.height) > dismissDistance {
                        dismiss()
                    } else {
                        withAnimation(.spring(duration: 0.3)) { dragOffset = 0 }
                    }
                },
            isEnabled: !isZoomed
        )
        .preferredColorScheme(.dark)
        .statusBarHidden()
    }

    private var topBar: some View {
        HStack {
            Button("Close", systemImage: "xmark") { dismiss() }
                .labelStyle(.iconOnly)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: 44, height: 44)
                .chatGlass(interactive: true, in: .circle)

            Spacer()

            VStack(spacing: 1) {
                Text(message.senderName)
                    .font(.headline)
                if message.images.count > 1 {
                    Text("\((index ?? startIndex) + 1) of \(message.images.count)")
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
                Text(message.date, format: .dateTime.day().month().hour().minute())
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer()

            if message.images.indices.contains(index ?? startIndex),
               let image = message.images[index ?? startIndex].uiImage {
                ShareLink(
                    item: Image(uiImage: image),
                    preview: SharePreview("Photo", image: Image(uiImage: image))
                ) {
                    Image(systemName: "square.and.arrow.up")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(.white)
                        .frame(width: 44, height: 44)
                        .chatGlass(interactive: true, in: .circle)
                }
                .accessibilityLabel("Share")
            }
        }
        .padding(.horizontal, 16)
    }

    @ViewBuilder private var caption: some View {
        if !message.text.isEmpty {
            Text(message.text)
                .font(.callout)
                .foregroundStyle(.white)
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .chatGlass(in: .rect(cornerRadius: 18))
                .padding(.horizontal, 16)
                .padding(.bottom, 8)
        }
    }
}

@available(iOS 18, *)
extension VideoAttachment: Identifiable {
    var id: URL { url }
}

/// Plays a video from a message full screen, with the system controls.
@available(iOS 18, *)
struct VideoViewer: View {
    let video: VideoAttachment

    @Environment(\.dismiss) private var dismiss
    @State private var player: AVPlayer?

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            if let player {
                VideoPlayer(player: player)
                    .ignoresSafeArea()
            }
        }
        .overlay(alignment: .topLeading) {
            Button("Close", systemImage: "xmark") { dismiss() }
                .labelStyle(.iconOnly)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: 44, height: 44)
                .chatGlass(interactive: true, in: .circle)
                .padding(16)
        }
        .onAppear {
            let player = AVPlayer(url: video.url)
            self.player = player
            player.play()
        }
        .onDisappear { player?.pause() }
        .preferredColorScheme(.dark)
    }
}
