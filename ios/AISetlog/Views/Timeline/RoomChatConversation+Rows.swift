import SwiftUI

extension RoomChatConversation {
    func timeSeparator(_ date: Date) -> some View {
        Text(date, format: .dateTime.month().day().hour().minute())
            .font(.system(size: 11, weight: .semibold, design: .rounded))
            .foregroundStyle(OneDay.inkFaint)
            .frame(maxWidth: .infinity)
            .padding(.top, 4)
    }

    private static let avatarSize: CGFloat = 26

    func bubble(_ entry: RoomChatEntry, namesAuthor: Bool, startsRun: Bool) -> some View {
        let mine = isMine(entry)
        return HStack(alignment: .top, spacing: 8) {
            if mine {
                Spacer(minLength: 40)
            } else {
                Group {
                    if startsRun {
                        MemberFace(
                            id: entry.message.authorID, name: entry.message.authorName,
                            size: Self.avatarSize, showsMood: false)
                    } else {
                        Color.clear
                    }
                }
                .frame(width: Self.avatarSize, height: Self.avatarSize)
                .accessibilityHidden(true)
                .padding(.top, namesAuthor ? 19 : 0)
            }
            VStack(alignment: mine ? .trailing : .leading, spacing: 5) {
                if namesAuthor {
                    Text(entry.message.authorName)
                        .font(.system(size: 11.5, weight: .bold, design: .rounded))
                        .foregroundStyle(Identity.tint(for: entry.message.authorName))
                }
                VStack(alignment: .leading, spacing: 7) {
                    if let context = entry.message.moment {
                        quote(context, mine: mine)
                    }
                    Text(entry.message.text)
                        .font(.system(size: 15, weight: .medium, design: .rounded))
                        .textSelection(.enabled)
                }
                .padding(.horizontal, 13)
                .padding(.vertical, 10)
                .foregroundStyle(mine ? OneDay.onBrand : OneDay.ink)
                .background {
                    let shape = UnevenRoundedRectangle(
                        cornerRadii: .init(
                            topLeading: 17,
                            bottomLeading: mine ? 17 : 5,
                            bottomTrailing: mine ? 5 : 17,
                            topTrailing: 17),
                        style: .continuous)
                    if mine {
                        shape.fill(OneDay.brandHorizontal)
                    } else {
                        shape.fill(OneDay.surface)
                            .overlay { shape.strokeBorder(OneDay.hairline, lineWidth: 1) }
                    }
                }
                .oneDaySoftShadow(strength: mine ? 0 : 0.5)
                .contextMenu {
                    if mine && entry.delivery == .sent {
                        Button(Strings.chatDeleteMessage, role: .destructive) {
                            deletionCandidate = entry.id
                        }.disabled(session.deletingIDs.contains(entry.id))
                    }
                }
                if mine { deliveryLine(entry) }
            }
            if !mine { Spacer(minLength: 40) }
        }
    }

    private static let clipThumbSize = CGSize(width: 116, height: 154)

    func clipRow(_ event: RoomChatClipEvent) -> some View {
        let mine = event.isMine
        return HStack(alignment: .top, spacing: 8) {
            if mine {
                Spacer(minLength: 40)
            } else {
                AvatarDot(name: event.authorName, size: Self.avatarSize)
                    .frame(width: Self.avatarSize, height: Self.avatarSize)
                    .accessibilityHidden(true)
            }
            VStack(alignment: mine ? .trailing : .leading, spacing: 6) {
                Text(Strings.chatClipEvent(name: event.authorName, moment: event.momentTitle))
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .foregroundStyle(mine ? OneDay.inkSoft : Identity.tint(for: event.authorName))
                    .lineLimit(2)
                    .multilineTextAlignment(mine ? .trailing : .leading)
                Button {
                    if let onOpenMoment { onOpenMoment(event.day) } else { playing = event }
                } label: {
                    ClipTile(url: event.url, refreshToken: event.recordedAt, scrim: true)
                        .frame(width: Self.clipThumbSize.width, height: Self.clipThumbSize.height)
                        .overlay {
                            Image(systemName: "play.fill")
                                .font(.system(size: 20, weight: .bold))
                                .foregroundStyle(.white.opacity(0.9))
                                .shadow(color: .black.opacity(0.35), radius: 3, y: 1)
                        }
                        .overlay(alignment: .bottomLeading) {
                            Text(event.recordedAt.formatted(.roomClock))
                                .font(.system(size: 20, weight: .heavy, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(.white)
                                .shadow(color: .black.opacity(0.35), radius: 3, y: 1)
                                .padding(OneDay.Space.s)
                        }
                }
                .buttonStyle(.plain)
                .accessibilityLabel(
                    "\(Strings.chatClipEvent(name: event.authorName, moment: event.momentTitle)), "
                        + event.recordedAt.formatted(date: .omitted, time: .shortened)
                )
                .accessibilityIdentifier("chat-clip")
            }
            if !mine { Spacer(minLength: 40) }
        }
    }

    func clipPlayer(_ event: RoomChatClipEvent) -> some View {
        ZStack(alignment: .topTrailing) {
            Color.black.ignoresSafeArea()
            LoopingClipPlayer(url: event.url, refreshToken: event.recordedAt)
                .aspectRatio(9 / 16, contentMode: .fit)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            Button {
                playing = nil
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: 44, height: 44)
                    .background(.ultraThinMaterial, in: Circle())
            }
            .accessibilityLabel(Strings.done)
            .padding(16)
        }
    }

    @ViewBuilder
    private func deliveryLine(_ entry: RoomChatEntry) -> some View {
        Group {
            if session.deletingIDs.contains(entry.id) {
                Text(Strings.chatDeleting)
            } else {
                switch entry.delivery {
                case .sending where entry.id == myLatestID:
                    Text(Strings.chatSending)
                case .failed:
                    Button(Strings.chatFailedRetry) {
                        Task { await session.retry(entry.id) }
                    }
                    .frame(minHeight: 44)
                default:
                    EmptyView()
                }
            }
        }
        .font(.system(size: 10.5, weight: .semibold, design: .rounded))
        .foregroundStyle(OneDay.inkFaint)
    }

    @ViewBuilder
    private func quote(_ day: Int, mine: Bool) -> some View {
        let rule = mine ? Color.white.opacity(0.55) : Color.oneDayLavender
        let ink = mine ? Color.white.opacity(0.9) : OneDay.inkSoft
        let label = HStack(spacing: 5) {
            Text(quoteLabel(day))
                .font(.system(size: 11.5, weight: .bold, design: .rounded))
                .foregroundStyle(ink)
                .lineLimit(1)
            if onOpenMoment != nil {
                Image(systemName: "arrow.up.right")
                    .font(.system(size: 9, weight: .black))
                    .foregroundStyle(ink)
            }
        }
        .padding(.leading, 7)
        .overlay(alignment: .leading) {
            Capsule().fill(rule).frame(width: 2.5)
        }

        if let onOpenMoment {
            Button {
                onOpenMoment(day)
            } label: {
                label
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("chat-moment-quote")
        } else {
            label
        }
    }
}
