// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

enum PiPComposer {
    static func compose(
        primary: URL, secondary: URL, secondaryIsMain: Bool,
        inset: CGRect = PiPInsetLayout.defaultRect(), aspect: CGFloat?
    ) async -> URL? {
        guard
            let url = try? await build(
                main: secondaryIsMain ? secondary : primary,
                inset: secondaryIsMain ? primary : secondary,
                audio: primary,
                insetRect: inset,
                aspect: aspect)
        else { return nil }
        try? FileManager.default.removeItem(at: primary)
        try? FileManager.default.removeItem(at: secondary)
        return url
    }

    private static func upright(_ track: AVAssetTrack) async throws -> (CGSize, CGAffineTransform) {
        let natural = try await track.load(.naturalSize)
        let transform = try await track.load(.preferredTransform)
        let rect = CGRect(origin: .zero, size: natural).applying(transform)
        return (
            CGSize(width: abs(rect.width), height: abs(rect.height)),
            transform.concatenating(CGAffineTransform(translationX: -rect.minX, y: -rect.minY))
        )
    }

    private static func even(_ value: CGFloat) -> CGFloat { (value / 2).rounded(.down) * 2 }

    private static func build(
        main: URL, inset: URL, audio: URL, insetRect: CGRect, aspect: CGFloat?
    ) async throws -> URL {
        let mainAsset = AVURLAsset(url: main)
        let insetAsset = AVURLAsset(url: inset)
        let audioAsset = AVURLAsset(url: audio)
        guard let mainTrack = try await mainAsset.loadTracks(withMediaType: .video).first,
            let insetTrack = try await insetAsset.loadTracks(withMediaType: .video).first
        else { throw SquareCrop.CropError.noVideoTrack }

        let duration = CMTimeMinimum(
            try await mainAsset.load(.duration), try await insetAsset.load(.duration))
        let range = CMTimeRange(start: .zero, duration: duration)

        let composition = AVMutableComposition()
        guard
            let mainOut = composition.addMutableTrack(
                withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid),
            let insetOut = composition.addMutableTrack(
                withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid)
        else { throw SquareCrop.CropError.sessionUnavailable }
        try mainOut.insertTimeRange(range, of: mainTrack, at: .zero)
        try insetOut.insertTimeRange(range, of: insetTrack, at: .zero)
        if let audioTrack = try await audioAsset.loadTracks(withMediaType: .audio).first,
            let audioOut = composition.addMutableTrack(
                withMediaType: .audio, preferredTrackID: kCMPersistentTrackID_Invalid)
        {
            try audioOut.insertTimeRange(range, of: audioTrack, at: .zero)
        }

        let (mainSize, mainUpright) = try await upright(mainTrack)
        let (insetSize, insetUpright) = try await upright(insetTrack)
        guard mainSize.width > 0, mainSize.height > 0, insetSize.width > 0, insetSize.height > 0
        else { throw SquareCrop.CropError.noVideoTrack }

        let canvas = canvasSize(main: mainSize, aspect: aspect)

        let mainScale = max(canvas.width / mainSize.width, canvas.height / mainSize.height)
        let mainLayer = AVMutableVideoCompositionLayerInstruction(assetTrack: mainOut)
        mainLayer.setTransform(
            mainUpright
                .concatenating(CGAffineTransform(scaleX: mainScale, y: mainScale))
                .concatenating(
                    CGAffineTransform(
                        translationX: (canvas.width - mainSize.width * mainScale) / 2,
                        y: (canvas.height - mainSize.height * mainScale) / 2)),
            at: .zero)

        let box = pictureBox(insetRect, in: canvas)
        let insetScale = max(box.width / insetSize.width, box.height / insetSize.height)
        let visible = CGRect(
            x: (insetSize.width - box.width / insetScale) / 2,
            y: (insetSize.height - box.height / insetScale) / 2,
            width: box.width / insetScale,
            height: box.height / insetScale)
        let insetLayer = AVMutableVideoCompositionLayerInstruction(assetTrack: insetOut)
        insetLayer.setCropRectangle(
            visible.applying(insetUpright.inverted()).standardized, at: .zero)
        insetLayer.setTransform(
            insetUpright
                .concatenating(CGAffineTransform(translationX: -visible.minX, y: -visible.minY))
                .concatenating(CGAffineTransform(scaleX: insetScale, y: insetScale))
                .concatenating(CGAffineTransform(translationX: box.minX, y: box.minY)),
            at: .zero)

        let instruction = AVMutableVideoCompositionInstruction()
        instruction.timeRange = range
        instruction.layerInstructions = [insetLayer, mainLayer]

        let video = AVMutableVideoComposition()
        video.renderSize = canvas
        video.frameDuration = CMTime(value: 1, timescale: 30)
        video.instructions = [instruction]
        video.animationTool = frameTool(around: insetRect, canvas: canvas)

        guard
            let export = AVAssetExportSession(
                asset: composition, presetName: AVAssetExportPresetHighestQuality)
        else { throw SquareCrop.CropError.sessionUnavailable }
        let output = FileManager.default.temporaryDirectory
            .appendingPathComponent("pip-\(UUID().uuidString).mov")
        export.outputURL = output
        export.outputFileType = .mov
        export.videoComposition = video

        await withCheckedContinuation { (cont: CheckedContinuation<Void, Never>) in
            export.exportAsynchronously { cont.resume() }
        }
        guard export.status == .completed else {
            try? FileManager.default.removeItem(at: output)
            throw SquareCrop.CropError.failed(export.error?.localizedDescription ?? "unknown")
        }
        return output
    }

    static func sidewaysRect(_ rect: CGRect) -> CGRect {
        CGRect(x: rect.minY, y: 1 - rect.maxX, width: rect.height, height: rect.width)
    }

    static func canvasSize(main: CGSize, aspect: CGFloat?) -> CGSize {
        let full = CGSize(width: even(main.width), height: even(main.height))
        guard let aspect, let cut = CameraStyleBaker.centredCrop(of: full, aspect: aspect)
        else { return full }
        return cut.size
    }

    static func pictureBox(_ rect: CGRect, in canvas: CGSize) -> CGRect {
        let box = PiPInsetLayout.pictureBox(rect, in: canvas)
        return CGRect(
            x: box.minX.rounded(), y: box.minY.rounded(),
            width: even(box.width), height: even(box.height))
    }

    private static func frameTool(
        around rect: CGRect, canvas: CGSize
    ) -> AVVideoCompositionCoreAnimationTool {
        let parent = CALayer()
        parent.frame = CGRect(origin: .zero, size: canvas)
        parent.isGeometryFlipped = true
        let videoLayer = CALayer()
        videoLayer.frame = parent.frame
        parent.addSublayer(videoLayer)
        parent.addSublayer(frameLayer(around: rect, canvas: canvas))
        return AVVideoCompositionCoreAnimationTool(
            postProcessingAsVideoLayer: videoLayer, in: parent)
    }

    private static func frameLayer(around rect: CGRect, canvas: CGSize) -> CALayer {
        let outer = PiPInsetLayout.box(rect, in: canvas)
        let border = PiPInsetLayout.border(in: canvas)
        let radius = PiPInsetLayout.cornerRadius(in: canvas)
        let path = CGMutablePath()
        path.addRoundedRect(in: outer, cornerWidth: radius, cornerHeight: radius)
        let innerRadius = max(radius - border, 0)
        path.addRoundedRect(
            in: outer.insetBy(dx: border, dy: border),
            cornerWidth: innerRadius, cornerHeight: innerRadius)
        let ring = CAShapeLayer()
        ring.frame = CGRect(origin: .zero, size: canvas)
        ring.path = path
        ring.fillRule = .evenOdd
        ring.fillColor = CGColor(gray: 1, alpha: 1)
        ring.shadowColor = CGColor(gray: 0, alpha: 1)
        ring.shadowOpacity = 0.28
        ring.shadowRadius = border * 2
        ring.shadowOffset = CGSize(width: 0, height: border * 0.75)
        return ring
    }
}
