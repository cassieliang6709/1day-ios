import Foundation

struct RoomSyncTransport {
    /// Third argument receives partial lists while videos are still downloading.
    var fetchClips:
        @MainActor (String, URL, @escaping @MainActor @Sendable ([RoomAPIClient.RemoteClip]) -> Void) async throws ->
            [RoomAPIClient.RemoteClip]
    var fetchInteractions:
        @MainActor (String) async throws -> (
            reactions: [RoomAPIClient.RemoteReaction], comments: [RoomAPIClient.RemoteComment]
        )
    var uploadClip: @MainActor (String, Int, String, String, URL, [Caption], Date, UUID?) async throws -> Void
    var updateClipCaption: @MainActor (String, Int, String, [Caption], UUID?) async throws -> Void
    var setReaction: @MainActor (String, Int, String, String, String, String, Bool) async throws -> Void
    var postComment: @MainActor (String, Int, String, String, String, String, String) async throws -> Void
    var deleteComment: @MainActor (String) async throws -> Void
    var sendPoke: @MainActor (String, String, String, String) async throws -> Void = { _, _, _, _ in
        throw CancellationError()
    }
    var fetchRoom: @MainActor (String) async throws -> RoomAPIClient.RemoteRoom = { _ in
        throw CancellationError()
    }
    var saveMember: @MainActor (String, String, String, Date) async throws -> Void = { _, _, _, _ in
        throw CancellationError()
    }
    var saveMemberProfile: @MainActor (RoomAPIClient.MemberProfileWrite) async throws -> Void = { _ in
        throw CancellationError()
    }
    var saveRoomTitle: @MainActor (String, String, String, String, Date) async throws -> Void = { _, _, _, _, _ in
        throw CancellationError()
    }
    var myRecordNames: @MainActor (String, String) async throws -> Set<String> = { _, _ in
        throw CancellationError()
    }
    var deleteRecords: @MainActor (Set<String>) async throws -> Set<String> = { _ in
        throw CancellationError()
    }
    var fetchMembers: @MainActor (String, URL) async throws -> [RoomAPIClient.RemoteMember] = { _, _ in
        throw CancellationError()
    }
    var findMyRooms: @MainActor (String) async throws -> RoomAPIClient.MyRooms = { _ in
        throw CancellationError()
    }
    var fetchClipsIncremental:
        (
            @MainActor (
                String, Int64?, [RoomAPIClient.RemoteClip], URL,
                @escaping @MainActor @Sendable ([RoomAPIClient.RemoteClip]) -> Void
            ) async throws -> RoomAPIClient.ClipsPage
        )? = nil
    var fetchMembersIncremental: (@MainActor (String, Int64?, URL) async throws -> RoomAPIClient.MembersPage)? = nil
    var fetchInteractionsIncremental: (@MainActor (String, Int64?) async throws -> RoomAPIClient.InteractionsPage)? =
        nil

    static var live: RoomSyncTransport {
        RoomSyncTransport(
            fetchClips: { try await RoomAPIClient.fetchClips(code: $0, into: $1, onProgress: $2) },
            fetchInteractions: { try await RoomAPIClient.fetchInteractions(code: $0) },
            uploadClip: {
                try await RoomAPIClient.uploadClip(
                    code: $0, day: $1, authorID: $2, authorName: $3, fileURL: $4, captions: $5, recordedAt: $6,
                    takeID: $7)
            },
            updateClipCaption: {
                try await RoomAPIClient.updateClipCaption(code: $0, day: $1, authorID: $2, captions: $3, takeID: $4)
            },
            setReaction: {
                try await RoomAPIClient.setReaction(
                    code: $0, day: $1, authorID: $2, authorName: $3, targetAuthorID: $4, emoji: $5, on: $6)
            },
            postComment: {
                try await RoomAPIClient.postComment(
                    code: $0, day: $1, id: $2, text: $3, authorID: $4, authorName: $5, targetAuthorID: $6)
            },
            deleteComment: { try await RoomAPIClient.deleteComment(id: $0) },
            sendPoke: {
                try await RoomAPIClient.sendPoke(code: $0, authorID: $1, authorName: $2, targetAuthorID: $3)
            },
            fetchRoom: { try await RoomAPIClient.fetchRoom(code: $0) },
            saveMember: { try await RoomAPIClient.saveMember(code: $0, authorID: $1, displayName: $2, joinedAt: $3) },
            saveMemberProfile: { try await RoomAPIClient.saveMemberProfile($0) },
            saveRoomTitle: {
                try await RoomAPIClient.saveRoomTitle(code: $0, authorID: $1, displayName: $2, title: $3, at: $4)
            },
            myRecordNames: { try await RoomAPIClient.myRecordNames(inRoom: $0, authorID: $1) },
            deleteRecords: { try await RoomAPIClient.deleteRecordsConfirmingEachOne($0) },
            fetchMembers: { try await RoomAPIClient.fetchMembers(code: $0, into: $1) },
            findMyRooms: { try await RoomAPIClient.myRooms(userID: $0) },
            fetchClipsIncremental: {
                try await RoomAPIClient.fetchClipsPage(
                    code: $0, since: $1, existing: $2, into: $3, onProgress: $4)
            },
            fetchMembersIncremental: {
                try await RoomAPIClient.fetchMembersPage(code: $0, since: $1, into: $2)
            },
            fetchInteractionsIncremental: {
                try await RoomAPIClient.fetchInteractionsPage(code: $0, since: $1)
            })
    }
}

#if DEBUG || LOCAL_ROOM_CHAT_DEMO
@MainActor
final class LocalRoomSyncSource {
    enum Failure: Error { case closed, unknownRoom, readOnly }
    private let code: String
    private var clips: [RoomAPIClient.RemoteClip]
    private var closed = false

    init(code: String, clips: [RoomAPIClient.RemoteClip]) {
        self.code = code
        self.clips = clips
    }

    var transport: RoomSyncTransport {
        RoomSyncTransport(
            fetchClips: { [self] code, _, _ in
                try check(code)
                return clips
            },
            fetchInteractions: { [self] code in
                try check(code)
                return ([], [])
            },
            uploadClip: { [self] code, _, _, _, _, _, _, _ in try rejectWrite(code) },
            updateClipCaption: { [self] code, _, _, _, _ in try rejectWrite(code) },
            setReaction: { [self] code, _, _, _, _, _, _ in try rejectWrite(code) },
            postComment: { [self] code, _, _, _, _, _, _ in try rejectWrite(code) },
            deleteComment: { [self] _ in
                guard !closed else { throw Failure.closed }
                throw Failure.readOnly
            },
            sendPoke: { [self] code, _, _, _ in try rejectWrite(code) },
            fetchRoom: { [self] code in
                try check(code)
                throw Failure.readOnly
            },
            saveMember: { [self] code, _, _, _ in try rejectWrite(code) })
    }

    func replaceClip(authorID: String, day: Int, url: URL) throws {
        try check(code)
        guard let index = clips.firstIndex(where: { $0.authorID == authorID && $0.day == day }) else {
            throw Failure.unknownRoom
        }
        let old = clips[index]
        clips[index] = .init(
            id: old.id, day: old.day, authorID: old.authorID,
            authorName: old.authorName, recordedAt: old.recordedAt,
            localURL: url, overlayText: old.overlayText,
            captionSticker: old.captionSticker, captionsJSON: old.captionsJSON)
    }

    func close() {
        closed = true
        clips = []
    }

    private func check(_ code: String) throws {
        guard !closed else { throw Failure.closed }
        guard code == self.code else { throw Failure.unknownRoom }
    }

    private func rejectWrite(_ code: String) throws {
        try check(code)
        throw Failure.readOnly
    }
}
#endif
