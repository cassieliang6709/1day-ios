import Foundation

enum AtomicFile {
    static func install(copyOf source: URL, at destination: URL, removingAfterSuccess stale: [URL] = []) throws {
        let fileManager = FileManager.default
        let directory = destination.deletingLastPathComponent()
        try fileManager.createDirectory(at: directory, withIntermediateDirectories: true)
        let staging = directory.appendingPathComponent(".staging-\(UUID().uuidString).\(destination.pathExtension)")
        try fileManager.copyItem(at: source, to: staging)
        do {
            if fileManager.fileExists(atPath: destination.path) {
                _ = try fileManager.replaceItemAt(destination, withItemAt: staging)
            } else {
                try fileManager.moveItem(at: staging, to: destination)
            }
        } catch {
            try? fileManager.removeItem(at: staging)
            throw error
        }
        for url in stale where url.standardizedFileURL != destination.standardizedFileURL {
            try? fileManager.removeItem(at: url)
        }
    }
}
