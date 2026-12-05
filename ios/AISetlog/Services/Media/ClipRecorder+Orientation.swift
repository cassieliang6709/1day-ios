// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

extension ClipRecorder {

    func attachPreview(_ layer: AVCaptureVideoPreviewLayer) {
        previewLayer = layer
        applyOrientation()
        Self.sessionQueue.async { [weak self] in
            guard let self, !self.session.isRunning else { return }
            self.session.startRunning()
            Task { @MainActor in self.applyTorch() }
        }
    }

    func applyOrientation() {
        applyAngles()
    }

    func applyAngles() {
        let sideways = forcedLandscape
        Self.sessionQueue.async { [self] in
            guard let device = videoInput?.device else { return }
            let native = CameraOrientation.nativePortrait(device)
            Self.setFileAngle(
                CameraOrientation.captureAngle(
                    sideways: sideways, nativePortrait: native, front: device.position == .front),
                mirrored: Self.mirrorsLikePreview(previewLayer?.connection, front: device.position == .front),
                on: movieOutput.connection(with: .video))
            Self.setAngle(
                CameraOrientation.previewAngle(nativePortrait: native),
                on: previewLayer?.connection)

            if let other = secondaryInput?.device {
                let otherNative = CameraOrientation.nativePortrait(other)
                for connection in secondaryConnections {
                    if connection.videoPreviewLayer == nil {
                        Self.setFileAngle(
                            CameraOrientation.captureAngle(
                                sideways: sideways, nativePortrait: otherNative,
                                front: other.position == .front),
                            mirrored: Self.mirrorsLikePreview(
                                secondaryConnections.first { $0.videoPreviewLayer != nil },
                                front: other.position == .front), on: connection)
                    } else {
                        Self.setAngle(
                            CameraOrientation.previewAngle(nativePortrait: otherNative), on: connection)
                    }
                }
            }
            #if DEBUG
            logAngles(sideways: sideways)
            #endif
        }
    }

    private static func setAngle(_ angle: CGFloat, on connection: AVCaptureConnection?) {
        guard let connection, connection.isVideoRotationAngleSupported(angle) else { return }
        connection.videoRotationAngle = angle
    }

    /// The front camera's file is mirrored, so the take looks exactly like the
    /// viewfinder (Cassie, 2026-11-21). Text filmed with the front camera reads
    /// backwards; that is the accepted cost. The back camera is never mirrored.
    static func mirrorsLikePreview(_ preview: AVCaptureConnection?, front: Bool) -> Bool {
        front
    }

    static func setFileAngle(
        _ angle: CGFloat, mirrored: Bool, on connection: AVCaptureConnection?
    ) {
        guard let connection else { return }
        setAngle(angle, on: connection)
        if connection.isVideoMirroringSupported {
            connection.automaticallyAdjustsVideoMirroring = false
            connection.isVideoMirrored = mirrored
        }
    }

    #if DEBUG
    nonisolated static func diag(_ items: Any...) {
        print(items.map { "\($0)" }.joined(separator: " "))
        fflush(stdout)
    }

    nonisolated static func diagName(_ device: AVCaptureDevice?) -> String {
        guard let device else { return "none" }
        let dims = CMVideoFormatDescriptionGetDimensions(device.activeFormat.formatDescription)
        let side = device.position == .front ? "front" : "back"
        return
            "\(side)/\(device.deviceType.rawValue.split(separator: ".").last ?? "")/format=\(dims.width)x\(dims.height)"
            + "/nativePortrait=\(CameraOrientation.nativePortrait(device))"
    }

    private func logAngles(sideways: Bool) {
        let file = movieOutput.connection(with: .video)
        Self.diag(
            "[诊断] angles sideways=\(sideways) primary=\(Self.diagName(videoInput?.device))",
            "file=\(file?.videoRotationAngle ?? -1) mirrored=\(file?.isVideoMirrored ?? false)",
            "preview=\(previewLayer?.connection?.videoRotationAngle ?? -1)")
        for connection in secondaryConnections {
            Self.diag(
                "[诊断]   inset=\(Self.diagName(secondaryInput?.device))",
                connection.videoPreviewLayer == nil ? "file" : "preview",
                "=\(connection.videoRotationAngle) mirrored=\(connection.isVideoMirrored)")
        }
    }
    #endif

    #if DEBUG
    nonisolated static func logTakeGeometry(_ url: URL, sideways: Bool, label: String = "final") {
        Task.detached {
            guard let track = try? await AVURLAsset(url: url).loadTracks(withMediaType: .video).first,
                let natural = try? await track.load(.naturalSize),
                let transform = try? await track.load(.preferredTransform)
            else { return }
            let shown = natural.applying(transform)
            diag(
                "[诊断] take \(label) sideways=\(sideways) natural=\(natural) transform=\(transform)",
                "shown=\(abs(shown.width))x\(abs(shown.height))")
        }
    }
    #endif

}
