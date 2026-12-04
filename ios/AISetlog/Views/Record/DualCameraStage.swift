import SwiftUI

struct DualCameraGlyph: View {
    var isOn: Bool

    var body: some View {
        ZStack(alignment: .topTrailing) {
            RoundedRectangle(cornerRadius: 3.5, style: .continuous)
                .strokeBorder(.white, lineWidth: 1.8)
                .frame(width: 15, height: 20)
                .frame(width: 20, height: 24, alignment: .bottomLeading)
            RoundedRectangle(cornerRadius: 2.5, style: .continuous)
                .fill(isOn ? Color.oneDayBrand : Color.black.opacity(0.55))
                .overlay(
                    RoundedRectangle(cornerRadius: 2.5, style: .continuous)
                        .strokeBorder(.white, lineWidth: 1.6)
                )
                .frame(width: 10, height: 13)
        }
        .frame(width: 20, height: 24)
        .accessibilityHidden(true)
    }
}

struct DualCameraStage<Primary: View, Secondary: View>: View {
    var showsInset: Bool
    var swapped: Bool
    var inset: CGRect = PiPInsetLayout.defaultRect()
    var isEditable = true
    var onInsetChange: (CGRect) -> Void = { _ in }
    var onTapInset: () -> Void = {}
    @ViewBuilder var primary: Primary
    @ViewBuilder var secondary: Secondary

    struct Adjustment: Equatable {
        var translation: CGSize = .zero
        var scale: CGFloat = 1
    }
    @GestureState private var live = Adjustment()
    @State private var lastAdjustment = Adjustment()

    var body: some View {
        GeometryReader { proxy in
            stage(in: proxy.size)
        }
    }

    private func stage(in size: CGSize) -> some View {
        let full = CGRect(origin: .zero, size: size)
        let rect = liveRect(in: size)
        let box = PiPInsetLayout.pictureBox(rect, in: size)
        let primaryIsInset = showsInset && swapped
        return ZStack(alignment: .topLeading) {
            framed(
                primary, in: primaryIsInset ? box : full,
                isInset: primaryIsInset, canvas: size
            )
            .zIndex(primaryIsInset ? 1 : 0)
            if showsInset {
                framed(
                    secondary, in: swapped ? full : box,
                    isInset: !swapped, canvas: size
                )
                .zIndex(swapped ? 0 : 1)
            }
        }
        .coordinateSpace(.named(Self.stageSpace))
    }

    private static var stageSpace: String { "DualCameraStage" }

    private func liveRect(in size: CGSize) -> CGRect {
        applying(live, in: size)
    }

    private func applying(_ adjustment: Adjustment, in size: CGSize) -> CGRect {
        PiPInsetLayout.adjusted(
            inset, scale: adjustment.scale, translation: adjustment.translation, in: size)
    }

    private func framed(
        _ view: some View, in rect: CGRect, isInset: Bool, canvas: CGSize
    ) -> some View {
        let border = PiPInsetLayout.border(in: canvas)
        let radius = PiPInsetLayout.cornerRadius(in: canvas)
        let innerRadius = max(radius - border, 0)
        return
            view
            .frame(width: rect.width, height: rect.height)
            .clipShape(RoundedRectangle(cornerRadius: isInset ? innerRadius : 0))
            .background {
                RoundedRectangle(cornerRadius: radius, style: .circular)
                    .fill(.white)
                    .padding(-border)
                    .shadow(color: .black.opacity(0.28), radius: border * 2, y: border * 0.75)
                    .opacity(isInset ? 1 : 0)
            }
            .contentShape(Rectangle())
            .gesture(
                insetGestures(canvas: canvas),
                including: isInset && isEditable ? .all : .subviews
            )
            .offset(x: rect.minX, y: rect.minY)
    }

    private func insetGestures(canvas: CGSize) -> some Gesture {
        let adjust = DragGesture(minimumDistance: 6, coordinateSpace: .named(Self.stageSpace))
            .simultaneously(with: MagnifyGesture(minimumScaleDelta: 0.01))
            .updating($live) { value, state, _ in
                state = Adjustment(
                    translation: value.first?.translation ?? state.translation,
                    scale: value.second?.magnification ?? state.scale)
            }
            .onChanged { value in
                lastAdjustment = Adjustment(
                    translation: value.first?.translation ?? lastAdjustment.translation,
                    scale: value.second?.magnification ?? lastAdjustment.scale)
            }
            .onEnded { _ in
                onInsetChange(applying(lastAdjustment, in: canvas))
                lastAdjustment = Adjustment()
            }
        let tap = TapGesture().onEnded { onTapInset() }
        return adjust.exclusively(before: tap)
    }
}

#if DEBUG && targetEnvironment(simulator)
struct SimulatedCameraPreview: View {
    private var sampleFootage: URL? {
        guard UserDefaults.standard.bool(forKey: "storeShots") else { return nil }
        return Bundle.main.url(forResource: "sample-film", withExtension: "mp4")
    }

    var body: some View {
        if let sampleFootage {
            LoopingClipPlayer(url: sampleFootage, muted: true)
        } else {
            drawnScene
        }
    }

    private var drawnScene: some View {
        TimelineView(.animation) { context in
            let t = context.date.timeIntervalSinceReferenceDate
            GeometryReader { proxy in
                let size = proxy.size
                ZStack {
                    LinearGradient(
                        colors: [
                            Color(hue: 0.58 + 0.04 * sin(t / 3), saturation: 0.45, brightness: 0.95),
                            Color(hue: 0.08, saturation: 0.35, brightness: 0.98),
                        ],
                        startPoint: .top, endPoint: .bottom)
                    Circle()
                        .fill(Color(hue: 0.12, saturation: 0.6, brightness: 1))
                        .frame(width: size.width * 0.28)
                        .position(
                            x: size.width * (0.5 + 0.3 * sin(t / 2)),
                            y: size.height * (0.3 + 0.05 * cos(t / 2)))
                    RoundedRectangle(cornerRadius: 40, style: .continuous)
                        .fill(Color(hue: 0.35, saturation: 0.35, brightness: 0.7))
                        .frame(width: size.width * 1.4, height: size.height * 0.45)
                        .position(x: size.width * 0.5, y: size.height * 0.95)
                    Text("SIMULATOR")
                        .font(.system(size: 13, weight: .heavy, design: .monospaced))
                        .foregroundStyle(.white.opacity(0.8))
                        .position(x: size.width * 0.5, y: size.height * 0.62)
                }
            }
        }
        .accessibilityHidden(true)
    }
}
#endif
