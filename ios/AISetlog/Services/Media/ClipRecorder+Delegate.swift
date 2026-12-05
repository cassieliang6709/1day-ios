// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

extension ClipRecorder {

    func fileOutput(
        _ output: AVCaptureFileOutput,
        didFinishRecordingTo outputFileURL: URL,
        from connections: [AVCaptureConnection],
        error: Error?
    ) {
        let finishedSuccessfully =
            error == nil
            || ((error as NSError?)?.userInfo[AVErrorRecordingSuccessfullyFinishedKey] as? Bool == true)

        let isPrimary = output === movieOutput
        let camera =
            connections
            .first { $0.inputPorts.contains { $0.mediaType == .video } }?
            .inputPorts.first { $0.mediaType == .video }?.input as? AVCaptureDeviceInput
        #if DEBUG
        Self.logTakeGeometry(
            outputFileURL, sideways: recordingSideways,
            label: "raw \(isPrimary ? "primary" : "inset") \(Self.diagName(camera?.device))")
        #endif

        Task { @MainActor in
            // Upright, PiP and style passes are several exports; without this they fail as soon as the app is
            // backgrounded and silently fall back to the raw take.
            let background = BackgroundTime.begin("clip-post-processing")
            defer { background.end() }
            let file: URL? = finishedSuccessfully ? outputFileURL : nil
            if !finishedSuccessfully {
                try? FileManager.default.removeItem(at: outputFileURL)
            }
            if isPrimary {
                self.pendingPrimary = .some(file)
                self.pendingPrimaryCamera = camera?.device.uniqueID
            } else {
                self.pendingSecondary = .some(file)
                self.pendingSecondaryCamera = camera?.device.uniqueID
            }
            guard case .some(let rawPrimary) = self.pendingPrimary,
                case .some(let rawSecondary) = self.pendingSecondary
            else { return }
            self.pendingPrimary = nil
            self.pendingSecondary = nil
            let primaryCamera = self.pendingPrimaryCamera
            let secondaryCamera = self.pendingSecondaryCamera

            let wantLandscape = self.recordingSideways
            var learnedSomething = false
            func checked(_ url: URL?, camera: String?) async -> URL? {
                guard let url else { return nil }
                let result = await CameraOrientation.upright(url, landscape: wantLandscape)
                if let camera, let native = result.nativePortrait,
                    CameraOrientation.remember(nativePortrait: native, for: camera)
                {
                    learnedSomething = true
                }
                return result.url
            }
            let primary = await checked(rawPrimary, camera: primaryCamera)
            let secondary = await checked(rawSecondary, camera: secondaryCamera)
            if learnedSomething { self.applyAngles() }

            guard let primary else {
                if let secondary { try? FileManager.default.removeItem(at: secondary) }
                self.recordedAt = nil
                self.state = .ready
                self.lastFailure = .now
                self.failureCount += 1
                return
            }
            if let secondary,
                let composed = await PiPComposer.compose(
                    primary: primary,
                    secondary: secondary,
                    secondaryIsMain: self.isSwapped,
                    inset: wantLandscape
                        ? PiPComposer.sidewaysRect(self.insetRect)
                        : self.insetRect,
                    aspect: self.cameraStyle.aspectRatio(for: self.orientation)
                        ?? (self.orientation.cropsAfterRecording ? 1 : nil))
            {
                self.clipURL = await CameraStyleBaker.bake(
                    composed, style: self.cameraStyle,
                    orientation: self.orientation, recordedAt: self.recordedAt)
                self.state = .ready
                return
            }
            if let secondary { try? FileManager.default.removeItem(at: secondary) }
            let kept =
                self.orientation.cropsAfterRecording
                ? await SquareCrop.copy(of: primary)
                : primary
            self.clipURL = await CameraStyleBaker.bake(
                kept, style: self.cameraStyle,
                orientation: self.orientation, recordedAt: self.recordedAt)
            self.state = .ready
        }
    }

}
