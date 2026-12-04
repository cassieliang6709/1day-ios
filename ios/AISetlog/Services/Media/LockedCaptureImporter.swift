import AVFoundation
import LockedCameraCapture

enum LockedCaptureImporter {
    @MainActor private static var receiving: Set<URL> = []

    @MainActor
    static func importDirectory(
        _ directory: URL, into drafts: ClipDraftStore, receipts: UserDefaults = .standard
    ) async throws {
        let files = try FileManager.default.contentsOfDirectory(
            at: directory, includingPropertiesForKeys: [.isRegularFileKey, .isSymbolicLinkKey])
        var imported = Set(receipts.stringArray(forKey: "capture.importedIDs.v1") ?? [])
        // A file that fails here may still be mid-write, so it is left in place and the import throws at the end
        // (keeping the session content for a retry) — but it no longer blocks the good clips behind it.
        var firstFailure: Error?
        var manifests: [LockedCaptureManifest] = []
        for file in files where file.pathExtension == "json" {
            try Task.checkCancellation()
            do {
                manifests.append(try readManifest(file))
            } catch {
                firstFailure = firstFailure ?? error
            }
        }
        for movie in files where movie.pathExtension == "mov" {
            guard let id = UUID(uuidString: movie.deletingPathExtension().lastPathComponent),
                !manifests.contains(where: { $0.id == id }), !imported.contains(id.uuidString)
            else { continue }
            do {
                manifests.append(try await recoverManifest(id: id, movie: movie))
            } catch {
                firstFailure = firstFailure ?? error
            }
        }
        for manifest in manifests {
            try Task.checkCancellation()
            if imported.contains(manifest.id.uuidString) { continue }
            let movie = directory.appendingPathComponent(manifest.movieName)
            do {
                try await validate(movie)
                try Task.checkCancellation()
                try drafts.keep(
                    tempURL: movie, orientation: manifest.landscape ? .landscape : .portrait,
                    recordedAt: manifest.recordedAt, id: manifest.id)
            } catch is CancellationError {
                throw CancellationError()
            } catch {
                firstFailure = firstFailure ?? error
                continue
            }
            imported.insert(manifest.id.uuidString)
            receipts.set(imported.sorted(), forKey: "capture.importedIDs.v1")
        }
        if let firstFailure { throw firstFailure }
    }

    private static func requireRegularFile(_ url: URL) throws {
        let values = try url.resourceValues(forKeys: [.isRegularFileKey, .isSymbolicLinkKey])
        guard values.isRegularFile == true, values.isSymbolicLink != true else {
            throw CocoaError(.fileReadCorruptFile)
        }
    }

    private static func readManifest(_ file: URL) throws -> LockedCaptureManifest {
        try requireRegularFile(file)
        let manifest = try JSONDecoder().decode(LockedCaptureManifest.self, from: Data(contentsOf: file))
        guard file.lastPathComponent == manifest.manifestName else {
            throw CocoaError(.fileReadCorruptFile)
        }
        return manifest
    }

    private static func recoverManifest(id: UUID, movie: URL) async throws -> LockedCaptureManifest {
        try requireRegularFile(movie)
        let modified = try movie.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate
        guard let track = try await AVURLAsset(url: movie).loadTracks(withMediaType: .video).first else {
            throw CocoaError(.fileReadCorruptFile)
        }
        let size = try await track.load(.naturalSize)
        let transform = try await track.load(.preferredTransform)
        let oriented = size.applying(transform)
        return LockedCaptureManifest(
            id: id, recordedAt: modified ?? .now, landscape: abs(oriented.width) > abs(oriented.height))
    }

    private static func validate(_ movie: URL) async throws {
        try requireRegularFile(movie)
        let asset = AVURLAsset(url: movie)
        let tracks = try await asset.loadTracks(withMediaType: .video)
        let duration = try await asset.load(.duration).seconds
        guard !tracks.isEmpty, duration.isFinite, duration > 0, duration <= 2.5 else {
            throw CocoaError(.fileReadCorruptFile)
        }
    }

    @available(iOS 18.0, *)
    @MainActor
    static func receive(_ directory: URL, into drafts: ClipDraftStore) async throws {
        guard receiving.insert(directory).inserted else { return }
        defer { receiving.remove(directory) }
        try await importDirectory(directory, into: drafts)
        try await LockedCameraCaptureManager.shared.invalidateSessionContent(at: directory)
    }
}
