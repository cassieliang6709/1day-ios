import XCTest
@testable import AISetlog

@MainActor
final class FeedbackDiagnosticsTests: XCTestCase {
    private var sampleDiagnostics: FeedbackDiagnostics {
        FeedbackDiagnostics(
            appVersion: "1.6.1",
            buildNumber: "40",
            iosVersion: "18.2",
            deviceModel: "iPhone16,1",
            notificationStatus: .authorized,
            hasAPNsToken: true,
            accountMode: .signedIn(provider: "Google"),
            localeIdentifier: "zh_CN",
            timeZoneIdentifier: "Asia/Shanghai")
    }

    func testTokenPresenceNeverLeaksRawAPNsToken() {
        let secretToken = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"
        XCTAssertTrue(FeedbackDiagnostics.hasNonEmptyToken(secretToken))
        XCTAssertFalse(FeedbackDiagnostics.hasNonEmptyToken(nil))
        XCTAssertFalse(FeedbackDiagnostics.hasNonEmptyToken("   "))

        let diagnostics = FeedbackDiagnostics(
            appVersion: "1.6.1",
            buildNumber: "40",
            iosVersion: "18.2",
            deviceModel: "iPhone16,1",
            notificationStatus: .authorized,
            hasAPNsToken: FeedbackDiagnostics.hasNonEmptyToken(secretToken),
            accountMode: .signedIn(provider: "Apple"),
            localeIdentifier: "en_US",
            timeZoneIdentifier: "America/Los_Angeles")

        let formattedEN = diagnostics.formatted(chinese: false)
        let formattedZH = diagnostics.formatted(chinese: true)
        XCTAssertFalse(formattedEN.contains(secretToken))
        XCTAssertFalse(formattedZH.contains(secretToken))
        XCTAssertTrue(formattedEN.contains("Local APNs Token: Yes"))
        XCTAssertTrue(formattedZH.contains("本地 APNs 令牌: 有"))
    }

    func testAbsentAPNsTokenAndLocalModeFormatting() {
        let diagnostics = FeedbackDiagnostics(
            appVersion: "1.6.1",
            buildNumber: "40",
            iosVersion: "17.6",
            deviceModel: "iPhone15,2",
            notificationStatus: .denied,
            hasAPNsToken: false,
            accountMode: .localOnly,
            localeIdentifier: "en_US",
            timeZoneIdentifier: "UTC")

        let formattedEN = diagnostics.formatted(chinese: false)
        XCTAssertTrue(formattedEN.contains("Local APNs Token: No"))
        XCTAssertTrue(formattedEN.contains("Mode: Local-only"))
        XCTAssertTrue(formattedEN.contains("Notifications: Denied"))

        let formattedZH = diagnostics.formatted(chinese: true)
        XCTAssertTrue(formattedZH.contains("本地 APNs 令牌: 无"))
        XCTAssertTrue(formattedZH.contains("使用模式: 仅本地模式"))
        XCTAssertTrue(formattedZH.contains("通知权限: 已拒绝"))
    }

    func testMailtoURLIncludesDiagnosticsWhenAttached() {
        let url = FeedbackDiagnostics.mailtoURL(
            category: .bug,
            message: "Camera freezes on flip",
            diagnostics: sampleDiagnostics,
            appVersion: "1.6.1",
            buildNumber: "40",
            chinese: false)

        let unwrapped = try? XCTUnwrap(url)
        XCTAssertNotNil(unwrapped)
        let components = unwrapped.flatMap { URLComponents(url: $0, resolvingAgainstBaseURL: false) }
        XCTAssertEqual(components?.scheme, "mailto")
        XCTAssertEqual(components?.path, FeedbackDiagnostics.recipientEmail)

        let subject = components?.queryItems?.first(where: { $0.name == "subject" })?.value
        let body = components?.queryItems?.first(where: { $0.name == "body" })?.value
        XCTAssertEqual(subject, "[1Day 1.6.1 (40)] Bug")
        XCTAssertTrue(body?.contains("Camera freezes on flip") == true)
        XCTAssertTrue(body?.contains("--- Diagnostics ---") == true)
        XCTAssertTrue(body?.contains("iPhone16,1") == true)
        XCTAssertTrue(body?.contains("Signed in (Google)") == true)
    }

    func testMailtoURLExcludesDiagnosticsWhenToggleOff() {
        let url = FeedbackDiagnostics.mailtoURL(
            category: .idea,
            message: "Add dark sepia filter",
            diagnostics: nil,
            appVersion: "1.6.1",
            buildNumber: "40",
            chinese: false)

        let components = url.flatMap { URLComponents(url: $0, resolvingAgainstBaseURL: false) }
        let subject = components?.queryItems?.first(where: { $0.name == "subject" })?.value
        let body = components?.queryItems?.first(where: { $0.name == "body" })?.value
        XCTAssertEqual(subject, "[1Day 1.6.1 (40)] Idea")
        XCTAssertEqual(body, "Add dark sepia filter")
        XCTAssertFalse(body?.contains("Diagnostics") == true)
        XCTAssertFalse(body?.contains("iPhone") == true)
    }

    func testAccountProviderDistinguishesGoogleAndApple() {
        let googleAccount = AccountStore.Account(id: "google:1234567890", displayName: "Cassie")
        let appleAccount = AccountStore.Account(id: "001234.abcdef123456.0123", displayName: "Cassie")
        XCTAssertEqual(googleAccount.provider, .google)
        XCTAssertEqual(appleAccount.provider, .apple)
    }
}
