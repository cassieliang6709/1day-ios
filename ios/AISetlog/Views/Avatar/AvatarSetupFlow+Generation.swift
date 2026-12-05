import AVFoundation
import PhotosUI
import SwiftUI
import ImagePlayground
import UIKit

extension AvatarSetupFlow {
    /// 抠图很快，白边动画至少放这么久，不让人干等
    static let minimumDrawSeconds: Double = 3
    nonisolated static let frames = 12

    func start(with image: UIImage) {
        guard let cg = AvatarComposer.upright(image) else {
            error = Strings.avatarFailed
            return
        }
        photo = AvatarHeadExtractor.downscaled(cg, to: AvatarHeadExtractor.workingSide)
        head = nil
        run(minimum: Self.minimumDrawSeconds)
    }

    func newPhoto() {
        work?.cancel()
        photo = nil
        head = nil
        result = nil
        frame = nil
        step = .upload
    }

    private func run(minimum: Double) {
        guard let photo else { return }
        work?.cancel()
        error = nil
        frame = nil
        result = nil
        step = .generating
        work = Task {
            let started = Date.now
            do {
                let made = try await Task.detached(priority: .userInitiated) {
                    try AvatarMaker.makeHead(from: photo)
                }.value
                try Task.checkCancellation()
                head = made
                let layout = AvatarComposer.layout(for: made.head)
                let images = await Task.detached(priority: .userInitiated) { () -> [CGImage] in
                    (0...Self.frames).compactMap {
                        AvatarDecorator.render(
                            head: made.head.image, layout: layout,
                            progress: CGFloat($0) / CGFloat(Self.frames))
                    }
                }.value
                guard let last = images.last else { throw AvatarHeadExtractor.Failure.renderFailed }
                let left = max(minimum - Date.now.timeIntervalSince(started), 2.5)
                let pause = left / Double(images.count)
                for image in images {
                    try Task.checkCancellation()
                    frame = image
                    try await Task.sleep(for: .seconds(pause))
                }
                result = last
                step = .confirm
            } catch is CancellationError {
                return
            } catch {
                Log.media.error("avatar: failed: \(String(describing: error))")
                self.error = Strings.avatarFailed
                step = .upload
            }
        }
    }

    func accept() {
        guard let result, let data = AvatarComposer.pngData(result) else { return }
        AvatarStore.shared.save(pngData: data)
        photo = nil
        head = nil
        step = .done
        Task {
            try? await Task.sleep(for: .seconds(1.3))
            onFinish(true)
        }
    }
}
