// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

enum SquareCrop {
    static func copy(of url: URL) async -> URL {
        guard let cropped = try? await square(url) else { return url }
        try? FileManager.default.removeItem(at: url)
        return cropped
    }

    private static func square(_ url: URL) async throws -> URL {
        let asset = AVURLAsset(url: url)
        guard let track = try await asset.loadTracks(withMediaType: .video).first
        else { throw CropError.noVideoTrack }

        let natural = try await track.load(.naturalSize)
        let transform = try await track.load(.preferredTransform)
        let upright = CGRect(origin: .zero, size: natural).applying(transform)
        let oriented = CGSize(width: abs(upright.width), height: abs(upright.height))
        guard oriented.width > 0, oriented.height > 0 else { throw CropError.noVideoTrack }

        let side = (min(oriented.width, oriented.height) / 2).rounded(.down) * 2
        guard side >= 2 else { throw CropError.noVideoTrack }
        let render = CGSize(width: side, height: side)

        let layer = AVMutableVideoCompositionLayerInstruction(assetTrack: track)
        layer.setTransform(
            transform
                .concatenating(
                    CGAffineTransform(
                        translationX: -upright.minX, y: -upright.minY)
                )
                .concatenating(
                    CGAffineTransform(
                        translationX: (side - oriented.width) / 2,
                        y: (side - oriented.height) / 2)),
            at: .zero)

        let instruction = AVMutableVideoCompositionInstruction()
        instruction.timeRange = CMTimeRange(start: .zero, duration: try await asset.load(.duration))
        instruction.layerInstructions = [layer]

        let composition = AVMutableVideoComposition()
        composition.renderSize = render
        composition.frameDuration = CMTime(value: 1, timescale: 30)
        composition.instructions = [instruction]

        guard
            let export = AVAssetExportSession(
                asset: asset, presetName: AVAssetExportPresetHighestQuality)
        else { throw CropError.sessionUnavailable }

        let output = FileManager.default.temporaryDirectory
            .appendingPathComponent("square-\(UUID().uuidString).mov")
        export.outputURL = output
        export.outputFileType = .mov
        export.videoComposition = composition

        await withCheckedContinuation { (cont: CheckedContinuation<Void, Never>) in
            export.exportAsynchronously { cont.resume() }
        }
        guard export.status == .completed else {
            try? FileManager.default.removeItem(at: output)
            throw CropError.failed(export.error?.localizedDescription ?? "unknown")
        }
        return output
    }

    enum CropError: LocalizedError {
        case noVideoTrack
        case sessionUnavailable
        case failed(String)

        var errorDescription: String? {
            switch self {
            case .noVideoTrack: "That take has no video to crop."
            case .sessionUnavailable: "The exporter was unavailable."
            case .failed(let reason): "Square crop failed: \(reason)"
            }
        }
    }
}
