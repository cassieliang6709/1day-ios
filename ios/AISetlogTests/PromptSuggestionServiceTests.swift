import XCTest
@testable import AISetlog

@MainActor
final class PromptSuggestionServiceTests: XCTestCase {
    private var session: URLSession!

    override func setUp() async throws {
        try await super.setUp()
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        session = URLSession(configuration: config)
    }

    override func tearDown() async throws {
        StubURLProtocol.reset()
        session = nil
        try await super.tearDown()
    }

    private func service(
        token: String? = "initial-jwt",
        refreshedToken: String? = nil
    ) -> RemotePromptSuggestionService {
        RemotePromptSuggestionService(
            session: session,
            // 测试用固定字面量地址，解析不会失败。
            // swift-format-ignore: NeverForceUnwrap
            endpoint: URL(string: "https://example.test/api/suggest-prompts")!,
            deviceID: "test-device",
            sessionToken: { token },
            refreshSessionToken: { refreshedToken })
    }

    func testAWellFormedResponseParsesIntoPrompts() throws {
        let data = Data(#"{"prompts":["出门前","第一个箱子","新家的灯"]}"#.utf8)

        let prompts = try RemotePromptSuggestionService.prompts(from: data, wanted: 7)

        XCTAssertEqual(prompts, ["出门前", "第一个箱子", "新家的灯"])
    }

    func testMalformedJSONThrowsRatherThanCrashing() {
        for body in ["not json at all", "{}", #"{"prompts":"一个箱子"}"#, ""] {
            XCTAssertThrowsError(
                try RemotePromptSuggestionService.prompts(from: Data(body.utf8), wanted: 7),
                body)
        }
    }

    func testTooFewPromptsCountsAsMalformed() {
        let data = Data(#"{"prompts":["就一个"]}"#.utf8)

        XCTAssertThrowsError(
            try RemotePromptSuggestionService.prompts(from: data, wanted: 7)
        ) { error in
            XCTAssertEqual(error as? PromptSuggestionError, .malformed)
        }
    }

    func testBlankAndPaddedPromptsAreCleanedUp() throws {
        let data = Data(#"{"prompts":["  出门前 ","","   ","第一个箱子"]}"#.utf8)

        let prompts = try RemotePromptSuggestionService.prompts(from: data, wanted: 7)

        XCTAssertEqual(prompts, ["出门前", "第一个箱子"])
    }

    func testMorePromptsThanAskedForAreTrimmed() throws {
        let data = Data(#"{"prompts":["一","二","三","四","五"]}"#.utf8)

        let prompts = try RemotePromptSuggestionService.prompts(from: data, wanted: 3)

        XCTAssertEqual(prompts, ["一", "二", "三"])
    }

    func testASuccessfulCallReturnsPrompts() async throws {
        StubURLProtocol.respond(status: 200, body: #"{"prompts":["出门前","第一个箱子"]}"#)

        let prompts = try await service().suggest(
            intent: "今天要搬家", count: 7, language: .chinese)

        XCTAssertEqual(prompts, ["出门前", "第一个箱子"])
    }

    func testTheSentenceAndLanguageActuallyReachTheServer() async throws {
        StubURLProtocol.respond(status: 200, body: #"{"prompts":["a","b"]}"#)

        _ = try await service().suggest(intent: "今天要搬家", count: 5, language: .english)

        let body = try XCTUnwrap(StubURLProtocol.lastBody)
        let sent = try XCTUnwrap(
            JSONSerialization.jsonObject(with: body) as? [String: Any])
        XCTAssertEqual(sent["intent"] as? String, "今天要搬家")
        XCTAssertEqual(sent["count"] as? Int, 5)
        XCTAssertEqual(sent["language"] as? String, "en")
        XCTAssertEqual(sent["device"] as? String, "test-device")
    }

    func testATransportFailureIsJustUnavailable() async {
        StubURLProtocol.fail(with: URLError(.notConnectedToInternet))

        await assertThrows(.unavailable) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
    }

    func testATimeoutIsTreatedAsAFailureRatherThanHanging() async {
        StubURLProtocol.fail(with: URLError(.timedOut))

        await assertThrows(.unavailable) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
    }

    func testRateLimitingIsDistinguishableFromEverythingElse() async {
        StubURLProtocol.respond(status: 429, body: #"{"error":"rate_limited"}"#)

        await assertThrows(.rateLimited) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
    }

    func testAServerErrorIsUnavailable() async {
        StubURLProtocol.respond(status: 502, body: #"{"error":"unavailable"}"#)

        await assertThrows(.unavailable) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
    }

    func testAGoodStatusWithABadBodyIsMalformed() async {
        StubURLProtocol.respond(status: 200, body: "<html>gateway</html>")

        await assertThrows(.malformed) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
    }

    func testATransientFailureIsRetriedOnce() async throws {
        StubURLProtocol.respond(status: 200, body: #"{"prompts":["出门前","第一个箱子"]}"#)
        StubURLProtocol.failuresBeforeSuccess = 1

        let prompts = try await service().suggest(
            intent: "今天要搬家", count: 7, language: .chinese)

        XCTAssertEqual(prompts, ["出门前", "第一个箱子"])
        XCTAssertEqual(StubURLProtocol.requestCount, 2)
    }

    func testItGivesUpAfterTheRetry() async {
        StubURLProtocol.fail(with: URLError(.timedOut))

        await assertThrows(.unavailable) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
        XCTAssertEqual(StubURLProtocol.requestCount, RemotePromptSuggestionService.attempts)
    }

    func testARateLimitIsNotRetried() async {
        StubURLProtocol.respond(status: 429, body: #"{"error":"rate_limited"}"#)

        await assertThrows(.rateLimited) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
        XCTAssertEqual(StubURLProtocol.requestCount, 1)
    }

    func testAMalformedAnswerIsNotRetried() async {
        StubURLProtocol.respond(status: 200, body: "<html>gateway</html>")

        await assertThrows(.malformed) {
            try await self.service().suggest(intent: "今天要搬家", count: 7, language: .chinese)
        }
        XCTAssertEqual(StubURLProtocol.requestCount, 1)
    }

    func testWarmUpIsAHeadThatNeverThrows() async {
        StubURLProtocol.fail(with: URLError(.notConnectedToInternet))

        await service().warmUp()

        XCTAssertEqual(StubURLProtocol.lastMethod, "HEAD")
        XCTAssertNil(StubURLProtocol.lastBody)
    }

    func testTheInstallIDIsMintedOnceAndKept() throws {
        let defaults = try XCTUnwrap(UserDefaults(suiteName: "install-id-tests"))
        defaults.removePersistentDomain(forName: "install-id-tests")

        let first = DeviceIdentity.installID(in: defaults)
        let second = DeviceIdentity.installID(in: defaults)

        XCTAssertFalse(first.isEmpty)
        XCTAssertEqual(first, second)
        defaults.removePersistentDomain(forName: "install-id-tests")
    }

    func testBearerTokenIsAttachedWhenSignedInAndOmittedWhenSignedOut() async throws {
        StubURLProtocol.respond(status: 200, body: #"{"prompts":["出门前","第一个箱子"]}"#)

        _ = try await service(token: "abc-token").suggest(
            intent: "今天要搬家", count: 5, language: .chinese)
        XCTAssertEqual(StubURLProtocol.seenAuthorizations, ["Bearer abc-token"])

        StubURLProtocol.respond(status: 200, body: #"{"prompts":["出门前","第一个箱子"]}"#)
        _ = try await service(token: nil).suggest(
            intent: "今天要搬家", count: 5, language: .chinese)
        XCTAssertEqual(StubURLProtocol.seenAuthorizations, [nil])
    }

    func test401RefreshesSessionTokenOnceAndSucceeds() async throws {
        StubURLProtocol.respond(status: 200, body: #"{"prompts":["出门前","第一个箱子"]}"#)
        StubURLProtocol.statusSequence = [401, 200]

        let prompts = try await service(token: "stale-jwt", refreshedToken: "fresh-jwt").suggest(
            intent: "今天要搬家", count: 5, language: .chinese)

        XCTAssertEqual(prompts, ["出门前", "第一个箱子"])
        XCTAssertEqual(StubURLProtocol.seenAuthorizations, ["Bearer stale-jwt", "Bearer fresh-jwt"])
        XCTAssertEqual(StubURLProtocol.requestCount, 2)
    }

    func test401WhenSignedOutThrowsUnauthorizedWithoutRetrying() async {
        StubURLProtocol.respond(status: 401, body: #"{"error":"unauthorized"}"#)

        await assertThrows(.unauthorized) {
            try await self.service(token: nil, refreshedToken: nil).suggest(
                intent: "今天要搬家", count: 5, language: .chinese)
        }
        XCTAssertEqual(StubURLProtocol.requestCount, 1)
    }

    private func assertThrows(
        _ expected: PromptSuggestionError,
        file: StaticString = #filePath,
        line: UInt = #line,
        _ body: () async throws -> [String]
    ) async {
        do {
            _ = try await body()
            XCTFail("expected \(expected)", file: file, line: line)
        } catch {
            XCTAssertEqual(error as? PromptSuggestionError, expected, file: file, line: line)
        }
    }
}

private final class StubURLProtocol: URLProtocol {
    nonisolated(unsafe) static var status = 200
    nonisolated(unsafe) static var body = Data()
    nonisolated(unsafe) static var error: Error?
    nonisolated(unsafe) static var lastBody: Data?
    nonisolated(unsafe) static var lastMethod: String?
    nonisolated(unsafe) static var requestCount = 0
    nonisolated(unsafe) static var failuresBeforeSuccess = 0
    nonisolated(unsafe) static var statusSequence: [Int] = []
    nonisolated(unsafe) static var seenAuthorizations: [String?] = []

    static func respond(status: Int, body: String) {
        reset()
        self.status = status
        self.body = Data(body.utf8)
    }

    static func fail(with error: Error) {
        reset()
        self.error = error
    }

    static func reset() {
        status = 200
        body = Data()
        error = nil
        lastBody = nil
        lastMethod = nil
        requestCount = 0
        failuresBeforeSuccess = 0
        statusSequence = []
        seenAuthorizations = []
    }

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        Self.lastBody = request.httpBody ?? request.httpBodyStream.map(Self.drain)
        Self.lastMethod = request.httpMethod
        Self.seenAuthorizations.append(request.value(forHTTPHeaderField: "authorization"))
        Self.requestCount += 1

        if Self.requestCount <= Self.failuresBeforeSuccess {
            client?.urlProtocol(self, didFailWithError: URLError(.timedOut))
            return
        }
        if let error = Self.error {
            client?.urlProtocol(self, didFailWithError: error)
            return
        }
        let code = Self.statusSequence.isEmpty ? Self.status : Self.statusSequence.removeFirst()
        let response = HTTPURLResponse(
            url: request.url!, statusCode: code,
            httpVersion: nil, headerFields: nil)!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: Self.body)
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}

    private static func drain(_ stream: InputStream) -> Data {
        stream.open()
        defer { stream.close() }
        var data = Data()
        var buffer = [UInt8](repeating: 0, count: 4096)
        while stream.hasBytesAvailable {
            let read = stream.read(&buffer, maxLength: buffer.count)
            if read <= 0 { break }
            data.append(buffer, count: read)
        }
        return data
    }
}
