// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

extension ClipRecorder {

    /// Multi-cam format limit. Older phones (iPhone SE) go over the system
    /// pressure budget with two 1080p30 cameras, so dual mode steps down.
    struct CaptureCap: Equatable {
        var width: Int32 = 1920
        var height: Int32 = 1080
        var fps: Int32 = 30
    }

    static let dualCaps: [(main: CaptureCap, other: CaptureCap)] = [
        (CaptureCap(), CaptureCap()),
        (CaptureCap(), CaptureCap(width: 1280, height: 720)),
        (CaptureCap(width: 1280, height: 720), CaptureCap(width: 1280, height: 720)),
        (CaptureCap(width: 1280, height: 720, fps: 24), CaptureCap(width: 1280, height: 720, fps: 24)),
        (CaptureCap(width: 1280, height: 720, fps: 24), CaptureCap(width: 640, height: 480, fps: 24)),
        (CaptureCap(width: 640, height: 480, fps: 24), CaptureCap(width: 640, height: 480, fps: 24)),
    ]

    static func prepare(
        _ device: AVCaptureDevice, for session: AVCaptureSession, cap: CaptureCap = CaptureCap()
    ) -> Bool {
        guard session is AVCaptureMultiCamSession else { return true }
        let formats = device.formats.filter { format in
            let size = CMVideoFormatDescriptionGetDimensions(format.formatDescription)
            return format.isMultiCamSupported
                && size.width <= cap.width && size.height <= cap.height
                && format.videoSupportedFrameRateRanges.contains { $0.maxFrameRate >= Double(cap.fps) }
        }
        guard
            let best = formats.max(by: {
                CMVideoFormatDescriptionGetDimensions($0.formatDescription).width
                    < CMVideoFormatDescriptionGetDimensions($1.formatDescription).width
            })
        else { return true }
        do {
            try device.lockForConfiguration()
            device.activeFormat = best
            device.activeVideoMinFrameDuration = CMTime(value: 1, timescale: cap.fps)
            device.activeVideoMaxFrameDuration = CMTime(value: 1, timescale: cap.fps)
            device.unlockForConfiguration()
            return true
        } catch {
            return false
        }
    }

    func setDualCamera(_ on: Bool) {
        guard state == .ready, clipURL == nil, supportsDualCamera, on != isDualCamera else { return }
        Self.sessionQueue.async { [self] in
            let ok =
                on
                ? addSecondaryCamera()
                : {
                    removeSecondaryCamera()
                    return true
                }()
            Task { @MainActor in
                self.isDualCamera = on && ok
                if !self.isDualCamera { self.isSwapped = false }
                self.applyOrientation()
                self.refreshZoom()
                self.applyTorch()
            }
        }
    }

    func attachSecondaryPreview(_ previewLayer: AVCaptureVideoPreviewLayer) {
        // 交给 sessionQueue 后主线程不再碰这个 layer 的连接，AVFoundation 要求在这条队列上建连接。
        nonisolated(unsafe) let layer = previewLayer
        Self.sessionQueue.async { [self] in
            secondaryPreviewLayer = layer
            guard let secondaryInput, let port = Self.videoPort(of: secondaryInput),
                !secondaryConnections.contains(where: { $0.videoPreviewLayer === layer })
            else { return }
            let connection = AVCaptureConnection(inputPort: port, videoPreviewLayer: layer)
            session.beginConfiguration()
            if session.canAddConnection(connection) {
                session.addConnection(connection)
                secondaryConnections.append(connection)
            }
            session.commitConfiguration()
            Task { @MainActor in self.applyAngles() }
        }
    }

    private static func videoPort(of input: AVCaptureDeviceInput) -> AVCaptureInput.Port? {
        input.ports(
            for: .video,
            sourceDeviceType: input.device.deviceType,
            sourceDevicePosition: input.device.position
        ).first
    }

    private func addSecondaryCamera() -> Bool {
        guard let multi = session as? AVCaptureMultiCamSession,
            let primary = videoInput
        else { return false }
        let pairs = AVCaptureDevice.DiscoverySession(
            deviceTypes: Self.backCameraTypes + Self.frontCameraTypes,
            mediaType: .video,
            position: .unspecified
        ).supportedMultiCamDeviceSets
        #if DEBUG
        Self.diag("[dual] multicam sets:", pairs.map { $0.map(Self.diagName) })
        #endif

        let backTypes =
            position == .back
            ? [primary.device.deviceType] + Self.backCameraTypes
            : [.builtInWideAngleCamera] + Self.backCameraTypes
        var chosen: (main: AVCaptureDevice, other: AVCaptureDevice)?
        for type in backTypes {
            guard let back = AVCaptureDevice.default(type, for: .video, position: .back),
                let front = AVCaptureDevice.default(
                    .builtInWideAngleCamera, for: .video, position: .front),
                pairs.contains(where: { $0.contains(back) && $0.contains(front) })
            else { continue }
            chosen = position == .back ? (back, front) : (front, back)
            break
        }
        #if DEBUG
        Self.diag("[dual] chosen:", Self.diagName(chosen?.main), Self.diagName(chosen?.other))
        #endif
        guard let chosen, Self.prepare(chosen.main, for: session),
            Self.prepare(chosen.other, for: session),
            let otherInput = try? AVCaptureDeviceInput(device: chosen.other)
        else {
            #if DEBUG
            Self.diag("[dual] fail: no pair / prepare / input")
            #endif
            return false
        }

        session.beginConfiguration()
        if chosen.main != primary.device {
            session.removeInput(primary)
            if let input = try? AVCaptureDeviceInput(device: chosen.main),
                session.canAddInput(input)
            {
                session.addInput(input)
                videoInput = input
            } else {
                session.addInput(primary)
            }
        }
        guard session.canAddInput(otherInput), session.canAddOutput(secondaryOutput) else {
            #if DEBUG
            Self.diag(
                "[dual] fail: canAddInput", session.canAddInput(otherInput),
                "canAddOutput", session.canAddOutput(secondaryOutput))
            #endif
            session.commitConfiguration()
            return false
        }
        session.addInputWithNoConnections(otherInput)
        session.addOutputWithNoConnections(secondaryOutput)
        var added: [AVCaptureConnection] = []
        if let port = Self.videoPort(of: otherInput) {
            let toFile = AVCaptureConnection(inputPorts: [port], output: secondaryOutput)
            if session.canAddConnection(toFile) {
                session.addConnection(toFile)
                added.append(toFile)
            }
            if let layer = secondaryPreviewLayer {
                let toPreview = AVCaptureConnection(inputPort: port, videoPreviewLayer: layer)
                if session.canAddConnection(toPreview) {
                    session.addConnection(toPreview)
                    added.append(toPreview)
                }
            }
        }
        session.commitConfiguration()
        #if DEBUG
        Self.diag(
            "[dual] added", added.count, "hardwareCost", multi.hardwareCost,
            "pressureCost", multi.systemPressureCost,
            Self.diagName(chosen.main), Self.diagName(chosen.other))
        #endif

        let main = videoInput?.device ?? chosen.main
        var fits = multi.hardwareCost <= 1 && multi.systemPressureCost <= 1
        for cap in Self.dualCaps.dropFirst() where !added.isEmpty && !fits {
            session.beginConfiguration()
            _ = Self.prepare(main, for: session, cap: cap.main)
            _ = Self.prepare(chosen.other, for: session, cap: cap.other)
            session.commitConfiguration()
            fits = multi.hardwareCost <= 1 && multi.systemPressureCost <= 1
            #if DEBUG
            Self.diag(
                "[dual] step down", "hardwareCost", multi.hardwareCost,
                "pressureCost", multi.systemPressureCost,
                Self.diagName(main), Self.diagName(chosen.other), "fps", cap.main.fps)
            #endif
        }

        guard !added.isEmpty, fits else {
            secondaryInput = otherInput
            secondaryConnections = added
            removeSecondaryCamera()
            return false
        }
        secondaryInput = otherInput
        secondaryConnections = added
        Task { @MainActor in self.applyAngles() }
        return true
    }

    private func removeSecondaryCamera() {
        session.beginConfiguration()
        for connection in secondaryConnections where session.connections.contains(where: { $0 === connection }) {
            session.removeConnection(connection)
        }
        secondaryConnections = []
        if let secondaryInput { session.removeInput(secondaryInput) }
        secondaryInput = nil
        if session.outputs.contains(secondaryOutput) { session.removeOutput(secondaryOutput) }
        if let current = videoInput { _ = Self.prepare(current.device, for: session) }
        if position == .back, let current = videoInput,
            let widest = camera(for: .back), widest != current.device,
            Self.prepare(widest, for: session)
        {
            session.removeInput(current)
            if let input = try? AVCaptureDeviceInput(device: widest), session.canAddInput(input) {
                session.addInput(input)
                videoInput = input
            } else {
                session.addInput(current)
            }
        }
        session.commitConfiguration()
    }

}
