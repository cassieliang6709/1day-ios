import AVFoundation
import UIKit

extension VideoStitcher {

    static func addTitleCard(
        _ card: TitleCard, to parentLayer: CALayer, renderSize: CGSize, duration: Double
    ) {
        let titleSize = renderSize.height * 0.05
        let subtitleSize = titleSize * 0.45

        func textLayer(_ string: String, size: CGFloat, weight: UIFont.Weight, alpha: CGFloat) -> (CATextLayer, CGSize)
        {
            let maxWidth = renderSize.width * 0.88
            var fontSize = size
            var attributed: NSAttributedString
            repeat {
                let base = UIFont.systemFont(ofSize: fontSize, weight: weight)
                let font = UIFont(
                    descriptor: base.fontDescriptor.withDesign(.rounded) ?? base.fontDescriptor,
                    size: fontSize)
                attributed = NSAttributedString(
                    string: string,
                    attributes: [
                        .font: font,
                        .foregroundColor: UIColor.white.withAlphaComponent(alpha),
                        .kern: fontSize * 0.04,
                    ])
                if attributed.size().width <= maxWidth { break }
                fontSize *= 0.94
            } while fontSize > size * 0.4
            let layer = CATextLayer()
            layer.string = attributed
            layer.alignmentMode = .center
            layer.contentsScale = 2
            return (layer, attributed.size())
        }

        let (title, titleTextSize) = textLayer(card.title, size: titleSize, weight: .heavy, alpha: 1)

        var layers: [CALayer] = [title]
        if let mark = mascotLayer(
            size: renderSize.height * 0.115,
            centredIn: renderSize,
            y: renderSize.height * 0.52 + titleTextSize.height * 1.9
        ) {
            layers.append(mark)
        }
        title.frame = CGRect(
            x: 0, y: renderSize.height * 0.52,
            width: renderSize.width, height: titleTextSize.height * 1.2)

        let (subtitle, subTextSize) = textLayer(card.subtitle, size: subtitleSize, weight: .semibold, alpha: 0.75)
        subtitle.frame = CGRect(
            x: 0, y: renderSize.height * 0.52 - subTextSize.height * 1.6,
            width: renderSize.width, height: subTextSize.height * 1.2)

        layers.append(subtitle)
        for layer in layers {
            layer.opacity = 0
            let anim = CAKeyframeAnimation(keyPath: "opacity")
            anim.values = [0, 1, 1, 0]
            let edge = min(0.35 / duration, 0.2)
            anim.keyTimes = [0, NSNumber(value: edge), NSNumber(value: 1 - edge), 1]
            anim.beginTime = AVCoreAnimationBeginTimeAtZero
            anim.duration = duration
            anim.isRemovedOnCompletion = false
            anim.fillMode = .both
            layer.add(anim, forKey: "titleWindow")
            parentLayer.addSublayer(layer)
        }
    }

    private static func mascotLayer(
        size: CGFloat, centredIn renderSize: CGSize, y: CGFloat
    ) -> CALayer? {
        guard let image = UIImage(named: "OneDayMascot")?.cgImage else { return nil }
        let layer = CALayer()
        layer.contents = image
        layer.contentsGravity = .resizeAspect
        layer.frame = CGRect(
            x: (renderSize.width - size) / 2, y: y, width: size, height: size)
        return layer
    }

    static func addWatermark(to parentLayer: CALayer, renderSize: CGSize) {
        let fontSize = max(renderSize.height * 0.016, 11)
        let attributed = NSAttributedString(
            string: "1Day",
            attributes: [
                .font: roundedFont(size: fontSize, weight: .heavy),
                .foregroundColor: UIColor.white.withAlphaComponent(0.62),
                .kern: fontSize * 0.04,
            ])
        let textSize = attributed.size()
        let left = renderSize.width * 0.045
        let bottom = renderSize.height * 0.028
        if let mascot = UIImage(named: "OneDayMascot")?.cgImage {
            let glyph = fontSize * 1.7
            let layer = CALayer()
            layer.contents = mascot
            layer.contentsGravity = .resizeAspect
            layer.opacity = 0.82
            layer.frame = CGRect(
                x: left, y: bottom - (glyph - textSize.height) / 2,
                width: glyph, height: glyph)
            parentLayer.addSublayer(layer)
        }
        let layer = CATextLayer()
        layer.string = attributed
        layer.contentsScale = 2
        layer.frame = CGRect(
            x: left + fontSize * 2.1,
            y: bottom,
            width: textSize.width, height: textSize.height)
        parentLayer.addSublayer(layer)
    }

    static func roundedFont(size: CGFloat, weight: UIFont.Weight) -> UIFont {
        let base = UIFont.systemFont(ofSize: size, weight: weight)
        return UIFont(
            descriptor: base.fontDescriptor.withDesign(.rounded) ?? base.fontDescriptor,
            size: size)
    }

}
