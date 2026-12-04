import SwiftUI
import AVFoundation

struct FilmFilterTarget: Identifiable {
    let person: String?
    var id: String { person ?? "" }
}

struct FilmPeopleRow: View {
    let people: [FilmPerson]
    let selection: FilmSelection
    let onOpen: (FilmFilterTarget) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Spacer()
                Button {
                    onOpen(FilmFilterTarget(person: nil))
                } label: {
                    Label(Strings.filmFilter, systemImage: "line.3.horizontal.decrease")
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(OneDay.brandText)
                        .frame(minHeight: 32)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("film-filter")
            }

            ScrollView(.horizontal) {
                HStack(spacing: 14) {
                    ForEach(Array(people.enumerated()), id: \.element.id) { index, person in
                        Button {
                            onOpen(FilmFilterTarget(person: person.id))
                        } label: {
                            FilmPersonBadge(person: person, selection: selection, size: 46)
                        }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("film-person-\(index)")
                    }
                }
                .padding(.vertical, 2)
            }
            .scrollIndicators(.hidden)
        }
        .padding(14)
        .glassSurface(radius: OneDay.Radius.card)
    }
}

private struct FilmPersonBadge: View {
    let person: FilmPerson
    let selection: FilmSelection
    var size: CGFloat = 46

    private var included: Bool { selection.includes(person: person.id) }
    private var keptCount: Int { person.clips.filter(selection.includes).count }
    private var heldCount: Int {
        person.clips.filter { selection.includes($0) && selection.freeze(of: $0.id) != nil }.count
    }

    var body: some View {
        VStack(spacing: 4) {
            MemberFace(id: person.id, name: person.name, size: size, showsMood: false)
                .opacity(included ? 1 : 0.32)
                .overlay(alignment: .bottomTrailing) {
                    if included, heldCount > 0 {
                        Image(systemName: "pause.circle.fill")
                            .font(.system(size: size * 0.34))
                            .foregroundStyle(.white, Color.oneDayLavender)
                            .offset(x: 3, y: 3)
                    }
                }
            Text(person.name ?? Strings.defaultMemberName)
                .font(.system(size: 12, weight: .bold, design: .rounded))
                .foregroundStyle(included ? OneDay.ink : OneDay.inkFaint)
                .lineLimit(1)
            Text(
                included
                    ? Strings.filmClipsKept(keptCount, of: person.clips.count)
                    : Strings.filmLeftOut
            )
            .font(.system(size: 11, weight: .medium, design: .rounded))
            .monospacedDigit()
            .foregroundStyle(OneDay.inkFaint)
        }
        .frame(width: max(size + 18, 64))
        .accessibilityElement(children: .combine)
    }
}

struct FilmFilterSheet: View {
    let people: [FilmPerson]
    let onApply: (FilmSelection) -> Void

    @State private var draft: FilmSelection
    @State private var path: [String]
    @Environment(\.dismiss) private var dismiss

    init(
        people: [FilmPerson],
        selection: FilmSelection,
        target: FilmFilterTarget,
        onApply: @escaping (FilmSelection) -> Void
    ) {
        self.people = people
        self.onApply = onApply
        _draft = State(initialValue: selection)
        _path = State(initialValue: target.person.map { [$0] } ?? [])
    }

    private var allClips: [DayClip] { people.flatMap(\.clips) }
    private var leavesNothing: Bool { !allClips.contains(where: draft.includes) }

    var body: some View {
        NavigationStack(path: $path) {
            Form {
                Section {
                    ScrollView(.horizontal) {
                        HStack(spacing: 12) {
                            ForEach(Array(people.enumerated()), id: \.element.id) { index, person in
                                Button {
                                    draft.set(
                                        person: person.id,
                                        included: !draft.includes(person: person.id))
                                } label: {
                                    FilmPersonBadge(person: person, selection: draft, size: 52)
                                        .overlay(alignment: .topTrailing) {
                                            Image(
                                                systemName: draft.includes(person: person.id)
                                                    ? "checkmark.circle.fill" : "circle"
                                            )
                                            .font(.system(size: 18, weight: .semibold))
                                            .foregroundStyle(
                                                draft.includes(person: person.id)
                                                    ? Color.oneDayBrand : OneDay.inkFaint
                                            )
                                            .background(Circle().fill(.white))
                                        }
                                }
                                .buttonStyle(.plain)
                                .accessibilityIdentifier("film-filter-toggle-\(index)")
                                .accessibilityAddTraits(
                                    draft.includes(person: person.id) ? .isSelected : [])
                            }
                        }
                        .padding(.vertical, 6)
                    }
                    .scrollIndicators(.hidden)
                } header: {
                    Text(Strings.filmPeopleHeader)
                }

                Section(Strings.filmPerPersonHeader) {
                    ForEach(Array(people.enumerated()), id: \.element.id) { index, person in
                        NavigationLink(value: person.id) {
                            HStack(spacing: 12) {
                                MemberFace(id: person.id, name: person.name, size: 30, showsMood: false)
                                    .opacity(draft.includes(person: person.id) ? 1 : 0.32)
                                Text(person.name ?? Strings.defaultMemberName)
                                    .font(.body.weight(.semibold))
                                Spacer()
                                Text(summary(for: person))
                                    .font(.footnote.monospacedDigit())
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .accessibilityIdentifier("film-filter-person-\(index)")
                    }
                }

                if Set(allClips.filter(draft.includes).map(\.day)).count > 1 {
                    Section {
                        NavigationLink(value: FilmOrderPage.route) {
                            Label(Strings.filmOrder, systemImage: "arrow.up.arrow.down")
                                .font(.body.weight(.semibold))
                        }
                        .accessibilityIdentifier("film-order")
                    }
                }

                if leavesNothing {
                    Section {
                        Text(Strings.filmNothingLeft)
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(.red)
                    }
                }
            }
            .tint(Color.oneDayBrand)
            .navigationTitle(Strings.filmFilter)
            .navigationBarTitleDisplayMode(.inline)
            .navigationDestination(for: String.self) { key in
                if key == FilmOrderPage.route {
                    FilmOrderPage(clips: allClips.filter(draft.includes), draft: $draft)
                } else if let person = people.first(where: { $0.id == key }) {
                    FilmPersonPage(person: person, draft: $draft)
                }
            }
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
                    .disabled(leavesNothing)
                    .accessibilityIdentifier("film-filter-apply")
                }
            }
        }
    }

    private func summary(for person: FilmPerson) -> String {
        guard draft.includes(person: person.id) else { return Strings.filmLeftOut }
        let kept = person.clips.filter(draft.includes)
        let held = kept.filter { draft.freeze(of: $0.id) != nil }.count
        let count = Strings.filmClipsKept(kept.count, of: person.clips.count)
        return held > 0 ? "\(count) · \(Strings.filmClipsHeld(held))" : count
    }
}
