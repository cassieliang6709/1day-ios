import SwiftUI
import UIKit
import UserNotifications

struct SettingsHelpRows: View {
    @Environment(\.openURL) private var openURL
    let onFeedback: (FeedbackCategory) -> Void

    var body: some View {
        SettingsButtonRow(
            symbol: "ladybug",
            accent: .red,
            title: Strings.reportAProblem,
            caption: nil
        ) { onFeedback(.bug) }
        .accessibilityIdentifier("settings-feedback-bug")
        Divider().overlay(OneDay.hairline).padding(.leading, 48)
        SettingsButtonRow(
            symbol: "lightbulb",
            accent: OneDay.brandText,
            title: Strings.suggestAFeature,
            caption: nil
        ) { onFeedback(.idea) }
        .accessibilityIdentifier("settings-feedback-idea")
        Divider().overlay(OneDay.hairline).padding(.leading, 48)
        SettingsButtonRow(
            symbol: "person.3",
            accent: .oneDayMint,
            title: Strings.joinBetaCommunity,
            caption: nil
        ) { openURL(SettingsView.communityURL) }
        .accessibilityIdentifier("settings-beta-community")
    }
}

struct FeedbackSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @Environment(AccountStore.self) private var account

    @State private var category: FeedbackCategory
    @State private var message = ""
    @State private var includeDiagnostics = true
    @State private var showDiagnosticsDetail = true
    @State private var notificationStatus: FeedbackNotificationStatus = .unknown
    @State private var copiedDiagnostics = false
    @State private var copiedFallbackEmail = false
    @State private var mailUnavailable = false

    @AppStorage(AppLanguage.storageKey) private var appLanguage: AppLanguage = .system

    init(initialCategory: FeedbackCategory) {
        _category = State(initialValue: initialCategory)
    }

    private var isChinese: Bool { appLanguage.resolved == .chinese }

    private var appVersion: String {
        Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "—"
    }

    private var buildNumber: String {
        Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "—"
    }

    private var accountMode: FeedbackAccountMode {
        guard account.isSignedIn, let acct = account.account else { return .localOnly }
        switch acct.provider {
        case .apple: return .signedIn(provider: "Apple")
        case .google: return .signedIn(provider: "Google")
        }
    }

    private var diagnostics: FeedbackDiagnostics {
        let token = UserDefaults.standard.string(
            forKey: SharedActivityNotificationService.deviceTokenKey)
        return FeedbackDiagnostics(
            appVersion: appVersion,
            buildNumber: buildNumber,
            iosVersion: UIDevice.current.systemVersion,
            deviceModel: FeedbackDiagnostics.hardwareModelIdentifier(),
            notificationStatus: notificationStatus,
            hasAPNsToken: FeedbackDiagnostics.hasNonEmptyToken(token),
            accountMode: accountMode,
            localeIdentifier: Locale.current.identifier,
            timeZoneIdentifier: TimeZone.current.identifier)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                OneDayCanvas(seed: 7)
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        headerCopy
                        categoryPicker
                        messageEditor
                        diagnosticsCard
                        actions
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 8)
                    .padding(.bottom, 28)
                }
                .scrollIndicators(.hidden)
                .scrollDismissesKeyboard(.interactively)
            }
            .navigationTitle(Strings.feedbackSheetTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(Strings.close) { dismiss() }
                }
            }
            .task { await loadNotificationStatus() }
            .alert(Strings.feedbackMailUnavailableTitle, isPresented: $mailUnavailable) {
                Button(Strings.feedbackCopyFullEmail) { copyFullEmailFallback() }
                Button(Strings.ok, role: .cancel) {}
            } message: {
                Text(Strings.feedbackMailUnavailableBody)
            }
        }
        .presentationDetents([.large])
    }

    private var headerCopy: some View {
        Text(Strings.feedbackHeaderCopy)
            .font(.system(size: 14.5, weight: .semibold, design: .rounded))
            .foregroundStyle(OneDay.inkSoft)
            .fixedSize(horizontal: false, vertical: true)
    }

    private var categoryPicker: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionLabel(text: Strings.feedbackCategoryLabel)
            Picker(Strings.feedbackCategoryLabel, selection: $category) {
                Text(Strings.feedbackCategoryBug).tag(FeedbackCategory.bug)
                Text(Strings.feedbackCategoryIdea).tag(FeedbackCategory.idea)
                Text(Strings.feedbackCategoryOther).tag(FeedbackCategory.other)
            }
            .pickerStyle(.segmented)
            .accessibilityIdentifier("feedback-category-picker")
        }
    }

    private var messageEditor: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionLabel(text: Strings.feedbackMessageLabel)
            ZStack(alignment: .topLeading) {
                if message.isEmpty {
                    Text(Strings.feedbackMessagePlaceholder)
                        .font(.system(size: 14.5, weight: .medium, design: .rounded))
                        .foregroundStyle(OneDay.inkFaint)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 14)
                        .allowsHitTesting(false)
                }
                TextEditor(text: $message)
                    .font(.system(size: 14.5, weight: .medium, design: .rounded))
                    .foregroundStyle(OneDay.ink)
                    .scrollContentBackground(.hidden)
                    .frame(minHeight: 112)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .accessibilityIdentifier("feedback-message-input")
            }
            .glassSurface(radius: 16)
        }
    }

    private var diagnosticsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Button {
                    withAnimation(OneDay.Motion.soft) { showDiagnosticsDetail.toggle() }
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: showDiagnosticsDetail ? "chevron.down" : "chevron.right")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundStyle(OneDay.inkFaint)
                        Text(Strings.feedbackDiagnosticsTitle)
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .foregroundStyle(OneDay.ink)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                Spacer(minLength: 8)
                Toggle("", isOn: $includeDiagnostics)
                    .labelsHidden()
                    .tint(Color.oneDayBrand)
                    .accessibilityLabel(Strings.feedbackDiagnosticsTitle)
                    .accessibilityIdentifier("feedback-include-diagnostics")
            }

            Text(Strings.feedbackDiagnosticsHint)
                .font(.system(size: 12, weight: .medium, design: .rounded))
                .foregroundStyle(OneDay.inkFaint)

            if showDiagnosticsDetail {
                VStack(spacing: 6) {
                    ForEach(diagnostics.rows(chinese: isChinese), id: \.label) { row in
                        HStack(alignment: .firstTextBaseline, spacing: 8) {
                            Text(row.label)
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .foregroundStyle(OneDay.inkSoft)
                            Spacer(minLength: 8)
                            Text(row.value)
                                .font(.system(size: 12, weight: .semibold, design: .monospaced))
                                .foregroundStyle(OneDay.ink)
                                .multilineTextAlignment(.trailing)
                        }
                    }
                }
                .padding(.top, 4)
                .opacity(includeDiagnostics ? 1 : 0.45)
            }
        }
        .padding(14)
        .glassSurface(radius: 18)
    }

    private var actions: some View {
        VStack(spacing: 10) {
            Button(action: sendEmail) {
                Label(Strings.feedbackSendEmail, systemImage: "envelope.fill")
            }
            .buttonStyle(.primaryAction)
            .accessibilityIdentifier("feedback-send-email")

            HStack(spacing: 10) {
                Button(action: copyDiagnostics) {
                    Label(
                        copiedDiagnostics ? Strings.feedbackCopied : Strings.feedbackCopyDiagnostics,
                        systemImage: copiedDiagnostics ? "checkmark" : "doc.on.doc")
                }
                .buttonStyle(.softAction)
                .accessibilityIdentifier("feedback-copy-diagnostics")

                Button {
                    openURL(SettingsView.communityURL)
                } label: {
                    Label(Strings.feedbackCommunityButton, systemImage: "person.3")
                }
                .buttonStyle(.softAction)
                .accessibilityIdentifier("feedback-community-link")
            }

            if copiedFallbackEmail {
                Text(
                    isChinese
                        ? "已复制邮箱和反馈内容（\(FeedbackDiagnostics.recipientEmail)）"
                        : "Copied email & message (\(FeedbackDiagnostics.recipientEmail))"
                )
                .font(.system(size: 12.5, weight: .semibold, design: .rounded))
                .foregroundStyle(OneDay.brandText)
                .frame(maxWidth: .infinity)
            }
        }
    }

    private func sendEmail() {
        let attached = includeDiagnostics ? diagnostics : nil
        guard
            let url = FeedbackDiagnostics.mailtoURL(
                category: category,
                message: message,
                diagnostics: attached,
                appVersion: appVersion,
                buildNumber: buildNumber,
                chinese: isChinese)
        else {
            mailUnavailable = true
            return
        }
        openURL(url) { accepted in
            guard !accepted else { return }
            Task { @MainActor in mailUnavailable = true }
        }
    }

    private func copyDiagnostics() {
        UIPasteboard.general.string = diagnostics.formatted(chinese: isChinese)
        copiedDiagnostics = true
        Task {
            try? await Task.sleep(for: .seconds(2))
            copiedDiagnostics = false
        }
    }

    private func copyFullEmailFallback() {
        let attached = includeDiagnostics ? diagnostics : nil
        let subject = FeedbackDiagnostics.subject(
            category: category,
            appVersion: appVersion,
            buildNumber: buildNumber,
            chinese: isChinese)
        let body = FeedbackDiagnostics.emailBody(
            message: message,
            diagnostics: attached,
            chinese: isChinese)
        UIPasteboard.general.string = """
            To: \(FeedbackDiagnostics.recipientEmail)
            Subject: \(subject)

            \(body)
            """
        copiedFallbackEmail = true
    }

    private func loadNotificationStatus() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        switch settings.authorizationStatus {
        case .authorized: notificationStatus = .authorized
        case .denied: notificationStatus = .denied
        case .notDetermined: notificationStatus = .notDetermined
        case .provisional: notificationStatus = .provisional
        case .ephemeral: notificationStatus = .ephemeral
        @unknown default: notificationStatus = .unknown
        }
    }
}
