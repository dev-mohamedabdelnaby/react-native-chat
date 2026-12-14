import AVFoundation
import SwiftUI
import UIKit

/// Runs a back-camera capture session for the live preview tile.
/// Session work happens on a private serial queue, as AVFoundation requires.
@available(iOS 18, *)
nonisolated final class CameraPreviewSession: @unchecked Sendable {
    let session = AVCaptureSession()
    private let queue = DispatchQueue(label: "chat.camera-preview")
    private var isConfigured = false

    func start() async {
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized:
            break
        case .notDetermined:
            guard await AVCaptureDevice.requestAccess(for: .video) else { return }
        default:
            return
        }

        queue.async { [self] in
            if !isConfigured { configure() }
            // No inputs means there's no camera (e.g. Simulator).
            if !session.isRunning, !session.inputs.isEmpty {
                session.startRunning()
            }
        }
    }

    func stop() {
        queue.async { [self] in
            if session.isRunning { session.stopRunning() }
        }
    }

    private func configure() {
        session.beginConfiguration()
        session.sessionPreset = .medium
        if let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back),
           let input = try? AVCaptureDeviceInput(device: device),
           session.canAddInput(input) {
            session.addInput(input)
        }
        session.commitConfiguration()
        isConfigured = true
    }
}

/// Shows an `AVCaptureSession` feed.
@available(iOS 18, *)
struct CameraPreviewView: UIViewRepresentable {
    let session: AVCaptureSession

    final class PreviewView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer? { layer as? AVCaptureVideoPreviewLayer }
    }

    func makeUIView(context: Context) -> PreviewView {
        let view = PreviewView()
        view.backgroundColor = .black
        view.previewLayer?.session = session
        view.previewLayer?.videoGravity = .resizeAspectFill
        return view
    }

    func updateUIView(_ view: PreviewView, context: Context) {}
}

/// First tile of the gallery: live camera feed with a camera icon on top.
@available(iOS 18, *)
struct CameraTile: View {
    @State private var camera = CameraPreviewSession()

    var body: some View {
        Color.black
            .aspectRatio(1, contentMode: .fit)
            .overlay { CameraPreviewView(session: camera.session) }
            .overlay {
                Image(systemName: "camera.fill")
                    .font(.title2)
                    .foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.5), radius: 4)
            }
            .clipped()
            .task { await camera.start() }
            .onDisappear { camera.stop() }
            .accessibilityLabel("Open camera")
            .accessibilityAddTraits(.isButton)
    }
}

/// System camera for taking a photo.
@available(iOS 18, *)
struct CameraPicker: UIViewControllerRepresentable {
    var onCapture: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeCoordinator() -> Coordinator {
        Coordinator(onCapture: onCapture, dismiss: { dismiss() })
    }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ picker: UIImagePickerController, context: Context) {}

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onCapture: (UIImage) -> Void
        let dismiss: () -> Void

        init(onCapture: @escaping (UIImage) -> Void, dismiss: @escaping () -> Void) {
            self.onCapture = onCapture
            self.dismiss = dismiss
        }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            if let image = info[.originalImage] as? UIImage {
                onCapture(image)
            }
            dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            dismiss()
        }
    }
}

@available(iOS 18, *)
extension UIImage {
    /// Scales the image down so its longest side is at most `maxSide` points.
    func downscaled(maxSide: CGFloat = 1600) -> UIImage {
        let scale = min(1, maxSide / max(size.width, size.height))
        guard scale < 1 else { return self }
        return preparingThumbnail(of: CGSize(width: size.width * scale, height: size.height * scale)) ?? self
    }
}
