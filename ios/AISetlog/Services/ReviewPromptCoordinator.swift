import Foundation
import StoreKit
import UIKit

@MainActor
final class ReviewPromptCoordinator {
    static let shared = ReviewPromptCoordinator()
    static let stateStorageKey = "reviewPrompt.state.v1"

    private let defaults: UserDefaults
    private let versionProvider: () -> String
    private let delayNanoseconds: UInt64
    private let isRunningTests: () -> Bool
    private let requestReview: @MainActor () -> Void
    private var pendingTask: Task<Void, Never>?

    init(
        defaults: UserDefaults = .standard,
        versionProvider: @escaping () -> String = {
            Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? ""
        },
        delayNanoseconds: UInt64 = UInt64(ReviewPromptGate.promptDelaySeconds * 1_000_000_000),
        isRunningTests: @escaping () -> Bool = {
            ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil
        },
        requestReview: @escaping @MainActor () -> Void = { ReviewPromptCoordinator.requestSystemReview() }
    ) {
        self.defaults = defaults
        self.versionProvider = versionProvider
        self.delayNanoseconds = delayNanoseconds
        self.isRunningTests = isRunningTests
        self.requestReview = requestReview
    }

    func loadState() -> ReviewPromptState {
        guard let data = defaults.data(forKey: Self.stateStorageKey),
            let state = try? JSONDecoder().decode(ReviewPromptState.self, from: data)
        else { return ReviewPromptState() }
        return state
    }

    func saveState(_ state: ReviewPromptState) {
        if let data = try? JSONEncoder().encode(state) {
            defaults.set(data, forKey: Self.stateStorageKey)
        }
    }

    func recordPositiveMoment(
        _ moment: ReviewPromptMoment,
        challenges: [Challenge],
        drafts: [ClipDraft],
        now: Date = .now,
        calendar: Calendar = .current
    ) {
        let dates = ReviewPromptGate.filmingDates(challenges: challenges, drafts: drafts)
        considerPrompt(moment: moment, filmingDates: dates, now: now, calendar: calendar)
    }

    func considerPrompt(
        moment: ReviewPromptMoment?,
        filmingDates: [Date],
        now: Date = .now,
        calendar: Calendar = .current
    ) {
        guard !isRunningTests() else { return }
        let version = versionProvider()
        guard
            ReviewPromptGate.shouldPrompt(
                moment: moment,
                filmingDates: filmingDates,
                currentVersion: version,
                state: loadState(),
                now: now,
                calendar: calendar)
        else { return }

        pendingTask?.cancel()
        let delay = delayNanoseconds
        pendingTask = Task { @MainActor [weak self] in
            if delay > 0 {
                try? await Task.sleep(nanoseconds: delay)
            }
            guard !Task.isCancelled, let self else { return }
            let latestVersion = self.versionProvider()
            guard
                ReviewPromptGate.shouldPrompt(
                    moment: moment,
                    filmingDates: filmingDates,
                    currentVersion: latestVersion,
                    state: self.loadState(),
                    now: now,
                    calendar: calendar)
            else { return }
            self.saveState(ReviewPromptGate.recordingPrompt(version: latestVersion, at: now))
            self.requestReview()
        }
    }

    func waitForPendingTask() async {
        await pendingTask?.value
    }

    private static func requestSystemReview() {
        guard
            let scene = UIApplication.shared.connectedScenes
                .compactMap({ $0 as? UIWindowScene })
                .first(where: { $0.activationState == .foregroundActive })
        else { return }
        if #available(iOS 18.0, *) {
            AppStore.requestReview(in: scene)
        } else {
            SKStoreReviewController.requestReview(in: scene)
        }
    }
}
