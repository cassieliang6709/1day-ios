import SwiftUI

struct ReservesTabBarClearanceKey: EnvironmentKey {
    static let defaultValue = true
}

extension EnvironmentValues {
    var reservesTabBarClearance: Bool {
        get { self[ReservesTabBarClearanceKey.self] }
        set { self[ReservesTabBarClearanceKey.self] = newValue }
    }
}
