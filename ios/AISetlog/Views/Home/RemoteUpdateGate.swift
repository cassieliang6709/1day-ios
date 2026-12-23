import SwiftUI

struct RemoteUpdateGate: ViewModifier {
    @Environment(\.openURL) private var openURL
    @State private var offered: String?
    private var remote: RemoteConfigStore { .shared }

    func body(content: Content) -> some View {
        content
            .fullScreenCover(isPresented: .constant(remote.updateNeed == .required)) {
                UpdateRequiredView(storeURL: remote.config.update?.storeURL)
                    .interactiveDismissDisabled()
            }
            .task(id: remote.updateNeed) {
                guard case .recommended(let version) = remote.updateNeed,
                    remote.shouldOfferRecommended(version)
                else { return }
                offered = version
            }
            .alert(
                offered.map(Strings.updateAvailable) ?? "",
                isPresented: Binding(get: { offered != nil }, set: { if !$0 { offered = nil } })
            ) {
                Button(Strings.updateNow) {
                    finishOffer()
                    if let url = remote.config.update?.storeURL { openURL(url) }
                }
                Button(Strings.updateLater, role: .cancel) { finishOffer() }
            }
    }

    private func finishOffer() {
        if let offered { remote.markRecommendedSeen(offered) }
        offered = nil
    }
}

private struct UpdateRequiredView: View {
    let storeURL: URL?
    @Environment(\.openURL) private var openURL

    var body: some View {
        ZStack {
            OneDayCanvas()
            VStack(spacing: OneDay.Space.l) {
                Spacer()
                Text(Strings.updateRequiredTitle)
                    .font(OneDay.Font.title)
                    .foregroundStyle(OneDay.ink)
                Text(Strings.updateRequiredBody)
                    .font(OneDay.Font.callout)
                    .foregroundStyle(OneDay.inkSoft)
                Spacer()
                if let storeURL {
                    Button(Strings.updateNow) { openURL(storeURL) }
                        .font(.system(size: 17, weight: .bold, design: .rounded))
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 54)
                        .background(Color.black, in: Capsule())
                        .accessibilityIdentifier("update-required")
                }
            }
            .multilineTextAlignment(.center)
            .padding(.horizontal, 28)
            .padding(.bottom, 24)
        }
    }
}
