import UIKit

@MainActor
final class BackgroundTime {
    private var id: UIBackgroundTaskIdentifier = .invalid

    private init() {}

    static func begin(_ name: String) -> BackgroundTime {
        let token = BackgroundTime()
        token.id = UIApplication.shared.beginBackgroundTask(withName: name) { [weak token] in
            token?.end()
        }
        return token
    }

    func end() {
        guard id != .invalid else { return }
        UIApplication.shared.endBackgroundTask(id)
        id = .invalid
    }
}
