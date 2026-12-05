import SwiftUI
import AVKit
import Observation

@MainActor
@Observable
final class VlogPlayback {
    let player: AVPlayer
    var isPlaying = false
    var current: Double = 0
    var duration: Double = 0
    var isScrubbing = false

    // deinit 不在主线程上，要读它解除观察；那时已经没有别的引用。
    @ObservationIgnored nonisolated(unsafe) private var timeObserver: Any?

    init(url: URL) {
        player = AVPlayer(url: url)
        observe()
    }

    deinit {
        if let timeObserver { player.removeTimeObserver(timeObserver) }
    }

    private func observe() {
        timeObserver = player.addPeriodicTimeObserver(
            forInterval: CMTime(seconds: 0.05, preferredTimescale: 600),
            queue: .main
        ) { [weak self] time in
            MainActor.assumeIsolated {
                guard let self, !self.isScrubbing else { return }
                self.current = time.seconds
                if let itemDuration = self.player.currentItem?.duration.seconds,
                    itemDuration.isFinite, itemDuration > 0
                {
                    self.duration = itemDuration
                }
            }
        }

        NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: player.currentItem,
            queue: .main
        ) { [weak self] _ in
            MainActor.assumeIsolated {
                guard let self else { return }
                self.isPlaying = false
                self.current = self.duration
            }
        }
    }

    func toggle() {
        if isPlaying {
            player.pause()
        } else {
            if duration > 0, current >= duration - 0.05 { seek(to: 0) }
            player.play()
        }
        isPlaying.toggle()
    }

    func seek(to seconds: Double) {
        current = seconds
        player.seek(
            to: CMTime(seconds: seconds, preferredTimescale: 600),
            toleranceBefore: .zero, toleranceAfter: .zero)
    }

    func pause() {
        player.pause()
        isPlaying = false
    }

    var progress: Double {
        guard duration > 0 else { return 0 }
        return min(max(current / duration, 0), 1)
    }

    static func timecode(_ seconds: Double) -> String {
        guard seconds.isFinite, seconds >= 0 else { return "0:00" }
        let total = Int(seconds.rounded())
        return String(format: "%d:%02d", total / 60, total % 60)
    }
}

struct VlogPlayer: View {
    @AppStorage(AppLanguage.storageKey) private var appLanguage: AppLanguage = .system

    let url: URL
    var aspectRatio: CGFloat = 9 / 16
    var autoplay = true

    @State private var playback: VlogPlayback
    @State private var showsChrome = true
    @State private var expanded = false
    @State private var measuredAspect: CGFloat?

    private var shape: CGFloat { measuredAspect ?? aspectRatio }

    init(url: URL, aspectRatio: CGFloat = 9 / 16, autoplay: Bool = true) {
        self.url = url
        self.aspectRatio = aspectRatio
        self.autoplay = autoplay
        _playback = State(initialValue: VlogPlayback(url: url))
    }

    var body: some View {
        PlayerSurface(player: playback.player)
            .aspectRatio(shape, contentMode: .fit)
            .task(id: url) { measuredAspect = await ClipGeometry.aspect(of: url) }
            .background(Color.black)
            .clipShape(RoundedRectangle(cornerRadius: OneDay.Radius.card, style: .continuous))
            .onTapGesture {
                withAnimation(OneDay.Motion.snap) { showsChrome.toggle() }
            }
            .overlay(alignment: .bottom) {
                if showsChrome {
                    controls
                        .padding(10)
                        .transition(.opacity.combined(with: .move(edge: .bottom)))
                }
            }
            .overlay {
                if !playback.isPlaying { bigPlayButton }
            }
            .overlay {
                RoundedRectangle(cornerRadius: OneDay.Radius.card, style: .continuous)
                    .strokeBorder(.white.opacity(0.14), lineWidth: 1)
            }
            .oneDaySoftShadow(strength: 1.2)
            .onAppear {
                guard autoplay else { return }
                playback.toggle()
            }
            .onDisappear { playback.pause() }
            .fullScreenCover(isPresented: $expanded) {
                FullscreenFilm(url: url) { expanded = false }
            }
    }

    private var bigPlayButton: some View {
        Button {
            playback.toggle()
        } label: {
            Image(systemName: "play.fill")
                .font(.system(size: 24))
                .foregroundStyle(OneDay.brandText)
                .frame(width: 62, height: 62)
                .background(.ultraThinMaterial, in: Circle())
                .overlay(Circle().strokeBorder(.white.opacity(0.6), lineWidth: 1))
                .oneDaySoftShadow()
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Strings.play)
        .transition(.scale.combined(with: .opacity))
    }

    private var controls: some View {
        HStack(spacing: 12) {
            Button {
                playback.toggle()
            } label: {
                Image(systemName: playback.isPlaying ? "pause.fill" : "play.fill")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: 30, height: 30)
                    .background(.white.opacity(0.2), in: Circle())
                    .contentTransition(.symbolEffect(.replace))
                    .frame(width: Self.hitTarget, height: Self.hitTarget)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .padding(-(Self.hitTarget - 30) / 2)
            .accessibilityLabel(playback.isPlaying ? Strings.pause : Strings.play)

            Scrubber(playback: playback)

            Text("\(VlogPlayback.timecode(playback.current)) / \(VlogPlayback.timecode(playback.duration))")
                .font(OneDay.Font.micro)
                .monospacedDigit()
                .lineLimit(1)
                .fixedSize()
                .foregroundStyle(.white.opacity(0.85))
                .accessibilityHidden(true)

            Button {
                expanded = true
            } label: {
                Image(systemName: "arrow.up.left.and.arrow.down.right")
                    .font(OneDay.Font.rounded(.caption, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: Self.hitTarget, height: Self.hitTarget)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .padding(-(Self.hitTarget - 16) / 2)
            .accessibilityLabel(Strings.fullScreen)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 9)
        .background(.ultraThinMaterial, in: Capsule())
        .environment(\.colorScheme, .dark)
    }

    private static let hitTarget: CGFloat = 44
}

private struct Scrubber: View {
    @Bindable var playback: VlogPlayback
    @GestureState private var isDragging = false

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            ZStack(alignment: .leading) {
                Capsule().fill(.white.opacity(0.25))
                Capsule()
                    .fill(.white)
                    .frame(width: max(width * playback.progress, 3))
            }
            .frame(height: isDragging ? 7 : 4)
            .frame(maxHeight: .infinity)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .updating($isDragging) { _, state, _ in state = true }
                    .onChanged { value in
                        guard playback.duration > 0 else { return }
                        playback.isScrubbing = true
                        let ratio = min(max(value.location.x / width, 0), 1)
                        playback.current = ratio * playback.duration
                    }
                    .onEnded { _ in
                        playback.seek(to: playback.current)
                        playback.isScrubbing = false
                    }
            )
            .animation(OneDay.Motion.snap, value: isDragging)
        }
        .frame(height: 22)
        .accessibilityElement()
        .accessibilityLabel(Strings.playbackPosition)
        .accessibilityValue(
            "\(VlogPlayback.timecode(playback.current)) / \(VlogPlayback.timecode(playback.duration))"
        )
        .accessibilityAdjustableAction { direction in
            guard playback.duration > 0 else { return }
            let step: Double
            switch direction {
            case .increment: step = 1
            case .decrement: step = -1
            @unknown default: return
            }
            playback.seek(to: min(max(playback.current + step, 0), playback.duration))
        }
    }
}

private struct PlayerSurface: UIViewRepresentable {
    let player: AVPlayer

    final class LayerView: UIView {
        override class var layerClass: AnyClass { AVPlayerLayer.self }
        // layerClass 已经声明成这个类型，强转一定成功。
        // swift-format-ignore: NeverForceUnwrap
        var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
    }

    func makeUIView(context: Context) -> LayerView {
        let view = LayerView()
        view.backgroundColor = .black
        view.playerLayer.videoGravity = .resizeAspect
        view.playerLayer.player = player
        return view
    }

    func updateUIView(_ uiView: LayerView, context: Context) {
        if uiView.playerLayer.player !== player {
            uiView.playerLayer.player = player
        }
    }
}

private struct FullscreenFilm: View {
    let url: URL
    let onClose: () -> Void

    @State private var player: AVPlayer?

    var body: some View {
        ZStack(alignment: .topLeading) {
            Color.black.ignoresSafeArea()
            VideoPlayer(player: player)
                .ignoresSafeArea()
            IconBubble(systemName: "xmark", label: Strings.close, overVideo: true, action: onClose)
                .padding(18)
        }
        .onAppear {
            let player = AVPlayer(url: url)
            self.player = player
            player.play()
        }
        .onDisappear { player?.pause() }
    }
}
