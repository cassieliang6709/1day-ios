import Foundation

extension ChallengeStore {
    func signOut() {
        for challenge in challenges {
            if let code = challenge.roomCode { roomSync.clearRoom(code) }
        }
        forgetMoods()
        account?.signOut()
    }

    func extraTakeRecordNames(in challenge: Challenge, authorID: String) -> [String] {
        guard let code = challenge.roomCode else { return [] }
        var names: Set<String> = []
        for card in challenge.cards {
            for take in card.moreTakes {
                names.insert(
                    RoomAPIClient.clipRecordName(
                        code: code, authorID: authorID, day: card.day, takeID: take.id))
            }
        }
        for clip in roomSync.remoteClips[code] ?? []
        where clip.authorID == authorID
            && RoomAPIClient.takeID(
                fromClipRecordName: clip.id, code: code,
                authorID: authorID, day: clip.day) != nil
        {
            names.insert(clip.id)
        }
        return names.sorted()
    }

    func wipeLocalAccountData() async {
        for challenge in challenges {
            fileStore.deleteClips(challengeID: challenge.id)
            if let code = challenge.roomCode { roomSync.clearRoom(code) }
        }
        challenges = []
        forgetMoods()
        account?.signOut()
        effects.resetNotificationPreferences()
    }
}
