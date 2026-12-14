import AVFoundation
import Observation
import Photos
import SwiftUI
import UIKit

/// Which media the attachment gallery shows.
@available(iOS 18, *)
enum GalleryMediaFilter: String, CaseIterable, Identifiable {
    case photos, photosAndVideos

    var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .photos: "Photos Only"
        case .photosAndVideos: "Photos & Videos"
        }
    }
}

/// Whether the gallery picks one item or several.
@available(iOS 18, *)
enum GallerySelectionMode: String, CaseIterable, Identifiable {
    case single, multiple

    var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .single: "Single"
        case .multiple: "Multiple"
        }
    }
}

/// Loads recent photos (and optionally videos) from the library for the attachment grid.
@available(iOS 18, *)
@Observable
final class PhotoLibrary {
    enum State {
        case loading, denied, ready
    }

    private(set) var state = State.loading
    private(set) var assets: [PHAsset] = []
    @ObservationIgnored private let imageManager = PHCachingImageManager()

    func load(filter: GalleryMediaFilter) async {
        let status = await PHPhotoLibrary.requestAuthorization(for: .readWrite)
        guard status == .authorized || status == .limited else {
            state = .denied
            return
        }
        let options = PHFetchOptions()
        options.sortDescriptors = [NSSortDescriptor(key: "creationDate", ascending: false)]
        options.fetchLimit = 300
        // Filter with the media-type fetch APIs rather than an NSPredicate: Photos copies
        // custom predicates internally and logs a warning about it.
        let result = switch filter {
        case .photos: PHAsset.fetchAssets(with: .image, options: options)
        case .photosAndVideos: PHAsset.fetchAssets(with: options)
        }
        var assets: [PHAsset] = []
        result.enumerateObjects { asset, _, _ in
            // The unfiltered fetch can also include audio assets.
            if asset.mediaType == .image || asset.mediaType == .video { assets.append(asset) }
        }
        self.assets = assets
        state = .ready
    }

    func asset(with id: String) -> PHAsset? {
        assets.first { $0.localIdentifier == id }
    }

    func image(for asset: PHAsset, targetSize: CGSize, contentMode: PHImageContentMode = .aspectFill) async -> UIImage? {
        let options = PHImageRequestOptions()
        // High quality delivers exactly one callback, which the continuation needs.
        options.deliveryMode = .highQualityFormat
        options.resizeMode = .fast
        options.isNetworkAccessAllowed = true
        return await withCheckedContinuation { continuation in
            imageManager.requestImage(for: asset, targetSize: targetSize, contentMode: contentMode, options: options) { image, _ in
                continuation.resume(returning: image)
            }
        }
    }

    func playerItem(for asset: PHAsset) async -> AVPlayerItem? {
        let options = PHVideoRequestOptions()
        options.isNetworkAccessAllowed = true
        options.deliveryMode = .automatic
        return await withCheckedContinuation { continuation in
            imageManager.requestPlayerItem(forVideo: asset, options: options) { item, _ in
                continuation.resume(returning: item)
            }
        }
    }

    /// Copies a video's original file into the temporary directory so it can be sent as a file.
    func exportVideo(_ asset: PHAsset) async -> FileAttachment? {
        let resources = PHAssetResource.assetResources(for: asset)
        guard let resource = resources.first(where: { $0.type == .fullSizeVideo })
                ?? resources.first(where: { $0.type == .video })
        else { return nil }

        let name = resource.originalFilename.isEmpty ? "video.mov" : resource.originalFilename
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        let url = folder.appendingPathComponent(name)
        let options = PHAssetResourceRequestOptions()
        options.isNetworkAccessAllowed = true
        do {
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            try await PHAssetResourceManager.default().writeData(for: resource, toFile: url, options: options)
            let size = (try? url.resourceValues(forKeys: [.fileSizeKey]))?.fileSize ?? 0
            return FileAttachment(url: url, name: name, size: Int64(size))
        } catch {
            return nil
        }
    }
}

@available(iOS 18, *)
extension PHAsset {
    var isVideo: Bool { mediaType == .video }
}

/// Telegram-style attachment sheet with Gallery and File tabs at the bottom.
@available(iOS 18, *)
struct AttachmentSheet: View {
    var mediaFilter: GalleryMediaFilter = .photosAndVideos
    var selectionMode: GallerySelectionMode = .multiple
    var maxSelection = 10
    /// Adds the picked photos and files (videos are sent as files) to the composer, where
    /// they're sent together with the typed caption as one message.
    var onAdd: ([PendingAttachment]) -> Void

    private enum AttachmentTab: Hashable {
        case gallery, file
    }

    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var tab = AttachmentTab.gallery
    @State private var library = PhotoLibrary()
    /// Selected asset identifiers, in selection order.
    @State private var selection: [String] = []
    @State private var isSending = false
    @State private var isShowingCamera = false
    @State private var isCameraUnavailable = false
    @State private var isImportingFiles = false
    /// The asset shown full screen before sending.
    @State private var previewItem: PreviewItem?
    /// Where each tile is on screen, for the preview's hero transition.
    @State private var tileFrames = FrameRegistry<String>()

    private struct PreviewItem: Identifiable {
        let id: String
        let thumbnail: UIImage?
    }

    private var allowsMultipleSelection: Bool { selectionMode == .multiple }

    var body: some View {
        // The system tab bar, so Gallery/File get the native Liquid Glass tab bar.
        TabView(selection: $tab) {
            Tab(value: AttachmentTab.gallery) {
                page {
                    galleryTab
                        .safeAreaInset(edge: .bottom) { sendBar }
                        .animation(.snappy, value: selection.isEmpty)
                }
            } label: {
                tabIcon("photo.fill", title: "Gallery")
            }

            Tab(value: AttachmentTab.file) {
                page { fileTab }
            } label: {
                tabIcon("doc.fill", title: "File")
            }
        }
        .sensoryFeedback(.selection, trigger: tab)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .task { await library.load(filter: mediaFilter) }

        .fullScreenCover(item: $previewItem) { item in
            MediaPreview(
                library: library,
                initialID: item.id,
                initialThumbnail: item.thumbnail,
                allowsMultipleSelection: allowsMultipleSelection,
                selection: $selection,
                maxSelection: maxSelection,
                isSending: isSending,
                sourceFrame: { tileFrames.frame(for: $0) },
                onSend: { ids in
                    Task { await send(ids) }
                },
                onClose: { setPreview(nil) }
            )
            // The preview runs its own hero animation over the grid.
            .presentationBackground(.clear)
        }
        .fullScreenCover(isPresented: $isShowingCamera) {
            CameraPicker { image in
                onAdd([PendingAttachment(content: .photo(image.downscaled()))])
                dismiss()
            }
            .ignoresSafeArea()
        }
        .fileImporter(isPresented: $isImportingFiles, allowedContentTypes: [.item], allowsMultipleSelection: true) { result in
            importFiles(result)
        }
        .alert("Camera Unavailable", isPresented: $isCameraUnavailable) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("This device doesn't have a camera.")
        }
    }

    private var title: String {
        switch tab {
        case .gallery: selection.isEmpty ? localized("Recents") : localized("\(selection.count) Selected")
        case .file: localized("Files")
        }
    }

    // MARK: - Gallery

    private var galleryTab: some View {
        ScrollView {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 2), count: 3), spacing: 2) {
                Button(action: openCamera) {
                    CameraTile()
                }
                .buttonStyle(.plain)

                ForEach(library.assets, id: \.localIdentifier) { asset in
                    PhotoTile(
                        asset: asset,
                        library: library,
                        showsSelection: allowsMultipleSelection,
                        selectionNumber: selection.firstIndex(of: asset.localIdentifier).map { $0 + 1 },
                        onToggle: { toggleSelection(asset.localIdentifier) },
                        onOpen: { thumbnail in
                            setPreview(PreviewItem(id: asset.localIdentifier, thumbnail: thumbnail))
                        }
                    )
                    .background(FrameAnchor(id: asset.localIdentifier, registry: tileFrames))
                }
            }

            switch library.state {
            case .loading:
                ProgressView().padding(.top, 40)
            case .denied:
                ContentUnavailableView {
                    Label("No Access to Photos", systemImage: "photo.on.rectangle.angled")
                } description: {
                    Text("Allow access in Settings to send photos from your library.")
                } actions: {
                    Button("Open Settings") {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    }
                }
            case .ready:
                EmptyView()
            }
        }
        .sensoryFeedback(.selection, trigger: selection)
    }

    private func toggleSelection(_ id: String) {
        withAnimation(.snappy(duration: 0.2)) {
            if let index = selection.firstIndex(of: id) {
                selection.remove(at: index)
            } else if selection.count < maxSelection {
                selection.append(id)
            }
        }
    }

    /// Shows or hides the preview without the system slide-up animation;
    /// the preview animates itself out of (and back into) the tapped tile.
    private func setPreview(_ item: PreviewItem?) {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) { previewItem = item }
    }

    private func openCamera() {
        if UIImagePickerController.isSourceTypeAvailable(.camera) {
            isShowingCamera = true
        } else {
            isCameraUnavailable = true
        }
    }

    /// Loads the picked assets in order (photos as images, videos exported to files with a
    /// thumbnail) and adds them to the composer.
    private func send(_ ids: [String]) async {
        guard !isSending else { return }
        isSending = true
        var attachments: [PendingAttachment] = []
        for id in ids {
            guard let asset = library.asset(with: id) else { continue }
            if asset.isVideo {
                // Exported to a local file; the thumbnail and length drive the ▶ badge.
                if let file = await library.exportVideo(asset) {
                    let thumbnail = await library.image(for: asset, targetSize: CGSize(width: 600, height: 600))
                    let video = VideoAttachment(url: file.url, thumbnail: thumbnail, duration: asset.duration)
                    attachments.append(PendingAttachment(content: .video(video)))
                }
            } else if let image = await library.image(
                for: asset,
                targetSize: CGSize(width: 1600, height: 1600),
                contentMode: .aspectFit
            ) {
                attachments.append(PendingAttachment(content: .photo(image)))
            }
        }
        isSending = false
        previewItem = nil
        onAdd(attachments)
        dismiss()
    }

    // MARK: - Files

    private var fileTab: some View {
        VStack(spacing: 16) {
            Button {
                isImportingFiles = true
            } label: {
                HStack(spacing: 14) {
                    Image(systemName: "folder.fill")
                        .font(.title3)
                        .foregroundStyle(.white)
                        .frame(width: 44, height: 44)
                        .background(Color.blue.gradient, in: .rect(cornerRadius: 12))
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Browse Files")
                            .font(.headline)
                        Text("Send any document from the Files app")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    Image(systemName: "chevron.forward")
                        .foregroundStyle(.tertiary)
                }
                .padding(14)
                .contentShape(.rect)
                .chatGlass(interactive: true, in: .rect(cornerRadius: 18))
            }
            .buttonStyle(.plain)

            Spacer()
        }
        .padding(16)
    }

    private func importFiles(_ result: Result<[URL], Error>) {
        guard case .success(let urls) = result else { return }
        let files = urls.compactMap(Self.copyIntoSandbox)
        guard !files.isEmpty else { return }
        onAdd(files.map { PendingAttachment(content: .file($0)) })
        dismiss()
    }

    /// Picked files are security-scoped, so copy them somewhere the app owns.
    nonisolated private static func copyIntoSandbox(_ url: URL) -> FileAttachment? {
        let didAccess = url.startAccessingSecurityScopedResource()
        defer { if didAccess { url.stopAccessingSecurityScopedResource() } }

        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        do {
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            let destination = folder.appendingPathComponent(url.lastPathComponent)
            try FileManager.default.copyItem(at: url, to: destination)
            let size = (try? destination.resourceValues(forKeys: [.fileSizeKey]))?.fileSize ?? 0
            return FileAttachment(url: destination, name: url.lastPathComponent, size: Int64(size))
        } catch {
            return nil
        }
    }

    // MARK: - Tabs

    /// Wraps a tab's content with the shared title and close button.
    private func page(@ViewBuilder _ content: () -> some View) -> some View {
        NavigationStack {
            content()
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Close", systemImage: "xmark") { dismiss() }
                    }
                }
        }
    }

    /// Icon-only tab item; the title is still read by VoiceOver.
    private func tabIcon(_ systemImage: String, title: LocalizedStringKey) -> some View {
        Image(systemName: systemImage)
            .accessibilityLabel(title)
    }

    // MARK: - Send bar

    /// Shown above the tab bar while photos are selected.
    @ViewBuilder private var sendBar: some View {
        if !selection.isEmpty {
            sendSelectionButton
                .padding(.horizontal, 16)
                .padding(.bottom, 8)
                .transition(.move(edge: .bottom).combined(with: .opacity))
        }
    }

    private var sendSelectionButton: some View {
        Button {
            Task { await send(selection) }
        } label: {
            HStack(spacing: 8) {
                if isSending {
                    ProgressView().tint(.white)
                }
                Text(selection.count == 1 ? "Add 1 Item" : "Add \(selection.count) Items")
            }
            .font(.headline)
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .background(
                LinearGradient(
                    colors: [Color(red: 0.68, green: 0.45, blue: 1), Color(red: 0.47, green: 0.22, blue: 0.96)],
                    startPoint: .leading,
                    endPoint: .trailing
                ),
                in: .capsule
            )
        }
        .buttonStyle(PressableButtonStyle())
        .disabled(isSending)
    }
}

/// Square thumbnail with Telegram-style numbered selection circle.
/// In multi-select, tapping selects and long-pressing opens the preview; in single-select,
/// both open the preview. The circle always toggles selection.
@available(iOS 18, *)
private struct PhotoTile: View {
    let asset: PHAsset
    let library: PhotoLibrary
    let showsSelection: Bool
    let selectionNumber: Int?
    var onToggle: () -> Void
    /// Opens the preview, passing the loaded thumbnail for the hero transition.
    var onOpen: (UIImage?) -> Void

    @State private var image: UIImage?
    @State private var longPressCount = 0

    var body: some View {
        Color.gray.opacity(0.2)
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                if let image {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                }
            }
            .clipped()
            .overlay(alignment: .bottomLeading) {
                if asset.isVideo {
                    Label(asset.duration.voiceTimestamp, systemImage: "video.fill")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 3)
                        .background(.black.opacity(0.5), in: .capsule)
                        .padding(5)
                }
            }
            .scaleEffect(selectionNumber == nil ? 1 : 0.9)
            .contentShape(.rect)
            .onTapGesture {
                if showsSelection { onToggle() } else { onOpen(image) }
            }
            .onLongPressGesture(minimumDuration: 0.3) {
                longPressCount += 1
                onOpen(image)
            }
            .sensoryFeedback(.impact(weight: .medium), trigger: longPressCount)
            .overlay(alignment: .topTrailing) {
                if showsSelection {
                    SelectionCircle(number: selectionNumber)
                        .padding(6)
                        // Generous hit area so the small circle is easy to tap.
                        .contentShape(.rect)
                        .onTapGesture(perform: onToggle)
                }
            }
            .task(id: asset.localIdentifier) {
                image = await library.image(for: asset, targetSize: CGSize(width: 300, height: 300))
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(asset.isVideo ? "Video" : "Photo")
            .accessibilityAddTraits(selectionNumber == nil ? .isButton : [.isButton, .isSelected])
            .accessibilityAction(named: "Preview") { onOpen(image) }
            .accessibilityAction(named: selectionNumber == nil ? "Select" : "Deselect", onToggle)
    }
}

/// Numbered purple circle when selected, empty white ring otherwise.
@available(iOS 18, *)
struct SelectionCircle: View {
    let number: Int?
    var size: CGFloat = 24

    var body: some View {
        ZStack {
            if let number {
                Circle().fill(Color.purple)
                Text("\(number)")
                    .font(.system(size: size * 0.5, weight: .bold))
                    .foregroundStyle(.white)
            } else {
                Circle()
                    .strokeBorder(.white, lineWidth: 1.5)
                    .shadow(color: .black.opacity(0.4), radius: 2)
            }
        }
        .frame(width: size, height: size)
    }
}
