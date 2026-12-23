import SwiftUI

struct PillButtonStyle: ButtonStyle {
    let filled: Bool

    func makeBody(configuration: Configuration) -> some View {
        Pill(configuration: configuration, filled: filled)
    }

    private struct Pill: View {
        let configuration: Configuration
        let filled: Bool
        @Environment(\.isEnabled) private var isEnabled

        var body: some View {
            configuration.label
                .font(.system(size: 13.5, weight: .semibold, design: .rounded))
                .foregroundStyle(OneDay.brandText)
                .lineLimit(1)
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(Color.oneDayBrand.opacity(filled ? 0.14 : 0), in: Capsule())
                .overlay(Capsule().strokeBorder(filled ? .clear : OneDay.hairline, lineWidth: 1))
                .opacity(isEnabled ? 1 : 0.45)
                .scaleEffect(configuration.isPressed ? 0.96 : 1)
                .animation(OneDay.Motion.snap, value: configuration.isPressed)
                .fixedSize()
        }
    }
}
