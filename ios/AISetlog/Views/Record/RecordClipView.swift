import SwiftUI
import Observation
import AVFoundation
import AVKit

struct RecordClipView: View {
    let day: Int
    var slotTitle: String?
    var momentCount = 0
    @State var clipLength: Challenge.ClipLength = .tiny
    var showsPrompt = true
    var isFreeform = false
    var orientation: Challenge.Orientation = .portrait
    var lockedCamera: CameraStyle? = nil
    var unfiledGuard: UnfiledClipGuard?
    var onCloseFreeform: (() -> Void)?
    var startsSideways = false
    let onSave: (URL, String?) -> Void

    @Environment(\.dismiss) var dismiss
    @Environment(ChallengeStore.self) var store
    @Environment(ClipDraftStore.self) var drafts
    @Environment(AccountStore.self) var account
    @State var recorder = ClipRecorder()
    @State var ringProgress: CGFloat = 0
    @State var overlayText = ""
    @State var showSavePicker = false
    @State var sendTo: Set<UUID> = []
    @State var afterSignIn: (() -> Void)?
    @State var showNoPlaceExits = false
    @State var toast: String?
    @State var freeformOrientation: Challenge.Orientation = .portrait
    @State var showsZoomSlider = false
    @State var pinchStartZoom: CGFloat?
    @State var manualSideways = false
    @State var tilt = DeviceTiltWatcher(holdSeconds: 0)
    var deviceTurn: Double { manualSideways ? 90 : 0 }
    var captureOrientation: Challenge.Orientation {
        manualSideways ? .landscape : effectiveOrientation
    }
    @State var reviewOrientation: Challenge.Orientation = .portrait
    @State var measuredReviewAspect: CGFloat?
    var isSideways: Bool { deviceTurn != 0 }
    @State var isLeaving = false
    @State var stopRequested = false
    @FocusState var overlayTextFocused: Bool

    @AppStorage(AppLanguage.storageKey) private var appLanguage: AppLanguage = .system

    var myName: String? { account.account?.displayName }
    var myTint: Color { Color.oneDayBrand }
    @AppStorage(CameraStyle.storageKey) private var cameraStyle: CameraStyle = CameraStyle.defaultCamera

    static let takeSeconds: Double = 2
    var clipSeconds: Double { Self.takeSeconds }
    var clipSecondsText: String { Challenge.ClipLength.tiny.secondsLabel }
    var bottomInset: CGFloat { isFreeform ? OneDay.tabBarClearance + 8 : 8 }
    var activeCamera: CameraStyle {
        let camera = lockedCamera ?? cameraStyle
        return CameraStyle.selectable.contains(camera) ? camera : CameraStyle.defaultCamera
    }

    var effectiveOrientation: Challenge.Orientation {
        isFreeform ? freeformOrientation : orientation
    }
    var filingOrientation: Challenge.Orientation {
        recorder.clipURL == nil ? captureOrientation : reviewOrientation
    }
    var trimmedOverlayText: String? {
        let text = overlayText.trimmingCharacters(in: .whitespacesAndNewlines)
        return text.isEmpty ? nil : text
    }
    var localizedMomentTitle: String {
        slotTitle.map { MomentCatalog.localize($0) } ?? Strings.thisMoment
    }

    var stampedMomentTitle: String? {
        isFreeform ? nil : localizedMomentTitle
    }

    var body: some View {
        if #available(iOS 18.0, *) {
            observingTake(withCaptureLifecycle(screen))
                .onCameraCaptureEvent(isEnabled: captureControlEnabled) { event in
                    guard event.phase == .ended else { return }
                    capturePressed()
                }
        } else {
            observingTake(withCaptureLifecycle(screen))
        }
    }

    private var screen: some View {
        ZStack {
            OneDay.canvas.ignoresSafeArea()
            CuteCameraBackdrop()

            if let url = recorder.clipURL {
                reviewView(url)
            } else {
                switch recorder.state {
                case .unavailable:
                    unavailableView
                case .idle:
                    loadingView
                default:
                    cameraView
                }
            }

            if let toast {
                VStack {
                    Spacer()
                    Text(toast)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 12)
                        .background(.black.opacity(0.65), in: Capsule())
                        .padding(.bottom, 130)
                }
                .transition(.opacity)
            }
        }
    }

    private func withCaptureLifecycle(_ content: some View) -> some View {
        content
            .onAppear { tilt.start() }
            .onDisappear { tilt.stop() }
            .task {
                if startsSideways {
                    manualSideways = true
                    recorder.forcedLandscape = true
                }
                recorder.orientation = captureOrientation
                if !CameraStyle.selectable.contains(cameraStyle) {
                    cameraStyle = CameraStyle.defaultCamera
                }
                recorder.cameraStyle = activeCamera
                await recorder.configure()
            }
            .onReceive(
                NotificationCenter.default.publisher(
                    for: AVCaptureDevice.wasConnectedNotification
                )
            ) { _ in
                guard recorder.state == .unavailable else { return }
                Task { await recorder.configure() }
            }
            .onDisappear {
                recorder.teardown()
                unfiledGuard?.isRecording = false
            }
            .allowsHitTesting(!isLeaving)
            .sensoryFeedback(.impact(weight: .medium), trigger: recorder.state) { _, now in
                now == .recording
            }
            .sensoryFeedback(.success, trigger: recorder.clipURL) { _, now in now != nil }
            .sensoryFeedback(.error, trigger: recorder.failureCount)
            .onChange(of: recorder.failureCount) { _, _ in
                ringProgress = 0
                showToast(Strings.recordingFailed)
            }
    }

    private func observingTake(_ content: some View) -> some View {
        content
            .signInGate($afterSignIn)
            .onChange(of: effectiveOrientation) { _, newValue in
                recorder.orientation = manualSideways ? .landscape : newValue
            }
            .onChange(of: cameraStyle) { _, _ in
                recorder.cameraStyle = activeCamera
            }
            .onChange(of: filingOrientation) { _, _ in
                sendTo.formIntersection(Set(sendableRooms.map(\.id)))
            }
            .onChange(of: recorder.state) { _, state in
                if state == .ready { stopRequested = false }
                unfiledGuard?.isRecording = state == .recording
                if state == .recording {
                    reviewOrientation = captureOrientation
                    measuredReviewAspect = nil
                    ringProgress = 0
                    withAnimation(.linear(duration: clipSeconds)) { ringProgress = 1 }
                }
            }
            .onChange(of: recorder.clipURL) { _, url in
                guard isFreeform, let unfiledGuard else { return }
                unfiledGuard.hasUnfiledClip = url != nil
                unfiledGuard.keep = { keepAsDraft() }
                unfiledGuard.discard = { clearReview() }
            }
    }
}
