import XCTest
@testable import AISetlog

@MainActor
final class MoodStoreTests: XCTestCase {
    private var tempDir: URL!
    private var clock = Date(timeIntervalSince1970: 1_760_600_000)

    override func setUp() async throws {
        try await super.setUp()
        tempDir = FileManager.default.temporaryDirectory
            .appendingPathComponent(UUID().uuidString, isDirectory: true)
    }

    override func tearDown() async throws {
        try? FileManager.default.removeItem(at: tempDir)
        tempDir = nil
        try await super.tearDown()
    }

    private var fileURL: URL { tempDir.appendingPathComponent("moods.json") }

    private func makeStore(sync: MoodSyncing? = nil) -> MoodStore {
        MoodStore(fileURL: fileURL, sync: sync, now: { [unowned self] in self.clock })
    }

    func testSettingTodaysMoodCreatesOneEntry() {
        let store = makeStore()
        XCTAssertNil(store.today)

        store.setMood(.happy)

        XCTAssertEqual(store.today?.mood, .happy)
        XCTAssertEqual(store.today?.day, MoodDay.key(for: clock))
        XCTAssertEqual(store.entries.count, 1)
    }

    func testChangingTheMoodLaterTheSameDayReplacesItAndKeepsTheNote() {
        let store = makeStore()
        store.setMood(.tired)
        store.setNote("slept badly")
        clock += 3600

        store.setMood(.calm)

        XCTAssertEqual(store.entries.count, 1)
        XCTAssertEqual(store.today?.mood, .calm)
        XCTAssertEqual(store.today?.note, "slept badly")
        XCTAssertEqual(store.today?.updatedAt, clock)
    }

    func testANoteWithoutAMoodIsIgnored() {
        let store = makeStore()
        store.setNote("hello")
        XCTAssertNil(store.today)
    }

    func testTheNextDayIsASeparateEntry() {
        let store = makeStore()
        store.setMood(.sad)
        let yesterday = clock
        clock += 86_400

        XCTAssertNil(store.today)
        store.setMood(.angry)

        XCTAssertEqual(store.mood(on: yesterday)?.mood, .sad)
        XCTAssertEqual(store.mood(on: clock)?.mood, .angry)
        XCTAssertEqual(store.entries.count, 2)
    }

    func testEntriesSurviveARelaunch() {
        let first = makeStore()
        first.setMood(.happy)
        first.setNote("good day")
        let saved = first.today

        let second = makeStore()

        XCTAssertEqual(second.today, saved)
    }

    func testNewerRemoteEntryReplacesLocalOlderDoesNot() {
        let store = makeStore()
        store.setMood(.calm)
        let day = MoodDay.key(for: clock)

        store.merge([MoodEntry(day: day, mood: .sad, note: "old", updatedAt: clock - 60)])
        XCTAssertEqual(store.today?.mood, .calm)

        store.merge([MoodEntry(day: day, mood: .angry, note: "new", updatedAt: clock + 60)])
        XCTAssertEqual(store.today?.mood, .angry)
        XCTAssertEqual(store.today?.note, "new")
    }

    func testPendingEditsArePushedOnSync() async {
        let fake = FakeSync()
        let store = makeStore(sync: fake)
        store.setMood(.tired)

        await store.syncNow()

        XCTAssertEqual(fake.pushed.last?.mood, .tired)
    }

    func testRecordRoundTrip() throws {
        let entry = MoodEntry(day: "2026-10-16", mood: .calm, note: "tea", updatedAt: clock)
        let row = MoodSync.row(for: entry)

        XCTAssertEqual(row.day, "2026-10-16")
        XCTAssertEqual(row.mood, "calm")
        XCTAssertEqual(row.note, "tea")
        XCTAssertEqual(row.updatedAt, clock.apiMillis)
        XCTAssertEqual(MoodSync.entry(from: row)?.mood, entry.mood)
        XCTAssertEqual(MoodSync.entry(from: row)?.updatedAt.apiMillis, clock.apiMillis)
    }

    func testRecordWithUnknownMoodIsSkipped() {
        let row = MoodSync.Row(day: "2026-10-16", mood: "ecstatic", note: "", updatedAt: 1)
        XCTAssertNil(MoodSync.entry(from: row))
    }

    func testASavedDayIsStillSavedAfterARelaunch() {
        let first = makeStore()
        first.setMood(.calm)
        first.setNote("tea")

        let second = makeStore()

        XCTAssertEqual(second.today?.mood, .calm)
        XCTAssertEqual(second.today?.note, "tea")
    }

    func testTheOldMascotChatIsDeletedOnLaunch() throws {
        try FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        let chat = tempDir.appendingPathComponent("mascot-chat.json")
        try Data(#"{"2026-10-19":[{"role":"user","content":"secret"}]}"#.utf8).write(to: chat)
        UserDefaults.standard.set("豆豆", forKey: "mascotName")

        _ = makeStore()

        XCTAssertFalse(FileManager.default.fileExists(atPath: chat.path))
        XCTAssertNil(UserDefaults.standard.string(forKey: "mascotName"))
    }

    func testEveryMoodHasAnImageInTheAppBundle() {
        for mood in Mood.allCases {
            XCTAssertNotNil(UIImage(named: mood.imageName, in: Bundle(for: MoodStore.self), with: nil), mood.imageName)
        }
    }

    func testAnotherAccountsMoodsAreNeverPushedIntoTheNewAccount() async {
        let sync = FakeSync()
        sync.account = "apple:a"
        let store = makeStore(sync: sync)
        store.setMood(.happy)
        await store.syncNow()
        sync.pushed = []

        sync.account = "apple:b"
        await store.syncNow()

        XCTAssertEqual(sync.pushed, [])
        XCTAssertTrue(store.entries.isEmpty)
        XCTAssertEqual(sync.feedRestarts, 1)
    }

    func testMoodsWrittenWhileSignedOutGoToTheFirstAccount() async {
        let sync = FakeSync()
        let store = makeStore(sync: sync)
        store.setMood(.calm)
        await store.syncNow()

        sync.account = "apple:a"
        await store.syncNow()

        XCTAssertEqual(store.today?.mood, .calm)
        XCTAssertEqual(sync.feedRestarts, 0)
    }

    func testForgettingTheAccountClearsItsMoodsAndSurvivesRelaunch() async {
        let sync = FakeSync()
        sync.account = "apple:a"
        let store = makeStore(sync: sync)
        store.setMood(.happy)
        await store.syncNow()

        store.forgetAccount()

        XCTAssertTrue(store.entries.isEmpty)
        XCTAssertTrue(makeStore().entries.isEmpty)
    }
}

private final class FakeSync: MoodSyncing {
    var pushed: [MoodEntry] = []
    var account: String?
    var feedRestarts = 0
    func push(_ entries: [MoodEntry]) async throws { pushed.append(contentsOf: entries) }
    func fetchChanges() async throws -> [MoodEntry] { [] }
    func isAvailable() async -> Bool { true }
    func accountID() -> String? { account }
    func restartChangeFeed() { feedRestarts += 1 }
}
