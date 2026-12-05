import AVFoundation
import UIKit

enum VideoStitcher {

    enum Layout: Codable {
        case sequential
        case friendsTogether
    }

    struct TitleCard: Codable {
        let title: String
        let subtitle: String
    }

    enum Aspect: String, Codable, CaseIterable, Identifiable {
        case portrait, landscape, square

        var id: String { rawValue }

        var ratio: CGFloat {
            switch self {
            case .portrait: 9.0 / 16.0
            case .landscape: 16.0 / 9.0
            case .square: 1
            }
        }

        func renderSize(sourceLongEdge: CGFloat) -> CGSize {
            let short = (sourceLongEdge * 9 / 16).rounded()
            let long = sourceLongEdge.rounded()
            let raw: CGSize =
                switch self {
                case .portrait: CGSize(width: short, height: long)
                case .landscape: CGSize(width: long, height: short)
                case .square: CGSize(width: short, height: short)
                }
            return CGSize(
                width: (raw.width / 2).rounded(.down) * 2,
                height: (raw.height / 2).rounded(.down) * 2)
        }
    }

    struct Options: Codable {
        var crossfadeSeconds: Double = 0.35
        var showDayCaptions = true
        var layout: Layout = .sequential
        var titleCard: TitleCard?
        var titleSeconds: Double = 2.2
        var aspect: Aspect?
        var keptClipIDs: Set<String>?
        var freezeFrames: [String: Double] = [:]
        var dayOrder: [Int]?
        static let `default` = Options()
    }

    enum StitchError: LocalizedError {
        case noClips
        case compositionFailed
        case exportFailed(String)

        var errorDescription: String? {
            switch self {
            case .noClips: return "No clips to stitch yet."
            case .compositionFailed: return "Could not build the video composition."
            case .exportFailed(let reason): return "Export failed: \(reason)"
            }
        }
    }

    struct LoadedClip {
        let id: String
        let day: Int
        let label: String?
        let authorName: String?
        let captions: [Caption]
        let recordedAt: Date?
        let emoji: [String]
        let comments: [String]
        let asset: AVURLAsset
        let videoRange: CMTimeRange
        let videoTrack: AVAssetTrack
        let audioTrack: AVAssetTrack?
        let audioRange: CMTimeRange
        let naturalSize: CGSize
        let preferredTransform: CGAffineTransform
        var frameDuration: CMTime = .invalid
        var hasCameraStamp = false
        var shownWhole: CGRect?

        var duration: CMTime { videoRange.duration }

        var orientedSize: CGSize {
            let r = CGRect(origin: .zero, size: naturalSize).applying(preferredTransform)
            return CGSize(width: abs(r.width), height: abs(r.height))
        }
    }

    struct AuthorCaptionWindow {
        let text: String
        let sticker: CaptionSticker
        let cell: CGRect
        let start: Double
        let end: Double
    }

    struct CaptionWindow {
        let day: Int
        let label: String?
        let authorName: String?
        let captions: [Caption]
        let recordedAt: Date?
        let emoji: [String]
        let comments: [String]
        let start: Double
        let end: Double
        var hasCameraStamp = false
        var captionFrame: CGRect?
    }

    static func stitch(
        clips allClips: [DayClip], options: Options = .default,
        progress: (@Sendable (Double) -> Void)? = nil
    ) async throws -> URL {
        let interval = Perf.begin("stitch")
        defer { interval.end() }
        try Task.checkCancellation()
        let clips = kept(allClips, ids: options.keptClipIDs)
        guard !clips.isEmpty else { throw StitchError.noClips }

        #if !targetEnvironment(simulator)
        let drawCaptions = options.showDayCaptions
        let titleCard = options.titleCard
        #endif

        var cameraStamped: Set<String> = []
        for clip in clips where await CameraStyleBaker.hasCameraStamp(clip.url) {
            cameraStamped.insert(clip.id)
        }

        let source = clips
        progress?(0.2)

        var loaded: [LoadedClip] = []
        for clip in source {
            // A missing or unreadable clip is dropped like one without video, so one bad day cannot fail the film.
            do {
                guard let one = try await load(clip, hasCameraStamp: cameraStamped.contains(clip.id)) else { continue }
                loaded.append(one)
            } catch is CancellationError {
                throw CancellationError()
            } catch {
                continue
            }
        }
        guard !loaded.isEmpty else { throw StitchError.noClips }

        let landscapeCount = loaded.filter { $0.orientedSize.width > $0.orientedSize.height }.count
        let majorityLandscape = landscapeCount * 2 > loaded.count
        let firstSize =
            loaded.first { ($0.orientedSize.width > $0.orientedSize.height) == majorityLandscape }?
            .orientedSize ?? loaded[0].orientedSize
        let sourceAspect = firstSize.height > 0 ? firstSize.width / firstSize.height : 1
        let widestMoment: Int =
            switch options.layout {
            case .sequential: 1
            case .friendsTogether:
                Dictionary(grouping: loaded, by: \.day).values.map(\.count).max() ?? 1
            }
        let renderSize =
            options.aspect?
            .renderSize(sourceLongEdge: max(firstSize.width, firstSize.height))
            ?? mosaicRenderSize(
                count: widestMoment, sourceAspect: sourceAspect,
                longEdge: max(firstSize.width, firstSize.height))

        var reframeScratch: [URL] = []
        defer { discard(reframeScratch) }
        if case .sequential = options.layout {
            (loaded, reframeScratch) = try await reframed(loaded, canvas: renderSize)
        }

        #if targetEnvironment(simulator)
        let titleOffset = CMTime.zero
        #else
        let titleOffset =
            titleCard == nil
            ? CMTime.zero
            : CMTime(seconds: options.titleSeconds, preferredTimescale: 600)
        #endif

        let composition = AVMutableComposition()
        var instructions: [any AVVideoCompositionInstructionProtocol] = []
        var audioParams: [AVMutableAudioMixInputParameters] = []
        var captions: [CaptionWindow] = []
        var authorCaptions: [AuthorCaptionWindow] = []

        switch options.layout {
        case .sequential:
            try buildSequential(
                loaded: loaded, into: composition, renderSize: renderSize,
                crossfadeSeconds: options.crossfadeSeconds, startAt: titleOffset,
                instructions: &instructions, audioParams: &audioParams, captions: &captions)
        case .friendsTogether:
            try buildFriendsTogether(
                loaded: loaded, into: composition, renderSize: renderSize,
                sourceAspect: sourceAspect, freezeFrames: options.freezeFrames,
                dayOrder: options.dayOrder,
                startAt: titleOffset, instructions: &instructions,
                audioParams: &audioParams, captions: &captions,
                authorCaptions: &authorCaptions)
        }

        if titleOffset > .zero {
            let inst = AVMutableVideoCompositionInstruction()
            inst.timeRange = CMTimeRange(start: .zero, duration: titleOffset)
            inst.backgroundColor = UIColor.black.cgColor
            inst.layerInstructions = []
            instructions.insert(inst, at: 0)
        }

        let videoComposition = AVMutableVideoComposition()
        videoComposition.renderSize = renderSize
        videoComposition.frameDuration = CMTime(value: 1, timescale: 30)
        videoComposition.instructions = instructions
        if case .friendsTogether = options.layout {
            videoComposition.customVideoCompositorClass = FriendsTogetherCompositor.self
        }

        let audioMix = AVMutableAudioMix()
        audioMix.inputParameters = audioParams

        #if !targetEnvironment(simulator)
        do {
            let videoLayer = CALayer()
            videoLayer.frame = CGRect(origin: .zero, size: renderSize)
            let parentLayer = CALayer()
            parentLayer.frame = videoLayer.frame
            parentLayer.addSublayer(videoLayer)

            if let titleCard {
                addTitleCard(
                    titleCard, to: parentLayer, renderSize: renderSize,
                    duration: options.titleSeconds)
            }
            if drawCaptions {
                let multiAuthor =
                    Set(
                        loaded.compactMap { $0.authorName?.trimmingCharacters(in: .whitespaces) }
                            .filter { !$0.isEmpty }
                    ).count > 1
                for caption in captions {
                    addCaption(caption, to: parentLayer, renderSize: renderSize, showAuthorMark: multiAuthor)
                }
            }
            for caption in authorCaptions {
                addAuthorCaption(caption, to: parentLayer, renderSize: renderSize)
            }
            addWatermark(to: parentLayer, renderSize: renderSize)

            videoComposition.animationTool = AVVideoCompositionCoreAnimationTool(
                postProcessingAsVideoLayer: videoLayer, in: parentLayer)
        }
        #endif

        let outURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("daily_film_\(UUID().uuidString).mp4")

        guard
            let export = AVAssetExportSession(
                asset: composition, presetName: AVAssetExportPresetHighestQuality)
        else { throw StitchError.compositionFailed }

        export.outputURL = outURL
        export.outputFileType = .mp4
        export.videoComposition = videoComposition
        export.audioMix = audioMix

        Log.media.info(
            "stitch: exporting clips=\(String(describing: loaded.count)) renderSize=\(String(describing: renderSize))")
        try await VideoExportSession.run(export) { fraction in
            progress?(0.2 + fraction * 0.8)
        }
        guard export.status == .completed else {
            Log.media.info(
                "stitch: export status=\(String(describing: export.status.rawValue)) error=\(String(describing: export.error))"
            )
            throw StitchError.exportFailed(export.error?.localizedDescription ?? "unknown")
        }
        return outURL
    }

    static func discard(_ urls: [URL]) {
        for url in urls { try? FileManager.default.removeItem(at: url) }
    }

    private static func load(_ clip: DayClip, hasCameraStamp: Bool) async throws -> LoadedClip? {
        let asset = AVURLAsset(url: clip.url)
        guard let video = try await asset.loadTracks(withMediaType: .video).first else { return nil }
        let audio = try await asset.loadTracks(withMediaType: .audio).first
        return LoadedClip(
            id: clip.id,
            day: clip.day, label: clip.label, authorName: clip.authorName,
            captions: clip.captions,
            recordedAt: clip.recordedAt,
            emoji: clip.emoji, comments: clip.comments,
            asset: asset, videoRange: try await video.load(.timeRange), videoTrack: video,
            audioTrack: audio, audioRange: try await audio?.load(.timeRange) ?? .zero,
            naturalSize: try await video.load(.naturalSize),
            preferredTransform: try await video.load(.preferredTransform),
            frameDuration: (try? await video.load(.minFrameDuration)) ?? .invalid,
            hasCameraStamp: hasCameraStamp)
    }

}
