import Foundation

extension ChallengeStore {
    enum RoomError: LocalizedError {
        case notSignedIn
        var errorDescription: String? { Strings.errorSignInFirst }
    }

    enum IsolationError: Error { case cloudRoomManagementDisabled }

    @discardableResult
    func createSharedRoom(
        title: String,
        mode: Challenge.Mode = .sevenDay,
        clipLength: Challenge.ClipLength = .tiny,
        orientation: Challenge.Orientation = .portrait,
        cameraStyle: CameraStyle? = nil,
        templateName: String? = nil,
        momentTitles: [String]? = nil
    ) async throws -> Challenge {
        guard effects.allowsCloudRoomManagement else { throw IsolationError.cloudRoomManagementDisabled }
        guard let me = account?.account else { throw RoomError.notSignedIn }
        let room = try await RoomAPIClient.createRoom(
            title: title, ownerID: me.id, ownerName: me.displayName,
            mode: mode, clipLength: clipLength, orientation: orientation,
            cameraStyle: cameraStyle,
            templateName: templateName, momentTitles: momentTitles)
        let challenge = Challenge(
            id: UUID(), title: room.title, startDate: room.startDate,
            cards: (1...cardCount(for: room.momentTitles)).map { DayCard(day: $0) },
            mode: room.mode, clipLength: room.clipLength,
            orientation: room.orientation,
            cameraStyle: room.cameraStyle,
            templateName: room.templateName,
            momentTitles: room.momentTitles,
            roomCode: room.code, ownerName: room.ownerName, ownerID: room.ownerID)
        challenges.insert(challenge, at: 0)
        await roomSync.recordMembership(
            code: room.code, authorID: me.id, displayName: me.displayName)
        await publishMyProfile(toRoom: room.code)
        effects.requestNotificationPermissionIfNeeded()
        return challenge
    }

    // 固定的公历日期，组件齐全，不会是 nil。
    // swift-format-ignore: NeverForceUnwrap
    static let ownerMemberRecordsSince = DateComponents(
        calendar: .init(identifier: .gregorian), timeZone: .init(identifier: "Asia/Shanghai"),
        year: 2026, month: 10, day: 28
    ).date!

    static let roomsAccountKey = "rooms.accountID.v1"

    func reconcileAccountRooms(defaults: UserDefaults = .standard) async {
        roomSync.reconcileCacheAccount()
        guard let me = account?.account else {
            Log.sync.notice("reconcileAccountRooms skipped: no account")
            return
        }
        Log.sync.info("reconcileAccountRooms start")
        if let previous = defaults.string(forKey: Self.roomsAccountKey), previous != me.id {
            for challenge in challenges where challenge.isShared {
                fileStore.deleteClips(challengeID: challenge.id)
                if let code = challenge.roomCode { roomSync.clearRoom(code) }
            }
            challenges.removeAll(where: \.isShared)
            forgetAvatar()
            Log.sync.info("room: another account signed in; this phone's copy of the old rooms is gone")
        }
        defaults.set(me.id, forKey: Self.roomsAccountKey)
        await restoreMyRooms()
    }

    func restoreMyRooms() async {
        guard effects.allowsCloudRoomManagement, let me = account?.account
        else { return }
        let revision = AccountStore.identityRevision
        guard roomRestoration?.userID != me.id || roomRestoration?.revision != revision else { return }
        let request = UUID()
        roomRestoration = (me.id, revision, request)
        defer {
            if roomRestoration?.request == request { roomRestoration = nil }
        }
        guard let mine = await roomSync.findMyRooms(userID: me.id) else { return }
        guard isCurrentAccount(me.id, revision: revision), roomRestoration?.request == request,
            !Task.isCancelled
        else { return }
        if me.name == nil, let name = mine.displayName { account?.rename(to: name) }
        if myRoomProfile()?.avatarURL == nil, let avatar = mine.avatarFile { adoptAvatar(avatar) }

        let have = Set(challenges.compactMap(\.roomCode))
        var rooms: [RoomAPIClient.RemoteRoom] = mine.owned.filter {
            !have.contains($0.code)
                && (mine.memberCodes.contains($0.code) || $0.startDate < Self.ownerMemberRecordsSince)
        }
        let ownedCodes = Set(rooms.map(\.code))
        for code in Set(mine.memberCodes) where !have.contains(code) && !ownedCodes.contains(code) {
            if let room = try? await roomSync.fetchRoom(code: code) { rooms.append(room) }
            guard isCurrentAccount(me.id, revision: revision), roomRestoration?.request == request,
                !Task.isCancelled
            else { return }
        }
        guard !rooms.isEmpty else { return }
        for room in rooms.sorted(by: { $0.startDate > $1.startDate })
        where !challenges.contains(where: { $0.roomCode == room.code }) {
            challenges.append(challenge(mirroring: room))
        }
        Log.sync.info("room: restored \(String(describing: rooms.count)) room(s) from the cloud")
    }

    private func challenge(mirroring room: RoomAPIClient.RemoteRoom) -> Challenge {
        Challenge(
            id: UUID(), title: room.title, startDate: room.startDate,
            cards: (1...cardCount(for: room.momentTitles)).map { DayCard(day: $0) },
            mode: room.mode, clipLength: room.clipLength,
            orientation: room.orientation,
            cameraStyle: room.cameraStyle,
            templateName: room.templateName,
            momentTitles: room.momentTitles,
            roomCode: room.code, ownerName: room.ownerName, ownerID: room.ownerID)
    }

    func adoptMyTakes(_ remote: [RoomAPIClient.RemoteClip], code: String, into id: UUID) {
        guard let me = account?.account,
            let ci = challenges.firstIndex(where: { $0.id == id })
        else { return }
        for clip in remote
        where clip.authorID == me.id
            && clip.id == RoomAPIClient.clipRecordName(code: code, authorID: me.id, day: clip.day)
        {
            guard let idx = challenges[ci].cards.firstIndex(where: { $0.day == clip.day }),
                challenges[ci].cards[idx].clipFileName == nil,
                let fileName = fileStore.storeClip(from: clip.localURL, day: clip.day, challengeID: id)
            else { continue }
            challenges[ci].cards[idx].clipFileName = fileName
            challenges[ci].cards[idx].recordedAt = clip.recordedAt
            challenges[ci].cards[idx].captions = clip.captions
        }
    }

    @discardableResult
    func joinRoom(code: String) async throws -> Challenge {
        guard effects.allowsCloudRoomManagement else { throw IsolationError.cloudRoomManagementDisabled }
        guard let me = account?.account else { throw RoomError.notSignedIn }
        let revision = AccountStore.identityRevision
        try Task.checkCancellation()
        let normalized = InviteCode.normalize(code)
        if let existing = challenges.first(where: { $0.roomCode == normalized }) {
            return existing
        }
        guard InviteCode.isValid(normalized) else {
            throw RoomAPIClient.CKServiceError.roomNotFound
        }
        let room = try await roomSync.fetchRoom(code: normalized)
        try Task.checkCancellation()
        guard isCurrentAccount(me.id, revision: revision) else { throw CancellationError() }
        let people = await roomSync.peopleInRoom(code: normalized, ownerID: room.ownerID)
        try Task.checkCancellation()
        guard isCurrentAccount(me.id, revision: revision) else { throw CancellationError() }
        if let existing = challenges.first(where: { $0.roomCode == normalized }) { return existing }
        if let people, !people.contains(me.id), people.count >= Self.roomCapacity {
            throw RoomAPIClient.CKServiceError.roomFull
        }
        let challenge = Challenge(
            id: UUID(), title: room.title, startDate: room.startDate,
            cards: (1...cardCount(for: room.momentTitles)).map { DayCard(day: $0) },
            mode: room.mode, clipLength: room.clipLength,
            orientation: room.orientation,
            cameraStyle: room.cameraStyle,
            templateName: room.templateName,
            momentTitles: room.momentTitles,
            roomCode: room.code, ownerName: room.ownerName, ownerID: room.ownerID)
        challenges.insert(challenge, at: 0)
        await roomSync.recordMembership(
            code: room.code, authorID: me.id, displayName: me.displayName)
        try Task.checkCancellation()
        guard isCurrentAccount(me.id, revision: revision), self.challenge(challenge.id) != nil
        else { throw CancellationError() }
        effects.requestNotificationPermissionIfNeeded()
        Task { @MainActor [weak self] in
            guard let self, self.isCurrentAccount(me.id, revision: revision) else { return }
            self.roomSync.forgetPublishedProfile(code: room.code)
            await self.publishMyProfile(toRoom: room.code)
            guard self.isCurrentAccount(me.id, revision: revision) else { return }
            await self.syncRoom(challenge.id)
        }
        return challenge
    }

    func renameRoom(_ id: UUID, to title: String) async {
        let title = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty, let index = challenges.firstIndex(where: { $0.id == id }),
            let code = challenges[index].roomCode
        else { return }
        challenges[index].title = title
        guard effects.allowsCloudRoomManagement, let me = account?.account else { return }
        await roomSync.publishRoomTitle(code: code, authorID: me.id, displayName: me.displayName, title: title)
    }

    func syncRoomTitle(_ id: UUID, code: String) async {
        if effects.allowsCloudRoomManagement, let me = account?.account {
            await roomSync.publishRoomTitle(code: code, authorID: me.id, displayName: me.displayName)
        }
        guard let latest = roomSync.latestRoomTitle(code: code),
            let index = challenges.firstIndex(where: { $0.id == id }),
            challenges[index].title != latest
        else { return }
        challenges[index].title = latest
    }

    @discardableResult
    func sendToRoom(
        from url: URL, roomID: UUID, overlayText: String? = nil,
        captions: [Caption]? = nil, recordedAt: Date = .now
    ) -> Bool {
        guard let room = challenge(roomID), room.isShared, let last = room.cards.last?.day else { return false }
        if let day = ClipFiling.targetDay(in: room) {
            saveClip(
                from: url, day: day, challengeID: roomID, overlayText: overlayText,
                captions: captions, recordedAt: recordedAt)
        } else {
            saveClip(
                from: url, day: last, challengeID: roomID, overlayText: overlayText,
                captions: captions, recordedAt: recordedAt, take: .append)
        }
        return true
    }
}
