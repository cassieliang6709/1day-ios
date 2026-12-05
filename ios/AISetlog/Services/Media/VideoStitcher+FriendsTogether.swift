import AVFoundation
import UIKit

extension VideoStitcher {

    static func buildFriendsTogether(
        loaded: [LoadedClip],
        into composition: AVMutableComposition,
        renderSize: CGSize,
        sourceAspect: CGFloat,
        freezeFrames: [String: Double] = [:],
        dayOrder: [Int]? = nil,
        startAt: CMTime,
        instructions: inout [any AVVideoCompositionInstructionProtocol],
        audioParams: inout [AVMutableAudioMixInputParameters],
        captions: inout [CaptionWindow],
        authorCaptions: inout [AuthorCaptionWindow]
    ) throws {
        let rank = Dictionary((dayOrder ?? []).enumerated().map { ($1, $0) }, uniquingKeysWith: { a, _ in a })
        let groups = Dictionary(grouping: loaded, by: \.day)
            .sorted { (rank[$0.key] ?? Int.max, $0.key) < (rank[$1.key] ?? Int.max, $1.key) }
        var cursor = startAt

        for (day, clips) in groups {
            guard let groupDuration = clips.map(\.duration).max(),
                groupDuration > .zero
            else { continue }
            let end = CMTimeAdd(cursor, groupDuration)
            var placements: [FriendsTogetherPlacement] = []

            let (rows, columns) = grid(for: clips.count, sourceAspect: sourceAspect)
            func edge(_ step: Int, of count: Int, across total: CGFloat) -> CGFloat {
                (total * CGFloat(step) / CGFloat(count)).rounded()
            }
            let volume = max(Float(0.15), Float(0.8) / Float(clips.count))

            for (index, clip) in clips.enumerated() {
                guard
                    let videoTrack = composition.addMutableTrack(
                        withMediaType: .video,
                        preferredTrackID: kCMPersistentTrackID_Invalid)
                else { throw StitchError.compositionFailed }

                let freezeAt = freezeFrames[clip.id]
                for segment in cellSegments(
                    videoRange: clip.videoRange, momentDuration: groupDuration,
                    freezeAt: freezeAt, frameDuration: clip.frameDuration)
                {
                    let at = CMTimeAdd(cursor, segment.offset)
                    try videoTrack.insertTimeRange(
                        segment.source, of: clip.videoTrack, at: at)
                    if segment.duration != segment.source.duration {
                        videoTrack.scaleTimeRange(
                            CMTimeRange(start: at, duration: segment.source.duration),
                            toDuration: segment.duration)
                    }
                }

                let row = index / columns
                let column = index % columns
                let left = edge(column, of: columns, across: renderSize.width)
                let top = edge(row, of: rows, across: renderSize.height)
                let cell = CGRect(
                    x: left,
                    y: top,
                    width: edge(column + 1, of: columns, across: renderSize.width) - left,
                    height: edge(row + 1, of: rows, across: renderSize.height) - top)
                placements.append(
                    FriendsTogetherPlacement(
                        trackID: videoTrack.trackID,
                        cell: cell,
                        orientation: FriendsTogetherPlacement.orientation(
                            for: clip.preferredTransform)))

                for caption in clip.captions {
                    guard let words = caption.trimmedText else { continue }
                    authorCaptions.append(
                        AuthorCaptionWindow(
                            text: words, sticker: caption.placed, cell: cell,
                            start: CMTimeGetSeconds(cursor), end: CMTimeGetSeconds(end)))
                }

                if freezeAt == nil,
                    let audio = clip.audioTrack,
                    let audioTrack = composition.addMutableTrack(
                        withMediaType: .audio,
                        preferredTrackID: kCMPersistentTrackID_Invalid)
                {
                    var audioCursor = cursor
                    while audioCursor < end {
                        let duration = CMTimeMinimum(
                            clip.audioRange.duration,
                            CMTimeSubtract(end, audioCursor))
                        guard duration > .zero else { break }
                        try audioTrack.insertTimeRange(
                            CMTimeRange(start: clip.audioRange.start, duration: duration),
                            of: audio,
                            at: audioCursor)
                        audioCursor = CMTimeAdd(audioCursor, duration)
                    }
                    let params = AVMutableAudioMixInputParameters(track: audioTrack)
                    params.setVolume(volume, at: cursor)
                    audioParams.append(params)
                }
            }

            instructions.append(
                FriendsTogetherInstruction(
                    timeRange: CMTimeRange(start: cursor, end: end),
                    placements: placements))
            captions.append(
                CaptionWindow(
                    day: day,
                    label: clips.first?.label,
                    authorName: nil,
                    captions: [],
                    recordedAt: clips.compactMap(\.recordedAt).max(),
                    emoji: clips.flatMap(\.emoji),
                    comments: clips.flatMap(\.comments),
                    start: CMTimeGetSeconds(cursor),
                    end: CMTimeGetSeconds(end)))
            cursor = end
        }
    }

    struct CellSegment: Equatable {
        let source: CMTimeRange
        let offset: CMTime
        let duration: CMTime
    }

    static func cellSegments(
        videoRange: CMTimeRange,
        momentDuration: CMTime,
        freezeAt: Double?,
        frameDuration: CMTime
    ) -> [CellSegment] {
        guard videoRange.duration > .zero, momentDuration > .zero else { return [] }

        if let freezeAt {
            let fallback = CMTime(value: 1, timescale: 30)
            let oneFrame = CMTimeMinimum(
                frameDuration.isValid && frameDuration > .zero ? frameDuration : fallback,
                videoRange.duration)
            let latest = CMTimeSubtract(videoRange.duration, oneFrame)
            let wanted = CMTime(seconds: max(freezeAt, 0), preferredTimescale: 600)
            let into = CMTimeClampToRange(
                wanted, range: CMTimeRange(start: .zero, duration: latest))
            return [
                CellSegment(
                    source: CMTimeRange(
                        start: CMTimeAdd(videoRange.start, into), duration: oneFrame),
                    offset: .zero,
                    duration: momentDuration)
            ]
        }

        var segments: [CellSegment] = []
        var offset = CMTime.zero
        while offset < momentDuration {
            let duration = CMTimeMinimum(
                videoRange.duration, CMTimeSubtract(momentDuration, offset))
            segments.append(
                CellSegment(
                    source: CMTimeRange(start: videoRange.start, duration: duration),
                    offset: offset,
                    duration: duration))
            offset = CMTimeAdd(offset, duration)
        }
        return segments
    }

    static func kept(_ clips: [DayClip], ids: Set<String>?) -> [DayClip] {
        guard let ids else { return clips }
        return clips.filter { ids.contains($0.id) }
    }

    static func grid(for count: Int, sourceAspect: CGFloat) -> (rows: Int, columns: Int) {
        guard count > 1 else { return (1, 1) }
        if count <= 3 {
            return sourceAspect < 1 ? (1, count) : (count, 1)
        }
        let columns = Int(ceil(sqrt(Double(count))))
        let rows = Int(ceil(Double(count) / Double(columns)))
        return (rows, columns)
    }

    private static let elongationLimit: CGFloat = 2

    static func mosaicRenderSize(
        count: Int, sourceAspect: CGFloat, longEdge: CGFloat
    ) -> CGSize {
        guard sourceAspect.isFinite, sourceAspect > 0, longEdge > 0 else {
            return CGSize(width: 2, height: 2)
        }
        let (rows, columns) = grid(for: max(count, 1), sourceAspect: sourceAspect)
        let mosaic = sourceAspect * CGFloat(columns) / CGFloat(rows)
        let ratio =
            mosaic > elongationLimit || mosaic < 1 / elongationLimit
            ? sourceAspect
            : mosaic
        let raw =
            ratio >= 1
            ? CGSize(width: longEdge, height: longEdge / ratio)
            : CGSize(width: longEdge * ratio, height: longEdge)
        return CGSize(
            width: max((raw.width / 2).rounded(.down) * 2, 2),
            height: max((raw.height / 2).rounded(.down) * 2, 2))
    }

}
