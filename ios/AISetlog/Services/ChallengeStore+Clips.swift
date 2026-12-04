import Foundation

extension ChallengeStore {
    @discardableResult
    func saveClip(
        from tempURL: URL,
        day: Int,
        challengeID: UUID,
        overlayText: String? = nil,
        captions: [Caption]? = nil,
        recordedAt: Date = .now,
        take: TakeTarget = .replace(nil)
    ) -> Bool {
        let captions = (captions ?? .single(overlayText)).drawable
        guard let ci = challenges.firstIndex(where: { $0.id == challengeID }) else { return false }
        guard let idx = challenges[ci].cards.firstIndex(where: { $0.day == day }) else { return false }

        let card = challenges[ci].cards[idx]
        let extraIndex: Int? =
            switch take {
            case .replace(let id?): card.moreTakes.firstIndex { $0.id == id }
            case .replace(nil), .append: nil
            }
        let writesTakeOne = card.clipFileName == nil || take == .replace(nil)

        let fileName: String
        let takeID: UUID?
        if writesTakeOne {
            guard let stored = fileStore.storeClip(from: tempURL, day: day, challengeID: challengeID) else {
                return false
            }
            fileName = stored
            takeID = nil
            challenges[ci].cards[idx].clipFileName = fileName
            challenges[ci].cards[idx].recordedAt = recordedAt
            challenges[ci].cards[idx].captions = captions
        } else if let t = extraIndex {
            let id = card.moreTakes[t].id
            guard
                let stored = fileStore.storeExtraTake(
                    from: tempURL, day: day, takeID: id, challengeID: challengeID)
            else { return false }
            fileName = stored
            takeID = id
            challenges[ci].cards[idx].moreTakes[t].fileName = stored
            challenges[ci].cards[idx].moreTakes[t].recordedAt = recordedAt
            challenges[ci].cards[idx].moreTakes[t].captions = captions
        } else {
            let id = UUID()
            guard
                let stored = fileStore.storeExtraTake(
                    from: tempURL, day: day, takeID: id, challengeID: challengeID)
            else { return false }
            fileName = stored
            takeID = id
            challenges[ci].cards[idx].moreTakes.append(
                ClipTake(
                    id: id, fileName: stored, recordedAt: recordedAt,
                    captions: captions))
        }

        if let code = challenges[ci].roomCode, let me = account?.account {
            let dest = fileStore.clipURL(fileName: fileName, challengeID: challengeID)
            Task { @MainActor in
                if await roomSync.uploadClip(
                    code: code, day: day, authorID: me.id,
                    authorName: me.displayName, fileURL: dest,
                    captions: captions, recordedAt: recordedAt,
                    takeID: takeID
                ) {
                    await syncRoom(challengeID)
                }
            }
        }
        return true
    }

    func clipURL(for card: DayCard, in challengeID: UUID) -> URL? {
        guard let name = card.clipFileName else { return nil }
        return fileStore.clipURL(fileName: name, challengeID: challengeID)
    }

    func updateOverlayText(_ text: String?, day: Int, challengeID: UUID, takeID: UUID? = nil) {
        guard let ci = challenges.firstIndex(where: { $0.id == challengeID }),
            let idx = challenges[ci].cards.firstIndex(where: { $0.day == day })
        else { return }
        let trimmed = text?.trimmingCharacters(in: .whitespacesAndNewlines)
        let words = trimmed?.isEmpty == true ? nil : trimmed
        if let takeID {
            guard let t = challenges[ci].cards[idx].moreTakes.firstIndex(where: { $0.id == takeID })
            else { return }
            challenges[ci].cards[idx].moreTakes[t].overlayText = words
            if words == nil { challenges[ci].cards[idx].moreTakes[t].captionSticker = nil }
        } else {
            challenges[ci].cards[idx].overlayText = words
            if words == nil { challenges[ci].cards[idx].captionSticker = nil }
        }
        pushCaptionsToRoom(day: day, takeID: takeID, challengeIndex: ci)
    }

    func updateCaptions(_ captions: [Caption], day: Int, challengeID: UUID, takeID: UUID? = nil) {
        guard let ci = challenges.firstIndex(where: { $0.id == challengeID }),
            let idx = challenges[ci].cards.firstIndex(where: { $0.day == day })
        else { return }
        let kept = captions.drawable
        if let takeID {
            guard let t = challenges[ci].cards[idx].moreTakes.firstIndex(where: { $0.id == takeID })
            else { return }
            guard challenges[ci].cards[idx].moreTakes[t].captions != kept else { return }
            challenges[ci].cards[idx].moreTakes[t].captions = kept
        } else {
            guard challenges[ci].cards[idx].captions != kept else { return }
            challenges[ci].cards[idx].captions = kept
        }
        pushCaptionsToRoom(day: day, takeID: takeID, challengeIndex: ci)
    }

    func updateCaptionSticker(_ sticker: CaptionSticker?, day: Int, challengeID: UUID, takeID: UUID? = nil) {
        guard let ci = challenges.firstIndex(where: { $0.id == challengeID }),
            let idx = challenges[ci].cards.firstIndex(where: { $0.day == day })
        else { return }
        if let takeID {
            guard let t = challenges[ci].cards[idx].moreTakes.firstIndex(where: { $0.id == takeID })
            else { return }
            challenges[ci].cards[idx].moreTakes[t].captionSticker = sticker
        } else {
            challenges[ci].cards[idx].captionSticker = sticker
        }
    }

    private func pushCaptionsToRoom(day: Int, takeID: UUID?, challengeIndex ci: Int) {
        guard let code = challenges[ci].roomCode, let me = account?.account,
            let card = challenges[ci].cards.first(where: { $0.day == day })
        else { return }
        let captions =
            takeID.map { id in
                card.moreTakes.first { $0.id == id }?.captions ?? []
            } ?? card.captions
        Task { @MainActor in
            await roomSync.updateClipCaption(
                code: code, day: day, authorID: me.id, captions: captions, takeID: takeID)
        }
    }

    func recordedClips(for challengeID: UUID) -> [DayClip] {
        guard let challenge = challenge(challengeID) else { return [] }
        let presenter = ChallengePresenter(challenge: challenge)
        if let code = challenge.roomCode,
            let remote = roomSync.remoteClips[code], !remote.isEmpty
        {
            let remoteReactions = roomSync.remoteReactions[code] ?? []
            let remoteComments = roomSync.remoteComments[code] ?? []
            let myID = account?.account?.id
            let uploaded = Set(
                remote.filter { $0.authorID == myID }
                    .map { Self.takeKey(day: $0.day, takeID: takeID(of: $0, code: code)) })
            let pending = localClips(in: challenge, presenter: presenter)
                .filter { !uploaded.contains(Self.takeKey(day: $0.day, takeID: $0.takeID)) }
            return
                (remote
                .map { clip in
                    let isMe = clip.authorID == (account?.account?.id ?? "")
                    let card = isMe ? challenge.cards.first { c in c.day == clip.day } : nil
                    let take = takeID(of: clip, code: code)
                    let carriesInteractions = take == nil
                    let localCaptions: [Caption]?
                    if !isMe {
                        localCaptions = nil
                    } else if let take {
                        localCaptions = card?.moreTakes.first { $0.id == take }?.captions
                    } else {
                        localCaptions = card?.captions
                    }

                    let emojis =
                        !carriesInteractions
                        ? []
                        : isMe
                            ? (card?.reactions.map(\.emoji) ?? [])
                            : remoteReactions.filter { $0.day == clip.day && $0.targetAuthorID == clip.authorID }.map(
                                \.emoji)

                    let commentLines =
                        !carriesInteractions
                        ? []
                        : isMe
                            ? (card.map(Self.commentLines(for:)) ?? [])
                            : remoteComments
                                .filter { $0.day == clip.day && $0.targetAuthorID == clip.authorID }
                                .sorted { $0.createdAt < $1.createdAt }
                                .map { "\($0.authorName): \($0.text)" }

                    return DayClip(
                        day: clip.day, url: clip.localURL, authorName: clip.authorName,
                        authorID: clip.authorID,
                        label: challenge.isTimeOnly ? nil : presenter.title(forSlot: clip.day),
                        captions: localCaptions ?? clip.captions,
                        recordedAt: clip.recordedAt,
                        emoji: emojis,
                        comments: commentLines,
                        key: clip.id,
                        takeID: take)
                } + pending)
                .sorted {
                    ($0.day, $0.authorName ?? "", $0.takeID == nil ? 0 : 1, $0.recordedAt ?? .distantPast)
                        < ($1.day, $1.authorName ?? "", $1.takeID == nil ? 0 : 1, $1.recordedAt ?? .distantPast)
                }
        }
        return localClips(in: challenge, presenter: presenter)
    }

    func takeID(of clip: RoomAPIClient.RemoteClip, code: String) -> UUID? {
        RoomAPIClient.takeID(
            fromClipRecordName: clip.id, code: code, authorID: clip.authorID, day: clip.day)
    }

    static func takeKey(day: Int, takeID: UUID?) -> String {
        "\(day)#\(takeID?.uuidString ?? "1")"
    }

    private func localClips(
        in challenge: Challenge, presenter: ChallengePresenter
    ) -> [DayClip] {
        challenge.cards.flatMap { card -> [DayClip] in
            guard let first = clipURL(for: card, in: challenge.id) else { return [] }
            let authorName = account?.account?.displayName
            let authorID = account?.account?.id ?? RoomProgress.soloAuthorID
            let label = challenge.isTimeOnly ? nil : presenter.title(forSlot: card.day)
            let takeOne = DayClip(
                day: card.day,
                url: first,
                authorName: authorName,
                authorID: authorID,
                label: label,
                captions: card.captions,
                recordedAt: card.recordedAt,
                emoji: card.reactions.map(\.emoji),
                comments: Self.commentLines(for: card))
            let others = card.moreTakes.map { take in
                DayClip(
                    day: card.day,
                    url: fileStore.clipURL(fileName: take.fileName, challengeID: challenge.id),
                    authorName: authorName,
                    authorID: authorID,
                    label: label,
                    captions: take.captions,
                    recordedAt: take.recordedAt,
                    key: "day\(card.day)_\(take.id.uuidString)",
                    takeID: take.id)
            }
            return [takeOne] + others
        }
    }
}
