import SwiftUI
import UIKit
// AVFoundation 的采集对象都只在 sessionQueue 上用，SDK 还没给它们标 Sendable。
@preconcurrency import AVFoundation
import Observation

@Observable
final class ClipRecorder: NSObject, AVCaptureFileOutputRecordingDelegate, @unchecked Sendable {
    enum State { case idle, ready, recording, unavailable }

    let session: AVCaptureSession =
        AVCaptureMultiCamSession.isMultiCamSupported
        ? AVCaptureMultiCamSession()
        : AVCaptureSession()
    static let sessionQueue = DispatchQueue(label: "com.cassie.AISetlog.capture-session")
    let movieOutput = AVCaptureMovieFileOutput()
    @ObservationIgnored private let inputLock = NSLock()
    @ObservationIgnored private var _videoInput: AVCaptureDeviceInput?
    var videoInput: AVCaptureDeviceInput? {
        get {
            access(keyPath: \.videoInput)
            return inputLock.withLock { _videoInput }
        }
        set {
            withMutation(keyPath: \.videoInput) { inputLock.withLock { _videoInput = newValue } }
        }
    }
    var position: AVCaptureDevice.Position = .back

    weak var previewLayer: AVCaptureVideoPreviewLayer?
    @ObservationIgnored private var connectionObservers: [NSObjectProtocol] = []

    let secondaryOutput = AVCaptureMovieFileOutput()
    @ObservationIgnored private var _secondaryInput: AVCaptureDeviceInput?
    var secondaryInput: AVCaptureDeviceInput? {
        get {
            access(keyPath: \.secondaryInput)
            return inputLock.withLock { _secondaryInput }
        }
        set {
            withMutation(keyPath: \.secondaryInput) { inputLock.withLock { _secondaryInput = newValue } }
        }
    }
    var secondaryConnections: [AVCaptureConnection] = []
    weak var secondaryPreviewLayer: AVCaptureVideoPreviewLayer?

    var isDualCamera = false
    var isSwapped = false
    var insetRect: CGRect = PiPInsetLayout.load() {
        didSet { PiPInsetLayout.save(insetRect) }
    }
    var pendingPrimary: URL??
    var pendingPrimaryCamera: String?
    var pendingSecondaryCamera: String?
    var recordingSideways = false
    var pendingSecondary: URL??

    var supportsDualCamera: Bool {
        session is AVCaptureMultiCamSession && !Self.isSimulated
    }

    private var isConfigured = false
    var orientation: Challenge.Orientation = .portrait {
        didSet { applyOrientation() }
    }
    var forcedLandscape = false {
        didSet { applyAngles() }
    }
    var cameraStyle: CameraStyle = .standard

    var state: State = .idle
    var clipURL: URL? {
        didSet {
            #if DEBUG
            if let clipURL { Self.logTakeGeometry(clipURL, sideways: forcedLandscape) }
            #endif
        }
    }
    var recordedAt: Date?

    var failureCount = 0
    var lastFailure: Date?

    private(set) var hasAudioAccess = true

    var zoomCapabilities: CameraZoom = .unavailable
    var zoom: CGFloat = 1

    var zoomPresets: [CGFloat] { zoomCapabilities.presets() }

    static let backCameraTypes: [AVCaptureDevice.DeviceType] = [
        .builtInTripleCamera,
        .builtInDualWideCamera,
        .builtInDualCamera,
        .builtInWideAngleCamera,
    ]

    static let frontCameraTypes: [AVCaptureDevice.DeviceType] = [.builtInWideAngleCamera]

    func camera(for position: AVCaptureDevice.Position) -> AVCaptureDevice? {
        let preferred = position == .front ? Self.frontCameraTypes : Self.backCameraTypes
        for type in preferred {
            if let device = AVCaptureDevice.default(type, for: .video, position: position) {
                return device
            }
        }
        let discovery = AVCaptureDevice.DiscoverySession(
            deviceTypes: [.builtInWideAngleCamera, .external],
            mediaType: .video,
            position: .unspecified
        )
        return discovery.devices.first
    }

    #if DEBUG && targetEnvironment(simulator)
    static var isSimulated: Bool {
        UserDefaults.standard.bool(forKey: "simulatedCamera")
    }
    var simulatedTake: Task<Void, Never>?
    var simulatedSeconds: Double = 0
    var simulatedFinishing = false
    #else
    static var isSimulated: Bool { false }
    #endif

    func configure() async {
        #if DEBUG && targetEnvironment(simulator)
        if Self.isSimulated {
            hasAudioAccess = true
            state = .ready
            return
        }
        #endif
        guard await AVCaptureDevice.requestAccess(for: .video) else {
            state = .unavailable
            return
        }
        let hasAudioAccess = await AVCaptureDevice.requestAccess(for: .audio)
        self.hasAudioAccess = hasAudioAccess

        let configured = await withCheckedContinuation { continuation in
            Self.sessionQueue.async { [self] in
                if isConfigured {
                    continuation.resume(returning: true)
                    return
                }

                session.beginConfiguration()
                if session.canSetSessionPreset(.high) {
                    session.sessionPreset = .high
                }

                guard
                    let camera = camera(for: position),
                    Self.prepare(camera, for: session),
                    let input = try? AVCaptureDeviceInput(device: camera),
                    session.canAddInput(input),
                    session.canAddOutput(movieOutput)
                else {
                    session.commitConfiguration()
                    continuation.resume(returning: false)
                    return
                }

                session.addInput(input)
                videoInput = input

                if hasAudioAccess,
                    let mic = AVCaptureDevice.default(for: .audio),
                    let audioInput = try? AVCaptureDeviceInput(device: mic),
                    session.canAddInput(audioInput)
                {
                    session.addInput(audioInput)
                }

                session.addOutput(movieOutput)
                session.commitConfiguration()
                isConfigured = true
                continuation.resume(returning: true)
            }
        }

        guard configured else {
            state = .unavailable
            return
        }
        if connectionObservers.isEmpty {
            let center = NotificationCenter.default
            let reapply: @Sendable (Notification) -> Void = { [weak self] _ in
                Task { @MainActor in self?.applyAngles() }
            }
            connectionObservers = [
                center.addObserver(
                    forName: AVCaptureInput.Port.formatDescriptionDidChangeNotification,
                    object: nil, queue: nil, using: reapply),
                center.addObserver(
                    forName: AVCaptureSession.didStartRunningNotification,
                    object: session, queue: nil, using: reapply),
            ]
        }
        applyOrientation()
        refreshZoom()
        state = .ready
    }

    deinit {
        connectionObservers.forEach(NotificationCenter.default.removeObserver)
    }

    var isTorchOn = false

}
