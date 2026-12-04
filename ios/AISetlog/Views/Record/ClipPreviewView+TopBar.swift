import SwiftUI

extension ClipPreviewView {
    var top: some View {
        ZStack {
            positionChip
            HStack {
                IconBubble(systemName: "xmark", overVideo: true) {
                    commitCaption()
                    dismiss()
                }
                .accessibilityLabel(Strings.close)
                .accessibilityIdentifier("moment-close")
                Spacer(minLength: 0)
                topTrailing
            }
        }
    }

    @ViewBuilder
    private var topTrailing: some View {
        if editingCaption {
            Button(action: commitCaption) {
                Text(Strings.done)
                    .font(.system(size: 15, weight: .heavy, design: .rounded))
                    .foregroundStyle(OneDay.onBrand)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(Capsule().fill(OneDay.brandHorizontal))
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("caption-done")
        } else {
            HStack(spacing: 8) {
                if isShared {
                    IconBubble(systemName: "bubble.left.fill", label: Strings.chatShort, overVideo: true) {
                        showComments = true
                    }
                    .overlay(alignment: .topTrailing) {
                        if !comments.isEmpty {
                            Text("\(comments.count)")
                                .font(.system(size: 10, weight: .heavy, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(OneDay.onBrand)
                                .padding(.horizontal, 5)
                                .frame(minWidth: 17, minHeight: 17)
                                .background(Capsule().fill(Color.oneDayBrand))
                                .offset(x: 2, y: -2)
                                .allowsHitTesting(false)
                        }
                    }
                    .accessibilityIdentifier("moment-chat")
                }
                let destructive = extraActions.filter(\.isDestructive)
                if !destructive.isEmpty {
                    Menu {
                        ForEach(destructive) { extra in
                            Button(role: .destructive, action: extra.action) {
                                Label(extra.title, systemImage: extra.symbol)
                            }
                            .accessibilityIdentifier(extra.id)
                        }
                    } label: {
                        Image(systemName: "ellipsis")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(.white)
                            .frame(width: 38, height: 38)
                            .background(.black.opacity(0.32), in: Circle())
                    }
                    .accessibilityLabel(Strings.moreLabel)
                    .accessibilityIdentifier("moment-more")
                }
            }
        }
    }

    @ViewBuilder
    private var positionChip: some View {
        let parts = [
            momentCount > 0 ? "\(day) / \(momentCount)" : nil,
            showsPrompt ? localizedMomentTitle : nil,
        ].compactMap { $0 }

        if !parts.isEmpty {
            Text(parts.joined(separator: "  ·  "))
                .font(.system(size: 13, weight: .heavy, design: .rounded))
                .foregroundStyle(.white)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
                .padding(.horizontal, 14)
                .padding(.vertical, 7)
                .background(.black.opacity(0.34), in: Capsule())
                .padding(.horizontal, 54)
        }
    }

    var commentsSheet: some View {
        Group {
            if let challengeID {
                RoomChatView(
                    challengeID: challengeID,
                    moment: day)
            }
        }
        .presentationDetents([.large])
        .presentationBackground(Color.oneDayMist)
    }
}
