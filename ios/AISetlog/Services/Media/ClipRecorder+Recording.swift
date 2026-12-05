// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

extension ClipRecorder {

    func flipCamera() {
        guard state == .ready else { return }
        if isDualCamera {
            isSwapped.toggle()
            return
        }
        let newPosition: AVCaptureDevice.Position = position == .front ? .back : .front
        Self.sessionQueue.sync {
            session.beginConfiguration()
            if let videoInput { session.removeInput(videoInput) }
            if let camera = camera(for: newPosition),
                Self.prepare(camera, for: session),
                let input = try? AVCaptureDeviceInput(device: camera),
                session.canAddInput(input)
            {
                session.addInput(input)
                videoInput = input
                position = newPosition
            } else if let videoInput, session.canAddInput(videoInput) {
                session.addInput(videoInput)
            }
            session.commitConfiguration()
        }
        applyOrientation()
        refreshZoom()
        applyTorch()
    }

    func startRecording(seconds: Double) {
        guard state == .ready else { return }
        #if DEBUG && targetEnvironment(simulator)
        if Self.isSimulated {
            recordedAt = .now
            state = .recording
            simulatedSeconds = seconds
            simulatedTake = Task { @MainActor [weak self] in
                try? await Task.sleep(for: .seconds(seconds))
                guard !Task.isCancelled else { return }
                await self?.finishSimulatedTake()
            }
            return
        }
        #endif

        let url = FileManager.default.temporaryDirectory
            .appendingPathComponent("clip_\(UUID().uuidString).mov")
        recordedAt = .now
        state = .recording
        let sideways = forcedLandscape
        recordingSideways = sideways

        Self.sessionQueue.async { [self] in
            if !session.isRunning { session.startRunning() }
            guard session.isRunning,
                movieOutput.connection(with: .video)?.isActive == true
            else {
                Task { @MainActor in
                    self.recordedAt = nil
                    self.state = .unavailable
                }
                return
            }

            movieOutput.maxRecordedDuration = CMTime(
                seconds: seconds,
                preferredTimescale: 600)
            if let device = videoInput?.device {
                Self.setFileAngle(
                    CameraOrientation.captureAngle(
                        sideways: sideways, nativePortrait: CameraOrientation.nativePortrait(device),
                        front: device.position == .front),
                    mirrored: Self.mirrorsLikePreview(previewLayer?.connection, front: device.position == .front),
                    on: movieOutput.connection(with: .video))
            }
            if let other = secondaryInput?.device {
                for connection in secondaryConnections where connection.videoPreviewLayer == nil {
                    Self.setFileAngle(
                        CameraOrientation.captureAngle(
                            sideways: sideways, nativePortrait: CameraOrientation.nativePortrait(other),
                            front: other.position == .front),
                        mirrored: Self.mirrorsLikePreview(
                            secondaryConnections.first { $0.videoPreviewLayer != nil }, front: other.position == .front),
                        on: connection)
                }
            }
            #if DEBUG
            let primaryAngle = movieOutput.connection(with: .video)?.videoRotationAngle ?? -1
            Self.diag(
                "[诊断] record start sideways=\(sideways) primary=\(Self.diagName(videoInput?.device))",
                "fileAngle=\(primaryAngle)",
                "inset=\(Self.diagName(secondaryInput?.device))",
                "insetFileAngle=\(secondaryConnections.first { $0.videoPreviewLayer == nil }?.videoRotationAngle ?? -1)"
            )
            #endif
            let dual =
                !secondaryConnections.isEmpty
                && secondaryOutput.connection(with: .video)?.isActive == true
            Task { @MainActor in
                self.pendingPrimary = nil
                self.pendingSecondary = dual ? nil : .some(nil)
            }
            movieOutput.startRecording(to: url, recordingDelegate: self)
            if dual {
                secondaryOutput.maxRecordedDuration = movieOutput.maxRecordedDuration
                secondaryOutput.startRecording(
                    to: FileManager.default.temporaryDirectory
                        .appendingPathComponent("clip_inset_\(UUID().uuidString).mov"),
                    recordingDelegate: self)
            }
        }
    }

    func stopRecording() {
        guard state == .recording else { return }
        #if DEBUG && targetEnvironment(simulator)
        if Self.isSimulated {
            simulatedTake?.cancel()
            Task { @MainActor in await finishSimulatedTake() }
            return
        }
        #endif
        Self.sessionQueue.async { [movieOutput, secondaryOutput] in
            if movieOutput.isRecording { movieOutput.stopRecording() }
            if secondaryOutput.isRecording { secondaryOutput.stopRecording() }
        }
    }

    #if DEBUG && targetEnvironment(simulator)
    @MainActor
    private func finishSimulatedTake() async {
        guard state == .recording, !simulatedFinishing, let started = recordedAt else { return }
        simulatedFinishing = true
        defer { simulatedFinishing = false }
        simulatedTake = nil
        let held = min(max(Date.now.timeIntervalSince(started), 1), simulatedSeconds)
        let url: URL?
        if let sampleTake = await Self.sampleFootageTake(seconds: held) {
            url = sampleTake
        } else {
            url = await DemoClipFactory.makeClip(
                moment: Int.random(in: 1...4),
                label: "Simulator",
                author: nil,
                seconds: held,
                orientation: orientation)
        }
        if let url {
            clipURL = await CameraStyleBaker.bake(
                url, style: cameraStyle, orientation: orientation, recordedAt: started)
        } else {
            clipURL = nil
        }
        state = .ready
    }

    private static func sampleFootageTake(seconds: Double) async -> URL? {
        guard UserDefaults.standard.bool(forKey: "storeShots"),
            let source = Bundle.main.url(forResource: "sample-film", withExtension: "mp4")
        else { return nil }
        let output = FileManager.default.temporaryDirectory
            .appendingPathComponent("simulated-take-\(UUID()).mov")
        let asset = AVURLAsset(url: source)
        guard let duration = try? await asset.load(.duration).seconds, duration > 0,
            let exporter = AVAssetExportSession(asset: asset, presetName: AVAssetExportPresetPassthrough)
        else { return nil }
        exporter.outputURL = output
        exporter.outputFileType = .mov
        exporter.timeRange = CMTimeRange(
            start: .zero, duration: CMTime(seconds: min(duration, seconds), preferredTimescale: 600))
        await exporter.export()
        guard exporter.status == .completed else {
            try? FileManager.default.removeItem(at: output)
            return nil
        }
        return output
    }
    #endif

    #if DEBUG
    func acceptDemoClip(_ url: URL) {
        clipURL = url
        recordedAt = .now
    }
    #endif

    func retake() {
        if let clipURL, Self.isTemporary(clipURL) {
            try? FileManager.default.removeItem(at: clipURL)
        }
        clipURL = nil
        recordedAt = nil
        if state != .unavailable { state = .ready }
    }

    private static func isTemporary(_ url: URL) -> Bool {
        let tmp = FileManager.default.temporaryDirectory.standardizedFileURL.path
        return url.standardizedFileURL.path.hasPrefix(tmp)
    }

    func teardown() {
        let session = self.session
        Self.sessionQueue.async {
            if session.isRunning { session.stopRunning() }
        }
    }

}
