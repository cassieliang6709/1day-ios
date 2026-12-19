import Foundation

struct ChallengeStoreEffects {
    let allowsCloudRoomManagement: Bool
    var reconcileReminders: ([Challenge]) -> Void
    var reconcileSubscriptions: ([Challenge]) -> Void
    var resetNotificationPreferences: () -> Void
    var requestNotificationPermissionIfNeeded: () -> Void = {}

    static var live: ChallengeStoreEffects {
        ChallengeStoreEffects(
            allowsCloudRoomManagement: true,
            reconcileReminders: { ReminderService.reconcile(for: $0) },
            reconcileSubscriptions: { SharedActivityNotificationService.reconcileSubscriptions(for: $0) },
            resetNotificationPreferences: { NotificationPreferences.resetAll() },
            requestNotificationPermissionIfNeeded: {
                Task { _ = await NotificationPermissionService.requestAuthorizationIfNotDetermined() }
            })
    }

    static var isolated: ChallengeStoreEffects {
        ChallengeStoreEffects(
            allowsCloudRoomManagement: false,
            reconcileReminders: { _ in },
            reconcileSubscriptions: { _ in },
            resetNotificationPreferences: {},
            requestNotificationPermissionIfNeeded: {})
    }
}
