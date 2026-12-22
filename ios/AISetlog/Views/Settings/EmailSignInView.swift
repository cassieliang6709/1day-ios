import SwiftUI

struct EmailSignInButton: View {
    var height: CGFloat = 50
    var onSignedIn: () -> Void = {}

    @State private var showSheet = false
    @State private var signedIn = false

    var body: some View {
        Button {
            signedIn = false
            showSheet = true
        } label: {
            ProviderCapsuleLabel(title: Strings.signInWithEmail, height: height) {
                Image(systemName: "envelope.fill")
            }
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("email-sign-in")
        // 等邮箱这层 sheet 收起后再回调，外层再关自己的 sheet，避免两层同时 dismiss 时动画打架。
        .sheet(isPresented: $showSheet, onDismiss: { if signedIn { onSignedIn() } }) {
            EmailSignInView { signedIn = true }
        }
    }
}

struct EmailSignInView: View {
    @Environment(AccountStore.self) private var account
    @Environment(\.dismiss) private var dismiss
    var onSignedIn: () -> Void

    @State private var email = ""
    @State private var sentTo: String?
    @State private var code = ""
    @State private var resendAt = Date.distantPast
    @State private var isWorking = false
    @State private var errorMessage: String?

    private static let resendDelay: TimeInterval = 60

    private var trimmedEmail: String { email.trimmingCharacters(in: .whitespacesAndNewlines) }

    var body: some View {
        NavigationStack {
            VStack(spacing: OneDay.Space.xl) {
                if let sentTo {
                    EmailCodeStep(
                        email: sentTo, code: $code, resendAt: resendAt, isWorking: isWorking,
                        onComplete: verify, onResend: { send(to: sentTo) }, onChangeEmail: changeEmail)
                } else {
                    EmailAddressStep(
                        email: $email, isWorking: isWorking, canSend: trimmedEmail.contains("@"),
                        onSend: { send(to: trimmedEmail) })
                }
                if let errorMessage {
                    Text(errorMessage)
                        .font(OneDay.Font.caption)
                        .foregroundStyle(.red)
                        .multilineTextAlignment(.center)
                        .accessibilityIdentifier("email-sign-in-error")
                }
                Spacer()
            }
            .padding(.horizontal, OneDay.Space.xl)
            .padding(.top, OneDay.Space.l)
            .navigationTitle(Strings.signInWithEmail)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(Strings.cancel) { dismiss() }
                }
            }
        }
    }

    private func send(to address: String) {
        guard !isWorking else { return }
        isWorking = true
        errorMessage = nil
        Task { @MainActor in
            defer { isWorking = false }
            do {
                try await AuthService().startEmailSignIn(address, language: Strings.lang)
                sentTo = address
                code = ""
                resendAt = .now.addingTimeInterval(Self.resendDelay)
            } catch {
                if case .tooSoon(let seconds) = error as? AuthService.EmailFailure {
                    resendAt = .now.addingTimeInterval(TimeInterval(seconds))
                }
                errorMessage = Strings.emailSignInFailure(error)
            }
        }
    }

    private func verify() {
        guard let sentTo, !isWorking else { return }
        isWorking = true
        errorMessage = nil
        Task { @MainActor in
            defer { isWorking = false }
            do {
                try await account.signInWithEmail(sentTo, code: code)
                onSignedIn()
                dismiss()
            } catch is CancellationError {
                return
            } catch {
                code = ""
                errorMessage = Strings.emailSignInFailure(error)
            }
        }
    }

    private func changeEmail() {
        sentTo = nil
        code = ""
        errorMessage = nil
    }
}

private struct EmailAddressStep: View {
    @Binding var email: String
    let isWorking: Bool
    let canSend: Bool
    let onSend: () -> Void

    @FocusState private var focused: Bool

    var body: some View {
        VStack(spacing: OneDay.Space.l) {
            TextField(Strings.emailPlaceholder, text: $email)
                .font(OneDay.Font.body)
                .keyboardType(.emailAddress)
                .textContentType(.emailAddress)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.send)
                .onSubmit { if canSend { onSend() } }
                .focused($focused)
                .padding(.horizontal, OneDay.Space.l)
                .frame(height: 52)
                .background(OneDay.surface, in: RoundedRectangle(cornerRadius: OneDay.Radius.chip))
                .overlay(
                    RoundedRectangle(cornerRadius: OneDay.Radius.chip)
                        .strokeBorder(OneDay.hairline, lineWidth: 1)
                )
                .accessibilityIdentifier("email-field")

            Button(action: onSend) {
                if isWorking {
                    ProgressView().tint(OneDay.onBrand)
                } else {
                    Text(Strings.sendCode)
                }
            }
            .buttonStyle(.primaryAction)
            .disabled(!canSend || isWorking)
            .accessibilityIdentifier("email-send-code")
        }
        .onAppear { focused = true }
    }
}

private struct EmailCodeStep: View {
    let email: String
    @Binding var code: String
    let resendAt: Date
    let isWorking: Bool
    let onComplete: () -> Void
    let onResend: () -> Void
    let onChangeEmail: () -> Void

    @FocusState private var focused: Bool

    var body: some View {
        VStack(spacing: OneDay.Space.l) {
            VStack(spacing: OneDay.Space.xs) {
                Text(Strings.enterEmailCode)
                    .font(OneDay.Font.headline)
                    .foregroundStyle(OneDay.ink)
                Text(Strings.codeSentTo(email))
                    .font(OneDay.Font.subhead)
                    .foregroundStyle(OneDay.inkSoft)
                    .multilineTextAlignment(.center)
            }
            codeEntry
            if isWorking { ProgressView() }
            HStack {
                resendButton
                Spacer()
                Button(Strings.changeEmail, action: onChangeEmail)
                    .accessibilityIdentifier("email-change")
            }
            .font(OneDay.Font.callout)
            .foregroundStyle(OneDay.brandText)
            .frame(minHeight: 44)
        }
        .onAppear { focused = true }
    }

    private var codeEntry: some View {
        ZStack {
            HStack(spacing: OneDay.Space.s) {
                ForEach(0..<6, id: \.self) { index in
                    CodeSlot(character: character(at: index), isActive: code.count == index)
                }
            }
            .accessibilityHidden(true)

            TextField("", text: $code)
                .keyboardType(.numberPad)
                .textContentType(.oneTimeCode)
                .focused($focused)
                .foregroundStyle(.clear)
                .tint(.clear)
                .opacity(0.01)
                .frame(height: 54)
                .disabled(isWorking)
                .accessibilityLabel(Strings.emailCodeLabel)
                .accessibilityIdentifier("email-code-field")
                .onChange(of: code) { _, newValue in
                    let digits = String(newValue.filter(\.isASCII).filter(\.isNumber).prefix(6))
                    if digits != newValue {
                        code = digits
                        return
                    }
                    if digits.count == 6 { onComplete() }
                }
        }
        .contentShape(Rectangle())
        .onTapGesture { focused = true }
    }

    private var resendButton: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let left = Int(resendAt.timeIntervalSince(context.date).rounded(.up))
            Button(left > 0 ? Strings.resendCode(in: left) : Strings.resendCode, action: onResend)
                .disabled(left > 0 || isWorking)
                .opacity(left > 0 || isWorking ? 0.4 : 1)
                .monospacedDigit()
                .accessibilityIdentifier("email-resend")
        }
    }

    private func character(at index: Int) -> String? {
        let chars = Array(code)
        guard chars.indices.contains(index) else { return nil }
        return String(chars[index])
    }
}
