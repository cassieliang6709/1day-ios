import XCTest
@testable import AISetlog

@MainActor
final class MediaDirectDownloadTests: XCTestCase {
    private var session: URLSession!
    private var directory: URL!

    override func setUp() async throws {
        try await super.setUp()
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MediaStubProtocol.self]
        session = URLSession(configuration: config)
        directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
    }

    override func tearDown() async throws {
        MediaStubProtocol.reset()
        try? FileManager.default.removeItem(at: directory)
        session.invalidateAndCancel()
        session = nil
        try await super.tearDown()
    }

    private func makeAPI(mediaBaseURL: URL?) throws -> OneDayAPI {
        OneDayAPI(
            baseURL: try XCTUnwrap(URL(string: "https://auth.example.test")),
            session: session,
            fixedSession: .init(token: "secret-jwt", userId: "apple:me", expiresAt: .distantFuture),
            mediaBaseURL: mediaBaseURL)
    }

    func testDirectMediaURLConstructsCustomDomainPath() throws {
        let api = try makeAPI(mediaBaseURL: URL(string: "https://media.liangyue.site/"))
        let url = api.directMediaURL(for: "u/0123456789abcdef/clip-id.mp4")
        XCTAssertEqual(url?.absoluteString, "https://media.liangyue.site/u/0123456789abcdef/clip-id.mp4")

        let disabled = try makeAPI(mediaBaseURL: nil)
        XCTAssertNil(disabled.directMediaURL(for: "u/0123456789abcdef/clip-id.mp4"))
    }

    func testDirectDownloadSucceedsWithoutSendingAuthorizationHeader() async throws {
        let api = try makeAPI(mediaBaseURL: URL(string: "https://media.example.test"))
        let destination = directory.appendingPathComponent("video.mp4")
        MediaStubProtocol.handler = { _ in
            .response(status: 200, data: Data([1, 2, 3, 4]))
        }

        try await api.download(key: "u/0123456789abcdef/abc.mp4", to: destination)

        XCTAssertEqual(try Data(contentsOf: destination), Data([1, 2, 3, 4]))
        XCTAssertEqual(
            MediaStubProtocol.seenURLs,
            ["https://media.example.test/u/0123456789abcdef/abc.mp4"])
        XCTAssertEqual(MediaStubProtocol.seenAuthorizations, [nil])
    }

    func testDirectDNSFailureFallsBackToAuthenticatedWorkerProxy() async throws {
        let api = try makeAPI(mediaBaseURL: URL(string: "https://media.example.test"))
        let destination = directory.appendingPathComponent("video.mp4")
        MediaStubProtocol.handler = { request in
            if request.url?.host == "media.example.test" {
                return .failure(URLError(.cannotFindHost))
            }
            return .response(status: 200, data: Data([5, 6, 7]))
        }

        try await api.download(key: "u/0123456789abcdef/abc.mp4", to: destination)

        XCTAssertEqual(try Data(contentsOf: destination), Data([5, 6, 7]))
        XCTAssertEqual(
            MediaStubProtocol.seenURLs,
            [
                "https://media.example.test/u/0123456789abcdef/abc.mp4",
                "https://auth.example.test/media/u/0123456789abcdef/abc.mp4",
            ])
        XCTAssertEqual(MediaStubProtocol.seenAuthorizations, [nil, "Bearer secret-jwt"])
    }

    func testDirect404FallsBackToAuthenticatedWorkerProxy() async throws {
        let api = try makeAPI(mediaBaseURL: URL(string: "https://media.example.test"))
        let destination = directory.appendingPathComponent("avatar.png")
        MediaStubProtocol.handler = { request in
            if request.url?.host == "media.example.test" {
                return .response(status: 404, data: Data())
            }
            return .response(status: 200, data: Data([9, 9]))
        }

        try await api.download(key: "u/0123456789abcdef/avatar.png", to: destination)

        XCTAssertEqual(try Data(contentsOf: destination), Data([9, 9]))
        XCTAssertEqual(MediaStubProtocol.seenURLs.count, 2)
        XCTAssertEqual(MediaStubProtocol.seenAuthorizations, [nil, "Bearer secret-jwt"])
    }
}

private final class MediaStubProtocol: URLProtocol {
    enum Outcome: Sendable {
        case response(status: Int, data: Data)
        case failure(Error)
    }

    nonisolated(unsafe) static var handler: (@Sendable (URLRequest) -> Outcome)?
    nonisolated(unsafe) static var seenURLs: [String] = []
    nonisolated(unsafe) static var seenAuthorizations: [String?] = []

    static func reset() {
        handler = nil
        seenURLs = []
        seenAuthorizations = []
    }

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        if let url = request.url?.absoluteString { Self.seenURLs.append(url) }
        Self.seenAuthorizations.append(request.value(forHTTPHeaderField: "authorization"))
        guard let handler = Self.handler else {
            client?.urlProtocol(self, didFailWithError: URLError(.unknown))
            return
        }
        switch handler(request) {
        case .failure(let error):
            client?.urlProtocol(self, didFailWithError: error)
        case .response(let status, let data):
            guard let url = request.url,
                let response = HTTPURLResponse(
                    url: url, statusCode: status, httpVersion: nil, headerFields: nil)
            else {
                client?.urlProtocol(self, didFailWithError: URLError(.badServerResponse))
                return
            }
            client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
            client?.urlProtocol(self, didLoad: data)
            client?.urlProtocolDidFinishLoading(self)
        }
    }

    override func stopLoading() {}
}
