import MetalKit
import SwiftUI

/// Must match `DustUniforms` in DustEffect.metal.
@available(iOS 18, *)
struct DustUniforms {
    var viewSize: SIMD2<Float>
    var contentOrigin: SIMD2<Float>
    var contentSize: SIMD2<Float>
    var cellSize: Float
    var columns: UInt32
    var time: Float
    var pixelScale: Float
    var sweepDuration: Float
}

/// A deleted message bubble that is currently disintegrating into dust.
@available(iOS 18, *)
struct DustItem: Identifiable {
    let id: UUID
    /// Frame of the bubble in global coordinates.
    let frame: CGRect
    let renderer: DustRenderer
}

/// Shared Metal objects, created once and reused for every deletion.
@available(iOS 18, *)
@MainActor
private enum DustMetal {
    static let device = MTLCreateSystemDefaultDevice()
    static let commandQueue = device?.makeCommandQueue()
    static let pipeline: MTLRenderPipelineState? = {
        // The pod ships its shaders in a resource bundle, not the app's default library.
        guard let device, let library = Dust.shaderBundle.flatMap({ try? device.makeDefaultLibrary(bundle: $0) })
        else { return nil }
        let descriptor = MTLRenderPipelineDescriptor()
        descriptor.vertexFunction = library.makeFunction(name: "dustVertex")
        descriptor.fragmentFunction = library.makeFunction(name: "dustFragment")

        // Premultiplied alpha blending.
        let attachment = descriptor.colorAttachments[0]
        attachment?.pixelFormat = .bgra8Unorm
        attachment?.isBlendingEnabled = true
        attachment?.rgbBlendOperation = .add
        attachment?.alphaBlendOperation = .add
        attachment?.sourceRGBBlendFactor = .one
        attachment?.sourceAlphaBlendFactor = .one
        attachment?.destinationRGBBlendFactor = .oneMinusSourceAlpha
        attachment?.destinationAlphaBlendFactor = .oneMinusSourceAlpha
        return try? device.makeRenderPipelineState(descriptor: descriptor)
    }()
}

/// Draws a snapshot of a bubble as ~100k tiny particles on the GPU.
/// Every particle's motion is computed in the vertex shader from its index,
/// so the CPU only updates a single time value per frame.
@available(iOS 18, *)
final class DustRenderer: NSObject, MTKViewDelegate {
    /// Room around the bubble for particles to drift into.
    static let padding = UIEdgeInsets(top: 160, left: 150, bottom: 150, right: 150)

    let device: MTLDevice
    private let commandQueue: MTLCommandQueue
    private let pipeline: MTLRenderPipelineState
    private let texture: MTLTexture
    private var uniforms: DustUniforms
    private let particleCount: Int
    private let duration: Double
    private var startTime: CFTimeInterval?
    private var hasFinished = false
    var onFinish: () -> Void = {}

    init?(snapshot: CGImage, size: CGSize, scale: CGFloat, maxParticles: Int = 350_000) {
        guard let device = DustMetal.device,
              let commandQueue = DustMetal.commandQueue,
              let pipeline = DustMetal.pipeline,
              let texture = Self.makeTexture(from: snapshot, device: device),
              size.width > 0, size.height > 0
        else { return nil }

        // Fine ~0.67pt (2px on 3x screens) particles; grow them only for very large bubbles.
        let cellSize = max(0.67, (size.width * size.height / CGFloat(maxParticles)).squareRoot())
        let columns = Int((size.width / cellSize).rounded(.up))
        let rows = Int((size.height / cellSize).rounded(.up))
        // Taller bubbles take a bit longer for the front to cross (~0.3s for a large photo).
        let sweepDuration = min(0.32, max(0.15, Double(size.height) / 1200))

        self.device = device
        self.commandQueue = commandQueue
        self.pipeline = pipeline
        self.texture = texture
        self.particleCount = columns * rows
        // Longest particle: max delay + jitter + max lifetime (see the shader).
        self.duration = sweepDuration + 0.08 + 1.6
        self.uniforms = DustUniforms(
            viewSize: .zero,
            contentOrigin: SIMD2(Float(Self.padding.left), Float(Self.padding.top)),
            contentSize: SIMD2(Float(size.width), Float(size.height)),
            cellSize: Float(cellSize),
            columns: UInt32(columns),
            time: 0,
            pixelScale: Float(scale),
            sweepDuration: Float(sweepDuration)
        )
        super.init()
    }

    /// Uploads the snapshot as a premultiplied BGRA texture.
    private static func makeTexture(from image: CGImage, device: MTLDevice) -> MTLTexture? {
        let width = image.width
        let height = image.height
        let colorSpace = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()
        let descriptor = MTLTextureDescriptor.texture2DDescriptor(
            pixelFormat: .bgra8Unorm, width: width, height: height, mipmapped: false
        )
        descriptor.usage = .shaderRead

        guard width > 0, height > 0,
              let texture = device.makeTexture(descriptor: descriptor),
              let context = CGContext(
                data: nil,
                width: width,
                height: height,
                bitsPerComponent: 8,
                bytesPerRow: width * 4,
                space: colorSpace,
                bitmapInfo: CGImageAlphaInfo.premultipliedFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue
              )
        else { return nil }

        context.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
        guard let data = context.data else { return nil }
        texture.replace(
            region: MTLRegionMake2D(0, 0, width, height),
            mipmapLevel: 0,
            withBytes: data,
            bytesPerRow: context.bytesPerRow
        )
        return texture
    }

    func mtkView(_ view: MTKView, drawableSizeWillChange size: CGSize) {}

    func draw(in view: MTKView) {
        let now = CACurrentMediaTime()
        let start = startTime ?? now
        startTime = start
        let elapsed = now - start

        guard let passDescriptor = view.currentRenderPassDescriptor,
              let drawable = view.currentDrawable,
              let commandBuffer = commandQueue.makeCommandBuffer(),
              let encoder = commandBuffer.makeRenderCommandEncoder(descriptor: passDescriptor)
        else { return }

        uniforms.time = Float(elapsed)
        uniforms.viewSize = SIMD2(Float(view.bounds.width), Float(view.bounds.height))

        encoder.setRenderPipelineState(pipeline)
        encoder.setVertexBytes(&uniforms, length: MemoryLayout<DustUniforms>.stride, index: 0)
        encoder.setFragmentTexture(texture, index: 0)
        encoder.drawPrimitives(type: .point, vertexStart: 0, vertexCount: particleCount)
        encoder.endEncoding()
        commandBuffer.present(drawable)
        commandBuffer.commit()

        if elapsed >= duration, !hasFinished {
            hasFinished = true
            view.isPaused = true
            onFinish()
        }
    }
}

/// Transparent, non-interactive MTKView running at the display's max refresh rate (120Hz on ProMotion).
@available(iOS 18, *)
struct DustMetalView: UIViewRepresentable {
    let renderer: DustRenderer

    func makeUIView(context: Context) -> MTKView {
        let view = MTKView(frame: .zero, device: renderer.device)
        view.isOpaque = false
        view.backgroundColor = .clear
        view.clearColor = MTLClearColor(red: 0, green: 0, blue: 0, alpha: 0)
        view.colorPixelFormat = .bgra8Unorm
        view.framebufferOnly = true
        view.preferredFramesPerSecond = 120
        view.isUserInteractionEnabled = false
        view.delegate = renderer
        return view
    }

    func updateUIView(_ view: MTKView, context: Context) {}
}

/// Places the dust effect over the bubble's global frame.
@available(iOS 18, *)
struct DustLayerView: View {
    let item: DustItem
    /// Global origin of the container this view is placed in.
    let containerOrigin: CGPoint

    var body: some View {
        let padding = DustRenderer.padding
        DustMetalView(renderer: item.renderer)
            .frame(
                width: item.frame.width + padding.left + padding.right,
                height: item.frame.height + padding.top + padding.bottom
            )
            .offset(
                x: item.frame.minX - containerOrigin.x - padding.left,
                y: item.frame.minY - containerOrigin.y - padding.top
            )
            .allowsHitTesting(false)
    }
}
