import Foundation

extension ChallengeStore {
    func syncRoom(_ id: UUID) async {
        guard let challenge = challenge(id), let code = challenge.roomCode else { return }
        guard !effects.allowsCloudRoomManagement || account?.isSignedIn == true else {
            Log.sync.notice("syncRoom \(code, privacy: .public) skipped: not signed in")
            return
        }
        let started = Date()
        Log.sync.info("syncRoom \(code, privacy: .public) start")
        defer {
            let ms = Int(Date().timeIntervalSince(started) * 1000)
            Log.sync.info("syncRoom \(code, privacy: .public) done \(ms)ms")
        }
        let userID = account?.account?.id
        let revision = AccountStore.identityRevision
        let isCurrent = {
            self.isCurrentAccount(userID, revision: revision)
                && self.challenge(id)?.roomCode == code && !Task.isCancelled
        }
        roomSync.restoreCachedContent(code: code)
        // Members and clips don't depend on each other; fetch them side by side.
        async let members: Void = roomSync.syncMembers(code: code)
        let clips = await roomSync.syncClips(code: code)
        await members
        guard isCurrent() else { return }
        if let remote = clips {
            guard isCurrent() else { return }
            adoptMyTakes(remote, code: code, into: id)
            if await uploadMissingClips(in: challenge, code: code, remote: remote) {
                guard isCurrent() else { return }
                _ = await roomSync.syncClips(code: code)
            }
            guard isCurrent() else { return }
            await pushStaleCaptions(in: id, code: code, remote: remote)
        }
        guard isCurrent() else { return }
        if let interactions = await roomSync.fetchInteractions(code: code) {
            guard isCurrent() else { return }
            let kept = keepingMyRecentInteractions(interactions, code: code)
            roomSync.remoteReactions[code] = kept.reactions
            roomSync.remoteComments[code] = kept.comments
            mergeInteractions(interactions, into: id)
        }
        guard isCurrent() else { return }
        await syncRoomTitle(id, code: code)
    }

    func isCurrentAccount(_ userID: String?, revision: UInt64) -> Bool {
        account?.account?.id == userID && AccountStore.identityRevision == revision
    }

    static let myInteractionGrace = RoomContentCache.confirmationGrace

    private func keepingMyRecentInteractions(
        _ fetched: (reactions: [RoomAPIClient.RemoteReaction], comments: [RoomAPIClient.RemoteComment]),
        code: String, now: Date = .now
    ) -> (reactions: [RoomAPIClient.RemoteReaction], comments: [RoomAPIClient.RemoteComment]) {
        guard let me = account?.account?.id else { return fetched }
        let recent = { (date: Date) in now.timeIntervalSince(date) < Self.myInteractionGrace }
        var reactions = fetched.reactions
        for mine in roomSync.remoteReactions[code] ?? []
        where mine.authorID == me && recent(mine.createdAt)
            && !reactions.contains(where: {
                $0.authorID == me && $0.emoji == mine.emoji && $0.day == mine.day
                    && $0.targetAuthorID == mine.targetAuthorID
            })
        {
            reactions.append(mine)
        }
        var comments = fetched.comments
        let ids = Set(comments.map(\.id))
        for mine in roomSync.remoteComments[code] ?? []
        where mine.authorID == me && recent(mine.createdAt) && !ids.contains(mine.id) {
            comments.append(mine)
        }
        return (reactions, comments)
    }

    private func uploadMissingClips(
        in challenge: Challenge, code: String, remote: [RoomAPIClient.RemoteClip]
    ) async -> Bool {
        guard effects.allowsCloudRoomManagement, let me = account?.account else { return false }
        let revision = AccountStore.identityRevision
        let roomCopies = Dictionary(
            remote.filter { $0.authorID == me.id }
                .map { (Self.takeKey(day: $0.day, takeID: takeID(of: $0, code: code)), $0.recordedAt) },
            uniquingKeysWith: max)
        var uploadedAny = false
        for card in challenge.cards {
            guard isCurrentAccount(me.id, revision: revision),
                self.challenge(challenge.id)?.roomCode == code, !Task.isCancelled
            else { return uploadedAny }
            guard let fileName = card.clipFileName else { continue }
            for take in card.moreTakes
            where roomCopies[Self.takeKey(day: card.day, takeID: take.id)] == nil {
                guard isCurrentAccount(me.id, revision: revision),
                    self.challenge(challenge.id)?.roomCode == code, !Task.isCancelled
                else { return uploadedAny }
                let file = fileStore.clipURL(fileName: take.fileName, challengeID: challenge.id)
                guard FileManager.default.fileExists(atPath: file.path) else { continue }
                if await roomSync.uploadClip(
                    code: code, day: card.day, authorID: me.id,
                    authorName: me.displayName, fileURL: file,
                    captions: take.captions,
                    recordedAt: take.recordedAt,
                    takeID: take.id
                ) {
                    uploadedAny = true
                }
            }
            guard isCurrentAccount(me.id, revision: revision),
                self.challenge(challenge.id)?.roomCode == code, !Task.isCancelled
            else { return uploadedAny }
            if let roomCopy = roomCopies[Self.takeKey(day: card.day, takeID: nil)],
                roomCopy >= (card.recordedAt ?? .distantPast)
            {
                continue
            }
            let file = fileStore.clipURL(fileName: fileName, challengeID: challenge.id)
            guard FileManager.default.fileExists(atPath: file.path) else { continue }
            if await roomSync.uploadClip(
                code: code, day: card.day, authorID: me.id,
                authorName: me.displayName, fileURL: file,
                captions: card.captions,
                recordedAt: card.recordedAt ?? .now
            ) {
                uploadedAny = true
            }
        }
        return uploadedAny
    }

    private func pushStaleCaptions(
        in id: UUID, code: String, remote: [RoomAPIClient.RemoteClip]
    ) async {
        guard effects.allowsCloudRoomManagement, let me = account?.account,
            let challenge = challenge(id)
        else { return }
        let revision = AccountStore.identityRevision
        for clip in remote where clip.authorID == me.id {
            guard isCurrentAccount(me.id, revision: revision), self.challenge(id)?.roomCode == code,
                !Task.isCancelled
            else { return }
            let take = takeID(of: clip, code: code)
            guard let card = challenge.cards.first(where: { $0.day == clip.day }) else { continue }
            let local: [Caption]
            if let take {
                guard let extra = card.moreTakes.first(where: { $0.id == take }) else { continue }
                local = extra.captions.drawable
            } else {
                guard card.clipFileName != nil else { continue }
                local = card.captions.drawable
            }
            guard Self.captionsDiffer(local: local, remote: clip) else { continue }
            await roomSync.updateClipCaption(
                code: code, day: clip.day, authorID: me.id, captions: local, takeID: take)
        }
    }

    static func captionsDiffer(local: [Caption], remote: RoomAPIClient.RemoteClip) -> Bool {
        let theirs = remote.captions
        if local.firstText != theirs.firstText { return true }
        guard remote.captionsJSON != nil else { return false }
        return local.count != theirs.count
            || zip(local, theirs).contains { $0.trimmedText != $1.trimmedText || $0.sticker != $1.sticker }
    }

    func syncSharedRooms() async {
        let ids = challenges.filter(\.isShared).map(\.id)
        Log.sync.info("syncSharedRooms \(ids.count) rooms")
        var pending = ids.makeIterator()
        await withTaskGroup(of: Void.self) { group in
            for _ in 0..<Self.sharedRoomSyncWidth {
                guard let id = pending.next() else { break }
                group.addTask { await self.syncRoom(id) }
            }
            while await group.next() != nil {
                guard let id = pending.next() else { continue }
                group.addTask { await self.syncRoom(id) }
            }
        }
    }

    static let sharedRoomSyncWidth = 3

    private func mergeInteractions(
        _ remote: (reactions: [RoomAPIClient.RemoteReaction], comments: [RoomAPIClient.RemoteComment]),
        into id: UUID
    ) {
        guard let ci = challenges.firstIndex(where: { $0.id == id }) else { return }
        let myID = account?.account?.id
        var friendKeys: Set<String> = []
        for cardIdx in challenges[ci].cards.indices {
            let day = challenges[ci].cards[cardIdx].day

            var reactions = remote.reactions
                .filter { $0.day == day && $0.targetAuthorID == myID }
                .map {
                    ClipReaction(
                        emoji: $0.emoji, authorID: $0.authorID, authorName: $0.authorName, createdAt: $0.createdAt)
                }
            for reaction in reactions where reaction.authorID != myID {
                friendKeys.insert("r:\(day):\(reaction.authorID):\(reaction.emoji)")
            }
            for mine in challenges[ci].cards[cardIdx].reactions where mine.authorID == myID {
                if !reactions.contains(where: { $0.id == mine.id }) { reactions.append(mine) }
            }
            challenges[ci].cards[cardIdx].reactions = reactions

            var comments = remote.comments
                .filter { $0.day == day && $0.targetAuthorID == myID }
                .compactMap { rc -> ClipComment? in
                    guard let uuid = UUID(uuidString: rc.id) else { return nil }
                    return ClipComment(
                        id: uuid, text: rc.text, authorID: rc.authorID, authorName: rc.authorName,
                        createdAt: rc.createdAt)
                }
            for comment in comments where comment.authorID != myID {
                friendKeys.insert("c:\(day):\(comment.id.uuidString)")
            }
            for mine in challenges[ci].cards[cardIdx].comments where mine.authorID == myID {
                if !comments.contains(where: { $0.id == mine.id }) { comments.append(mine) }
            }
            challenges[ci].cards[cardIdx].comments = comments.sorted { $0.createdAt < $1.createdAt }
        }
        // Only treat friend interactions arriving after the initial room sync as a live positive moment,
        // so cold-launch syncs never trigger a review prompt.
        if let previous = observedFriendInteractions[id] {
            observedFriendInteractions[id] = friendKeys
            if !friendKeys.subtracting(previous).isEmpty {
                onFriendInteractionReceived()
            }
        } else {
            observedFriendInteractions[id] = friendKeys
        }
    }
}
