import Foundation

struct ReviewPromptState: Codable, Equatable, Sendable {
    var lastPromptedVersion: String?
    var lastPromptedAt: Date?
}

enum ReviewPromptMoment: Equatable, Sendable {
    case vlogSaved
    case vlogShared
    case friendInteractionReceived
}

enum ReviewPromptGate {
    static let minimumDistinctFilmingDays = 3
    static let minimumDaysBetweenPrompts = 90
    static let promptDelaySeconds: Double = 2

    static func distinctFilmingDayCount(
        dates: [Date],
        calendar: Calendar = .current
    ) -> Int {
        Set(dates.map { calendar.startOfDay(for: $0) }).count
    }

    static func filmingDates(challenges: [Challenge], drafts: [ClipDraft]) -> [Date] {
        var dates = drafts.map(\.recordedAt)
        for challenge in challenges {
            for card in challenge.cards {
                if card.clipFileName != nil, let recordedAt = card.recordedAt {
                    dates.append(recordedAt)
                }
                for take in card.moreTakes {
                    dates.append(take.recordedAt)
                }
            }
        }
        return dates
    }

    static func shouldPrompt(
        moment: ReviewPromptMoment?,
        filmingDates: [Date],
        currentVersion: String,
        state: ReviewPromptState,
        now: Date,
        calendar: Calendar = .current
    ) -> Bool {
        guard moment != nil else { return false }
        let version = currentVersion.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !version.isEmpty else { return false }
        guard distinctFilmingDayCount(dates: filmingDates, calendar: calendar) >= minimumDistinctFilmingDays else {
            return false
        }
        if state.lastPromptedVersion == version {
            return false
        }
        if let lastPromptedAt = state.lastPromptedAt {
            guard
                let earliestNext = calendar.date(
                    byAdding: .day, value: minimumDaysBetweenPrompts, to: lastPromptedAt)
            else { return false }
            if now < earliestNext { return false }
        }
        return true
    }

    static func recordingPrompt(version: String, at now: Date) -> ReviewPromptState {
        ReviewPromptState(lastPromptedVersion: version, lastPromptedAt: now)
    }
}
