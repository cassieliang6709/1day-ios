import Foundation

struct RoomRefreshPolicy: Equatable, Sendable {
    static let defaultBaselineSeconds: TimeInterval = 60
    static let defaultMaxSeconds: TimeInterval = 120
    static let clockSkewOverlapMillis: Int64 = 2_000

    let baselineSeconds: TimeInterval
    let maxSeconds: TimeInterval
    private(set) var idleTicks: Int = 0

    init(
        baselineSeconds: TimeInterval = defaultBaselineSeconds,
        maxSeconds: TimeInterval = defaultMaxSeconds
    ) {
        self.baselineSeconds = max(baselineSeconds, 1)
        self.maxSeconds = max(maxSeconds, self.baselineSeconds)
    }

    var currentDelaySeconds: TimeInterval {
        let multiplier = pow(2.0, Double(min(idleTicks, 10)))
        return min(maxSeconds, baselineSeconds * multiplier)
    }

    mutating func nextDelaySeconds() -> TimeInterval {
        let delay = currentDelaySeconds
        if delay < maxSeconds {
            idleTicks += 1
        }
        return delay
    }

    mutating func noteActivity() {
        idleTicks = 0
    }

    static func sinceCursor(
        from cursor: Int64?,
        overlapMillis: Int64 = clockSkewOverlapMillis
    ) -> Int64? {
        guard let cursor else { return nil }
        return max(0, cursor - max(0, overlapMillis))
    }

    static func advanceCursor(_ current: Int64?, serverTime: Int64?) -> Int64? {
        switch (current, serverTime) {
        case (nil, let next): return next
        case (let existing, nil): return existing
        case (let existing?, let next?): return max(existing, next)
        }
    }
}
