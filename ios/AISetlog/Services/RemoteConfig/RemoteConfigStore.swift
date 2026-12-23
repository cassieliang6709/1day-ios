import Foundation
import Observation

// 文案和接口超时在非主线程也要读，所以生效中的那份另存一个加锁副本。
enum RemoteConfigSnapshot {
    private static let lock = NSLock()
    nonisolated(unsafe) private static var value = RemoteConfig.empty

    static var current: RemoteConfig { lock.withLock { value } }

    static func set(_ config: RemoteConfig) { lock.withLock { value = config } }
}

@MainActor
@Observable
final class RemoteConfigStore {
    static let shared = RemoteConfigStore()

    static let fetchTimeout: TimeInterval = 3
    private static let dismissedKey = "remoteConfig.dismissedBanners"
    private static let recommendedSeenKey = "remoteConfig.recommendedSeen"

    private(set) var config: RemoteConfig
    private(set) var dismissedBanners: Set<String>
    private var pending: RemoteConfig?

    @ObservationIgnored private let directory: URL
    @ObservationIgnored private let session: URLSession
    @ObservationIgnored private let endpoint: URL
    @ObservationIgnored private let defaults: UserDefaults
    @ObservationIgnored private var refreshing = false

    init(
        directory: URL = RemoteConfigStore.defaultDirectory,
        session: URLSession = .shared,
        endpoint: URL = RemoteConfigStore.defaultEndpoint,
        defaults: UserDefaults = .standard
    ) {
        self.directory = directory
        self.session = session
        self.endpoint = endpoint
        self.defaults = defaults
        let cached = (try? Data(contentsOf: directory.appendingPathComponent("config.json")))
            .flatMap { try? JSONDecoder().decode(RemoteConfig.self, from: $0) }
        config = cached ?? .empty
        dismissedBanners = Set(defaults.stringArray(forKey: Self.dismissedKey) ?? [])
        RemoteConfigSnapshot.set(config)
    }

    static var defaultDirectory: URL {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("RemoteConfig", isDirectory: true)
    }

    static var baseURL: URL {
        #if DEBUG
        if let override = UserDefaults.standard.string(forKey: "remoteConfigBaseURL"),
            let url = URL(string: override)
        {
            return url
        }
        #endif
        return AuthService.defaultBaseURL
    }

    static var defaultEndpoint: URL { baseURL.appendingPathComponent("config") }

    static func assetURL(_ path: String) -> URL {
        baseURL.appendingPathComponent("assets").appendingPathComponent(path)
    }

    // 单元测试的宿主就是 App 本身，测试时不去碰真实网络和曲库。
    static func activateUnlessTesting() async {
        guard ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] == nil else { return }
        await shared.activate()
        await RemoteMusicLibrary.sync(shared.config)
    }

    private var etagFile: URL { directory.appendingPathComponent("etag") }
    private var configFile: URL { directory.appendingPathComponent("config.json") }

    // 回到前台时先换上上次拉到的那份，再去拉新的；新的等下次回到前台才生效，用户不会看到界面中途变样。
    func activate() async {
        applyPending()
        await refresh()
    }

    func applyPending() {
        guard let pending else { return }
        self.pending = nil
        guard pending != config else { return }
        config = pending
        RemoteConfigSnapshot.set(pending)
    }

    func refresh() async {
        guard !refreshing else { return }
        refreshing = true
        defer { refreshing = false }
        var request = URLRequest(url: endpoint, timeoutInterval: Self.fetchTimeout)
        if let tag = try? String(contentsOf: etagFile, encoding: .utf8), !tag.isEmpty {
            request.setValue(tag, forHTTPHeaderField: "if-none-match")
        }
        guard let (data, response) = try? await session.data(for: request),
            let http = response as? HTTPURLResponse, http.statusCode == 200,
            let fetched = try? JSONDecoder().decode(RemoteConfig.self, from: data),
            fetched.schema == 1
        else { return }
        do {
            try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            try data.write(to: configFile, options: .atomic)
            try (http.value(forHTTPHeaderField: "etag") ?? "").write(to: etagFile, atomically: true, encoding: .utf8)
        } catch {
            Log.api.info("remote config: not cached: \(String(describing: error))")
        }
        pending = fetched
    }

    var version: AppVersion? { AppVersion.installed }

    func isEnabled(_ feature: RemoteFeature) -> Bool { config.isEnabled(feature, version: version) }

    var updateNeed: UpdateNeed { config.updateNeed(version: version) }

    func banner(on day: Date) -> RemoteConfig.Banner? {
        config.banner(version: version, day: RemoteConfig.dayString(day), dismissed: dismissedBanners)
    }

    func topics(on day: Date) -> [RemoteConfig.Topic] {
        config.topics(version: version, day: RemoteConfig.dayString(day))
    }

    func dismissBanner(_ id: String) {
        dismissedBanners.insert(id)
        defaults.set(Array(dismissedBanners).sorted(), forKey: Self.dismissedKey)
    }

    func shouldOfferRecommended(_ version: String) -> Bool {
        defaults.string(forKey: Self.recommendedSeenKey) != version
    }

    func markRecommendedSeen(_ version: String) {
        defaults.set(version, forKey: Self.recommendedSeenKey)
    }
}
