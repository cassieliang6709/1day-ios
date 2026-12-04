import SwiftUI

struct RoomChatView: View {
    let challengeID: UUID
    var moment: Int? = nil
    var onOpenMoment: ((Int) -> Void)?
    var reactionTarget: ReactionTarget?
    var draft = ""

    struct ReactionTarget: Equatable {
        let day: Int
        let authorID: String
    }

    @Environment(ChallengeStore.self) private var store
    @Environment(AccountStore.self) private var account
    @Environment(\.roomChatSessionSource) private var sessionSource
    @Environment(\.dismiss) private var dismiss
    @AppStorage(AppLanguage.storageKey) private var language: AppLanguage = .system

    private func momentTitle(_ day: Int) -> String? {
        guard let challenge = store.challenge(challengeID) else { return nil }
        return ChallengePresenter(challenge: challenge).momentName(forSlot: day)
    }

    @ViewBuilder
    private func reactionRow(_ target: ReactionTarget, myID: String) -> some View {
        let interactions = store.interactions(
            for: challengeID, day: target.day, targetAuthorID: target.authorID)
        ReactionBar(reactions: interactions.reactions, myID: myID) { emoji in
            store.toggleReaction(
                emoji, day: target.day, challengeID: challengeID,
                targetAuthorID: target.authorID)
        }
        .padding(.horizontal, 16)
        .padding(.top, 12)
        .padding(.bottom, 4)
    }

    var body: some View {
        if let code = store.challenge(challengeID)?.roomCode, let me = account.account {
            RoomChatConversation(
                scope: .init(accountID: me.id, roomCode: code),
                authorName: me.displayName,
                moment: moment,
                source: sessionSource,
                clips: RoomChatTimeline.clipEvents(
                    from: RoomPeek(clips: store.recordedClips(for: challengeID), myID: me.id, now: .now)
                        .visible(store.recordedClips(for: challengeID)),
                    myID: me.id,
                    momentTitle: momentTitle),
                momentTitle: momentTitle,
                onOpenMoment: onOpenMoment,
                draft: draft,
                header: reactionTarget.map { AnyView(reactionRow($0, myID: me.id)) }
            )
            .id("\(sessionSource.identity):\(me.id):\(code)")
        } else {
            VStack(spacing: 20) {
                Text(Strings.chatSignInToJoin)
                Button(Strings.done) { dismiss() }
            }.padding()
        }
    }
}
