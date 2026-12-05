// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Foundation

extension ClipRecorder {

    var canUseTorch: Bool { torchDevice != nil }

    private var torchDevice: AVCaptureDevice? {
        [videoInput?.device, secondaryInput?.device]
            .compactMap { $0 }
            .first { $0.position == .back && $0.hasTorch && $0.isTorchModeSupported(.on) }
    }

    func toggleTorch() {
        isTorchOn.toggle()
        applyTorch()
    }

    func applyTorch() {
        guard let device = torchDevice else { return }
        let on = isTorchOn
        Self.sessionQueue.async {
            do { try device.lockForConfiguration() } catch { return }
            device.torchMode = on ? .on : .off
            device.unlockForConfiguration()
        }
    }

    func setZoom(_ display: CGFloat) {
        guard let device = videoInput?.device else { return }
        let clamped = zoomCapabilities.clampedDisplay(display)
        zoom = clamped

        let factor = zoomCapabilities.factor(forDisplay: clamped)
        Self.sessionQueue.async {
            do {
                try device.lockForConfiguration()
            } catch {
                return
            }
            device.videoZoomFactor = min(
                max(factor, device.minAvailableVideoZoomFactor),
                device.maxAvailableVideoZoomFactor)
            device.unlockForConfiguration()
        }
    }

    func refreshZoom() {
        guard let device = videoInput?.device else {
            zoomCapabilities = .unavailable
            zoom = 1
            return
        }
        zoomCapabilities = CameraZoom(device: device)
        setZoom(1)
    }

}
