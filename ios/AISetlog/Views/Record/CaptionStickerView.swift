import SwiftUI

struct CaptionStickerView: View {
    let caption: Caption
    let stageSize: CGSize
    let isSelected: Bool
    let isMine: Bool
    @Binding var snappedToCentre: Bool
    let onTap: () -> Void
    let onChange: (CaptionSticker) -> Void
    let onDelete: () -> Void

    @State private var drag: CGSize = .zero
    @State private var pinch: CGFloat = 1
    @State private var twist: Double = 0
    @State private var handleScale: CGFloat = 1
    @State private var handleTwist: Double = 0

    static let stageSpace = "caption-stage"

    private var sticker: CaptionSticker { caption.placed }

    var body: some View {
        captionText
            .overlay {
                if isSelected, isMine { selectionChrome }
            }
            .frame(maxWidth: stageSize.width * 0.76)
            .scaleEffect(pinch * handleScale)
            .rotationEffect(.degrees(sticker.angle + twist + handleTwist))
            .contentShape(Rectangle())
            .onTapGesture(perform: onTap)
            .position(
                x: (sticker.x + dragFraction.x) * stageSize.width,
                y: (sticker.y + dragFraction.y) * stageSize.height
            )
            .gesture(isMine ? shape : nil)
            .animation(nil, value: drag)
            .animation(nil, value: pinch)
            .animation(nil, value: twist)
            .animation(nil, value: handleScale)
            .animation(nil, value: handleTwist)
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("caption-sticker")
    }

    private var captionText: some View {
        let minEdge = min(stageSize.width, stageSize.height)
        let base = minEdge * (sticker.style == .headline ? 0.092 : 0.062)
        let fontSize = base * sticker.scale
        return Text(caption.trimmedText ?? "")
            .font(
                .system(
                    size: fontSize,
                    weight: sticker.style == .headline ? .heavy : .bold,
                    design: .rounded)
            )
            .foregroundStyle(sticker.tint.color)
            .multilineTextAlignment(.center)
            .lineLimit(2)
            .minimumScaleFactor(0.68)
            .padding(.horizontal, (sticker.style.plate?.padH ?? 0) * fontSize)
            .padding(.vertical, (sticker.style.plate?.padV ?? 0) * fontSize)
            .background {
                if let plate = sticker.style.plate, let fill = sticker.plateColor {
                    RoundedRectangle(
                        cornerRadius: fontSize * (1 + plate.padV * 2) * plate.radius,
                        style: .continuous
                    )
                    .fill(fill)
                }
            }
            .shadow(
                color: .black.opacity(sticker.style.plate == nil ? 0.28 : 0),
                radius: 5, y: 2
            )
            .accessibilityIdentifier("caption-text")
    }

    private var selectionChrome: some View {
        RoundedRectangle(cornerRadius: 9, style: .continuous)
            .strokeBorder(
                .white.opacity(0.92),
                style: StrokeStyle(lineWidth: 1.2, dash: [4.5, 3.5])
            )
            .padding(-9)
            .overlay(alignment: .topLeading) {
                Button(action: onDelete) {
                    Image(systemName: "xmark")
                        .font(.system(size: 12, weight: .black))
                        .foregroundStyle(Color(uiColor: UIColor(hex: 0x0F2E6B)))
                        .frame(width: 28, height: 28)
                        .background(.white, in: Circle())
                        .shadow(color: .black.opacity(0.35), radius: 3, y: 1)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .offset(x: -22, y: -22)
                .accessibilityLabel(Strings.deleteCaptionAction)
                .accessibilityIdentifier("caption-delete")
            }
            .overlay(alignment: .topTrailing) { handleDot.offset(x: 4, y: -14) }
            .overlay(alignment: .bottomLeading) { handleDot.offset(x: -14, y: 4) }
            .overlay(alignment: .bottomTrailing) {
                handleDot
                    .offset(x: 4, y: 4)
                    .gesture(cornerDrag)
                    .accessibilityLabel(Strings.captionResizeHandle)
                    .accessibilityIdentifier("caption-handle")
            }
    }

    private var handleDot: some View {
        Circle()
            .fill(.white)
            .frame(width: 11, height: 11)
            .shadow(color: .black.opacity(0.35), radius: 3, y: 1)
            .contentShape(Circle().scale(2.6))
    }

    private var shape: some Gesture {
        SimultaneousGesture(
            dragGesture,
            SimultaneousGesture(
                MagnifyGesture()
                    .onChanged { pinch = $0.magnification }
                    .onEnded { value in
                        pinch = 1
                        onChange(sticker.reshaped(scale: sticker.scale * value.magnification))
                    },
                RotateGesture()
                    .onChanged { twist = $0.rotation.degrees }
                    .onEnded { value in
                        twist = 0
                        onChange(sticker.reshaped(angle: sticker.angle + value.rotation.degrees))
                    }))
    }

    private var dragFraction: (x: Double, y: Double) {
        guard stageSize.width > 0, stageSize.height > 0 else { return (0, 0) }
        return (drag.width / stageSize.width, drag.height / stageSize.height)
    }

    private var dragGesture: some Gesture {
        DragGesture()
            .onChanged { value in
                guard stageSize.width > 0 else {
                    drag = value.translation
                    return
                }
                let wanted = sticker.x + value.translation.width / stageSize.width
                if let snapped = CaptionGestureMath.snapToCentre(wanted) {
                    drag = CGSize(
                        width: (snapped - sticker.x) * stageSize.width,
                        height: value.translation.height)
                    snappedToCentre = true
                } else {
                    drag = value.translation
                    snappedToCentre = false
                }
            }
            .onEnded { value in
                let moved = dragFraction
                let wasSnapped = snappedToCentre
                drag = .zero
                snappedToCentre = false
                guard abs(value.translation.width) + abs(value.translation.height) > 2
                else { return }
                onChange(
                    sticker.reshaped(
                        x: wasSnapped ? 0.5 : sticker.x + moved.x,
                        y: sticker.y + moved.y))
            }
    }

    private var cornerDrag: some Gesture {
        DragGesture(coordinateSpace: .named(Self.stageSpace))
            .onChanged { value in
                guard
                    let move = CaptionGestureMath.cornerDrag(
                        centre: CGPoint(
                            x: sticker.x * stageSize.width, y: sticker.y * stageSize.height),
                        start: value.startLocation,
                        current: value.location)
                else { return }
                handleScale = move.scale
                handleTwist = move.angleDelta
            }
            .onEnded { _ in
                let grown = sticker.scale * handleScale
                let turned = sticker.angle + handleTwist
                handleScale = 1
                handleTwist = 0
                onChange(sticker.reshaped(scale: grown, angle: turned))
            }
    }
}

extension CaptionSticker {
    func reshaped(
        x: Double? = nil, y: Double? = nil,
        style: Style? = nil,
        scale: Double? = nil, angle: Double? = nil,
        tint: Tint? = nil
    ) -> CaptionSticker {
        CaptionSticker(
            x: x ?? self.x,
            y: y ?? self.y,
            style: style ?? self.style,
            scale: scale ?? self.scale,
            angle: angle ?? self.angle,
            tint: tint ?? self.tint)
    }
}
