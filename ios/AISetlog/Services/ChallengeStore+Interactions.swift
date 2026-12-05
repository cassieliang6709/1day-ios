import Foundation

extension ChallengeStore {
    var currentAuthor: (id: String, name: String) {
        if let me = account?.account { return (me.id, me.displayName) }
        return ("local", "You")
    }

    func toggleReaction(_ emoji: String, day: Int, challengeID: UUID, targetAuthorID: String) {
        let me = currentAuthor
        let isMe = targetAuthorID == me.id || targetAuthorID == "local"
        let nowOn: Bool

        if isMe {
            guard let ci = challenges.firstIndex(where: { $0.id == challengeID }),
                let idx = challenges[ci].cards.firstIndex(where: { $0.day == day })
            else { return }
            var reactions = challenges[ci].cards[idx].reactions
            if let hit = reactions.firstIndex(where: { $0.authorID == me.id && $0.emoji == emoji }) {
                reactions.remove(at: hit)
                nowOn = false
            } else {
                reactions.append(ClipReaction(emoji: emoji, authorID: me.id, authorName: me.name))
                nowOn = true
            }
            challenges[ci].cards[idx].reactions = reactions
        } else {
            guard let code = challenge(challengeID)?.roomCode else { return }
            var remoteR = roomSync.remoteReactions[code] ?? []
            let existingIdx = remoteR.firstIndex {
                $0.authorID == me.id && $0.emoji == emoji && $0.targetAuthorID == targetAuthorID && $0.day == day
            }
            if let existingIdx {
                remoteR.remove(at: existingIdx)
                nowOn = false
            } else {
                remoteR.append(
                    .init(
                        day: day, emoji: emoji, authorID: me.id, authorName: me.name, targetAuthorID: targetAuthorID,
                        createdAt: .now))
                nowOn = true
            }
            roomSync.remoteReactions[code] = remoteR
        }

        if let code = challenge(challengeID)?.roomCode, let acct = account?.account {
            Task { @MainActor in
                await roomSync.setReaction(
                    code: code, day: day, authorID: acct.id, authorName: acct.displayName,
                    targetAuthorID: targetAuthorID, emoji: emoji, on: nowOn)
            }
        }
    }

    func hasPokedToday(challengeID: UUID, targetAuthorID: String) -> Bool {
        guard let code = challenge(challengeID)?.roomCode else { return false }
        return PokeLimiter().hasPoked(code: code, targetAuthorID: targetAuthorID)
    }

    @discardableResult
    func poke(challengeID: UUID, targetAuthorID: String) -> Bool {
        guard let code = challenge(challengeID)?.roomCode,
            let acct = account?.account, targetAuthorID != acct.id,
            PokeLimiter().claim(code: code, targetAuthorID: targetAuthorID)
        else { return false }
        Task { @MainActor in
            if await !roomSync.sendPoke(
                code: code, authorID: acct.id, authorName: acct.displayName,
                targetAuthorID: targetAuthorID)
            {
                PokeLimiter().release(code: code, targetAuthorID: targetAuthorID)
            }
        }
        return true
    }

    func addComment(_ text: String, day: Int, challengeID: UUID, targetAuthorID: String) {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }

        let me = currentAuthor
        let isMe = targetAuthorID == me.id || targetAuthorID == "local"
        let comment = ClipComment(text: trimmed, authorID: me.id, authorName: me.name)

        if isMe {
            guard let ci = challenges.firstIndex(where: { $0.id == challengeID }),
                let idx = challenges[ci].cards.firstIndex(where: { $0.day == day })
            else { return }
            challenges[ci].cards[idx].comments.append(comment)
        } else {
            guard let code = challenge(challengeID)?.roomCode else { return }
            var remoteC = roomSync.remoteComments[code] ?? []
            remoteC.append(
                .init(
                    id: comment.id.uuidString, day: day, text: trimmed, authorID: me.id, authorName: me.name,
                    targetAuthorID: targetAuthorID, createdAt: comment.createdAt))
            roomSync.remoteComments[code] = remoteC
        }

        if let code = challenge(challengeID)?.roomCode, let acct = account?.account {
            Task { @MainActor in
                await roomSync.postComment(
                    code: code, day: day, id: comment.id.uuidString,
                    text: trimmed, authorID: acct.id, authorName: acct.displayName, targetAuthorID: targetAuthorID)
            }
        }
    }

    func deleteComment(_ commentID: UUID, day: Int, challengeID: UUID, targetAuthorID: String) {
        let me = currentAuthor
        let isMe = targetAuthorID == me.id || targetAuthorID == "local"

        if isMe {
            guard let ci = challenges.firstIndex(where: { $0.id == challengeID }),
                let idx = challenges[ci].cards.firstIndex(where: { $0.day == day })
            else { return }
            challenges[ci].cards[idx].comments.removeAll { $0.id == commentID && $0.authorID == me.id }
        } else {
            guard let code = challenge(challengeID)?.roomCode else { return }
            var remoteC = roomSync.remoteComments[code] ?? []
            remoteC.removeAll { $0.id == commentID.uuidString && $0.authorID == me.id }
            roomSync.remoteComments[code] = remoteC
        }

        if let code = challenge(challengeID)?.roomCode, account?.account != nil {
            Task { @MainActor in
                await roomSync.deleteComment(id: commentID.uuidString, code: code)
            }
        }
    }

    func interactions(for challengeID: UUID, day: Int, targetAuthorID: String) -> (
        reactions: [ClipReaction], comments: [ClipComment]
    ) {
        let me = account?.account?.id ?? "local"
        let isMe = targetAuthorID == me || targetAuthorID == "local"

        if isMe {
            guard let challenge = challenge(challengeID),
                let card = challenge.cards.first(where: { $0.day == day })
            else { return ([], []) }
            return (card.reactions, card.comments.sorted { $0.createdAt < $1.createdAt })
        } else {
            guard let code = challenge(challengeID)?.roomCode else { return ([], []) }
            let r = (roomSync.remoteReactions[code] ?? [])
                .filter { $0.day == day && $0.targetAuthorID == targetAuthorID }
                .map {
                    ClipReaction(
                        emoji: $0.emoji, authorID: $0.authorID, authorName: $0.authorName, createdAt: $0.createdAt)
                }
            let c = (roomSync.remoteComments[code] ?? [])
                .filter { $0.day == day && $0.targetAuthorID == targetAuthorID }
                .compactMap { rc -> ClipComment? in
                    guard let id = UUID(uuidString: rc.id) else { return nil }
                    return ClipComment(
                        id: id, text: rc.text, authorID: rc.authorID, authorName: rc.authorName, createdAt: rc.createdAt
                    )
                }
                .sorted { $0.createdAt < $1.createdAt }
            return (r, c)
        }
    }

    static func commentLines(for card: DayCard) -> [String] {
        card.comments
            .sorted { $0.createdAt < $1.createdAt }
            .map { "\($0.authorName): \($0.text)" }
    }
}
