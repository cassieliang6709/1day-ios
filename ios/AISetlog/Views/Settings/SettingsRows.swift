import SwiftUI

struct SettingsIcon: View {
    let symbol: String
    let accent: Color

    var body: some View {
        Image(systemName: symbol)
            .font(.system(size: 13, weight: .bold))
            .foregroundStyle(accent)
            .frame(width: 28, height: 28)
            .background(
                accent.opacity(0.14),
                in: RoundedRectangle(
                    cornerRadius: 9, style: .continuous))
    }
}

struct SettingsToggleRow: View {
    let symbol: String
    let accent: Color
    let title: String
    let caption: String?
    @Binding var isOn: Bool

    var body: some View {
        HStack(spacing: 11) {
            SettingsIcon(symbol: symbol, accent: accent)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 14.5, weight: .bold, design: .rounded))
                    .foregroundStyle(OneDay.ink)
                if let caption {
                    Text(caption)
                        .font(.system(size: 11.5, weight: .medium, design: .rounded))
                        .foregroundStyle(OneDay.inkFaint)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 8)
            Toggle("", isOn: $isOn)
                .labelsHidden()
                .tint(Color.oneDayBrand)
        }
        .padding(.horizontal, 13)
        .padding(.vertical, 11)
        .accessibilityElement(children: .combine)
        .accessibilityLabel(title)
    }
}

struct SettingsLinkRow<Destination: View>: View {
    let symbol: String
    let accent: Color
    let title: String
    let value: String
    @ViewBuilder var destination: Destination

    var body: some View {
        NavigationLink {
            destination
        } label: {
            HStack(spacing: 11) {
                SettingsIcon(symbol: symbol, accent: accent)
                Text(title)
                    .font(.system(size: 14.5, weight: .bold, design: .rounded))
                    .foregroundStyle(OneDay.ink)
                Spacer(minLength: 8)
                Text(value)
                    .font(.system(size: 12.5, weight: .semibold, design: .rounded))
                    .foregroundStyle(OneDay.inkSoft)
                    .lineLimit(1)
                Image(systemName: "chevron.right")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundStyle(OneDay.inkFaint)
            }
            .padding(.horizontal, 13)
            .padding(.vertical, 11)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
    }
}

struct SettingsButtonRow: View {
    let symbol: String
    let accent: Color
    let title: String
    let caption: String?
    var isDestructive = false
    var isDisabled = false
    let action: (() -> Void)?

    var body: some View {
        if let action {
            Button(action: action) { content }
                .buttonStyle(.plain)
                .disabled(isDisabled)
                .opacity(isDisabled ? 0.5 : 1)
                .accessibilityLabel(title)
        } else {
            content
        }
    }

    private var content: some View {
        HStack(spacing: 11) {
            SettingsIcon(symbol: symbol, accent: accent)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 14.5, weight: .bold, design: .rounded))
                    .foregroundStyle(isDestructive ? Color.red : OneDay.ink)
                if let caption {
                    Text(caption)
                        .font(.system(size: 11.5, weight: .medium, design: .rounded))
                        .foregroundStyle(OneDay.inkFaint)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 8)
        }
        .padding(.horizontal, 13)
        .padding(.vertical, 11)
        .contentShape(Rectangle())
    }
}

struct SettingsSignedOutCard: View {
    @Binding var signInError: String?

    var body: some View {
        VStack(spacing: 0) {
            Image("OneDayMascotCream")
                .resizable()
                .scaledToFit()
                .frame(width: 64, height: 64)
                .padding(.bottom, 10)
                .accessibilityHidden(true)
            Text(Strings.signedOutTitle)
                .font(.system(size: 17, weight: .heavy, design: .rounded))
                .foregroundStyle(OneDay.ink)
                .padding(.bottom, 14)
            AppleSignInButton(height: 46) {
                signInError = nil
            } onError: {
                signInError = $0
            }
            .clipShape(Capsule())
            .accessibilityIdentifier("settings-sign-in")
            GoogleAccountButton(height: 46) {
                signInError = nil
            } onError: {
                signInError = $0
            }
            .padding(.top, 10)
            if let signInError {
                Text(signInError)
                    .font(.footnote)
                    .foregroundStyle(.red)
                    .multilineTextAlignment(.center)
                    .padding(.top, 8)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.top, 18)
        .padding(.bottom, 16)
        .glassSurface(radius: 22)
    }
}

#if DEBUG
struct DebugTestRoomRows: View {
    @Environment(ChallengeStore.self) private var store
    @Environment(AccountStore.self) private var account

    @State private var creating = false
    @State private var created: Challenge?
    @State private var message: String?

    var body: some View {
        SettingsButtonRow(
            symbol: "testtube.2",
            accent: .oneDayNavy,
            title: creating ? Strings.debugCreatingTestRoom : Strings.debugCreateTestRoom,
            caption: message ?? Strings.debugTestRoomCaption,
            isDisabled: creating,
            action: create
        )
        .accessibilityIdentifier("settings-debug-create-test-room")
        if let created {
            RoomInviteCodeCard(challenge: created)
        }
    }

    private func create() {
        guard account.isSignedIn else {
            message = Strings.debugTestRoomNeedsSignIn
            return
        }
        creating = true
        message = nil
        Task {
            defer { creating = false }
            do {
                created = try await DebugTestRoom.create(in: store)
                message = Strings.debugTestRoomCreated
            } catch {
                message = error.localizedDescription
            }
        }
    }
}
#endif
