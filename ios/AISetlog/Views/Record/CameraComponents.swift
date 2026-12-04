import SwiftUI

struct CuteCameraBackdrop: View {
    var body: some View {
        LinearGradient(
            colors: [
                OneDay.canvas,
                Color.cyan.opacity(0.12),
                OneDay.canvas,
            ],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
        .ignoresSafeArea()
    }
}

struct CameraGlass: ViewModifier {
    enum Shape { case circle, capsule }
    var shape: Shape = .circle
    var diameter: CGFloat = 38

    func body(content: Content) -> some View {
        switch shape {
        case .circle:
            content
                .font(.system(size: 17, weight: .bold))
                .foregroundStyle(.white)
                .frame(width: diameter, height: diameter)
                .background(.black.opacity(0.32), in: Circle())
                .background(.ultraThinMaterial, in: Circle())
                .overlay(Circle().strokeBorder(.white.opacity(0.22), lineWidth: 1))
                .environment(\.colorScheme, .dark)
                .shadow(color: .black.opacity(0.12), radius: 8, y: 4)
                .frame(minWidth: 44, minHeight: 44)
                .contentShape(Rectangle())
        case .capsule:
            content
                .foregroundStyle(.white)
                .background(.black.opacity(0.32), in: Capsule())
                .background(.ultraThinMaterial, in: Capsule())
                .overlay(Capsule().strokeBorder(.white.opacity(0.22), lineWidth: 1))
                .environment(\.colorScheme, .dark)
        }
    }
}

extension View {
    func cameraGlass(_ shape: CameraGlass.Shape = .circle, diameter: CGFloat = 38) -> some View {
        modifier(CameraGlass(shape: shape, diameter: diameter))
    }
}

struct CameraShell<Content: View>: View {
    let name: String?
    let momentTitle: String?
    let day: Int
    var momentCount = 0
    let mode: MomentStampOverlay.Mode
    let timestamp: Date?
    let overlayText: String?
    let clipSeconds: Double
    var showsPrompt = true
    var aspectRatio: CGFloat? = nil
    var cameraStyle: CameraStyle = .standard
    var showsDate = true
    var turn: Double = 0
    @ViewBuilder var content: Content

    private var tint: Color { Color.oneDayBrand }

    var body: some View {
        GeometryReader { proxy in
            ZStack {
                content
                    .frame(width: proxy.size.width, height: proxy.size.height)
                    .clipped()
                let sideways = turn != 0
                ZStack {
                    CameraStyleOverlay(style: cameraStyle, date: timestamp)
                    MomentStampOverlay(
                        momentTitle: momentTitle,
                        day: day,
                        momentCount: momentCount,
                        mode: mode,
                        timestamp: timestamp,
                        overlayText: overlayText,
                        clipSeconds: clipSeconds,
                        showsPrompt: showsPrompt,
                        showsDate: showsDate && cameraStyle == .standard,
                        showsRecordingBadge: cameraStyle == .standard
                    )
                }
                .frame(
                    width: sideways ? proxy.size.height : proxy.size.width,
                    height: sideways ? proxy.size.width : proxy.size.height
                )
                .rotationEffect(.degrees(turn))
                .frame(width: proxy.size.width, height: proxy.size.height)
                .animation(OneDay.Motion.snap, value: turn)
            }
            .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .stroke(tint, lineWidth: 3)
            }
            .shadow(color: tint.opacity(0.35), radius: 18, y: 8)
        }
        .aspectRatio(aspectRatio ?? 9 / 16, contentMode: .fit)
    }
}
