import SwiftUI
import AVFoundation

extension RecordClipView {
    var cameraView: some View {
        VStack(spacing: 10) {
            topBar

            CameraShell(
                name: myName,
                momentTitle: stampedMomentTitle,
                day: day,
                momentCount: momentCount,
                mode: recorder.state == .recording ? .recording : .live,
                timestamp: recorder.recordedAt,
                overlayText: nil,
                clipSeconds: clipSeconds,
                showsPrompt: showsPrompt,
                aspectRatio: activeCamera.aspectRatio(for: effectiveOrientation)
                    ?? effectiveOrientation.aspectRatio,
                cameraStyle: activeCamera,
                turn: deviceTurn
            ) {
                #if DEBUG && targetEnvironment(simulator)
                if ClipRecorder.isSimulated {
                    SimulatedCameraPreview()
                } else {
                    livePreview
                }
                #else
                livePreview
                #endif
            }
            .overlay(alignment: .topLeading) {
                if !recorder.hasAudioAccess {
                    Button {
                        guard let url = URL(string: UIApplication.openSettingsURLString)
                        else { return }
                        UIApplication.shared.open(url)
                    } label: {
                        Label(Strings.noSoundOpenSettings, systemImage: "mic.slash.fill")
                            .font(.caption2.weight(.bold))
                            .padding(.horizontal, 9)
                            .padding(.vertical, 6)
                            .cameraGlass(.capsule)
                    }
                    .buttonStyle(.plain)
                    .padding(12)
                }
            }
            .gesture(
                MagnifyGesture(minimumScaleDelta: 0.01)
                    .onChanged { value in
                        let start = pinchStartZoom ?? recorder.zoom
                        pinchStartZoom = start
                        recorder.setZoom(start * value.magnification)
                    }
                    .onEnded { _ in pinchStartZoom = nil }
            )
            .overlay(alignment: zoomAlignment) {
                if isSideways {
                    zoomControls
                        .fixedSize()
                        .rotationEffect(.degrees(deviceTurn))
                        .frame(width: 56)
                        .padding(deviceTurn > 0 ? .leading : .trailing, Self.burnInHeight - 16)
                } else {
                    zoomControls
                        .padding(.bottom, Self.burnInHeight)
                }
            }
            .overlay {
                if isSideways && recorder.state != .recording && !tilt.isHeldSideways {
                    sidewaysHint.transition(.opacity)
                }
            }
            .layoutPriority(1)

            shutterRow
        }
        .animation(OneDay.Motion.snap, value: deviceTurn)
        .onChange(of: manualSideways) { _, on in
            recorder.forcedLandscape = on
            recorder.orientation = captureOrientation
        }
        .padding(.horizontal, 12)
        .padding(.top, 8)
        .padding(.bottom, bottomInset)
    }

    private var sidewaysHint: some View {
        VStack(spacing: 10) {
            Image(systemName: "rotate.left")
                .font(.system(size: 44, weight: .semibold))
            Text(Strings.turnPhoneSideways)
                .font(.system(size: 17, weight: .heavy, design: .rounded))
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 22)
        .padding(.vertical, 18)
        .background(.black.opacity(0.45), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .allowsHitTesting(false)
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("camera-sideways")
    }

    private var zoomAlignment: Alignment {
        guard isSideways else { return .bottom }
        return deviceTurn > 0 ? .leading : .trailing
    }

    private static let burnInHeight: CGFloat = 72

    private var recordButtonVisual: some View {
        ZStack {
            Circle()
                .stroke(.white.opacity(0.55), lineWidth: 4)
                .frame(width: 66, height: 66)
            Circle()
                .fill(Color.oneDayBrand)
                .frame(width: 50, height: 50)
        }
    }

    private var idleRecordingControl: some View {
        CenteredCaptureControl(instruction: nil) {
            Button {
                startCapture()
            } label: {
                recordButtonVisual
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityAddTraits(.isButton)
        .accessibilityLabel(
            Strings.captureState(
                recording: false,
                secondsLabel: clipSecondsText
            )
        )
        .accessibilityHint(Strings.tapToFilmTwoSeconds)
        .accessibilityIdentifier("camera-shutter")
        .accessibilityAction { startCapture() }
    }

    private var recordingControls: some View {
        CenteredCaptureControl(instruction: nil) {
            Button(action: capturePressed) { countdownRing }
                .buttonStyle(.plain)
                .disabled(stopRequested)
                .accessibilityLabel(Strings.stopRecording)
                .accessibilityIdentifier("camera-stop")
        }
    }

    var captureControlEnabled: Bool {
        !isLeaving && !stopRequested && recorder.clipURL == nil
            && !showSavePicker && !showNoPlaceExits
            && (recorder.state == .ready || recorder.state == .recording)
    }

    func capturePressed() {
        guard captureControlEnabled else { return }
        if recorder.state == .recording {
            stopRequested = true
            recorder.stopRecording()
        } else {
            startCapture()
        }
    }

    private func startCapture() {
        guard !isLeaving, recorder.state == .ready, recorder.clipURL == nil else { return }
        stopRequested = false
        recorder.startRecording(seconds: clipSeconds)
    }

    private var countdownRing: some View {
        ZStack {
            Circle()
                .stroke(Color(.systemGray5), lineWidth: 4)
                .frame(width: 68, height: 68)
            Circle()
                .trim(from: 0, to: ringProgress)
                .stroke(myTint, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .frame(width: 68, height: 68)
            countdownNumber
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Strings.captureState(recording: true, secondsLabel: clipSecondsText))
    }

    private var countdownNumber: some View {
        TimelineView(.periodic(from: .now, by: 0.1)) { context in
            let elapsed = context.date.timeIntervalSince(recorder.recordedAt ?? context.date)
            let remaining = max(Int((clipSeconds - elapsed).rounded(.up)), 0)
            Text("\(remaining)")
                .font(.system(size: 28, weight: .black, design: .rounded))
                .foregroundStyle(myTint)
                .monospacedDigit()
        }
    }

    @ViewBuilder
    private var zoomControls: some View {
        let presets = recorder.zoomPresets
        if presets.count > 1 {
            ZoomControlRow(
                presets: presets,
                capabilities: recorder.zoomCapabilities,
                tint: Color.oneDayBrand,
                zoom: zoomBinding,
                showsSlider: $showsZoomSlider)
        }
    }

    private var zoomBinding: Binding<CGFloat> {
        Binding(
            get: { recorder.zoom },
            set: { recorder.setZoom($0) })
    }

    private var shutterRow: some View {
        HStack(spacing: 0) {
            HStack(spacing: 6) {
                sidewaysButton
                if recorder.supportsDualCamera { dualCameraButton.rotationEffect(.degrees(deviceTurn)) }
            }
            .frame(maxWidth: .infinity)

            ZStack {
                if recorder.state == .recording {
                    recordingControls
                } else {
                    idleRecordingControl
                }
            }

            HStack(spacing: 6) {
                flipButton.rotationEffect(.degrees(deviceTurn))
                flashButton.rotationEffect(.degrees(deviceTurn))
            }
            .frame(maxWidth: .infinity)
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 8)
    }

    private var sidewaysButton: some View {
        Button {
            withAnimation(OneDay.Motion.snap) { manualSideways.toggle() }
        } label: {
            Image(systemName: "rectangle.landscape.rotate")
                .foregroundStyle(isSideways ? Color.oneDayBrand : .white)
                .cameraGlass()
                .rotationEffect(.degrees(deviceTurn))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Strings.filmingSideways)
        .accessibilityAddTraits(isSideways ? .isSelected : [])
        .accessibilityIdentifier("camera-sideways-toggle")
        .disabled(recorder.state == .recording)
    }

    private var orientationButton: some View {
        Button {
            freeformOrientation =
                switch freeformOrientation {
                case .portrait: .landscape
                case .landscape: .square
                case .square: .portrait
                }
        } label: {
            Image(systemName: SetupStep.orientationIcon(freeformOrientation))
                .cameraGlass()
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Strings.switchOrientation)
        .disabled(recorder.state == .recording || recorder.clipURL != nil)
        .opacity(recorder.state == .recording || recorder.clipURL != nil ? 0.45 : 1)
    }

    private var livePreview: some View {
        DualCameraStage(
            showsInset: recorder.isDualCamera,
            swapped: recorder.isSwapped,
            inset: recorder.insetRect,
            isEditable: recorder.state == .ready,
            onInsetChange: { recorder.insetRect = $0 },
            onTapInset: { recorder.flipCamera() }
        ) {
            CameraPreview(session: recorder.session) { recorder.attachPreview($0) }
        } secondary: {
            SecondaryCameraPreview(session: recorder.session) {
                recorder.attachSecondaryPreview($0)
            }
        }
    }

    private var dualCameraButton: some View {
        Button {
            recorder.setDualCamera(!recorder.isDualCamera)
        } label: {
            DualCameraGlyph(isOn: recorder.isDualCamera)
                .cameraGlass()
                .overlay(dualCameraOnRing)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Strings.dualCamera)
        .accessibilityAddTraits(recorder.isDualCamera ? .isSelected : [])
        .disabled(recorder.state != .ready || recorder.clipURL != nil)
        .opacity(recorder.state == .ready && recorder.clipURL == nil ? 1 : 0.45)
    }

    private var dualCameraOnRing: some View {
        Circle()
            .strokeBorder(Color.oneDayBrand, lineWidth: 2)
            .frame(width: 38, height: 38)
            .opacity(recorder.isDualCamera ? 1 : 0)
            .allowsHitTesting(false)
    }

    private var flashButton: some View {
        Button {
            recorder.toggleTorch()
        } label: {
            Image(systemName: recorder.isTorchOn ? "bolt.fill" : "bolt.slash.fill")
                .foregroundStyle(recorder.isTorchOn && recorder.canUseTorch ? Color.oneDayButter : .white)
                .cameraGlass()
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Strings.cameraFlash)
        .accessibilityAddTraits(recorder.isTorchOn ? .isSelected : [])
        .accessibilityIdentifier("camera-flash")
        .disabled(!recorder.canUseTorch)
        .opacity(recorder.canUseTorch ? 1 : 0.45)
    }

    private var flipButton: some View {
        Button {
            recorder.flipCamera()
        } label: {
            Image(systemName: "arrow.triangle.2.circlepath.camera.fill")
                .cameraGlass()
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Strings.flipCamera)
        .disabled(recorder.state != .ready || recorder.clipURL != nil)
        .opacity(recorder.state == .ready && recorder.clipURL == nil ? 1 : 0.45)
    }
}
