import SwiftUI

@Observable
final class UnfiledClipGuard {
    var isRecording = false
    var hasUnfiledClip = false
    var keep: (() -> Bool)?
    var discard: (() -> Void)?

    func keepForNavigation() -> Bool {
        guard hasUnfiledClip else { return true }
        guard keep?() == true else { return false }
        hasUnfiledClip = false
        return true
    }
}

struct CameraTabView: View {
    var unfiledGuard: UnfiledClipGuard?
    var onClose: (() -> Void)?
    var onOpenDrafts: (() -> Void)?
    var startsSideways = false

    @Environment(ClipDraftStore.self) private var drafts
    @State private var showDrafts = false

    var body: some View {
        RecordClipView(
            day: 1,
            slotTitle: Strings.freeformSlot,
            isFreeform: true,
            unfiledGuard: unfiledGuard,
            onCloseFreeform: onClose,
            startsSideways: startsSideways
        ) { _, _ in }
    }
}
