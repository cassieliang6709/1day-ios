import AVFoundation
import PhotosUI
import SwiftUI
import ImagePlayground
import UIKit

struct AvatarCard<Content: View>: View {
    @ViewBuilder let content: () -> Content

    static var cardColor: Color { Color(uiColor: UIColor(hex: 0xFDF3D8)) }

    var body: some View {
        ZStack { content() }
            .padding(14)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Self.cardColor, in: RoundedRectangle(cornerRadius: 36, style: .continuous))
            .oneDaySoftShadow(strength: 0.6)
    }
}

struct AvatarPlaceholderCard: View {
    var body: some View {
        ZStack {
            Circle()
                .fill(AvatarCard<EmptyView>.cardColor)
            Circle()
                .strokeBorder(style: StrokeStyle(lineWidth: 3, dash: [8, 8]))
                .foregroundStyle(OneDay.inkFaint)
            Image(systemName: "face.smiling")
                .font(.system(size: 72, weight: .regular))
                .foregroundStyle(OneDay.inkFaint)
        }
        .accessibilityHidden(true)
    }
}

struct CameraPhotoPicker: UIViewControllerRepresentable {
    let onDone: (UIImage?) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.cameraCaptureMode = .photo
        if UIImagePickerController.isCameraDeviceAvailable(.front) { picker.cameraDevice = .front }
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ controller: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(onDone: onDone) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onDone: (UIImage?) -> Void
        init(onDone: @escaping (UIImage?) -> Void) { self.onDone = onDone }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            let image = info[.originalImage] as? UIImage
            onDone(picker.cameraDevice == .front ? image.map(Self.mirrored) : image)
        }

        private static func mirrored(_ image: UIImage) -> UIImage {
            let format = UIGraphicsImageRendererFormat()
            format.scale = image.scale
            return UIGraphicsImageRenderer(size: image.size, format: format)
                .image { context in
                    context.cgContext.translateBy(x: image.size.width, y: 0)
                    context.cgContext.scaleBy(x: -1, y: 1)
                    image.draw(at: .zero)
                }
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { onDone(nil) }
    }
}

struct AvatarSourceTile: View {
    let title: String
    let systemImage: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: OneDay.Space.xs) {
                Image(systemName: systemImage)
                    .font(OneDay.Font.rounded(.title3, weight: .semibold))
                    .foregroundStyle(OneDay.brandText)
                Text(title)
                    .font(OneDay.Font.caption)
                    .foregroundStyle(OneDay.ink)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.85)
            }
            .padding(.vertical, OneDay.Space.m)
            .padding(.horizontal, OneDay.Space.xs)
            .frame(maxWidth: .infinity, minHeight: 76, maxHeight: .infinity)
            .background(
                Color.oneDayBrand.opacity(0.12),
                in: RoundedRectangle(cornerRadius: OneDay.Radius.chip, style: .continuous)
            )
            .contentShape(RoundedRectangle(cornerRadius: OneDay.Radius.chip, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}

struct PlaygroundSheet: ViewModifier {
    @Binding var isPresented: Bool
    let onImage: (URL) -> Void

    @ViewBuilder
    func body(content: Content) -> some View {
        // `.emoji` only exists in the iOS 27 SDK (Xcode 27, Swift 6.4). Older Xcode, such as the
        // 26.x on GitHub's macOS runners, builds without it and shows the default styles.
        #if compiler(>=6.4)
        if #available(iOS 26.4, *) {
            sheet(content)
                .imagePlaygroundGenerationStyle(.emoji, in: [.emoji])
                .imagePlaygroundPersonalizationPolicy(.enabled)
        } else {
            fallback(content)
        }
        #else
        fallback(content)
        #endif
    }

    @ViewBuilder
    private func fallback(_ content: Content) -> some View {
        if #available(iOS 18.1, *) {
            sheet(content)
        } else {
            content
        }
    }

    @available(iOS 18.1, *)
    private func sheet(_ content: Content) -> some View {
        content.imagePlaygroundSheet(
            isPresented: $isPresented,
            concepts: [],
            sourceImage: nil,
            onCompletion: onImage)
    }
}

/// 在表情键盘里挑 Memoji 或普通 emoji。挑好后点「用这个」，键盘收起，进确认页。
struct StickerPickerSheet: View {
    let onPick: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var picked: UIImage?
    @State private var focused = true

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button(Strings.cancel) { dismiss() }
                    .foregroundStyle(OneDay.inkSoft)
                    .accessibilityIdentifier("sticker-cancel")
                Spacer()
                Button(Strings.avatarUseThis) {
                    focused = false
                    if let picked { onPick(picked) }
                }
                .fontWeight(.heavy)
                .foregroundStyle(picked == nil ? OneDay.inkFaint : OneDay.brandText)
                .disabled(picked == nil)
                .accessibilityIdentifier("sticker-use")
            }
            .font(OneDay.Font.callout)
            .frame(minHeight: 44)
            .padding(.horizontal, OneDay.Space.xl)
            .padding(.top, OneDay.Space.s)

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(Strings.avatarMemojiHint)
                        .font(.system(size: 17, weight: .heavy, design: .rounded))
                        .foregroundStyle(OneDay.ink)
                    ForEach(Array(Strings.avatarMemojiSteps.enumerated()), id: \.offset) { index, step in
                        HStack(alignment: .top, spacing: 10) {
                            Text("\(index + 1)")
                                .font(.system(size: 13, weight: .heavy, design: .rounded))
                                .foregroundStyle(OneDay.onBrand)
                                .frame(width: 22, height: 22)
                                .background(Circle().fill(Color.oneDayBrand))
                            Text(step)
                                .font(.system(size: 14, weight: .medium, design: .rounded))
                                .foregroundStyle(OneDay.ink)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    StickerField(focused: $focused) { picked = $0 }
                        .frame(height: 64)
                        .padding(.horizontal, 12)
                        .background(OneDay.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    Text(Strings.avatarMemojiNone)
                        .font(.system(size: 13, weight: .medium, design: .rounded))
                        .foregroundStyle(OneDay.inkSoft)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(24)
            }
            .scrollDismissesKeyboard(.interactively)
        }
    }
}

struct StickerField: UIViewRepresentable {
    @Binding var focused: Bool
    let onChange: (UIImage?) -> Void

    func makeUIView(context: Context) -> UITextView {
        let view = UITextView()
        view.font = .systemFont(ofSize: 40)
        view.backgroundColor = .clear
        if #available(iOS 18.0, *) { view.supportsAdaptiveImageGlyph = true }
        view.delegate = context.coordinator
        return view
    }

    func updateUIView(_ view: UITextView, context: Context) {
        if focused, !view.isFirstResponder {
            DispatchQueue.main.async { view.becomeFirstResponder() }
        } else if !focused, view.isFirstResponder {
            view.resignFirstResponder()
        }
    }

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, UITextViewDelegate {
        let parent: StickerField
        init(_ parent: StickerField) { self.parent = parent }

        func textViewDidBeginEditing(_ textView: UITextView) {
            if !parent.focused { DispatchQueue.main.async { self.parent.focused = true } }
        }

        func textViewDidEndEditing(_ textView: UITextView) {
            if parent.focused { DispatchQueue.main.async { self.parent.focused = false } }
        }

        func textViewDidChange(_ view: UITextView) {
            parent.onChange(Self.lastImage(in: view.attributedText ?? NSAttributedString()))
        }

        /// 取最后放进去的那个：Memoji / Genmoji 贴纸、图片附件，或者普通 emoji（画成图）。
        static func lastImage(in text: NSAttributedString) -> UIImage? {
            var found: UIImage?
            let all = NSRange(location: 0, length: text.length)
            if #available(iOS 18.0, *) {
                text.enumerateAttribute(.adaptiveImageGlyph, in: all, options: .reverse) { value, _, stop in
                    if let glyph = value as? NSAdaptiveImageGlyph, let image = UIImage(data: glyph.imageContent) {
                        found = image
                        stop.pointee = true
                    }
                }
            }
            if found == nil {
                text.enumerateAttribute(.attachment, in: all, options: .reverse) { value, _, stop in
                    if let image = (value as? NSTextAttachment)?.image {
                        found = image
                        stop.pointee = true
                    }
                }
            }
            if found == nil,
                let emoji = text.string.last(where: {
                    $0.unicodeScalars.contains { $0.properties.isEmojiPresentation }
                        || $0.unicodeScalars.count > 1 && $0.unicodeScalars.first?.properties.isEmoji == true
                })
            {
                found = render(String(emoji))
            }
            return found
        }

        private static func render(_ emoji: String) -> UIImage {
            let side: CGFloat = 512
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1
            format.opaque = false
            let text = NSAttributedString(string: emoji, attributes: [.font: UIFont.systemFont(ofSize: side * 0.8)])
            let size = text.size()
            return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { _ in
                text.draw(at: CGPoint(x: (side - size.width) / 2, y: (side - size.height) / 2))
            }
        }
    }
}
