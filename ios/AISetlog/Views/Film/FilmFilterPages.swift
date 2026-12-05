import SwiftUI
import AVFoundation

struct FilmPersonPage: View {
    let person: FilmPerson
    @Binding var draft: FilmSelection

    private var included: Bool { draft.includes(person: person.id) }

    private var allHeld: Binding<Bool> {
        Binding {
            let kept = person.clips.filter(draft.includes)
            return !kept.isEmpty && kept.allSatisfy { draft.freeze(of: $0.id) != nil }
        } set: { hold in
            for clip in person.clips where draft.includes(clip) {
                if hold {
                    if draft.freeze(of: clip.id) == nil { draft.set(freeze: 0, for: clip.id) }
                } else {
                    draft.set(freeze: nil, for: clip.id)
                }
            }
        }
    }

    var body: some View {
        Form {
            Section {
                Toggle(
                    Strings.filmPersonIncluded,
                    isOn: Binding(
                        get: { included },
                        set: { draft.set(person: person.id, included: $0) })
                )
                .accessibilityIdentifier("film-person-include")
                Toggle(Strings.filmPersonAllHeld, isOn: allHeld)
                    .disabled(!included)
                    .accessibilityIdentifier("film-person-hold-all")
            }

            Section(Strings.filmEachClip) {
                ForEach(Array(person.clips.enumerated()), id: \.element.id) { index, clip in
                    FilmClipPickRow(clip: clip, index: index, draft: $draft)
                        .disabled(!included)
                        .opacity(included ? 1 : 0.45)
                }
            }
        }
        .tint(Color.oneDayBrand)
        .navigationTitle(person.name ?? Strings.defaultMemberName)
        .navigationBarTitleDisplayMode(.inline)
    }
}

struct FilmClipPickRow: View {
    let clip: DayClip
    let index: Int
    @Binding var draft: FilmSelection

    @State private var duration: Double?

    private var inFilm: Binding<Bool> {
        Binding(
            get: { !draft.leftOutClips.contains(clip.id) },
            set: { draft.set(clip: clip.id, included: $0) })
    }

    private var held: Binding<Bool> {
        Binding(
            get: { draft.freeze(of: clip.id) != nil },
            set: { draft.set(freeze: $0 ? 0 : nil, for: clip.id) })
    }

    private var heldAt: Double { draft.freeze(of: clip.id) ?? 0 }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                ClipTile(url: clip.url)
                    .frame(width: 48, height: 64)
                Text(timeLabel)
                    .font(.body.weight(.semibold).monospacedDigit())
                Spacer()
                Toggle(Strings.filmClipInFilm, isOn: inFilm)
                    .labelsHidden()
                    .accessibilityLabel(Text("\(Strings.filmClipInFilm) \(timeLabel)"))
                    .accessibilityIdentifier("film-clip-include-\(index)")
            }

            if inFilm.wrappedValue {
                Toggle(Strings.filmHold, isOn: held)
                    .accessibilityIdentifier("film-clip-hold-\(index)")

                if held.wrappedValue {
                    HStack(alignment: .top, spacing: 12) {
                        FrameThumbnail(url: clip.url, seconds: heldAt)
                            .frame(width: 72, height: 96)
                            .clipShape(RoundedRectangle(cornerRadius: OneDay.Radius.tile, style: .continuous))
                            .overlay {
                                RoundedRectangle(cornerRadius: OneDay.Radius.tile, style: .continuous)
                                    .strokeBorder(OneDay.hairline, lineWidth: 1)
                            }
                        VStack(alignment: .leading, spacing: 6) {
                            Text(Strings.filmHeldAt(heldAt))
                                .font(.footnote.weight(.semibold).monospacedDigit())
                            if let duration, duration > 0 {
                                Slider(
                                    value: Binding(
                                        get: { min(heldAt, duration) },
                                        set: { draft.set(freeze: $0, for: clip.id) }),
                                    in: 0...duration
                                )
                                .accessibilityIdentifier("film-clip-hold-frame-\(index)")
                            } else {
                                ProgressView().controlSize(.small)
                            }
                            Text(Strings.filmHoldDragHint)
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
        .padding(.vertical, 4)
        .task(id: clip.url) {
            let seconds =
                (try? await AVURLAsset(url: clip.url).load(.duration))
                .map(CMTimeGetSeconds) ?? 0
            duration = seconds.isFinite ? max(seconds - 1.0 / 30, 0) : 0
        }
    }

    private var timeLabel: String {
        guard let recordedAt = clip.recordedAt else { return Strings.filmClipNumber(index + 1) }
        let day = recordedAt.formatted(
            Date.FormatStyle().month(.defaultDigits).day()
                .locale(AppLanguage.effective.resolved.locale))
        return day + " " + recordedAt.formatted(.roomClock)
    }
}

struct FrameThumbnail: View {
    let url: URL
    let seconds: Double

    @State private var image: UIImage?

    var body: some View {
        ZStack {
            Color(.systemGray5)
            if let image {
                Image(uiImage: image).resizable().scaledToFill()
            }
        }
        .task(id: (seconds * 10).rounded()) {
            try? await Task.sleep(for: .milliseconds(80))
            guard !Task.isCancelled else { return }
            let generator = AVAssetImageGenerator(asset: AVURLAsset(url: url))
            generator.appliesPreferredTrackTransform = true
            generator.maximumSize = CGSize(width: 300, height: 300)
            generator.requestedTimeToleranceBefore = .zero
            generator.requestedTimeToleranceAfter = .zero
            let time = CMTime(seconds: seconds, preferredTimescale: 600)
            if let cgImage = try? await generator.image(at: time).image, !Task.isCancelled {
                image = UIImage(cgImage: cgImage)
            }
        }
    }
}

struct FilmOrderPage: View {
    static let route = "__film-order"

    let clips: [DayClip]
    @Binding var draft: FilmSelection

    private var days: [Int] { draft.orderedDays(clips.map(\.day)) }

    var body: some View {
        List {
            ForEach(days, id: \.self) { day in
                HStack(spacing: 6) {
                    ForEach(clips.filter { $0.day == day }) { clip in
                        ClipTile(url: clip.url, refreshToken: clip.recordedAt)
                            .frame(width: 42, height: 56)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.vertical, 2)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Strings.filmClipNumber((days.firstIndex(of: day) ?? 0) + 1))
                .accessibilityIdentifier("film-order-row")
            }
            .onMove { from, to in
                var order = days
                order.move(fromOffsets: from, toOffset: to)
                draft.dayOrder = order
            }
        }
        .environment(\.editMode, .constant(.active))
        .navigationTitle(Strings.filmOrder)
        .navigationBarTitleDisplayMode(.inline)
    }
}
