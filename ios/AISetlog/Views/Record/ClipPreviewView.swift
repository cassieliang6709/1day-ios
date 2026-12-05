import SwiftUI

struct ClipPreviewView: View {
    struct ExtraAction: Identifiable {
        let id: String
        let symbol: String
        let title: String
        var isDestructive = false
        let action: () -> Void
    }

    let day: Int
    var slotTitle: String?
    var momentCount = 0
    var authorName: String?
    var captions: [Caption] = []
    var clipLength: Challenge.ClipLength = .tiny
    var showsPrompt = true
    var isLive = true
    let url: URL
    let recordedAt: Date?
    var challengeID: UUID?
    var targetAuthorID: String?
    var takeID: UUID? = nil
    let onReRecord: (() -> Void)?
    var onAddTake: (() -> Void)? = nil
    var onDraftCaptions: (([Caption]) -> Void)? = nil
    var extraActions: [ExtraAction] = []

    @State private var draftCaptions: [Caption]?

    @Environment(\.dismiss) var dismiss
    @Environment(ChallengeStore.self) private var store
    @Environment(AccountStore.self) private var account

    @State var selectedID: UUID?
    @State var editingCaption = false
    @State var editingID: UUID?
    @State var editingIsNew = false
    @State var captionDraft = ""
    @State private var snappedToCentre = false
    @AppStorage("caption.gestureHintSeen.v1") var gestureHintSeen = false
    @FocusState var captionFocused: Bool
    @State var showComments = false
    @State var deleted: DeletedCaption?

    struct DeletedCaption: Equatable {
        let caption: Caption
        let index: Int
    }

    @AppStorage(AppLanguage.storageKey) private var appLanguage: AppLanguage = .system

    private var myID: String { account.account?.id ?? "local" }

    private var card: DayCard? {
        guard let challengeID else { return nil }
        return store.challenge(challengeID)?.cards.first { $0.day == day }
    }

    private var extraTake: ClipTake? {
        guard let takeID else { return nil }
        return card?.moreTakes.first { $0.id == takeID }
    }

    var comments: [ClipComment] {
        guard let challengeID else { return [] }
        return store.interactions(
            for: challengeID, day: day, targetAuthorID: targetAuthorID ?? myID
        ).comments
    }

    var isShared: Bool {
        guard let challengeID else { return false }
        return store.challenge(challengeID)?.isShared ?? false
    }

    @State private var measuredAspect: CGFloat?

    private var isLandscape: Bool {
        guard let challengeID else { return false }
        return store.challenge(challengeID)?.resolvedOrientation == .landscape
    }

    private var aspectRatio: CGFloat { measuredAspect ?? (isLandscape ? 16 / 9 : 9 / 16) }

    var isMine: Bool {
        targetAuthorID == nil || targetAuthorID == "local" || targetAuthorID == myID
    }

    var canWrite: Bool { challengeID != nil || onDraftCaptions != nil }

    var liveCaptions: [Caption] {
        if onDraftCaptions != nil { return draftCaptions ?? captions }
        if takeID != nil {
            return ClipCaptionSelection.captions(
                isMine: isMine, hasLiveCard: extraTake != nil,
                live: extraTake?.captions ?? [], snapshot: captions)
        }
        return ClipCaptionSelection.captions(
            isMine: isMine, hasLiveCard: card != nil,
            live: card?.captions ?? [], snapshot: captions)
    }

    func writeCaptions(_ list: [Caption]) {
        let kept = list.drawable
        if let onDraftCaptions {
            draftCaptions = kept
            onDraftCaptions(kept)
        } else if let challengeID {
            store.updateCaptions(kept, day: day, challengeID: challengeID, takeID: takeID)
        }
    }

    var target: Caption? {
        let list = liveCaptions.drawable
        if let selectedID, let hit = list.first(where: { $0.id == selectedID }) { return hit }
        return list.count == 1 ? list.first : nil
    }

    func saveSticker(_ sticker: CaptionSticker, for id: UUID) {
        var list = liveCaptions
        guard let i = list.firstIndex(where: { $0.id == id }) else { return }
        list[i].sticker = sticker
        writeCaptions(list)
    }

    var localizedMomentTitle: String {
        slotTitle.map { MomentCatalog.localize($0) } ?? Strings.dayN(day)
    }

    private var displayLocale: Locale {
        Locale(identifier: appLanguage.resolved.localeCode)
    }

    var timeText: String? {
        recordedAt?.formatted(.dateTime.hour().minute().locale(displayLocale))
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            backdrop
            stage
            scrims
            if editingCaption { outsideTapCatcher }
            chrome
            if deleted != nil { undoToast }
        }
        .statusBarHidden()
        .ignoresSafeArea(.keyboard, edges: .bottom)
        .task(id: url) { measuredAspect = await ClipGeometry.aspect(of: url) }
        .sheet(isPresented: $showComments) { commentsSheet }
        .onChange(of: captionFocused) { _, focused in
            if !focused, editingCaption { saveCaption() }
        }
        .onSubmit { commitCaption() }
        .onChange(of: captionDraft) { old, new in limitCaptionLines(old: old, new: new) }
    }

    private var outsideTapCatcher: some View {
        Color.clear
            .contentShape(Rectangle())
            .ignoresSafeArea()
            .onTapGesture { commitCaption() }
    }

    @ViewBuilder
    private var stage: some View {
        EmptyView()
    }

    private var cardLayout: some View {
        VStack(spacing: 12) {
            Spacer(minLength: 0)
            top
            Color.clear
                .aspectRatio(aspectRatio, contentMode: .fit)
                .overlay { videoStage }
                .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                .accessibilityIdentifier("moment-stage")
            bottomControls
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
    }

    private var videoStage: some View {
        ZStack {
            if isLive {
                ClipThumbnail(url: url, refreshToken: recordedAt)
                LoopingClipPlayer(url: url, refreshToken: recordedAt)
            } else {
                Color.black
            }
            captionLayer
        }
    }

    private var backdrop: some View {
        Color.clear
            .overlay { ClipThumbnail(url: url, refreshToken: recordedAt) }
            .clipped()
            .blur(radius: 44)
            .overlay(Color.black.opacity(0.28))
            .ignoresSafeArea()
            .allowsHitTesting(false)
    }

    private var scrims: some View {
        VStack(spacing: 0) {
            LinearGradient(
                colors: [.black.opacity(0.45), .clear], startPoint: .top, endPoint: .bottom
            )
            .frame(height: 150)
            Spacer(minLength: 0)
            LinearGradient(
                colors: [.clear, .black.opacity(0.6)], startPoint: .top, endPoint: .bottom
            )
            .frame(height: 300)
            .opacity(editingCaption ? 0 : 1)
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }

    @ViewBuilder
    private var captionLayer: some View {
        if editingCaption {
            ZStack {
                Color.clear
                    .contentShape(Rectangle())
                    .onTapGesture { captionFocused = false }
                CaptionOverlayEditor(text: $captionDraft, isFocused: $captionFocused)
            }
        } else {
            let list = liveCaptions.drawable
            if !list.isEmpty {
                GeometryReader { proxy in
                    ZStack {
                        if selectedID != nil {
                            Color.clear
                                .contentShape(Rectangle())
                                .onTapGesture { deselectCaption() }
                            if snappedToCentre { centreGuide }
                        }

                        ForEach(list) { caption in
                            CaptionStickerView(
                                caption: caption,
                                stageSize: proxy.size,
                                isSelected: selectedID == caption.id,
                                isMine: isMine,
                                snappedToCentre: $snappedToCentre,
                                onTap: { tapCaption(caption.id) },
                                onChange: { saveSticker($0, for: caption.id) },
                                onDelete: { deleteCaption(caption.id) })
                        }

                        if selectedID != nil, isMine, !gestureHintSeen { gestureHint }
                    }
                    .frame(width: proxy.size.width, height: proxy.size.height)
                    .coordinateSpace(name: CaptionStickerView.stageSpace)
                    .sensoryFeedback(.alignment, trigger: snappedToCentre) { _, now in now }
                }
            }
        }
    }

    private var centreGuide: some View {
        Rectangle()
            .fill(.white.opacity(0.85))
            .frame(width: 1)
            .padding(.vertical, 12)
            .allowsHitTesting(false)
            .transition(.opacity)
    }

    private var gestureHint: some View {
        VStack {
            Spacer(minLength: 0)
            Text(Strings.captionGestureHint)
                .font(.system(size: 11, weight: .bold, design: .rounded))
                .foregroundStyle(.white)
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(.black.opacity(0.45), in: Capsule())
                .padding(.bottom, 12)
        }
        .allowsHitTesting(false)
        .accessibilityIdentifier("caption-gesture-hint")
    }

    @ViewBuilder
    private var chrome: some View {
        cardLayout
    }
}
