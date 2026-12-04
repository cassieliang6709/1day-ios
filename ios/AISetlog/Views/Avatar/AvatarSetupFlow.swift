import AVFoundation
import PhotosUI
import SwiftUI
import ImagePlayground
import UIKit

struct AvatarSetupFlow: View {
    let onFinish: (Bool) -> Void
    var skipLabel: String = Strings.avatarSkip

    enum Step: Equatable { case upload, generating, confirm, done }

    @State var step: Step = .upload
    @State var photo: CGImage?
    @State var head: AvatarHeadResult?
    @State var result: CGImage?
    @State var frame: CGImage?
    @State var error: String?
    @State private var pickerItem: PhotosPickerItem?
    @State private var showsPicker = false
    @State private var showsCamera = false
    @State var work: Task<Void, Never>?
    @State private var showsEmojiPlayground = false
    @State private var showsStickerPicker = false

    var body: some View {
        ZStack {
            OneDayCanvas(seed: 3)
            switch step {
            case .upload: upload
            case .generating: generating
            case .confirm: confirm
            case .done: done
            }
        }
        .animation(.smooth(duration: 0.35), value: step)
        .photosPicker(isPresented: $showsPicker, selection: $pickerItem, matching: .images)
        .onChange(of: pickerItem) { _, item in
            guard let item else { return }
            Task {
                let data = try? await item.loadTransferable(type: Data.self)
                pickerItem = nil
                if let data, let image = UIImage(data: data) { start(with: image) }
            }
        }
        .fullScreenCover(isPresented: $showsCamera) {
            CameraPhotoPicker { image in
                showsCamera = false
                if let image { start(with: image) }
            }
            .ignoresSafeArea()
        }
        .task { startDebugSampleIfAsked() }
        .onDisappear { work?.cancel() }
    }

    private var upload: some View {
        // 小屏（iPhone SE）放不下时可以滚动，不然标题和「取消」会被切掉
        ViewThatFits(in: .vertical) {
            uploadContent
            ScrollView { uploadContent }
                .scrollIndicators(.hidden)
        }
        .sheet(isPresented: $showsStickerPicker) {
            StickerPickerSheet(onPick: useSticker)
                .presentationDetents([.large])
        }
        .modifier(
            PlaygroundSheet(
                isPresented: $showsEmojiPlayground, onImage: useEmojiImage))
    }

    private var uploadContent: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 24)
            Text(Strings.avatarUploadHeadline)
                .font(.system(size: 28, weight: .heavy, design: .rounded))
                .foregroundStyle(OneDay.ink)
                .multilineTextAlignment(.center)
                .padding(.top, 10)

            AvatarPlaceholderCard()
                .frame(width: 240, height: 240)
                .padding(.top, 40)

            if let error {
                Text(error)
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .foregroundStyle(Color.oneDayEmber)
                    .multilineTextAlignment(.center)
                    .padding(.top, 18)
            }

            Spacer(minLength: 24)

            VStack(spacing: 12) {
                // 一排小卡片，三个来源同级（2026-11-21 Cassie：按钮别那么大）
                HStack(spacing: OneDay.Space.s) {
                    AvatarSourceTile(title: Strings.avatarTakePhoto, systemImage: "camera.fill", action: takePhoto)
                        .accessibilityIdentifier("avatar-take-photo")
                    AvatarSourceTile(title: Strings.avatarUseMemoji, systemImage: "face.smiling") {
                        showsStickerPicker = true
                    }
                    .accessibilityIdentifier("avatar-memoji")
                    AvatarSourceTile(title: Strings.avatarPickPhoto, systemImage: "photo.on.rectangle") {
                        showsPicker = true
                    }
                    .accessibilityIdentifier("avatar-pick-photo")
                    if Self.playgroundAvailable {
                        AvatarSourceTile(title: Strings.avatarMakeEmoji, systemImage: "sparkles") {
                            showsEmojiPlayground = true
                        }
                        .accessibilityIdentifier("avatar-genmoji")
                    }
                }
                .fixedSize(horizontal: false, vertical: true)  // 文字折行时几张卡片一样高

                if !AvatarStore.shared.history.isEmpty {
                    Text(Strings.avatarHistory)
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundStyle(OneDay.inkSoft)
                        .padding(.top, 10)
                    ScrollView(.horizontal) {
                        HStack(spacing: 12) {
                            ForEach(AvatarStore.shared.history, id: \.self) { url in
                                Button {
                                    restore(url)
                                } label: {
                                    Group {
                                        if let image = UIImage(contentsOfFile: url.path) {
                                            Image(uiImage: image).resizable().scaledToFit()
                                        }
                                    }
                                    .padding(4)
                                    .frame(width: 56, height: 56)
                                    .background(Circle().fill(AvatarCard<EmptyView>.cardColor))
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel(Strings.avatarUseEarlier)
                            }
                        }
                    }
                    .scrollIndicators(.hidden)
                }

                Text(Strings.avatarOrBuddy)
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .foregroundStyle(OneDay.inkSoft)
                    .padding(.top, 10)
                HStack(spacing: 18) {
                    ForEach(Self.builtInAvatars, id: \.self) { name in
                        Button {
                            pickBuiltIn(name)
                        } label: {
                            Image(name)
                                .resizable()
                                .scaledToFit()
                                .padding(4)
                                .frame(width: 56, height: 56)
                                .background(Circle().fill(AvatarCard<EmptyView>.cardColor))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(Strings.avatarUseBuddy)
                        .accessibilityIdentifier("avatar-builtin-\(name)")
                    }
                }

                Button {
                    onFinish(false)
                } label: {
                    Text(skipLabel)
                        .font(.system(size: 15, weight: .semibold, design: .rounded))
                        .foregroundStyle(OneDay.inkSoft)
                        .frame(minHeight: 44)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("avatar-skip")
            }
            .padding(.bottom, 18)
        }
        .padding(.horizontal, 28)
    }

    private func restore(_ url: URL) {
        AvatarStore.shared.restore(url)
        onFinish(true)
    }

    private func useSticker(_ image: UIImage) {
        showsStickerPicker = false
        guard let cg = AvatarComposer.upright(image), let framed = Self.centred(cg) else {
            error = Strings.avatarFailed
            return
        }
        work?.cancel()
        error = nil
        head = AvatarHeadResult(head: AvatarHead(image: cg, face: nil, cheeks: nil), path: .sticker)
        result = framed
        step = .confirm
    }

    private func useEmojiImage(_ url: URL) {
        guard let image = UIImage(contentsOfFile: url.path) else {
            error = Strings.avatarFailed
            return
        }
        useSticker(image)
    }

    static func centred(_ image: CGImage, side: CGFloat = 768) -> CGImage? {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = false
        let inset = side * 0.06
        let box = CGRect(x: inset, y: inset, width: side - inset * 2, height: side - inset * 2)
        let w = CGFloat(image.width)
        let h = CGFloat(image.height)
        let scale = min(box.width / w, box.height / h)
        let rect = CGRect(
            x: box.midX - w * scale / 2, y: box.midY - h * scale / 2,
            width: w * scale, height: h * scale)
        return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { _ in
            UIImage(cgImage: image).draw(in: rect)
        }.cgImage
    }

    private func takePhoto() {
        guard UIImagePickerController.isSourceTypeAvailable(.camera) else {
            showsPicker = true
            return
        }
        showsCamera = true
    }

    private var generating: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 24)
            Text(Strings.avatarGeneratingHeadline)
                .font(.system(size: 28, weight: .heavy, design: .rounded))
                .foregroundStyle(OneDay.ink)

            AvatarCard {
                if let frame {
                    Image(decorative: frame, scale: 1)
                        .resizable()
                        .scaledToFit()
                        .transition(.opacity)
                        .id(ObjectIdentifier(frame))
                } else if let photo {
                    Image(decorative: photo, scale: 1)
                        .resizable()
                        .scaledToFill()
                        .clipShape(Circle())
                        .padding(36)
                        .opacity(0.85)
                }
            }
            .frame(width: 290, height: 290)
            .animation(.easeInOut(duration: 0.6), value: frame.map(ObjectIdentifier.init))
            .padding(.top, 36)

            Spacer(minLength: 24)
        }
        .padding(.horizontal, 28)
    }

    private var confirm: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 24)
            Text(Strings.avatarConfirmHeadline)
                .font(.system(size: 28, weight: .heavy, design: .rounded))
                .foregroundStyle(OneDay.ink)

            if let result {
                Image(decorative: result, scale: 1)
                    .resizable()
                    .scaledToFit()
                    .frame(maxWidth: 340, maxHeight: 340)
                    .padding(.top, 28)
                    .accessibilityLabel(Strings.avatarAccessibility)
                    .accessibilityIdentifier("avatar-result")
            }

            #if DEBUG
            if UserDefaults.standard.bool(forKey: "debugAvatarPath"), let path = head?.path {
                Text(Self.debugLabel(path))
                    .font(.system(size: 11, weight: .medium, design: .monospaced))
                    .foregroundStyle(OneDay.inkFaint)
                    .padding(.top, 10)
                    .accessibilityIdentifier("avatar-debug-path")
            }
            #endif

            Spacer(minLength: 24)

            VStack(spacing: 12) {
                Button(action: accept) { Text(Strings.avatarConfirm) }
                    .buttonStyle(.primaryAction)
                    .accessibilityIdentifier("avatar-confirm")
                Button(action: newPhoto) {
                    Text(Strings.avatarNewPhoto)
                        .font(.system(size: 15, weight: .semibold, design: .rounded))
                        .foregroundStyle(OneDay.inkSoft)
                        .frame(minHeight: 44)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("avatar-new-photo")
            }
            .padding(.bottom, 18)
        }
        .padding(.horizontal, 28)
    }

    static var playgroundAvailable: Bool {
        if #available(iOS 18.1, *) { return ImagePlaygroundViewController.isAvailable }
        return false
    }

    private var done: some View {
        VStack(spacing: 18) {
            if let result {
                Image(decorative: result, scale: 1)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 120, height: 120)
                    .accessibilityIdentifier("avatar-done")
            }
        }
    }

    static let builtInAvatars = ["OneDayBuddyYellow", "OneDayBuddyBlue", "OneDayBuddyMint"]

    private func pickBuiltIn(_ name: String) {
        guard let cg = UIImage(named: name)?.cgImage else { return }
        work?.cancel()
        result = cg
        accept()
    }

    private func startDebugSampleIfAsked() {
        #if DEBUG
        guard photo == nil, step == .upload,
            let path = UserDefaults.standard.string(forKey: "debugAvatarSample"),
            let image = UIImage(contentsOfFile: path)
        else { return }
        start(with: image)
        #endif
    }

    #if DEBUG
    static func debugLabel(_ path: AvatarPath) -> String {
        switch path {
        case .cutout: return "Vision cut-out"
        case .sticker: return "Memoji / Genmoji sticker"
        }
    }
    #endif
}
