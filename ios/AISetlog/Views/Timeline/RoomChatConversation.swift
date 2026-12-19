import SwiftUI

struct RoomChatConversation: View {
    @StateObject var session: RoomChatSession
    let authorName: String
    private let preview: RoomChatDemoTransport?
    private let clips: [RoomChatClipEvent]
    @State var playing: RoomChatClipEvent?
    @State var moment: Int?
    @State private var followsLatest = true
    @State var deletionCandidate: UUID?
    @State private var refreshPolicy = RoomRefreshPolicy()
    @State private var refreshTick = 0
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @AppStorage(AppLanguage.storageKey) private var language: AppLanguage = .system

    let momentTitle: (Int) -> String?
    let onOpenMoment: ((Int) -> Void)?
    private let header: AnyView?
    private let draft: String

    init(
        scope: RoomChatScope,
        authorName: String,
        moment: Int?,
        source: RoomChatSessionSource,
        clips: [RoomChatClipEvent] = [],
        momentTitle: @escaping (Int) -> String?,
        onOpenMoment: ((Int) -> Void)?,
        draft: String = "",
        header: AnyView? = nil
    ) {
        self.header = header
        self.draft = draft
        self.authorName = authorName
        self.preview = source.preview
        self.clips = clips
        self.momentTitle = momentTitle
        self.onOpenMoment = onOpenMoment
        _moment = State(initialValue: moment)
        _session = StateObject(wrappedValue: source.makeSession(scope: scope))
    }

    private func momentLabel(_ day: Int) -> String {
        guard let title = momentTitle(day), !title.isEmpty else { return Strings.thisMoment }
        return MomentCatalog.localize(title)
    }

    func quoteLabel(_ day: Int) -> String { momentLabel(day) }

    private var entries: [RoomChatEntry] { session.state?.orderedEntries ?? [] }

    private var items: [RoomChatItem] { RoomChatTimeline.merge(entries: entries, clips: clips) }

    private var myAccountID: String { session.state?.scope.accountID ?? "" }

    var myLatestID: UUID? { entries.last(where: isMine)?.id }

    private func startsNewTimeBlock(at index: Int, in items: [RoomChatItem]) -> Bool {
        guard index > 0 else { return true }
        return items[index].date.timeIntervalSince(items[index - 1].date) > 5 * 60
    }

    func startsRun(at index: Int, in items: [RoomChatItem]) -> Bool {
        guard index > 0, !startsNewTimeBlock(at: index, in: items) else { return true }
        return items[index - 1].authorKey(myID: myAccountID)
            != items[index].authorKey(myID: myAccountID)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                header
                if preview != nil {
                    Text(Strings.chatLocalDemoBanner)
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(OneDay.inkSoft)
                        .padding(10)
                        .frame(maxWidth: .infinity)
                        .background(Color.oneDayLavender.opacity(0.14))
                        .accessibilityIdentifier("chat-local-demo-banner")
                }
                if let error = session.error, error != .send {
                    HStack {
                        Text(errorText(error))
                            .font(.system(size: 13, weight: .medium, design: .rounded))
                            .foregroundStyle(OneDay.ink)
                        if error == .fetch {
                            Button(Strings.retry) { Task { await session.refresh() } }
                                .font(.system(size: 13, weight: .bold, design: .rounded))
                                .foregroundStyle(OneDay.brandText)
                        }
                    }
                    .padding(12)
                    .frame(maxWidth: .infinity)
                    .background(Color.oneDayAmber.opacity(0.16))
                }
                ScrollViewReader { proxy in
                    let rows = items
                    let entryIndex = Dictionary(
                        uniqueKeysWithValues: entries.enumerated().map { ($1.id, $0) })
                    ScrollView {
                        LazyVStack(spacing: 16) {
                            ForEach(Array(rows.enumerated()), id: \.element.id) { index, item in
                                VStack(spacing: 10) {
                                    if startsNewTimeBlock(at: index, in: rows) {
                                        timeSeparator(item.date)
                                    }
                                    switch item {
                                    case .message(let entry):
                                        bubble(
                                            entry,
                                            namesAuthor: entryIndex[entry.id].map { namesAuthor(at: $0) } ?? false,
                                            startsRun: startsRun(at: index, in: rows))
                                    case .clip(let event):
                                        clipRow(event)
                                    }
                                }
                                .id(item.id)
                            }
                            Color.clear.frame(height: 1).id("latest")
                                .onAppear { followsLatest = true }
                                .onDisappear { followsLatest = false }
                        }.padding()
                    }
                    .defaultScrollAnchor(.bottom)
                    .scrollDismissesKeyboard(.interactively)
                    .onChange(of: items.count) { _, _ in
                        if followsLatest { proxy.scrollTo("latest", anchor: .bottom) }
                    }
                }
            }
            .background(OneDayCanvas(seed: 4))
            .navigationTitle(Strings.chatTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.done) { dismiss() }
                        .accessibilityIdentifier("chat-done")
                }
            }
            .fullScreenCover(item: $playing) { event in
                clipPlayer(event)
            }
            .safeAreaInset(edge: .bottom, spacing: 0) { composer }
            .confirmationDialog(
                Strings.chatDeleteTitle,
                isPresented: Binding(
                    get: { deletionCandidate != nil }, set: { if !$0 { deletionCandidate = nil } })
            ) {
                Button(Strings.chatDeleteMessage, role: .destructive) {
                    if let id = deletionCandidate { Task { await session.delete(id) } }
                    deletionCandidate = nil
                }
            } message: {
                Text(Strings.chatDeleteForEveryone)
            }
        }
        .onReceive(NotificationCenter.default.publisher(for: .roomActivityArrived)) { note in
            guard note.userInfo?["roomCode"] as? String == session.state?.scope.roomCode else { return }
            refreshPolicy.noteActivity()
            refreshTick &+= 1
        }
        .onAppear {
            if !draft.isEmpty, session.state?.draft.isEmpty == true { session.setDraft(draft) }
        }
        .task(id: "\(scenePhase == .active):\(refreshTick)") {
            guard scenePhase == .active else { return }
            if await session.refresh() { refreshPolicy.noteActivity() }
            while !Task.isCancelled {
                let delay = refreshPolicy.nextDelaySeconds()
                do { try await Task.sleep(for: .seconds(delay)) } catch { return }
                if await session.refresh() { refreshPolicy.noteActivity() }
            }
        }
    }

    func isMine(_ entry: RoomChatEntry) -> Bool {
        entry.message.authorID == session.state?.scope.accountID
    }

    func namesAuthor(at index: Int) -> Bool {
        let entry = entries[index]
        guard !isMine(entry) else { return false }
        let earlier = entries[..<index]
        guard earlier.contains(where: { !isMine($0) }) else { return true }
        let others = Set(entries.filter { !isMine($0) }.map(\.message.authorID))
        guard others.count > 1 else { return false }
        return earlier.last?.message.authorID != entry.message.authorID
    }

    private var composer: some View {
        VStack(spacing: 8) {
            if let context = moment {
                HStack(spacing: 6) {
                    Text(Strings.chatAbout(momentLabel(context)))
                        .font(.system(size: 11.5, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.oneDayNavy)
                        .lineLimit(1)
                        .accessibilityIdentifier("chat-moment-about")
                    Spacer(minLength: 4)
                    Button {
                        moment = nil
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 10, weight: .black))
                            .foregroundStyle(OneDay.inkSoft)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text(Strings.chatRemoveContext))
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 7)
                .background(
                    Color.oneDayLavender.opacity(0.16),
                    in: RoundedRectangle(
                        cornerRadius: 11, style: .continuous)
                )
                .overlay(alignment: .leading) {
                    Capsule().fill(Color.oneDayLavender).frame(width: 2.5).padding(.vertical, 5)
                }
            }
            HStack(alignment: .bottom, spacing: 10) {
                TextField(
                    Strings.chatPlaceholder,
                    text: Binding(
                        get: { session.state?.draft ?? "" }, set: { session.setDraft($0) }), axis: .vertical
                )
                .font(.system(size: 15, weight: .medium, design: .rounded))
                .foregroundStyle(OneDay.ink)
                .tint(Color.oneDayBrand)
                .lineLimit(1...5)
                .padding(.horizontal, 14)
                .padding(.vertical, 11)
                .background(
                    OneDay.surface,
                    in: RoundedRectangle(
                        cornerRadius: 20, style: .continuous)
                )
                .overlay {
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .strokeBorder(Color.oneDayBrand.opacity(0.3), lineWidth: 1.5)
                }
                .oneDayGlow(.oneDayBrand, strength: 0.45)
                .disabled(session.state == nil)
                .accessibilityIdentifier("chat-input")
                Button {
                    followsLatest = true
                    refreshPolicy.noteActivity()
                    Task { await session.send(authorName: authorName, moment: moment) }
                } label: {
                    Image(systemName: "arrow.up")
                        .font(.system(size: 16, weight: .black))
                        .foregroundStyle(canSend ? OneDay.onBrand : OneDay.inkFaint)
                        .frame(width: 44, height: 44)
                        .background {
                            if canSend {
                                Circle().fill(OneDay.brandHorizontal)
                            } else {
                                Circle().fill(OneDay.surfaceSoft)
                            }
                        }
                        .oneDayGlow(.oneDayBrand, strength: canSend ? 0.8 : 0)
                        .animation(.easeOut(duration: 0.15), value: canSend)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(Strings.chatSend))
                .accessibilityIdentifier("chat-send")
                .disabled(!canSend)
            }
            if let count = session.state?.draft.count, count > 1_800 {
                Text("\(count) / \(RoomChatState.maximumMessageLength)")
                    .font(.system(size: 11.5, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(
                        count > RoomChatState.maximumMessageLength
                            ? Color.red : OneDay.inkFaint
                    )
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
        .padding(12)
        .background(.regularMaterial)
    }

    private var canSend: Bool {
        let trimmed = session.state?.draft.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return !trimmed.isEmpty && trimmed.count <= RoomChatState.maximumMessageLength
    }

    private func errorText(_ error: RoomChatSession.Failure) -> String {
        switch error {
        case .storage: Strings.chatErrorStorage
        case .fetch: Strings.chatErrorFetch
        case .send: Strings.chatErrorSend
        case .delete: Strings.chatErrorDelete
        case .messageTooLong: Strings.chatErrorTooLong(RoomChatState.maximumMessageLength)
        }
    }
}
