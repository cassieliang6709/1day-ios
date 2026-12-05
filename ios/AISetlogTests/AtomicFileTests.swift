import XCTest

@testable import AISetlog

@MainActor
final class AtomicFileTests: XCTestCase {
    private var directory: URL!

    override func setUp() async throws {
        directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
    }

    override func tearDown() async throws {
        try? FileManager.default.removeItem(at: directory)
    }

    private func file(_ name: String, _ text: String) throws -> URL {
        let url = directory.appendingPathComponent(name)
        try Data(text.utf8).write(to: url)
        return url
    }

    private func text(at url: URL) throws -> String {
        String(decoding: try Data(contentsOf: url), as: UTF8.self)
    }

    func testFailedCopyKeepsTheOldFile() throws {
        let destination = try file("day1.mov", "old")
        let missing = directory.appendingPathComponent("missing.mov")

        XCTAssertThrowsError(try AtomicFile.install(copyOf: missing, at: destination))

        XCTAssertEqual(try text(at: destination), "old")
    }

    func testReplacesAnExistingFile() throws {
        let destination = try file("day1.mov", "old")
        let source = try file("take.mov", "new")

        try AtomicFile.install(copyOf: source, at: destination)

        XCTAssertEqual(try text(at: destination), "new")
        XCTAssertTrue(FileManager.default.fileExists(atPath: source.path))
    }

    func testRemovesTheOtherExtensionOnlyAfterSuccess() throws {
        let stale = try file("day1.mp4", "old mp4")
        let destination = directory.appendingPathComponent("day1.mov")
        let source = try file("take.mov", "new")

        try AtomicFile.install(copyOf: source, at: destination, removingAfterSuccess: [stale, destination])

        XCTAssertEqual(try text(at: destination), "new")
        XCTAssertFalse(FileManager.default.fileExists(atPath: stale.path))
    }

    func testLeavesNoStagingFilesBehind() throws {
        let destination = directory.appendingPathComponent("day1.mov")
        let source = try file("take.mov", "new")

        try AtomicFile.install(copyOf: source, at: destination)

        let leftovers = try FileManager.default.contentsOfDirectory(atPath: directory.path)
            .filter { $0.hasPrefix(".staging-") }
        XCTAssertEqual(leftovers, [])
    }
}
