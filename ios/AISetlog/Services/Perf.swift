import os

enum Perf {
    static let signposter = OSSignposter(subsystem: Log.subsystem, category: .pointsOfInterest)

    struct Interval {
        fileprivate let name: StaticString
        fileprivate let state: OSSignpostIntervalState

        func end() { Perf.signposter.endInterval(name, state) }
    }

    static func begin(_ name: StaticString) -> Interval {
        Interval(name: name, state: signposter.beginInterval(name, id: signposter.makeSignpostID()))
    }

    @MainActor private static var launch: Interval? = Perf.begin("launch")

    @MainActor static func markLaunchStarted() { _ = launch }

    @MainActor static func markFirstScreen() {
        launch?.end()
        launch = nil
    }
}
