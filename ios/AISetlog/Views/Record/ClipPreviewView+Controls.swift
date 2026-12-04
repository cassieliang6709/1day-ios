import SwiftUI

extension ClipPreviewView {
    var bottomControls: some View {
        VStack(spacing: 9) {
            if !isMine { byline }
            if isMine, let target {
                tintRows(for: target)
                plateRow(for: target)
            }
            buttonRow
        }
        .opacity(editingCaption ? 0 : 1)
        .allowsHitTesting(!editingCaption)
        .animation(OneDay.Motion.soft, value: editingCaption)
    }

    private var byline: some View {
        HStack(spacing: 8) {
            Text(isMine ? "" : (authorName ?? ""))
                .font(.system(size: 13, weight: .heavy, design: .rounded))
                .foregroundStyle(.white.opacity(0.92))
            Spacer(minLength: 4)
            if let timeText {
                Text(timeText)
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.white.opacity(0.7))
            }
        }
        .shadow(color: .black.opacity(0.35), radius: 4, y: 1)
    }

    private func tintRows(for caption: Caption) -> some View {
        let sticker = caption.placed
        return VStack(spacing: 7) {
            ForEach(Array(tintPages.enumerated()), id: \.offset) { _, page in
                HStack(spacing: 7) {
                    ForEach(page) { tint in
                        Button {
                            saveSticker(
                                sticker.reshaped(
                                    style: CaptionSticker.legibleStyle(
                                        picking: tint, keeping: sticker.style),
                                    tint: tint),
                                for: caption.id)
                        } label: {
                            Circle()
                                .fill(tint.color)
                                .frame(height: 26)
                                .frame(maxWidth: .infinity)
                                .overlay {
                                    Circle()
                                        .strokeBorder(.white.opacity(0.55), lineWidth: 1)
                                        .frame(width: 26, height: 26)
                                    if tint == sticker.tint {
                                        Circle()
                                            .strokeBorder(Color.oneDayBrand, lineWidth: 2.5)
                                            .frame(width: 33, height: 33)
                                    }
                                }
                                .shadow(color: .black.opacity(0.3), radius: 4, y: 1)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(Strings.captionTintName(tint))
                        .accessibilityAddTraits(tint == sticker.tint ? .isSelected : [])
                    }
                }
            }
        }
        .accessibilityIdentifier("caption-tints")
    }

    private var tintPages: [[CaptionSticker.Tint]] {
        let all = CaptionSticker.Tint.allCases
        return stride(from: 0, to: all.count, by: 6).map {
            Array(all[$0..<min($0 + 6, all.count)])
        }
    }

    private func plateRow(for caption: Caption) -> some View {
        let sticker = caption.placed
        return HStack(spacing: 7) {
            ForEach(CaptionSticker.Style.picker) { style in
                let chosen = style == sticker.style.pickerEquivalent
                let sample = CaptionSticker(
                    x: 0.5, y: 0.5, style: style,
                    tint: CaptionSticker.legibleTint(
                        picking: style, keeping: sticker.tint))
                Button {
                    saveSticker(sticker.reshaped(style: style, tint: sample.tint), for: caption.id)
                } label: {
                    Text(Strings.captionPlateSample)
                        .font(.system(size: 13, weight: .heavy, design: .rounded))
                        .foregroundStyle(sample.tint.color)
                        .frame(maxWidth: .infinity)
                        .frame(height: 30)
                        .background {
                            if let fill = sample.plateColor, let plate = style.plate {
                                RoundedRectangle(
                                    cornerRadius: 30 * plate.radius, style: .continuous
                                )
                                .fill(fill)
                            } else {
                                RoundedRectangle(cornerRadius: 9, style: .continuous)
                                    .fill(.white.opacity(0.1))
                                    .overlay {
                                        RoundedRectangle(cornerRadius: 9, style: .continuous)
                                            .strokeBorder(
                                                .white.opacity(0.4),
                                                style: StrokeStyle(lineWidth: 1, dash: [3.5, 3]))
                                    }
                            }
                        }
                        .overlay {
                            RoundedRectangle(cornerRadius: 9, style: .continuous)
                                .strokeBorder(
                                    chosen
                                        ? AnyShapeStyle(Color.oneDayBrand)
                                        : AnyShapeStyle(.white.opacity(0.2)),
                                    lineWidth: chosen ? 2.5 : 1)
                        }
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.captionPlateName(style))
                .accessibilityAddTraits(chosen ? .isSelected : [])
            }
        }
        .accessibilityIdentifier("caption-plates")
    }

    private var buttonRow: some View {
        HStack(spacing: 7) {
            if isMine, canWrite {
                actionButton(
                    "text.badge.plus", Strings.captionAction,
                    accented: !isShared && sendActions.isEmpty,
                    identifier: "moment-caption",
                    action: startNewCaption)
            }
            if isMine {
                if let onReRecord {
                    actionButton(
                        "arrow.counterclockwise", Strings.rerecordShort,
                        accented: false, identifier: "moment-rerecord", action: onReRecord)
                }
                if let onAddTake {
                    actionButton(
                        "plus.rectangle.on.rectangle", Strings.addTakeShort,
                        accented: false, identifier: "moment-add-take", action: onAddTake)
                }
            }
            ForEach(sendActions) { extra in
                actionButton(
                    extra.symbol, extra.title, accented: extra.id == sendActions.first?.id,
                    identifier: extra.id, action: extra.action)
            }
        }
    }

    private var sendActions: [ExtraAction] { extraActions.filter { !$0.isDestructive } }

    private func actionButton(
        _ symbol: String, _ title: String, accented: Bool, identifier: String,
        badge: Int? = nil, action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Image(systemName: symbol)
                    .font(.system(size: 13, weight: .bold))
                Text(title)
                    .font(.system(size: 13.5, weight: .heavy, design: .rounded))
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                if let badge {
                    Text("\(badge)")
                        .font(.system(size: 11, weight: .heavy, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(accented ? OneDay.onBrand.opacity(0.85) : .white.opacity(0.7))
                }
            }
            .foregroundStyle(accented ? OneDay.onBrand : .white)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            .background {
                if accented {
                    Capsule().fill(OneDay.brandHorizontal)
                } else {
                    ZStack {
                        Capsule().fill(.ultraThinMaterial)
                        Capsule().fill(.black.opacity(0.18))
                    }
                    .overlay(Capsule().strokeBorder(.white.opacity(0.22), lineWidth: 1))
                    .environment(\.colorScheme, .dark)
                }
            }
            .shadow(color: .black.opacity(0.18), radius: 8, y: 3)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier(identifier)
    }
}
