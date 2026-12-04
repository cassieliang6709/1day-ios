import Foundation
import Observation

@MainActor
@Observable
final class RoomSyncService {
    var remoteClips: [String: [RoomAPIClient.RemoteClip]] = [:]
    var remoteReactions: [String: [RoomAPIClient.RemoteReaction]] = [:]
    var remoteComments: [String: [RoomAPIClient.RemoteComment]] = [:]
    var remoteMembers: [String: [String: RoomAPIClient.RemoteMember]] = [:]
    private(set) var syncing: Set<String> = []
    @ObservationIgnored private var uploading: Set<String> = []
    @ObservationIgnored var roomGenerations: [String: UUID] = [:]
    private(set) var lastError: [String: String] = [:]

    let fileStore: ClipFileStore
    let transport: RoomSyncTransport
    private let cacheAccountID: () -> String?
    @ObservationIgnored private var loadedAccountID: String?

    init(
        fileStore: ClipFileStore = DiskClipFileStore(), transport: RoomSyncTransport = .live,
        cacheAccountID: @escaping () -> String? = { AccountStore.persistedUserID }
    ) {
        self.fileStore = fileStore
        self.transport = transport
        self.cacheAccountID = cacheAccountID
        self.loadedAccountID = cacheAccountID()
    }

    func remoteCacheDir(for code: String) -> URL {
        fileStore.remoteCacheDir(roomCode: code)
    }

    func reconcileCacheAccount() {
        let current = cacheAccountID()
        guard current != loadedAccountID else { return }
        let codes = Set(remoteClips.keys).union(remoteReactions.keys).union(remoteComments.keys)
            .union(remoteMembers.keys).union(clipPulls.keys).union(memberPulls.keys)
        for code in codes { clearRoom(code) }
        loadedAccountID = current
    }

    func restoreCachedContent(code: String) {
        reconcileCacheAccount()
        restoreCachedMembers(code: code)
        let directory = remoteCacheDir(for: code)
        let accountID = cacheAccountID()
        if remoteClips[code] == nil {
            remoteClips[code] = RoomContentCache.loadClips(in: directory, accountID: accountID)
        }
        if let saved = RoomContentCache.loadInteractions(in: directory, accountID: accountID) {
            if remoteReactions[code] == nil { remoteReactions[code] = saved.reactions }
            if remoteComments[code] == nil { remoteComments[code] = saved.comments }
        }
    }

    func clearRoom(_ code: String) {
        roomGenerations[code] = UUID()
        clipPulls[code]?.cancel()
        memberPulls[code]?.cancel()
        syncing.remove(code)
        let directory = remoteCacheDir(for: code)
        fileStore.deleteRemoteCache(roomCode: code)
        ClipThumbnailCache.shared.removeImages(in: directory)
        remoteClips[code] = nil
        remoteReactions[code] = nil
        remoteComments[code] = nil
        remoteMembers[code] = nil
        lastError[code] = nil
        forgetPublishedProfile(code: code)
        if pendingRoomTitles[code] != nil { setPendingRoomTitle(nil, code: code) }
    }

    func syncClips(code: String) async -> [RoomAPIClient.RemoteClip]? {
        let interval = Perf.begin("room-sync")
        defer { interval.end() }
        restoreCachedContent(code: code)
        let generation = roomGenerations[code]
        while let running = clipPulls[code] {
            _ = await running.value
            guard roomGenerations[code] == generation, !Task.isCancelled else { return nil }
        }
        guard !Task.isCancelled else { return nil }
        let pull = Task { @MainActor in
            let clips = await self.pullClips(code: code, generation: generation)
            self.clipPulls[code] = nil
            return clips
        }
        clipPulls[code] = pull
        return await pull.value
    }

    @ObservationIgnored private var clipPulls: [String: Task<[RoomAPIClient.RemoteClip]?, Never>] = [:]

    private func pullClips(code: String, generation: UUID?) async -> [RoomAPIClient.RemoteClip]? {
        let accountID = cacheAccountID()
        syncing.insert(code)
        defer { syncing.remove(code) }
        do {
            var clips = try await transport.fetchClips(
                code, fileStore.remoteCacheDir(roomCode: code)
            ) { [weak self] partial in
                guard let self, self.roomGenerations[code] == generation,
                    self.cacheAccountID() == accountID, !Task.isCancelled
                else { return }
                self.remoteClips[code] = partial
            }
            #if DEBUG
            clips += await DebugFakeFriends.clips(for: code)
            #endif
            guard roomGenerations[code] == generation, cacheAccountID() == accountID,
                !Task.isCancelled
            else { return nil }
            try? RoomContentCache.saveClips(clips, in: remoteCacheDir(for: code), accountID: accountID)
            remoteClips[code] = clips
            lastError[code] = nil
            return clips
        } catch {
            guard roomGenerations[code] == generation, cacheAccountID() == accountID,
                !Task.isCancelled
            else { return nil }
            Log.sync.error("room: sync failed: \(String(describing: error))")
            lastError[code] = error.localizedDescription
            #if DEBUG
            let fakes = await DebugFakeFriends.clips(for: code)
            if !fakes.isEmpty { remoteClips[code] = fakes }
            #endif
            return nil
        }
    }

    func fetchInteractions(code: String) async -> (
        reactions: [RoomAPIClient.RemoteReaction], comments: [RoomAPIClient.RemoteComment]
    )? {
        restoreCachedContent(code: code)
        let generation = roomGenerations[code]
        let accountID = cacheAccountID()
        let fetched = try? await transport.fetchInteractions(code)
        guard roomGenerations[code] == generation, cacheAccountID() == accountID,
            !Task.isCancelled
        else { return nil }
        guard let fetched else { return nil }
        let directory = remoteCacheDir(for: code)
        let saved = RoomContentCache.loadInteractions(in: directory, accountID: accountID) ?? .init()
        let merged = saved.refreshing(with: .init(reactions: fetched.reactions, comments: fetched.comments))
        try? RoomContentCache.saveInteractions(merged, in: directory, accountID: accountID)
        return (merged.reactions, merged.comments)
    }

    func uploadClip(
        code: String, day: Int, authorID: String, authorName: String,
        fileURL: URL, overlayText: String?, recordedAt: Date,
        takeID: UUID? = nil
    ) async -> Bool {
        await uploadClip(
            code: code, day: day, authorID: authorID, authorName: authorName,
            fileURL: fileURL, captions: .single(overlayText), recordedAt: recordedAt,
            takeID: takeID)
    }

    func uploadClip(
        code: String, day: Int, authorID: String, authorName: String,
        fileURL: URL, captions: [Caption], recordedAt: Date,
        takeID: UUID? = nil
    ) async -> Bool {
        let key = "\(code)#\(authorID)#\(day)#\(takeID?.uuidString ?? "1")"
        guard uploading.insert(key).inserted else { return false }
        defer { uploading.remove(key) }
        let generation = roomGenerations[code]
        do {
            try await transport.uploadClip(
                code, day, authorID, authorName, fileURL, captions, recordedAt, takeID)
            guard roomGenerations[code] == generation, !Task.isCancelled else { return false }
            lastError[code] = nil
            return true
        } catch {
            guard roomGenerations[code] == generation, !Task.isCancelled else { return false }
            Log.sync.error("room: upload failed: \(String(describing: error))")
            lastError[code] = error.localizedDescription
            return false
        }
    }

    func updateClipCaption(
        code: String, day: Int, authorID: String, overlayText: String?, takeID: UUID? = nil
    ) async {
        await updateClipCaption(
            code: code, day: day, authorID: authorID, captions: .single(overlayText),
            takeID: takeID)
    }

    func updateClipCaption(
        code: String, day: Int, authorID: String, captions: [Caption], takeID: UUID? = nil
    ) async {
        do {
            try await transport.updateClipCaption(code, day, authorID, captions, takeID)
        } catch {
            Log.sync.error("room: caption update failed: \(String(describing: error))")
        }
    }

    func setReaction(
        code: String, day: Int, authorID: String, authorName: String,
        targetAuthorID: String, emoji: String, on: Bool
    ) async {
        reconcileCacheAccount()
        let generation = roomGenerations[code]
        let accountID = cacheAccountID()
        do {
            try await transport.setReaction(code, day, authorID, authorName, targetAuthorID, emoji, on)
            guard roomGenerations[code] == generation, cacheAccountID() == accountID, !Task.isCancelled else { return }
            updateCachedInteractions(
                code: code,
                change: .reaction(
                    .init(
                        day: day, emoji: emoji, authorID: authorID, authorName: authorName,
                        targetAuthorID: targetAuthorID, createdAt: .now), on: on))
        } catch { return }
    }

    func postComment(
        code: String, day: Int, id: String, text: String,
        authorID: String, authorName: String, targetAuthorID: String
    ) async {
        reconcileCacheAccount()
        let generation = roomGenerations[code]
        let accountID = cacheAccountID()
        do {
            try await transport.postComment(code, day, id, text, authorID, authorName, targetAuthorID)
            guard roomGenerations[code] == generation, cacheAccountID() == accountID, !Task.isCancelled else { return }
            updateCachedInteractions(
                code: code,
                change: .comment(
                    .init(
                        id: id, day: day, text: text, authorID: authorID, authorName: authorName,
                        targetAuthorID: targetAuthorID, createdAt: .now)))
        } catch { return }
    }

    func deleteComment(id: String, code: String) async {
        reconcileCacheAccount()
        let generation = roomGenerations[code]
        let accountID = cacheAccountID()
        do {
            try await transport.deleteComment(id)
            guard roomGenerations[code] == generation,
                cacheAccountID() == accountID, !Task.isCancelled
            else { return }
            updateCachedInteractions(code: code, change: .deletedComment(id: id, at: .now))
        } catch { return }
    }

    private func updateCachedInteractions(code: String, change: RoomContentCache.ConfirmedChange) {
        let directory = remoteCacheDir(for: code)
        let accountID = cacheAccountID()
        var saved = RoomContentCache.loadInteractions(in: directory, accountID: accountID) ?? .init()
        saved.confirm(change)
        try? RoomContentCache.saveInteractions(saved, in: directory, accountID: accountID)
    }

    func fetchRoom(code: String) async throws -> RoomAPIClient.RemoteRoom {
        try await transport.fetchRoom(code)
    }

    func findMyRooms(userID: String) async -> RoomAPIClient.MyRooms? {
        do {
            return try await transport.findMyRooms(userID)
        } catch {
            Log.sync.error("room: finding my rooms failed: \(String(describing: error))")
            return nil
        }
    }

    @ObservationIgnored var memberPulls: [String: Task<Void, Never>] = [:]

    @ObservationIgnored var publishedProfiles: [String: String] =
        UserDefaults.standard.dictionary(forKey: RoomSyncService.publishedProfilesKey) as? [String: String] ?? [:]
    @ObservationIgnored var pendingRoomTitles: [String: PendingRoomTitle] = {
        guard let data = UserDefaults.standard.data(forKey: RoomSyncService.pendingRoomTitlesKey) else { return [:] }
        return (try? JSONDecoder().decode([String: PendingRoomTitle].self, from: data)) ?? [:]
    }()
}
