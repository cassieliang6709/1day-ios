import SwiftUI

struct RemoteBannerSlot: View {
    @Environment(\.openURL) private var openURL
    private var remote: RemoteConfigStore { .shared }

    var body: some View {
        if let banner = remote.banner(on: .now) {
            HStack(spacing: 6) {
                Button {
                    if let url = banner.url { openURL(url) }
                } label: {
                    HStack(spacing: 6) {
                        Text(banner.text(chinese: Strings.lang == .chinese))
                            .font(.system(size: 14, weight: .heavy, design: .rounded))
                            .foregroundStyle(OneDay.ink)
                            .multilineTextAlignment(.leading)
                        Spacer(minLength: 0)
                        if banner.url != nil {
                            Image(systemName: "chevron.right")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(OneDay.inkSoft)
                        }
                    }
                    .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .disabled(banner.url == nil)
                .accessibilityIdentifier("remote-banner")

                Button {
                    withAnimation(OneDay.Motion.soft) { remote.dismissBanner(banner.id) }
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(OneDay.inkSoft)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.dismissBanner)
                .accessibilityIdentifier("remote-banner-dismiss")
            }
            .padding(.leading, 14)
            .glassSurface(radius: 18)
            .padding(.horizontal, 20)
            .transition(.opacity)
        }
    }
}
