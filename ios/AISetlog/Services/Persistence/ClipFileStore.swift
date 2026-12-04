import Foundation

protocol ClipFileStore {
    @discardableResult
    func storeClip(from tempURL: URL, day: Int, challengeID: UUID) -> String?
    @discardableResult
    func storeExtraTake(from tempURL: URL, day: Int, takeID: UUID, challengeID: UUID) -> String?
    func clipURL(fileName: String, challengeID: UUID) -> URL
    func deleteClips(challengeID: UUID)
    func remoteCacheDir(roomCode: String) -> URL
    func deleteRemoteCache(roomCode: String)
    func migrateLegacyClips(_ fileNames: [String], into challengeID: UUID)
}

extension ClipFileStore {
    func storeExtraTake(from tempURL: URL, day: Int, takeID: UUID, challengeID: UUID) -> String? {
        nil
    }
}

final class DiskClipFileStore: ClipFileStore {
    private var clipsRoot: URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("clips", isDirectory: true)
    }

    private func clipsDirectory(for id: UUID) -> URL {
        clipsRoot.appendingPathComponent(id.uuidString, isDirectory: true)
    }

    @discardableResult
    func storeClip(from tempURL: URL, day: Int, challengeID: UUID) -> String? {
        install(tempURL, as: "day\(day)", in: clipsDirectory(for: challengeID))
    }

    @discardableResult
    func storeExtraTake(from tempURL: URL, day: Int, takeID: UUID, challengeID: UUID) -> String? {
        install(tempURL, as: "day\(day)_\(takeID.uuidString)", in: clipsDirectory(for: challengeID))
    }

    // The old take stays on disk until the new one is in place, so a failed copy never empties the day.
    private func install(_ tempURL: URL, as baseName: String, in directory: URL) -> String? {
        let destination = directory.appendingPathComponent("\(baseName).\(tempURL.pathExtension)")
        let otherExtensions = ["mov", "mp4"].map { directory.appendingPathComponent("\(baseName).\($0)") }
        do {
            try AtomicFile.install(copyOf: tempURL, at: destination, removingAfterSuccess: otherExtensions)
            return destination.lastPathComponent
        } catch {
            return nil
        }
    }

    func clipURL(fileName: String, challengeID: UUID) -> URL {
        clipsDirectory(for: challengeID).appendingPathComponent(fileName)
    }

    func deleteClips(challengeID: UUID) {
        let directory = clipsDirectory(for: challengeID)
        try? FileManager.default.removeItem(at: directory)
        ClipThumbnailCache.shared.removeImages(in: directory)
    }

    func remoteCacheDir(roomCode: String) -> URL {
        clipsRoot.appendingPathComponent("room_\(roomCode)", isDirectory: true)
    }

    func deleteRemoteCache(roomCode: String) {
        try? FileManager.default.removeItem(at: remoteCacheDir(roomCode: roomCode))
    }

    func migrateLegacyClips(_ fileNames: [String], into challengeID: UUID) {
        let newDir = clipsDirectory(for: challengeID)
        try? FileManager.default.createDirectory(at: newDir, withIntermediateDirectories: true)
        for name in fileNames {
            let oldURL = clipsRoot.appendingPathComponent(name)
            try? FileManager.default.moveItem(
                at: oldURL, to: newDir.appendingPathComponent(name))
        }
    }
}
