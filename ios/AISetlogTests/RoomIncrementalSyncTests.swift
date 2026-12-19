import XCTest
@testable import AISetlog

@MainActor
final class RoomIncrementalSyncTests: XCTestCase {
    private var directory: URL!
    private var files: IncrementalClipFiles!

    override func setUp() async throws {
        directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        files = IncrementalClipFiles(root: directory)
    }

    override func tearDown() async throws {
        try? FileManager.default.removeItem(at: directory)
        files = nil
    }

    func testRefreshPolicyBacksOffWhenIdleAndResetsOnPushOrActivity() {
        var policy = RoomRefreshPolicy(baselineSeconds: 60, maxSeconds: 120)
        XCTAssertEqual(policy.nextDelaySeconds(), 60)
        XCTAssertEqual(policy.nextDelaySeconds(), 120)
        XCTAssertEqual(policy.nextDelaySeconds(), 120)

        policy.noteActivity()
        XCTAssertEqual(policy.nextDelaySeconds(), 60)
        XCTAssertEqual(policy.nextDelaySeconds(), 120)
    }

    func testCursorHelpersApplyOverlapAndRemainMonotonic() {
        XCTAssertNil(RoomRefreshPolicy.sinceCursor(from: nil))
        XCTAssertEqual(RoomRefreshPolicy.sinceCursor(from: 10_000, overlapMillis: 2_000), 8_000)
        XCTAssertEqual(RoomRefreshPolicy.sinceCursor(from: 500, overlapMillis: 2_000), 0)

        XCTAssertEqual(RoomRefreshPolicy.advanceCursor(nil, serverTime: 5_000), 5_000)
        XCTAssertEqual(RoomRefreshPolicy.advanceCursor(5_000, serverTime: 4_000), 5_000)
        XCTAssertEqual(RoomRefreshPolicy.advanceCursor(5_000, serverTime: 7_000), 7_000)
    }

    func testIncrementalMembersMergeUpdatesAndRemovalsAndResetsCursorOnClear() async {
        var receivedSince: [Int64?] = []
        var call = 0
        var transport = baseTransport()
        transport.fetchMembersIncremental = { _, since, _ in
            receivedSince.append(since)
            call += 1
            if call == 1 {
                return .init(
                    members: [
                        .init(
                            userID: "alice", displayName: "Alice", avatarURL: nil,
                            moodKind: nil, moodDay: nil),
                        .init(
                            userID: "bob", displayName: "Bob", avatarURL: nil,
                            moodKind: nil, moodDay: nil),
                    ],
                    deletedMemberIDs: [],
                    serverTime: 10_000,
                    isIncremental: false)
            }
            return .init(
                members: [
                    .init(
                        userID: "alice", displayName: "Alice A.", avatarURL: nil,
                        moodKind: "happy", moodDay: Date(apiMillis: 10_000)),
                    .init(
                        userID: "cara", displayName: "Cara", avatarURL: nil,
                        moodKind: nil, moodDay: nil),
                ],
                deletedMemberIDs: ["bob"],
                serverTime: 15_000,
                isIncremental: true)
        }

        let service = RoomSyncService(fileStore: files, transport: transport, cacheAccountID: { "alice" })
        await service.syncMembers(code: "ROOM01")
        XCTAssertEqual(receivedSince, [nil])
        XCTAssertEqual(Set(service.remoteMembers["ROOM01", default: [:]].keys), ["alice", "bob"])

        await service.syncMembers(code: "ROOM01")
        XCTAssertEqual(receivedSince, [nil, 8_000])
        XCTAssertEqual(Set(service.remoteMembers["ROOM01", default: [:]].keys), ["alice", "cara"])
        XCTAssertEqual(service.remoteMembers["ROOM01"]?["alice"]?.displayName, "Alice A.")
        XCTAssertEqual(service.membersCursor["ROOM01"], 15_000)

        service.clearRoom("ROOM01")
        XCTAssertNil(service.membersCursor["ROOM01"])
    }

    func testIncrementalClipAndInteractionMergesPreserveExistingAndApplyDeletions() async {
        let clip1 = RoomAPIClient.RemoteClip(
            id: "c1", day: 1, authorID: "alice", authorName: "Alice",
            recordedAt: Date(apiMillis: 1_000), localURL: directory.appendingPathComponent("c1.mov"),
            overlayText: "hi")
        let clip2 = RoomAPIClient.RemoteClip(
            id: "c2", day: 2, authorID: "bob", authorName: "Bob",
            recordedAt: Date(apiMillis: 2_000), localURL: directory.appendingPathComponent("c2.mov"),
            overlayText: nil)
        let mergedClips = RoomAPIClient.mergeClips(existing: [clip1], updates: [clip2], deletedIDs: [])
        XCTAssertEqual(mergedClips.map(\.id), ["c1", "c2"])
        let afterDelete = RoomAPIClient.mergeClips(existing: mergedClips, updates: [], deletedIDs: ["c1"])
        XCTAssertEqual(afterDelete.map(\.id), ["c2"])

        let reaction1 = RoomAPIClient.RemoteReaction(
            day: 1, emoji: "🔥", authorID: "alice", authorName: "Alice",
            targetAuthorID: "bob", createdAt: Date(apiMillis: 1_000))
        let comment1 = RoomAPIClient.RemoteComment(
            id: "11111111-1111-4111-8111-111111111111", day: 1, text: "old",
            authorID: "alice", authorName: "Alice", targetAuthorID: "bob",
            createdAt: Date(apiMillis: 1_000))
        let comment2 = RoomAPIClient.RemoteComment(
            id: "22222222-2222-4222-8222-222222222222", day: 1, text: "new",
            authorID: "bob", authorName: "Bob", targetAuthorID: "alice",
            createdAt: Date(apiMillis: 2_000))
        let saved = RoomContentCache.Interactions(reactions: [reaction1], comments: [comment1])
        let deletedReactionID = RoomAPIClient.reactionRecordName(
            code: "ROOM01", targetAuthorID: "bob", authorID: "alice", day: 1, emoji: "🔥")
        let mergedInteractions = RoomSyncService.mergeInteractions(
            code: "ROOM01",
            saved: saved,
            page: .init(
                reactions: [],
                comments: [comment2],
                deletedReactionIDs: [deletedReactionID],
                deletedCommentIDs: [comment1.id],
                serverTime: 5_000,
                isIncremental: true))
        XCTAssertTrue(mergedInteractions.reactions.isEmpty)
        XCTAssertEqual(mergedInteractions.comments.map(\.id), [comment2.id])
    }

    func testChatSessionUsesIncrementalCursorAndMergesDeltasWithoutFalseDeletions() async throws {
        let transport = IncrementalChatTransport()
        let firstID = UUID()
        let secondID = UUID()
        let firstMessage = RoomChatMessage(
            id: firstID, roomCode: "ROOM01", authorID: "bob", authorName: "Bob",
            text: "first", createdAt: Date(apiMillis: 1_000), moment: nil)
        let secondMessage = RoomChatMessage(
            id: secondID, roomCode: "ROOM01", authorID: "bob", authorName: "Bob",
            text: "second", createdAt: Date(apiMillis: 5_000), moment: nil)

        transport.pages = [
            RoomChatPage(messages: [firstMessage], deletedIDs: [], serverTime: 10_000, isIncremental: false),
            RoomChatPage(messages: [secondMessage], deletedIDs: [], serverTime: 15_000, isIncremental: true),
            RoomChatPage(messages: [], deletedIDs: [], serverTime: 20_000, isIncremental: true),
            RoomChatPage(messages: [], deletedIDs: [firstID], serverTime: 25_000, isIncremental: true),
        ]

        let session = RoomChatSession(
            scope: .init(accountID: "alice", roomCode: "ROOM01"),
            directory: directory,
            transport: transport,
            identityIsCurrent: { true })

        let changed1 = await session.refresh()
        XCTAssertTrue(changed1)
        XCTAssertEqual(session.state?.orderedEntries.map(\.id), [firstID])
        XCTAssertEqual(transport.receivedSince, [nil])

        let changed2 = await session.refresh()
        XCTAssertTrue(changed2)
        XCTAssertEqual(session.state?.orderedEntries.map(\.id), [firstID, secondID])
        XCTAssertEqual(transport.receivedSince, [nil, 8_000])
        XCTAssertEqual(transport.confirmedMissingCalls, 0)

        let changed3 = await session.refresh()
        XCTAssertFalse(changed3)

        let changed4 = await session.refresh()
        XCTAssertTrue(changed4)
        XCTAssertEqual(session.state?.orderedEntries.map(\.id), [secondID])
    }

    func testIncrementalInteractionsFetchCannotOverwriteConfirmedMutation() async {
        var receivedSince: [Int64?] = []
        var continuation: CheckedContinuation<RoomAPIClient.InteractionsPage, Never>?
        var transport = baseTransport()
        transport.fetchInteractionsIncremental = { _, since in
            receivedSince.append(since)
            return await withCheckedContinuation { continuation = $0 }
        }
        let service = RoomSyncService(fileStore: files, transport: transport, cacheAccountID: { "me" })

        let firstRequest = Task { await service.fetchInteractions(code: "ROOM01") }
        while continuation == nil { await Task.yield() }
        await service.postComment(
            code: "ROOM01", day: 1, id: "first-sent", text: "First",
            authorID: "me", authorName: "Me", targetAuthorID: "friend")
        continuation?.resume(
            returning: .init(reactions: [], comments: [], serverTime: 10_000, isIncremental: false))
        continuation = nil
        let firstResult = await firstRequest.value
        XCTAssertEqual(firstResult?.comments.map(\.id), ["first-sent"])

        let afterFirstRelaunch = RoomSyncService(fileStore: files, transport: transport, cacheAccountID: { "me" })
        afterFirstRelaunch.restoreCachedContent(code: "ROOM01")
        XCTAssertEqual(afterFirstRelaunch.remoteComments["ROOM01"]?.map(\.id), ["first-sent"])

        let secondRequest = Task { await service.fetchInteractions(code: "ROOM01") }
        while continuation == nil { await Task.yield() }
        await service.postComment(
            code: "ROOM01", day: 1, id: "second-sent", text: "Second",
            authorID: "me", authorName: "Me", targetAuthorID: "friend")
        let remoteComment = RoomAPIClient.RemoteComment(
            id: "remote-1", day: 1, text: "From friend", authorID: "friend", authorName: "Friend",
            targetAuthorID: "me", createdAt: Date(apiMillis: 12_000))
        continuation?.resume(
            returning: .init(
                reactions: [], comments: [remoteComment], serverTime: 15_000, isIncremental: true))
        continuation = nil
        let secondResult = await secondRequest.value
        XCTAssertEqual(receivedSince, [nil, 8_000])
        XCTAssertEqual(
            Set(secondResult?.comments.map(\.id) ?? []),
            ["first-sent", "second-sent", "remote-1"])

        let afterSecondRelaunch = RoomSyncService(fileStore: files, transport: transport, cacheAccountID: { "me" })
        afterSecondRelaunch.restoreCachedContent(code: "ROOM01")
        XCTAssertEqual(
            Set(afterSecondRelaunch.remoteComments["ROOM01"]?.map(\.id) ?? []),
            ["first-sent", "second-sent", "remote-1"])
    }

    func testIncrementalMembersFetchPreservesInFlightUpdates() async {
        var continuation: CheckedContinuation<RoomAPIClient.MembersPage, Never>?
        var call = 0
        var transport = baseTransport()
        transport.fetchMembersIncremental = { _, _, _ in
            call += 1
            if call == 1 {
                return .init(
                    members: [
                        .init(userID: "alice", displayName: "Alice", avatarURL: nil, moodKind: nil, moodDay: nil)
                    ],
                    deletedMemberIDs: [],
                    serverTime: 10_000,
                    isIncremental: false)
            }
            return await withCheckedContinuation { continuation = $0 }
        }
        let service = RoomSyncService(fileStore: files, transport: transport, cacheAccountID: { "alice" })
        await service.syncMembers(code: "ROOM01")

        let secondPull = Task { await service.syncMembers(code: "ROOM01") }
        while continuation == nil { await Task.yield() }
        service.remoteMembers["ROOM01"]?["bob"] = .init(
            userID: "bob", displayName: "Bob", avatarURL: nil, moodKind: nil, moodDay: nil)
        continuation?.resume(
            returning: .init(
                members: [
                    .init(userID: "cara", displayName: "Cara", avatarURL: nil, moodKind: nil, moodDay: nil)
                ],
                deletedMemberIDs: [],
                serverTime: 15_000,
                isIncremental: true))
        await secondPull.value
        XCTAssertEqual(Set(service.remoteMembers["ROOM01", default: [:]].keys), ["alice", "bob", "cara"])
    }

    private func baseTransport() -> RoomSyncTransport {
        RoomSyncTransport(
            fetchClips: { _, _, _ in [] },
            fetchInteractions: { _ in ([], []) },
            uploadClip: { _, _, _, _, _, _, _, _ in },
            updateClipCaption: { _, _, _, _, _ in },
            setReaction: { _, _, _, _, _, _, _ in },
            postComment: { _, _, _, _, _, _, _ in },
            deleteComment: { _ in })
    }
}

@MainActor
private final class IncrementalChatTransport: RoomChatTransport {
    var pages: [RoomChatPage] = []
    var receivedSince: [Int64?] = []
    var confirmedMissingCalls = 0

    func fetch(roomCode: String) async throws -> [RoomChatMessage] { [] }

    func fetchPage(roomCode: String, since: Int64?) async throws -> RoomChatPage {
        receivedSince.append(since)
        guard !pages.isEmpty else { return RoomChatPage(messages: [], isIncremental: since != nil) }
        return pages.removeFirst()
    }

    func send(_ message: RoomChatMessage) async throws {}
    func delete(_ message: RoomChatMessage, accountID: String) async throws {}
    func confirmedMissing(_ ids: Set<UUID>, roomCode: String) async throws -> Set<UUID> {
        confirmedMissingCalls += 1
        return []
    }
}

private final class IncrementalClipFiles: ClipFileStore {
    let root: URL
    init(root: URL) { self.root = root }
    func storeClip(from tempURL: URL, day: Int, challengeID: UUID) -> String? { nil }
    func clipURL(fileName: String, challengeID: UUID) -> URL { root.appendingPathComponent(fileName) }
    func deleteClips(challengeID: UUID) {}
    func migrateLegacyClips(_ fileNames: [String], into challengeID: UUID) {}
    func remoteCacheDir(roomCode: String) -> URL { root.appendingPathComponent(roomCode) }
    func deleteRemoteCache(roomCode: String) {
        try? FileManager.default.removeItem(at: remoteCacheDir(roomCode: roomCode))
    }
}
