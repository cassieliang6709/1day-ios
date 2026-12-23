import Foundation

// 远程配乐只在下载完、大小核对无误之后才进曲库，「换一首」时不会等网络。
enum RemoteMusicLibrary {
    static var directory: URL {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("RemoteMusic", isDirectory: true)
    }

    static func file(for track: RemoteConfig.Track, in directory: URL = directory) -> URL {
        directory.appendingPathComponent("\(track.id).m4a")
    }

    static func isReady(_ track: RemoteConfig.Track, in directory: URL = directory) -> Bool {
        let size = (try? file(for: track, in: directory).resourceValues(forKeys: [.fileSizeKey]))?.fileSize
        return size == track.bytes
    }

    static func readyTracks(
        _ config: RemoteConfig = RemoteConfigSnapshot.current,
        version: AppVersion? = .installed,
        in directory: URL = directory
    ) -> [RemoteConfig.Track] {
        config.tracks(version: version).filter { isReady($0, in: directory) }
    }

    static func sync(
        _ config: RemoteConfig,
        version: AppVersion? = .installed,
        session: URLSession = .shared,
        in directory: URL = directory,
        url: (String) -> URL = RemoteConfigStore.assetURL
    ) async {
        let wanted = config.tracks(version: version)
        let fileManager = FileManager.default
        try? fileManager.createDirectory(at: directory, withIntermediateDirectories: true)
        let keep = Set(wanted.map { file(for: $0, in: directory).lastPathComponent })
        for stale in (try? fileManager.contentsOfDirectory(atPath: directory.path)) ?? [] where !keep.contains(stale) {
            try? fileManager.removeItem(at: directory.appendingPathComponent(stale))
        }
        for track in wanted where !isReady(track, in: directory) {
            guard let (download, response) = try? await session.download(from: url(track.path)),
                (response as? HTTPURLResponse)?.statusCode == 200
            else { continue }
            defer { try? fileManager.removeItem(at: download) }
            let size = (try? download.resourceValues(forKeys: [.fileSizeKey]))?.fileSize
            guard size == track.bytes else {
                Log.media.info("remote music: \(track.id, privacy: .public) size mismatch")
                continue
            }
            try? AtomicFile.install(copyOf: download, at: file(for: track, in: directory))
        }
    }
}
