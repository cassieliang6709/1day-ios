import SwiftUI

extension ClipPreviewView {
    func startNewCaption() {
        guard canWrite else { return }
        captionDraft = ""
        editingID = UUID()
        editingIsNew = true
        beginTyping()
    }

    private func startEditing(_ id: UUID) {
        guard let caption = liveCaptions.first(where: { $0.id == id }) else { return }
        captionDraft = caption.text
        editingID = id
        editingIsNew = false
        beginTyping()
    }

    private func beginTyping() {
        editingCaption = true
        captionFocused = true
        selectedID = nil
    }

    func saveCaption() {
        editingCaption = false
        guard canWrite, let id = editingID else { return }
        let text = captionDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        captionDraft = ""
        editingID = nil
        var list = liveCaptions
        if editingIsNew {
            guard !text.isEmpty else { return }
            list.append(Caption(id: id, text: text, sticker: Self.placement(after: list)))
        } else if let i = list.firstIndex(where: { $0.id == id }) {
            if text.isEmpty {
                list.remove(at: i)
            } else {
                list[i].text = text
            }
        }
        writeCaptions(list)
    }

    static func placement(after list: [Caption]) -> CaptionSticker? {
        let shown = list.drawable
        guard let last = shown.last?.placed else { return nil }
        let bands: [Double] = [0.62, 0.25, 0.78, 0.15, 0.5]
        let taken = shown.map(\.placed.y)
        let y =
            bands.first { band in taken.allSatisfy { abs($0 - band) > 0.1 } }
            ?? bands[shown.count % bands.count]
        return CaptionSticker(x: 0.5, y: y, style: last.style, tint: last.tint)
    }

    func commitCaption() {
        captionFocused = false
        if editingCaption { saveCaption() }
    }

    func limitCaptionLines(old: String, new text: String) {
        guard editingCaption else { return }
        let breaks = { (s: String) in s.filter { $0 == "\n" }.count }
        if text.count == old.count + 1, breaks(text) > breaks(old) {
            captionDraft = old
            commitCaption()
            return
        }
        let parts = text.split(separator: "\n", omittingEmptySubsequences: false)
        guard parts.count > 2 else { return }
        captionDraft = String(parts[0]) + "\n" + parts[1...].joined()
        commitCaption()
    }

    func tapCaption(_ id: UUID) {
        guard isMine, canWrite else { return }
        if selectedID == id {
            gestureHintSeen = true
            startEditing(id)
        } else {
            withAnimation(OneDay.Motion.soft) { selectedID = id }
        }
    }

    func deselectCaption() {
        withAnimation(OneDay.Motion.soft) { selectedID = nil }
        gestureHintSeen = true
    }

    func deleteCaption(_ id: UUID) {
        guard canWrite else { return }
        var list = liveCaptions
        guard let i = list.firstIndex(where: { $0.id == id }) else { return }
        let removed = DeletedCaption(caption: list.remove(at: i), index: i)
        writeCaptions(list)
        withAnimation(OneDay.Motion.soft) {
            deleted = removed
            selectedID = nil
        }
        gestureHintSeen = true
        Task { @MainActor in
            try? await Task.sleep(for: .seconds(4))
            if deleted == removed {
                withAnimation(OneDay.Motion.soft) { deleted = nil }
            }
        }
    }

    var undoToast: some View {
        VStack {
            Spacer(minLength: 0)
            HStack(spacing: 14) {
                Text(Strings.captionDeleted)
                    .font(.subheadline.weight(.semibold))
                Button(Strings.undo) {
                    guard let deleted else { return }
                    var list = liveCaptions
                    list.insert(deleted.caption, at: min(deleted.index, list.count))
                    writeCaptions(list)
                    withAnimation(OneDay.Motion.soft) { self.deleted = nil }
                }
                .font(.subheadline.weight(.heavy))
                .foregroundStyle(Color.oneDaySky)
                .frame(minHeight: 44)
                .accessibilityIdentifier("caption-undo")
            }
            .foregroundStyle(.white)
            .padding(.horizontal, 18)
            .background(.black.opacity(0.75), in: Capsule())
            .padding(.bottom, 130)
        }
        .transition(.opacity)
    }
}
