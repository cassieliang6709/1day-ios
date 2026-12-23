import XCTest
@testable import AISetlog

final class RemoteConfigRulesTests: XCTestCase {
    private func version(_ text: String) -> AppVersion? { AppVersion(text) }

    // 救急开关只该关掉出问题的那几个版本；范围判断写反，修好的新版也会被一起关掉。
    func testFeatureSwitchOnlyAppliesInsideItsVersionRange() {
        var config = RemoteConfig.empty
        config.features = ["clipPick": .init(enabled: false, minVersion: "1.6.1", maxVersion: "1.6.1")]

        XCTAssertFalse(config.isEnabled(.clipPick, version: version("1.6.1")))
        XCTAssertTrue(config.isEnabled(.clipPick, version: version("1.6.2")))
        XCTAssertTrue(config.isEnabled(.clipPick, version: version("1.6.0")))
        XCTAssertTrue(config.isEnabled(.promptSuggestions, version: version("1.6.1")))
    }

    func testFeaturesStayOnWhenTheServerSaysNothing() {
        XCTAssertTrue(RemoteConfig.empty.isEnabled(.clipPick, version: version("1.6.1")))
        XCTAssertTrue(RemoteConfig.empty.isEnabled(.promptSuggestions, version: nil))
    }

    func testUpdateNeedComparesVersionsNumericallyNotAsText() {
        var config = RemoteConfig.empty
        config.update = .init(minimum: "1.10.0", recommended: "1.12", storeURL: nil)

        XCTAssertEqual(config.updateNeed(version: version("1.9.9")), .required)
        XCTAssertEqual(config.updateNeed(version: version("1.10")), .recommended("1.12"))
        XCTAssertEqual(config.updateNeed(version: version("1.12.0")), UpdateNeed.none)
        XCTAssertEqual(config.updateNeed(version: nil), UpdateNeed.none)
    }

    func testBannerRespectsDismissalAndItsDateWindowInclusively() {
        var config = RemoteConfig.empty
        config.banner = .init(id: "ny", zh: "跨年", en: "NYE", start: "2026-12-28", end: "2027-01-02")
        let v = version("1.6.1")

        XCTAssertNil(config.banner(version: v, day: "2026-12-27", dismissed: []))
        XCTAssertEqual(config.banner(version: v, day: "2026-12-28", dismissed: [])?.id, "ny")
        XCTAssertEqual(config.banner(version: v, day: "2027-01-02", dismissed: [])?.id, "ny")
        XCTAssertNil(config.banner(version: v, day: "2027-01-03", dismissed: []))
        XCTAssertNil(config.banner(version: v, day: "2026-12-30", dismissed: ["ny"]))
    }

    func testBlankRemoteCopyFallsBackToTheBuiltInSentence() {
        var config = RemoteConfig.empty
        config.copy = ["startTodayCTA": .init(zh: "  ", en: "Film something")]

        XCTAssertNil(config.copyText(.startTodayCTA, chinese: true))
        XCTAssertEqual(config.copyText(.startTodayCTA, chinese: false), "Film something")
        XCTAssertNil(config.copyText(.mineEmptyTitle, chinese: false))
    }

    // Worker 那边的示例配置用到了所有字段；iOS 解不开它，说明两边的字段名已经对不上了。
    func testTheWorkerExampleConfigDecodes() throws {
        let example = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("workers/api/config/remote-config.example.json")
        let config = try JSONDecoder().decode(RemoteConfig.self, from: Data(contentsOf: example))

        XCTAssertEqual(config.topics?.first?.zh.prompts.count, 4)
        XCTAssertEqual(config.tracks?.first?.bytes, 812345)
        XCTAssertFalse(config.isEnabled(.clipPick, version: version("1.6.1")))
    }
}

@MainActor
final class RemoteConfigStoreTests: XCTestCase {
    private var directory: URL!
    private var session: URLSession!
    private var defaults: UserDefaults!

    override func setUp() async throws {
        try await super.setUp()
        directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [ConfigStubProtocol.self]
        session = URLSession(configuration: config)
        defaults = UserDefaults(suiteName: "RemoteConfigStoreTests.\(UUID().uuidString)")
    }

    override func tearDown() async throws {
        ConfigStubProtocol.response = nil
        RemoteConfigSnapshot.set(.empty)
        try? FileManager.default.removeItem(at: directory)
        try await super.tearDown()
    }

    private func store() -> RemoteConfigStore {
        RemoteConfigStore(
            directory: directory, session: session,
            endpoint: URL(string: "https://example.test/config")!, defaults: defaults)
    }

    private let fetched = Data(#"{"schema":1,"copy":{"startTodayCTA":{"zh":"拍点什么","en":"Film it"}}}"#.utf8)

    // 拉到的新配置如果当场生效，用户正在看的界面会突然变样。
    func testAFetchedConfigWaitsForTheNextActivation() async {
        ConfigStubProtocol.response = (200, fetched)
        let store = store()

        await store.refresh()
        XCTAssertEqual(store.config, .empty)

        store.applyPending()
        XCTAssertEqual(store.config.copyText(.startTodayCTA, chinese: true), "拍点什么")
        XCTAssertEqual(RemoteConfigSnapshot.current.copyText(.startTodayCTA, chinese: false), "Film it")
    }

    func testTheCachedConfigIsUsedOnTheNextLaunch() async {
        ConfigStubProtocol.response = (200, fetched)
        await store().refresh()
        ConfigStubProtocol.response = nil

        XCTAssertEqual(store().config.copyText(.startTodayCTA, chinese: false), "Film it")
    }

    func testAFailedOrGarbledFetchKeepsWhatTheAppHas() async {
        for response in [(500, fetched), (200, Data("not json".utf8)), (200, Data(#"{"schema":2}"#.utf8))] {
            ConfigStubProtocol.response = response
            let store = store()
            await store.refresh()
            store.applyPending()
            XCTAssertEqual(store.config, .empty, "\(response.0)")
        }
    }

    func testADismissedBannerStaysDismissedAcrossLaunches() {
        store().dismissBanner("ny")
        XCTAssertEqual(store().dismissedBanners, ["ny"])
    }
}

final class RemoteMusicLibraryTests: XCTestCase {
    // 下载到一半的文件不能进曲库，否则配乐时会读到坏文件。
    func testOnlyTracksWithTheExpectedSizeAreReady() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: directory) }
        let whole = RemoteConfig.Track(
            id: "snow", path: "music/snow.m4a", bytes: 4, moods: ["calm"], name: .init(zh: "雪", en: "Snow"))
        var partial = whole
        partial.id = "rain2"
        try Data([1, 2, 3, 4]).write(to: RemoteMusicLibrary.file(for: whole, in: directory))
        try Data([1, 2]).write(to: RemoteMusicLibrary.file(for: partial, in: directory))
        var config = RemoteConfig.empty
        config.tracks = [whole, partial]

        let ready = RemoteMusicLibrary.readyTracks(config, version: AppVersion("1.6.1"), in: directory)

        XCTAssertEqual(ready.map(\.id), ["snow"])
    }
}

private final class ConfigStubProtocol: URLProtocol {
    nonisolated(unsafe) static var response: (Int, Data)?

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let (status, data) = Self.response, let url = request.url,
            let http = HTTPURLResponse(url: url, statusCode: status, httpVersion: nil, headerFields: ["etag": "\"t\""])
        else {
            client?.urlProtocol(self, didFailWithError: URLError(.notConnectedToInternet))
            return
        }
        client?.urlProtocol(self, didReceive: http, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: data)
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}
}
