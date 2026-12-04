import SwiftUI

struct RoomSendList: View {
    let rooms: [Challenge]
    @Binding var picked: Set<UUID>

    var body: some View {
        if !rooms.isEmpty {
            ScrollView {
                VStack(spacing: 6) {
                    ForEach(rooms) { room in row(room) }
                }
            }
            .frame(maxHeight: min(CGFloat(rooms.count) * 50, 150))
            .scrollBounceBehavior(.basedOnSize)
        }
    }

    private func row(_ room: Challenge) -> some View {
        let on = picked.contains(room.id)
        return Button {
            if on { picked.remove(room.id) } else { picked.insert(room.id) }
        } label: {
            HStack(spacing: 10) {
                Image(systemName: on ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundStyle(on ? Color.oneDayBrand : OneDay.inkFaint)
                Text(ChallengePresenter(challenge: room).displayTitle)
                    .font(.system(size: 15, weight: .bold, design: .rounded))
                    .foregroundStyle(OneDay.ink)
                    .lineLimit(1)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 14)
            .frame(minHeight: 44)
            .background(OneDay.surface, in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? .isSelected : [])
        .accessibilityIdentifier("send-room-row")
    }
}
