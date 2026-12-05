import SwiftUI
import AVFoundation

extension RecordClipView {
    @discardableResult
    func keepAsDraft(then next: (() -> Void)? = nil) -> Bool {
        guard let url = recorder.clipURL else { return false }
        do {
            try drafts.keep(
                tempURL: url,
                orientation: filingOrientation,
                overlayText: trimmedOverlayText,
                recordedAt: recorder.recordedAt ?? .now)
            clearReview()
            showToast(Strings.draftKept)
            if let next {
                isLeaving = true
                Task { @MainActor in
                    try? await Task.sleep(for: .seconds(1))
                    next()
                    isLeaving = false
                }
            }
            return true
        } catch {
            showToast(Strings.draftSaveFailed)
            return false
        }
    }

    var cameraAccessDenied: Bool {
        AVCaptureDevice.authorizationStatus(for: .video) == .denied
    }

    private func closeRequested() {
        guard recorder.clipURL != nil else {
            dismiss()
            return
        }
        if isFreeform {
            finishFreeTake { dismiss() }
            return
        }
        if let url = recorder.clipURL {
            onSave(url, trimmedOverlayText)
        }
        dismiss()
    }

    func finishFreeTake(then next: (() -> Void)? = nil) {
        guard let url = recorder.clipURL else {
            next?()
            return
        }
        let eligible = Set(sendableRooms.map(\.id))
        let rooms = sendTo.intersection(eligible)
        guard !rooms.isEmpty else {
            keepAsDraft(then: next)
            return
        }
        guard account.isSignedIn else {
            afterSignIn = { finishFreeTake(then: next) }
            return
        }
        let at = recorder.recordedAt ?? .now
        for id in rooms {
            store.sendToRoom(from: url, roomID: id, overlayText: trimmedOverlayText, recordedAt: at)
        }
        sendTo = []
        clearReview()
        showToast(Strings.sentToRooms)
        if let next {
            isLeaving = true
            Task { @MainActor in
                try? await Task.sleep(for: .seconds(1))
                next()
                isLeaving = false
            }
        }
    }

    func discardTake() {
        sendTo = []
        clearReview()
    }

    func clearReview() {
        recorder.retake()
        ringProgress = 0
        overlayText = ""
    }

    func showToast(_ text: String) {
        withAnimation { toast = text }
        Task { @MainActor in
            try? await Task.sleep(for: .seconds(1.9))
            if toast == text { withAnimation { toast = nil } }
        }
    }

    var topBar: some View {
        let turn = recorder.clipURL == nil ? deviceTurn : 0
        let sideways = turn != 0
        return HStack {
            if isFreeform {
                if let onCloseFreeform {
                    Button {
                        onCloseFreeform()
                    } label: {
                        Image(systemName: "xmark")
                            .cameraGlass()
                            .rotationEffect(.degrees(turn))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Strings.closeCamera)
                    .accessibilityIdentifier("camera-close")
                    .disabled(recorder.state == .recording)
                } else {
                    Color.clear.frame(width: 44, height: 1)
                }
            } else {
                Button {
                    closeRequested()
                } label: {
                    Image(systemName: "xmark")
                        .cameraGlass()
                        .rotationEffect(.degrees(turn))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.closeCamera)
                .disabled(recorder.state == .recording)
            }

            Spacer(minLength: 8)

            VStack(spacing: 1) {
                OneDayBrandLogo(width: sideways ? 64 : 92)
                Text(localizedMomentTitle)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.72)
            }
            .frame(maxWidth: sideways ? 80 : 170)
            .rotationEffect(.degrees(turn))
            .offset(y: sideways ? -14 : 0)

            Spacer(minLength: 8)

            Color.clear.frame(width: 44, height: 1)
        }
    }
}
