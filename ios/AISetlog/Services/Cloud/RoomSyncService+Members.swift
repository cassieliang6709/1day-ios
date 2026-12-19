import Foundation
import Observation

extension RoomSyncService {
    func recordMembership(code: String, authorID: String, displayName: String, joinedAt: Date = .now) async {
        do {
            try await transport.saveMember(code, authorID, displayName, joinedAt)
        } catch {
            Log.sync.error("room: member record failed: \(String(describing: error))")
        }
    }

    func syncMembers(code: String) async {
        let generation = roomGenerations[code]
        while let running = memberPulls[code] {
            await running.value
            guard roomGenerations[code] == generation, !Task.isCancelled else { return }
        }
        guard !Task.isCancelled else { return }
        let pull = Task { @MainActor in
            await self.pullMembers(code: code, generation: generation)
            self.memberPulls[code] = nil
        }
        memberPulls[code] = pull
        await pull.value
    }

    private func pullMembers(code: String, generation: UUID?) async {
        do {
            if let fetchIncremental = transport.fetchMembersIncremental {
                let hasExisting = !(remoteMembers[code] ?? [:]).isEmpty
                let since = hasExisting ? RoomRefreshPolicy.sinceCursor(from: membersCursor[code]) : nil
                let page = try await fetchIncremental(code, since, membersDir(code))
                guard roomGenerations[code] == generation, !Task.isCancelled else { return }
                membersCursor[code] = RoomRefreshPolicy.advanceCursor(
                    membersCursor[code], serverTime: page.serverTime)
                if page.isIncremental {
                    guard !page.members.isEmpty || !page.deletedMemberIDs.isEmpty else { return }
                    var merged = remoteMembers[code] ?? [:]
                    for id in page.deletedMemberIDs { merged.removeValue(forKey: id) }
                    for member in page.members { merged[member.userID] = member }
                    remoteMembers[code] = merged
                    saveCachedMembers(Array(merged.values), code: code)
                    lastSyncChanged[code] = true
                } else {
                    remoteMembers[code] = Dictionary(
                        page.members.map { ($0.userID, $0) }, uniquingKeysWith: { a, _ in a })
                    saveCachedMembers(page.members, code: code)
                }
            } else {
                let members = try await transport.fetchMembers(code, membersDir(code))
                guard roomGenerations[code] == generation, !Task.isCancelled else { return }
                remoteMembers[code] = Dictionary(members.map { ($0.userID, $0) }, uniquingKeysWith: { a, _ in a })
                saveCachedMembers(members, code: code)
            }
        } catch {
            guard roomGenerations[code] == generation, !Task.isCancelled else { return }
            Log.sync.error("room: member fetch failed: \(String(describing: error))")
        }
        #if DEBUG
        DebugMemberMoods.add(to: &remoteMembers, code: code, authors: (remoteClips[code] ?? []).map(\.authorID))
        #endif
    }

    private func membersDir(_ code: String) -> URL {
        fileStore.remoteCacheDir(roomCode: code).appendingPathComponent("members", isDirectory: true)
    }

    private func cachedMembersFile(_ code: String) -> URL {
        membersDir(code).appendingPathComponent("members.json")
    }

    private struct CachedMember: Codable {
        var userID: String
        var displayName: String
        var avatarFileName: String?
        var moodKind: String?
        var moodDay: Date?
        var roomTitle: String?
        var roomTitleAt: Date?
    }

    func restoreCachedMembers(code: String) {
        guard remoteMembers[code] == nil,
            let data = try? Data(contentsOf: cachedMembersFile(code)),
            let cached = try? JSONDecoder().decode([CachedMember].self, from: data)
        else { return }
        let dir = membersDir(code)
        let fm = FileManager.default
        let members = cached.map { c in
            let avatar = c.avatarFileName.map { dir.appendingPathComponent($0) }
            return RoomAPIClient.RemoteMember(
                userID: c.userID, displayName: c.displayName,
                avatarURL: avatar.flatMap { fm.fileExists(atPath: $0.path) ? $0 : nil },
                moodKind: c.moodKind, moodDay: c.moodDay,
                roomTitle: c.roomTitle, roomTitleAt: c.roomTitleAt)
        }
        remoteMembers[code] = Dictionary(members.map { ($0.userID, $0) }, uniquingKeysWith: { a, _ in a })
    }

    private func saveCachedMembers(_ members: [RoomAPIClient.RemoteMember], code: String) {
        let cached = members.map {
            CachedMember(
                userID: $0.userID, displayName: $0.displayName,
                avatarFileName: $0.avatarURL?.lastPathComponent,
                moodKind: $0.moodKind, moodDay: $0.moodDay,
                roomTitle: $0.roomTitle, roomTitleAt: $0.roomTitleAt)
        }
        guard let data = try? JSONEncoder().encode(cached) else { return }
        try? FileManager.default.createDirectory(at: membersDir(code), withIntermediateDirectories: true)
        try? data.write(to: cachedMembersFile(code), options: .atomic)
    }

    func peopleInRoom(code: String, ownerID: String) async -> Set<String>? {
        guard
            let members = try? await transport.fetchMembers(
                code, fileStore.remoteCacheDir(roomCode: code).appendingPathComponent("members", isDirectory: true))
        else { return nil }
        var people = Set(members.map(\.userID))
        if !ownerID.isEmpty { people.insert(ownerID) }
        return people
    }

    static let publishedProfilesKey = "memberProfile.published.v1"

    @discardableResult
    func publishProfile(_ write: RoomAPIClient.MemberProfileWrite, signature: String) async -> Bool {
        guard publishedProfiles[write.code] != signature else { return false }
        let generation = roomGenerations[write.code]
        do {
            try await transport.saveMemberProfile(write)
            guard roomGenerations[write.code] == generation, !Task.isCancelled else { return false }
            publishedProfiles[write.code] = signature
            UserDefaults.standard.set(publishedProfiles, forKey: Self.publishedProfilesKey)
            return true
        } catch {
            Log.sync.error("room: member profile failed: \(String(describing: error))")
            return false
        }
    }

    func publishedProfileSignature(code: String) -> String? {
        publishedProfiles[code]
    }

    func forgetPublishedProfile(code: String) {
        guard publishedProfiles.removeValue(forKey: code) != nil else { return }
        UserDefaults.standard.set(publishedProfiles, forKey: Self.publishedProfilesKey)
    }

    @discardableResult
    func leaveRemotely(code: String, authorID: String) async -> Bool {
        do {
            let names = try await transport.myRecordNames(code, authorID)
            let gone = try await transport.deleteRecords(names)
            Log.sync.info(
                "room: left code=\(String(describing: code)) deleted=\(String(describing: gone.count))/\(String(describing: names.count))"
            )
            return gone.count == names.count
        } catch {
            Log.sync.error("room: leave failed: \(String(describing: error))")
            return false
        }
    }

    struct PendingRoomTitle: Codable, Equatable {
        var title: String
        var at: Date
    }
    static let pendingRoomTitlesKey = "roomTitle.pending.v1"

    func publishRoomTitle(code: String, authorID: String, displayName: String, title: String? = nil, at: Date = .now)
        async
    {
        let generation = roomGenerations[code]
        if let title { setPendingRoomTitle(.init(title: title, at: at), code: code) }
        guard let pending = pendingRoomTitles[code] else { return }
        do {
            try await transport.saveRoomTitle(code, authorID, displayName, pending.title, pending.at)
            guard roomGenerations[code] == generation, !Task.isCancelled else { return }
            if pendingRoomTitles[code] == pending { setPendingRoomTitle(nil, code: code) }
        } catch {
            Log.sync.error("room: room title failed: \(String(describing: error))")
        }
    }

    func latestRoomTitle(code: String) -> String? {
        guard pendingRoomTitles[code] == nil else { return nil }
        return (remoteMembers[code] ?? [:]).values
            .compactMap { m in m.roomTitle.flatMap { t in m.roomTitleAt.map { (t, $0) } } }
            .max { $0.1 < $1.1 }?.0
    }

    func setPendingRoomTitle(_ value: PendingRoomTitle?, code: String) {
        pendingRoomTitles[code] = value
        if let data = try? JSONEncoder().encode(pendingRoomTitles) {
            UserDefaults.standard.set(data, forKey: Self.pendingRoomTitlesKey)
        }
    }

    @discardableResult
    func sendPoke(code: String, authorID: String, authorName: String, targetAuthorID: String) async -> Bool {
        do {
            try await transport.sendPoke(code, authorID, authorName, targetAuthorID)
            return true
        } catch {
            Log.sync.error("room: poke failed: \(String(describing: error))")
            return false
        }
    }
}
