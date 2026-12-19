import Foundation

extension RoomAPIClient {
    struct RemoteClip: Identifiable, Sendable {
        let id: String
        let day: Int
        let authorID: String
        let authorName: String
        let recordedAt: Date
        let localURL: URL
        let overlayText: String?
        var captionSticker: CaptionSticker? = nil
        var captionsJSON: String? = nil

        var captions: [Caption] {
            Caption.fromCloud(json: captionsJSON, overlayText: overlayText, sticker: captionSticker)
        }
    }

    struct ClipsPage: Sendable {
        let clips: [RemoteClip]
        var serverTime: Int64? = nil
        var changed: Bool = true
    }

    static func clipRecordName(code: String, authorID: String, day: Int, takeID: UUID? = nil) -> String {
        let first = "\(code)_\(authorID)_day\(day)"
        guard let takeID else { return first }
        return "\(first)_\(takeID.uuidString)"
    }

    static func takeID(fromClipRecordName name: String, code: String, authorID: String, day: Int) -> UUID? {
        let prefix = clipRecordName(code: code, authorID: authorID, day: day) + "_"
        guard name.hasPrefix(prefix) else { return nil }
        return UUID(uuidString: String(name.dropFirst(prefix.count)))
    }

    private struct CaptionPatch: Encodable {
        let overlayText: String?
        let captionsJSON: String?
    }

    static func updateClipCaption(
        code: String, day: Int, authorID: String, captions: [Caption], takeID: UUID? = nil
    ) async throws {
        let id = clipRecordName(code: code, authorID: authorID, day: day, takeID: takeID)
        do {
            try await api.send(
                "PATCH", ["clips", id],
                json: CaptionPatch(
                    overlayText: captions.firstText, captionsJSON: Caption.cloudJSON(captions)))
        } catch OneDayAPI.Failure.notFound {
            return
        } catch {
            throw serviceError(from: error, fallback: .networkUnavailable)
        }
    }

    private struct ClipWrite: Encodable {
        let roomCode: String
        let day: Int
        let authorName: String
        let recordedAt: Int64
        let videoKey: String
        let overlayText: String?
        let captionsJSON: String?
    }

    static func uploadClip(
        code: String,
        day: Int,
        authorID: String,
        authorName: String,
        fileURL: URL,
        captions: [Caption] = [],
        recordedAt: Date,
        takeID: UUID? = nil
    ) async throws {
        let id = clipRecordName(code: code, authorID: authorID, day: day, takeID: takeID)
        let type = fileURL.pathExtension.lowercased() == "mp4" ? "video/mp4" : "video/quicktime"
        try await mapped(.networkUnavailable) {
            let key = try await api.upload(fileURL, contentType: type)
            try await api.send(
                "PUT", ["clips", id],
                json: ClipWrite(
                    roomCode: code, day: day, authorName: authorName,
                    recordedAt: recordedAt.apiMillis, videoKey: key,
                    overlayText: captions.firstText, captionsJSON: Caption.cloudJSON(captions)))
        }
        Log.sync.info(
            "room: uploaded clip code=\(String(describing: code)) day=\(String(describing: day)) recordedAt=\(String(describing: recordedAt)) take=\(String(describing: takeID?.uuidString ?? "1"))"
        )
    }

    private struct ClipBody: Decodable {
        let id: String
        let day: Int
        let authorID: String
        let authorName: String
        let recordedAt: Int64
        let videoKey: String
        let overlayText: String?
        let captionSticker: String?
        let captionsJSON: String?
    }

    private static let parallelDownloads = 4

    static func fetchClips(
        code: String, into cacheDir: URL,
        onProgress: @escaping @MainActor @Sendable ([RemoteClip]) -> Void = { _ in }
    ) async throws -> [RemoteClip] {
        try await fetchClipsPage(
            code: code, since: nil, existing: [], into: cacheDir, onProgress: onProgress
        ).clips
    }

    static func fetchClipsPage(
        code: String, since: Int64?, existing: [RemoteClip], into cacheDir: URL,
        onProgress: @escaping @MainActor @Sendable ([RemoteClip]) -> Void = { _ in }
    ) async throws -> ClipsPage {
        try Task.checkCancellation()
        struct Body: Decodable {
            let clips: [ClipBody]
            let deletedClipIDs: [String]?
            let serverTime: Int64?
        }
        let query = since.map { [URLQueryItem(name: "since", value: String($0))] } ?? []
        let body = try await mapped(.networkUnavailable) {
            try await api.get(Body.self, ["rooms", code, "clips"], query: query)
        }
        let clips = body.clips
        let deleted = Set(body.deletedClipIDs ?? [])
        let isIncremental = since != nil
        if isIncremental, clips.isEmpty, deleted.isEmpty {
            return ClipsPage(clips: existing, serverTime: body.serverTime, changed: false)
        }
        try Task.checkCancellation()
        try? FileManager.default.createDirectory(at: cacheDir, withIntermediateDirectories: true)
        let remote = clips.map {
            RoomClipCache.RemoteEntry(
                recordName: $0.id,
                version: RoomClipCache.videoVersion(recordedAt: nil, changeTag: $0.videoKey))
        }
        let previous = RoomClipCache.loadManifest(in: cacheDir)
        let plan = RoomClipCache.plan(
            remote: remote, manifest: previous,
            cachedFiles: RoomClipCache.cachedRecordNames(in: cacheDir))
        let keys = Dictionary(clips.map { ($0.id, $0.videoKey) }, uniquingKeysWith: { a, _ in a })
        let cached = Dictionary(
            (RoomContentCache.loadClips(in: cacheDir, accountID: AccountStore.persistedUserID) ?? []).map {
                ($0.id, $0)
            },
            uniquingKeysWith: { first, _ in first })

        func list(_ downloaded: Set<String>) -> [RemoteClip] {
            let available = Set(plan.reuse).union(downloaded)
            let resolved: [RemoteClip] = clips.compactMap { c in
                guard available.contains(c.id) else { return cached[c.id] }
                return RemoteClip(
                    id: c.id,
                    day: c.day,
                    authorID: c.authorID,
                    authorName: c.authorName,
                    recordedAt: Date(apiMillis: c.recordedAt),
                    localURL: RoomClipCache.fileURL(recordName: c.id, in: cacheDir),
                    overlayText: c.overlayText,
                    captionSticker: c.captionSticker.flatMap(CaptionSticker.init(cloudValue:)),
                    captionsJSON: c.captionsJSON)
            }
            guard isIncremental else { return resolved }
            return Self.mergeClips(existing: existing, updates: resolved, deletedIDs: deleted)
        }

        func updatedManifest(_ done: Set<String>) -> RoomClipCache.Manifest {
            if isIncremental {
                return RoomClipCache.incrementalManifest(
                    after: plan, remote: remote, downloaded: done, removed: deleted, previous: previous)
            }
            return RoomClipCache.manifest(after: plan, remote: remote, downloaded: done, previous: previous)
        }

        let recordedAt = Dictionary(clips.map { ($0.id, $0.recordedAt) }, uniquingKeysWith: { a, _ in a })
        let downloaded = try await downloadClipVideos(
            coverFirst(plan.download, recordedAt: recordedAt), keys: keys, into: cacheDir
        ) { done in
            // Save after every file so a quit mid-sync doesn't re-download what already landed.
            try? RoomClipCache.saveManifest(updatedManifest(done), in: cacheDir)
            await onProgress(list(done))
        }
        try Task.checkCancellation()
        RoomClipCache.removeFiles(isIncremental ? Array(deleted) : plan.remove, in: cacheDir)
        try? RoomClipCache.saveManifest(updatedManifest(downloaded), in: cacheDir)
        return ClipsPage(clips: list(downloaded), serverTime: body.serverTime, changed: true)
    }

    static func mergeClips(
        existing: [RemoteClip], updates: [RemoteClip], deletedIDs: Set<String>
    ) -> [RemoteClip] {
        var byID = Dictionary(
            existing.filter { !deletedIDs.contains($0.id) }.map { ($0.id, $0) },
            uniquingKeysWith: { _, latest in latest })
        for clip in updates where !deletedIDs.contains(clip.id) {
            byID[clip.id] = clip
        }
        return byID.values.sorted {
            if $0.day != $1.day { return $0.day < $1.day }
            if $0.recordedAt != $1.recordedAt { return $0.recordedAt < $1.recordedAt }
            return $0.id < $1.id
        }
    }

    /// Room cards use the newest clip as cover, story rows the oldest; fetch those two first,
    /// then the rest newest-first.
    static func coverFirst(_ names: [String], recordedAt: [String: Int64]) -> [String] {
        var ordered = names.sorted { (recordedAt[$0] ?? 0) > (recordedAt[$1] ?? 0) }
        if ordered.count > 2, let oldest = ordered.popLast() { ordered.insert(oldest, at: 1) }
        return ordered
    }

    private static func downloadClipVideos(
        _ names: [String], keys: [String: String], into cacheDir: URL,
        onEach: (Set<String>) async -> Void
    ) async throws -> Set<String> {
        var done = Set<String>()
        var pending = names.filter { keys[$0] != nil }.makeIterator()
        try await withThrowingTaskGroup(of: String?.self) { group in
            func addNext() -> Bool {
                guard let name = pending.next(), let key = keys[name] else { return false }
                group.addTask {
                    let temp = FileManager.default.temporaryDirectory
                        .appendingPathComponent("clip-\(UUID().uuidString).mov")
                    defer { try? FileManager.default.removeItem(at: temp) }
                    guard (try? await api.download(key: key, to: temp)) != nil, !Task.isCancelled,
                        (try? RoomClipCache.install(temp, recordName: name, in: cacheDir)) != nil
                    else { return nil }
                    return name
                }
                return true
            }
            // Sliding window: a slow file only holds its own slot, not a whole batch.
            for _ in 0..<parallelDownloads where !addNext() { break }
            while let result = try await group.next() {
                try Task.checkCancellation()
                if let name = result {
                    done.insert(name)
                    await onEach(done)
                }
                _ = addNext()
            }
        }
        return done
    }
}
