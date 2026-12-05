import SwiftUI
import AVKit
import Photos

struct FilmAdjustments: Equatable {
    var includeTitleCard = true
    var includeCaptions = true
    var fadeSeconds = 0.35
}

struct AdjustFilmSheet: View {
    let onApply: (FilmAdjustments) -> Void

    @State private var draft: FilmAdjustments

    @Environment(\.dismiss) private var dismiss
    @AppStorage(AppLanguage.storageKey) private var appLanguage: AppLanguage = .system

    init(initial: FilmAdjustments, onApply: @escaping (FilmAdjustments) -> Void) {
        self.onApply = onApply
        _draft = State(initialValue: initial)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section(Strings.overlays) {
                    Toggle(Strings.openingTitleCard, isOn: $draft.includeTitleCard)
                    Toggle(Strings.dayCaptions, isOn: $draft.includeCaptions)
                }
                Section {
                    HStack {
                        Text(Strings.transition)
                        Slider(value: $draft.fadeSeconds, in: 0...0.6, step: 0.05)
                        Text(
                            draft.fadeSeconds == 0
                                ? Strings.cut : String(format: "%.2fs", draft.fadeSeconds)
                        )
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(.secondary)
                        .frame(width: 44, alignment: .trailing)
                    }
                } header: {
                    Text(Strings.sequence)
                } footer: {
                    Text(Strings.hardCutsFooter)
                }
            }
            .tint(Color.oneDayBrand)
            .navigationTitle(Strings.adjust)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(Strings.cancel) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.apply) {
                        onApply(draft)
                        dismiss()
                    }
                    .bold()
                }
            }
        }
    }
}

@MainActor
enum FilmRenderCache {
    private struct Entry {
        let revision: [FilmView.RenderRevision]
        let context: String
        let url: URL
    }

    private static var entries: [UUID: Entry] = [:]

    static func film(
        for story: UUID, revision: [FilmView.RenderRevision], context: String
    ) -> URL? {
        guard let entry = entries[story],
            entry.revision == revision,
            entry.context == context,
            FileManager.default.fileExists(atPath: entry.url.path)
        else { return nil }
        return entry.url
    }

    static func store(
        _ url: URL, for story: UUID, revision: [FilmView.RenderRevision], context: String
    ) {
        if let old = entries[story]?.url, old != url {
            try? FileManager.default.removeItem(at: old)
        }
        entries[story] = Entry(revision: revision, context: context, url: url)
    }
}
