import XCTest
@testable import AISetlog

@MainActor
final class ReviewPromptGateTests: XCTestCase {
    private var utcCalendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0) ?? .current
        return calendar
    }

    private func date(year: Int, month: Int, day: Int, hour: Int = 12) -> Date {
        let components = DateComponents(year: year, month: month, day: day, hour: hour)
        // Fixed Gregorian calendar components always produce a valid date.
        // swift-format-ignore: NeverForceUnwrap
        return utcCalendar.date(from: components)!
    }

    private var threeDistinctDays: [Date] {
        [
            date(year: 2026, month: 12, day: 1),
            date(year: 2026, month: 12, day: 2),
            date(year: 2026, month: 12, day: 3),
        ]
    }

    func testBlocksWhenFewerThanThreeDistinctFilmingDays() {
        let twoDaysWithMultipleClips = [
            date(year: 2026, month: 12, day: 1, hour: 9),
            date(year: 2026, month: 12, day: 1, hour: 18),
            date(year: 2026, month: 12, day: 2, hour: 10),
            date(year: 2026, month: 12, day: 2, hour: 21),
        ]
        XCTAssertEqual(
            ReviewPromptGate.distinctFilmingDayCount(
                dates: twoDaysWithMultipleClips, calendar: utcCalendar), 2)
        XCTAssertFalse(
            ReviewPromptGate.shouldPrompt(
                moment: .vlogSaved,
                filmingDates: twoDaysWithMultipleClips,
                currentVersion: "1.6.1",
                state: ReviewPromptState(),
                now: date(year: 2026, month: 12, day: 3),
                calendar: utcCalendar))
    }

    func testAllowsWhenThreeDistinctDaysAndPositiveMoment() {
        XCTAssertTrue(
            ReviewPromptGate.shouldPrompt(
                moment: .vlogSaved,
                filmingDates: threeDistinctDays,
                currentVersion: "1.6.1",
                state: ReviewPromptState(),
                now: date(year: 2026, month: 12, day: 4),
                calendar: utcCalendar))
        XCTAssertTrue(
            ReviewPromptGate.shouldPrompt(
                moment: .friendInteractionReceived,
                filmingDates: threeDistinctDays,
                currentVersion: "1.6.1",
                state: ReviewPromptState(),
                now: date(year: 2026, month: 12, day: 4),
                calendar: utcCalendar))
    }

    func testNeverPromptsWithoutPositiveMoment() {
        XCTAssertFalse(
            ReviewPromptGate.shouldPrompt(
                moment: nil,
                filmingDates: threeDistinctDays,
                currentVersion: "1.6.1",
                state: ReviewPromptState(),
                now: date(year: 2026, month: 12, day: 4),
                calendar: utcCalendar))
    }

    func testBlocksSameMarketingVersionEvenAfterNinetyDays() {
        let state = ReviewPromptGate.recordingPrompt(
            version: "1.6.1", at: date(year: 2026, month: 1, day: 1))
        XCTAssertFalse(
            ReviewPromptGate.shouldPrompt(
                moment: .vlogSaved,
                filmingDates: threeDistinctDays,
                currentVersion: "1.6.1",
                state: state,
                now: date(year: 2026, month: 12, day: 1),
                calendar: utcCalendar))
    }

    func testBlocksNewVersionWithinNinetyDays() {
        let promptedAt = date(year: 2026, month: 9, day: 1)
        let eightyNineDaysLater = date(year: 2026, month: 11, day: 29)
        let state = ReviewPromptGate.recordingPrompt(version: "1.6.1", at: promptedAt)

        XCTAssertFalse(
            ReviewPromptGate.shouldPrompt(
                moment: .vlogSaved,
                filmingDates: threeDistinctDays,
                currentVersion: "1.7.0",
                state: state,
                now: eightyNineDaysLater,
                calendar: utcCalendar))
    }

    func testAllowsNewVersionAtOrAfterNinetyDays() {
        let promptedAt = date(year: 2026, month: 9, day: 1)
        let ninetyDaysLater = date(year: 2026, month: 11, day: 30)
        let state = ReviewPromptGate.recordingPrompt(version: "1.6.1", at: promptedAt)

        XCTAssertTrue(
            ReviewPromptGate.shouldPrompt(
                moment: .vlogSaved,
                filmingDates: threeDistinctDays,
                currentVersion: "1.7.0",
                state: state,
                now: ninetyDaysLater,
                calendar: utcCalendar))
    }

    func testFilmingDatesCollectsDraftsCardsAndExtraTakesOnlyWhenFilmed() {
        let d1 = date(year: 2026, month: 12, day: 1)
        let d2 = date(year: 2026, month: 12, day: 2)
        let d3 = date(year: 2026, month: 12, day: 3)
        let unfilmedDate = date(year: 2026, month: 12, day: 4)

        let challenge = Challenge(
            id: UUID(),
            title: "Week",
            startDate: d1,
            cards: [
                DayCard(
                    day: 1,
                    clipFileName: "day1.mov",
                    recordedAt: d1,
                    moreTakes: [ClipTake(id: UUID(), fileName: "take2.mov", recordedAt: d2, captions: [])]),
                DayCard(day: 2, clipFileName: nil, recordedAt: unfilmedDate),
            ])
        let draft = ClipDraft(fileName: "draft.mov", recordedAt: d3, orientation: .portrait)

        let dates = ReviewPromptGate.filmingDates(challenges: [challenge], drafts: [draft])
        XCTAssertEqual(dates.count, 3)
        XCTAssertEqual(
            ReviewPromptGate.distinctFilmingDayCount(dates: dates, calendar: utcCalendar), 3)
    }

    func testCoordinatorPersistsPromptAndBlocksRepeatOnSameVersion() async {
        let suiteName = "reviewPrompt.tests.\(UUID().uuidString)"
        guard let defaults = UserDefaults(suiteName: suiteName) else {
            XCTFail("Expected isolated UserDefaults suite")
            return
        }
        defer { defaults.removePersistentDomain(forName: suiteName) }

        var promptCount = 0
        let coordinator = ReviewPromptCoordinator(
            defaults: defaults,
            versionProvider: { "1.6.1" },
            delayNanoseconds: 0,
            isRunningTests: { false },
            requestReview: { promptCount += 1 })

        let now = date(year: 2026, month: 12, day: 5)
        coordinator.considerPrompt(
            moment: .vlogSaved,
            filmingDates: threeDistinctDays,
            now: now,
            calendar: utcCalendar)
        await coordinator.waitForPendingTask()
        XCTAssertEqual(promptCount, 1)
        XCTAssertEqual(coordinator.loadState().lastPromptedVersion, "1.6.1")

        coordinator.considerPrompt(
            moment: .friendInteractionReceived,
            filmingDates: threeDistinctDays,
            now: date(year: 2026, month: 12, day: 6),
            calendar: utcCalendar)
        await coordinator.waitForPendingTask()
        XCTAssertEqual(promptCount, 1)
    }
}
