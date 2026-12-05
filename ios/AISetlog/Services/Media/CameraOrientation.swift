// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

enum CameraOrientation {
    static let storageKey = "camera.nativePortrait.v1"

    static func nativePortrait(_ device: AVCaptureDevice, defaults: UserDefaults = .standard) -> Bool {
        nativePortrait(uniqueID: device.uniqueID, defaults: defaults)
    }

    static func nativePortrait(uniqueID: String, defaults: UserDefaults = .standard) -> Bool {
        (defaults.dictionary(forKey: storageKey)?[uniqueID] as? Bool) ?? false
    }

    @discardableResult
    static func remember(
        nativePortrait: Bool, for uniqueID: String, defaults: UserDefaults = .standard
    ) -> Bool {
        var known = defaults.dictionary(forKey: storageKey) ?? [:]
        let before = Self.nativePortrait(uniqueID: uniqueID, defaults: defaults)
        known[uniqueID] = nativePortrait
        defaults.set(known, forKey: storageKey)
        return before != nativePortrait
    }

    static func captureAngle(sideways: Bool, nativePortrait: Bool, front: Bool) -> CGFloat {
        let upright: CGFloat = nativePortrait ? 0 : 90
        guard sideways else { return upright }
        let turned = upright + (front ? 90 : -90)
        return (turned + 360).truncatingRemainder(dividingBy: 360)
    }

    static func previewAngle(nativePortrait: Bool) -> CGFloat {
        nativePortrait ? 0 : 90
    }

    static func corrected(
        natural: CGSize, transform: CGAffineTransform, landscape: Bool
    ) -> CGAffineTransform? {
        let shown = CGRect(origin: .zero, size: natural).applying(transform)
        guard natural.width > 0, natural.height > 0,
            (abs(shown.width) > abs(shown.height)) != landscape
        else { return nil }
        let turn: CGFloat = natural.height > natural.width ? -.pi / 2 : .pi / 2
        let linear = CGAffineTransform(
            a: transform.a, b: transform.b, c: transform.c, d: transform.d, tx: 0, ty: 0)
        let turned = CGAffineTransform(rotationAngle: turn).concatenating(linear)
        let box = CGRect(origin: .zero, size: natural).applying(turned)
        func snap(_ v: CGFloat) -> CGFloat { abs(v - v.rounded()) < 1e-9 ? v.rounded() : v }
        return CGAffineTransform(
            a: snap(turned.a), b: snap(turned.b), c: snap(turned.c), d: snap(turned.d),
            tx: -box.minX.rounded(), ty: -box.minY.rounded())
    }

    static func upright(_ url: URL, landscape: Bool) async -> (url: URL, nativePortrait: Bool?) {
        let asset = AVURLAsset(url: url)
        guard let video = try? await asset.loadTracks(withMediaType: .video).first,
            let natural = try? await video.load(.naturalSize),
            let transform = try? await video.load(.preferredTransform)
        else { return (url, nil) }
        let native = natural.height > natural.width
        guard let fixed = corrected(natural: natural, transform: transform, landscape: landscape)
        else { return (url, native) }

        let composition = AVMutableComposition()
        guard let duration = try? await asset.load(.duration),
            let videoOut = composition.addMutableTrack(
                withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid)
        else { return (url, native) }
        let range = CMTimeRange(start: .zero, duration: duration)
        do {
            try videoOut.insertTimeRange(range, of: video, at: .zero)
            if let audio = try await asset.loadTracks(withMediaType: .audio).first,
                let audioOut = composition.addMutableTrack(
                    withMediaType: .audio, preferredTrackID: kCMPersistentTrackID_Invalid)
            {
                try audioOut.insertTimeRange(range, of: audio, at: .zero)
            }
        } catch {
            return (url, native)
        }
        videoOut.preferredTransform = fixed
        guard
            let export = AVAssetExportSession(
                asset: composition, presetName: AVAssetExportPresetPassthrough)
        else { return (url, native) }
        let output = FileManager.default.temporaryDirectory
            .appendingPathComponent("upright-\(UUID().uuidString).mov")
        export.outputURL = output
        export.outputFileType = .mov
        await withCheckedContinuation { (cont: CheckedContinuation<Void, Never>) in
            export.exportAsynchronously { cont.resume() }
        }
        guard export.status == .completed else {
            try? FileManager.default.removeItem(at: output)
            return (url, native)
        }
        try? FileManager.default.removeItem(at: url)
        return (output, native)
    }
}
