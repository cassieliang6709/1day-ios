import SwiftUI

struct ZoomControlRow: View {
    let presets: [CGFloat]
    let capabilities: CameraZoom
    let tint: Color
    @Binding var zoom: CGFloat
    @Binding var showsSlider: Bool

    @State private var dragStartZoom: CGFloat?

    private var isOffPreset: Bool {
        !presets.contains { CameraZoom.isSame($0, zoom) }
    }

    private static let pill: CGFloat = 30

    var body: some View {
        Group {
            if showsSlider {
                sliderRow
            } else {
                track
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }

    private var track: some View {
        HStack(spacing: 0) {
            ForEach(Array(presets.enumerated()), id: \.element) { index, preset in
                if index > 0 { ticks }
                chip(preset)
            }
            if isOffPreset {
                ticks
                pinchedChip
            }
        }
        .padding(.horizontal, 7)
        .padding(.vertical, 4)
        .background(.black.opacity(0.28), in: Capsule())
        .background(.ultraThinMaterial, in: Capsule())
        .overlay(Capsule().strokeBorder(.white.opacity(0.22), lineWidth: 1))
        .highPriorityGesture(
            DragGesture(minimumDistance: 6)
                .onChanged { value in
                    let start = dragStartZoom ?? zoom
                    dragStartZoom = start
                    zoom = CameraZoom.zoom(
                        draggedBy: value.translation.width, from: start)
                }
                .onEnded { _ in dragStartZoom = nil }
        )
        .accessibilityElement(children: .contain)
    }

    private var ticks: some View {
        HStack(spacing: 2.5) {
            ForEach(0..<5, id: \.self) { i in
                Capsule()
                    .fill(Color.white.opacity(i == 2 ? 0.85 : 0.45))
                    .frame(width: 1.5, height: i == 2 ? 11 : 7)
            }
        }
        .padding(.horizontal, 5)
        .accessibilityHidden(true)
    }

    private func chip(_ preset: CGFloat) -> some View {
        let selected = CameraZoom.isSame(zoom, preset)
        return Button {
            if selected {
                showsSlider = true
            } else {
                zoom = preset
            }
        } label: {
            dotLabel(CameraZoom.label(preset), selected: selected)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(
            selected ? Strings.customZoom : Strings.zoomTo(CameraZoom.label(preset))
        )
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private var pinchedChip: some View {
        Button {
            showsSlider = true
        } label: {
            dotLabel(CameraZoom.label(zoom), selected: true)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Strings.customZoom)
        .accessibilityValue(CameraZoom.label(zoom))
    }

    private func dotLabel(_ text: String, selected: Bool) -> some View {
        Text(text)
            .font(.system(size: 12.5, weight: .heavy, design: .rounded))
            .monospacedDigit()
            .lineLimit(1)
            .minimumScaleFactor(0.62)
            .foregroundStyle(selected ? Color.white : Color.white.opacity(0.82))
            .shadow(color: .black.opacity(selected ? 0 : 0.35), radius: 3)
            .padding(.horizontal, 10)
            .frame(minWidth: 34)
            .frame(height: Self.pill)
            .background {
                if selected {
                    Capsule().fill(tint)
                } else {
                    Capsule().fill(.black.opacity(0.28))
                }
            }
            .contentShape(Capsule())
    }

    private var sliderRow: some View {
        HStack(spacing: 10) {
            Button {
                showsSlider = false
            } label: {
                Image(systemName: "chevron.left")
                    .font(.caption.weight(.black))
                    .foregroundStyle(.white)
                    .frame(width: 30, height: 30)
                    .background(Circle().fill(.black.opacity(0.35)))
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Strings.closeCustomZoom)

            Slider(value: $zoom, in: capabilities.minDisplay...capabilities.maxDisplay)
                .tint(tint)
                .accessibilityLabel(Strings.zoomSlider)
                .accessibilityValue(CameraZoom.label(zoom))

            Text(CameraZoom.label(zoom))
                .font(.caption.weight(.heavy))
                .monospacedDigit()
                .lineLimit(1)
                .foregroundStyle(.white)
                .frame(minWidth: 44, alignment: .trailing)
        }
    }
}
