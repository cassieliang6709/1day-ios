import AVFoundation
import UIKit

extension VideoStitcher {

    struct Placement {
        let clip: LoadedClip
        let start: CMTime
        let trackIndex: Int
        var end: CMTime { CMTimeAdd(start, clip.duration) }
    }

    static func buildSequential(
        loaded: [LoadedClip],
        into composition: AVMutableComposition,
        renderSize: CGSize,
        crossfadeSeconds: Double,
        startAt: CMTime,
        instructions: inout [any AVVideoCompositionInstructionProtocol],
        audioParams: inout [AVMutableAudioMixInputParameters],
        captions: inout [CaptionWindow]
    ) throws {
        var fade = CMTime(seconds: crossfadeSeconds, preferredTimescale: 600)
        if let shortest = loaded.map(\.duration).min() {
            let cap = CMTimeMultiplyByFloat64(shortest, multiplier: 0.45)
            if fade > cap { fade = cap }
        }
        if loaded.count == 1 { fade = .zero }

        var videoTracks: [AVMutableCompositionTrack] = []
        var audioTracks: [AVMutableCompositionTrack] = []
        for _ in 0..<2 {
            guard
                let v = composition.addMutableTrack(
                    withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid),
                let a = composition.addMutableTrack(
                    withMediaType: .audio, preferredTrackID: kCMPersistentTrackID_Invalid)
            else { throw StitchError.compositionFailed }
            videoTracks.append(v)
            audioTracks.append(a)
        }

        var placements: [Placement] = []
        var cursor = startAt
        for (i, clip) in loaded.enumerated() {
            let trackIndex = i % 2
            try videoTracks[trackIndex].insertTimeRange(clip.videoRange, of: clip.videoTrack, at: cursor)
            if let audio = clip.audioTrack {
                let audioDuration = CMTimeMinimum(clip.audioRange.duration, clip.duration)
                let audioRange = CMTimeRange(start: clip.audioRange.start, duration: audioDuration)
                try audioTracks[trackIndex].insertTimeRange(audioRange, of: audio, at: cursor)
            }
            placements.append(Placement(clip: clip, start: cursor, trackIndex: trackIndex))
            cursor = CMTimeAdd(cursor, clip.duration)
            if i < loaded.count - 1 { cursor = CMTimeSubtract(cursor, fade) }
        }

        for (i, p) in placements.enumerated() {
            let isFirst = i == 0
            let isLast = i == placements.count - 1
            let visibleStart = isFirst ? p.start : CMTimeAdd(p.start, fade)
            let visibleEnd = isLast ? p.end : CMTimeSubtract(p.end, fade)

            if visibleEnd > visibleStart {
                let inst = AVMutableVideoCompositionInstruction()
                inst.timeRange = CMTimeRange(start: visibleStart, end: visibleEnd)
                let layer = AVMutableVideoCompositionLayerInstruction(
                    assetTrack: videoTracks[p.trackIndex])
                layer.setTransform(
                    fillTransform(for: p.clip, into: CGRect(origin: .zero, size: renderSize)),
                    at: visibleStart)
                inst.layerInstructions = [layer]
                instructions.append(inst)
            }

            if !isLast, fade > .zero {
                let next = placements[i + 1]
                let overlap = CMTimeRange(start: next.start, duration: fade)
                let inst = AVMutableVideoCompositionInstruction()
                inst.timeRange = overlap
                let outgoing = AVMutableVideoCompositionLayerInstruction(
                    assetTrack: videoTracks[p.trackIndex])
                outgoing.setTransform(
                    fillTransform(for: p.clip, into: CGRect(origin: .zero, size: renderSize)),
                    at: next.start)
                outgoing.setOpacityRamp(fromStartOpacity: 1, toEndOpacity: 0, timeRange: overlap)
                let incoming = AVMutableVideoCompositionLayerInstruction(
                    assetTrack: videoTracks[next.trackIndex])
                incoming.setTransform(
                    fillTransform(for: next.clip, into: CGRect(origin: .zero, size: renderSize)),
                    at: next.start)
                inst.layerInstructions = [outgoing, incoming]
                instructions.append(inst)
            }

            let fadeSeconds = CMTimeGetSeconds(fade)
            captions.append(
                CaptionWindow(
                    day: p.clip.day, label: p.clip.label, authorName: p.clip.authorName,
                    captions: p.clip.captions,
                    recordedAt: p.clip.recordedAt, emoji: p.clip.emoji, comments: p.clip.comments,
                    start: isFirst ? CMTimeGetSeconds(p.start) : CMTimeGetSeconds(p.start) + fadeSeconds,
                    end: isLast ? CMTimeGetSeconds(p.end) : CMTimeGetSeconds(p.end) - fadeSeconds,
                    hasCameraStamp: p.clip.hasCameraStamp,
                    captionFrame: p.clip.shownWhole))
        }

        var params: [Int: AVMutableAudioMixInputParameters] = [:]
        for (index, track) in audioTracks.enumerated() {
            if track.segments.isEmpty {
                composition.removeTrack(track)
            } else {
                params[index] = AVMutableAudioMixInputParameters(track: track)
            }
        }
        guard !params.isEmpty else { return }

        for (i, p) in placements.enumerated() {
            guard let track = params[p.trackIndex] else { continue }
            if i == 0 {
                track.setVolume(1, at: .zero)
            } else if fade > .zero {
                track.setVolumeRamp(
                    fromStartVolume: 0, toEndVolume: 1,
                    timeRange: CMTimeRange(start: p.start, duration: fade))
            } else {
                track.setVolume(1, at: p.start)
            }
            if i < placements.count - 1, fade > .zero {
                track.setVolumeRamp(
                    fromStartVolume: 1, toEndVolume: 0,
                    timeRange: CMTimeRange(start: placements[i + 1].start, duration: fade))
            }
        }
        audioParams.append(contentsOf: params.values)
    }

    private static func fillTransform(for clip: LoadedClip, into rect: CGRect) -> CGAffineTransform {
        let r = CGRect(origin: .zero, size: clip.naturalSize).applying(clip.preferredTransform)
        var transform = clip.preferredTransform.concatenating(
            CGAffineTransform(translationX: -r.minX, y: -r.minY))
        let oriented = CGSize(width: abs(r.width), height: abs(r.height))
        let scale = max(rect.width / oriented.width, rect.height / oriented.height)
        transform = transform.concatenating(CGAffineTransform(scaleX: scale, y: scale))
        let scaled = CGSize(width: oriented.width * scale, height: oriented.height * scale)
        transform = transform.concatenating(
            CGAffineTransform(
                translationX: rect.minX + (rect.width - scaled.width) / 2,
                y: rect.minY + (rect.height - scaled.height) / 2))
        return transform
    }

    enum SequentialFraming: Equatable {
        case fill
        case fitOnBed(subject: CGRect)
    }

    static func sequentialFraming(orientedSize: CGSize, canvas: CGSize) -> SequentialFraming {
        guard orientedSize.width > 0, orientedSize.height > 0,
            !FriendsTogetherCompositor.coversByCropping(
                oriented: orientedSize, cell: canvas)
        else { return .fill }
        let fit = min(canvas.width / orientedSize.width, canvas.height / orientedSize.height)
        return .fitOnBed(
            subject: FriendsTogetherCompositor.frame(
                of: orientedSize, scaledBy: fit,
                centredIn: CGRect(origin: .zero, size: canvas)))
    }

    static func reframed(
        _ loaded: [LoadedClip], canvas: CGSize
    ) async throws -> (clips: [LoadedClip], scratch: [URL]) {
        var out: [LoadedClip] = []
        var scratch: [URL] = []
        for clip in loaded {
            guard
                case .fitOnBed(let subject) = sequentialFraming(
                    orientedSize: clip.orientedSize, canvas: canvas)
            else {
                out.append(clip)
                continue
            }
            do {
                let url = try await bedCopy(of: clip, canvas: canvas)
                scratch.append(url)
                var copy = try await reloaded(clip, from: url)
                copy.shownWhole = subject
                out.append(copy)
            } catch is CancellationError {
                discard(scratch)
                throw CancellationError()
            } catch {
                Log.media.error(
                    "stitch: reframe failed for day \(String(describing: clip.day)): \(String(describing: error))")
                out.append(clip)
            }
        }
        return (out, scratch)
    }

    private static func bedCopy(of clip: LoadedClip, canvas: CGSize) async throws -> URL {
        let composition = AVMutableComposition()
        guard
            let video = composition.addMutableTrack(
                withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid)
        else { throw StitchError.compositionFailed }
        try video.insertTimeRange(clip.videoRange, of: clip.videoTrack, at: .zero)
        if let audio = clip.audioTrack,
            let track = composition.addMutableTrack(
                withMediaType: .audio, preferredTrackID: kCMPersistentTrackID_Invalid)
        {
            let duration = CMTimeMinimum(clip.audioRange.duration, clip.duration)
            try track.insertTimeRange(
                CMTimeRange(start: clip.audioRange.start, duration: duration),
                of: audio, at: .zero)
        }

        let videoComposition = AVMutableVideoComposition()
        videoComposition.renderSize = canvas
        videoComposition.frameDuration = CMTime(value: 1, timescale: 30)
        videoComposition.customVideoCompositorClass = FriendsTogetherCompositor.self
        videoComposition.instructions = [
            FriendsTogetherInstruction(
                timeRange: CMTimeRange(start: .zero, duration: clip.duration),
                placements: [
                    FriendsTogetherPlacement(
                        trackID: video.trackID,
                        cell: CGRect(origin: .zero, size: canvas),
                        orientation: FriendsTogetherPlacement.orientation(
                            for: clip.preferredTransform))
                ])
        ]

        let url = FileManager.default.temporaryDirectory
            .appendingPathComponent("reframed_\(UUID().uuidString).mov")
        guard
            let export = AVAssetExportSession(
                asset: composition, presetName: AVAssetExportPresetHighestQuality)
        else { throw StitchError.compositionFailed }
        export.outputURL = url
        export.outputFileType = .mov
        export.videoComposition = videoComposition
        try await VideoExportSession.run(export)
        guard export.status == .completed else {
            try? FileManager.default.removeItem(at: url)
            throw StitchError.exportFailed(export.error?.localizedDescription ?? "unknown")
        }
        return url
    }

    private static func reloaded(_ clip: LoadedClip, from url: URL) async throws -> LoadedClip {
        let asset = AVURLAsset(url: url)
        guard let video = try await asset.loadTracks(withMediaType: .video).first
        else { throw StitchError.compositionFailed }
        let audio = try await asset.loadTracks(withMediaType: .audio).first
        return LoadedClip(
            id: clip.id,
            day: clip.day, label: clip.label, authorName: clip.authorName,
            captions: clip.captions,
            recordedAt: clip.recordedAt,
            emoji: clip.emoji, comments: clip.comments,
            asset: asset,
            videoRange: try await video.load(.timeRange),
            videoTrack: video,
            audioTrack: audio,
            audioRange: try await audio?.load(.timeRange) ?? .zero,
            naturalSize: try await video.load(.naturalSize),
            preferredTransform: try await video.load(.preferredTransform),
            frameDuration: (try? await video.load(.minFrameDuration)) ?? .invalid,
            hasCameraStamp: clip.hasCameraStamp)
    }

}
