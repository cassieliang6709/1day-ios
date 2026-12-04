import AVFoundation
import UIKit

extension VideoStitcher {

    private static func captionLayer(
        text: String, sticker: CaptionSticker, in frame: CGRect, renderSize: CGSize
    ) -> CALayer {
        let minEdge = min(frame.width, frame.height)
        let maxWidth = frame.width * 0.76
        let plate = sticker.style.plate
        let banded = plate != nil
        var fontSize = minEdge * (sticker.style == .headline ? 0.092 : 0.062) * sticker.scale
        let weight: UIFont.Weight = sticker.style == .headline ? .heavy : .bold
        let ink = sticker.tint.uiColor
        var attributed = NSAttributedString()
        repeat {
            attributed = NSAttributedString(
                string: text,
                attributes: [
                    .font: roundedFont(size: fontSize, weight: weight),
                    .foregroundColor: ink,
                ])
            let plateWidth = (plate?.padH ?? 0) * 2 * fontSize
            if attributed.size().width + plateWidth <= maxWidth { break }
            fontSize *= 0.92
        } while fontSize > 10

        let textSize = attributed.size()
        let padH = (plate?.padH ?? 0) * fontSize
        let padV = (plate?.padV ?? 0) * fontSize
        let box = CGSize(
            width: min(textSize.width, maxWidth) + padH * 2,
            height: textSize.height + padV * 2)

        let inset = frame.width * 0.03
        let lower = frame.minX + inset
        let upper = max(lower, frame.maxX - inset - box.width)
        let x = min(max(frame.minX + frame.width * sticker.x - box.width / 2, lower), upper)
        let yFromTop = frame.minY + frame.height * sticker.y
        let container = CALayer()
        container.frame = CGRect(
            x: x, y: renderSize.height - yFromTop - box.height / 2,
            width: box.width, height: box.height)
        if let plate, let fill = sticker.plateUIColor {
            container.backgroundColor = fill.cgColor
            container.cornerRadius = box.height * plate.radius
        }
        if sticker.angle != 0 {
            container.transform = CATransform3DMakeRotation(
                -sticker.angle * .pi / 180, 0, 0, 1)
        }

        let layer = CATextLayer()
        layer.string = attributed
        layer.alignmentMode = .center
        layer.truncationMode = .end
        layer.contentsScale = 2
        layer.frame = CGRect(
            x: padH, y: padV, width: box.width - padH * 2, height: textSize.height)
        if !banded {
            layer.shadowColor = UIColor.black.withAlphaComponent(0.32).cgColor
            layer.shadowOpacity = 1
            layer.shadowRadius = max(fontSize * 0.08, 3)
            layer.shadowOffset = CGSize(width: 0, height: fontSize * 0.06)
        }
        container.addSublayer(layer)
        return container
    }

    static func addAuthorCaption(
        _ caption: AuthorCaptionWindow, to parentLayer: CALayer, renderSize: CGSize
    ) {
        let pill = captionLayer(
            text: caption.text, sticker: caption.sticker,
            in: caption.cell, renderSize: renderSize)

        pill.opacity = 0
        let duration = max(caption.end - caption.start, 0.1)
        let edge = min(0.2 / duration, 0.15)
        let anim = CAKeyframeAnimation(keyPath: "opacity")
        anim.values = [0, 1, 1, 0]
        anim.keyTimes = [0, NSNumber(value: edge), NSNumber(value: 1 - edge), 1]
        anim.beginTime = caption.start <= 0 ? AVCoreAnimationBeginTimeAtZero : caption.start
        anim.duration = duration
        anim.isRemovedOnCompletion = false
        anim.fillMode = .both
        pill.add(anim, forKey: "authorCaption")

        parentLayer.addSublayer(pill)
    }

    private static func addDayPill(
        _ caption: CaptionWindow, to parentLayer: CALayer, renderSize: CGSize
    ) {
        let label = caption.label?.uppercased() ?? "DAY \(caption.day)"
        let maxWidth = renderSize.width * 0.82
        var fontSize = renderSize.height * 0.036
        var attributed: NSAttributedString
        repeat {
            let baseFont = UIFont.systemFont(ofSize: fontSize, weight: .heavy)
            let font = UIFont(
                descriptor: baseFont.fontDescriptor.withDesign(.rounded) ?? baseFont.fontDescriptor,
                size: fontSize)
            attributed = NSAttributedString(
                string: label,
                attributes: [
                    .font: font,
                    .foregroundColor: UIColor.white,
                    .kern: fontSize * 0.08,
                ])
            let padH = fontSize * 0.95
            if attributed.size().width + padH * 2 <= maxWidth { break }
            fontSize *= 0.92
        } while fontSize > 9
        let textSize = attributed.size()

        let padH = fontSize * 0.95
        let padV = fontSize * 0.45
        let pillSize = CGSize(width: textSize.width + padH * 2, height: textSize.height + padV * 2)

        let pillOrigin = CGPoint(
            x: (renderSize.width - pillSize.width) / 2,
            y: renderSize.height * 0.075)

        let pill = CALayer()
        pill.frame = CGRect(origin: pillOrigin, size: pillSize)
        pill.backgroundColor = UIColor.black.withAlphaComponent(0.45).cgColor
        pill.cornerRadius = pillSize.height / 2

        let text = CATextLayer()
        text.string = attributed
        text.alignmentMode = .center
        text.contentsScale = 2
        text.frame = CGRect(
            x: 0, y: (pillSize.height - textSize.height) / 2,
            width: pillSize.width, height: textSize.height)
        pill.addSublayer(text)

        pill.opacity = 0
        let duration = max(caption.end - caption.start, 0.1)
        let edge = min(0.2 / duration, 0.15)
        let anim = CAKeyframeAnimation(keyPath: "opacity")
        anim.values = [0, 1, 1, 0]
        anim.keyTimes = [0, NSNumber(value: edge), NSNumber(value: 1 - edge), 1]
        anim.beginTime = caption.start <= 0 ? AVCoreAnimationBeginTimeAtZero : caption.start
        anim.duration = duration
        anim.isRemovedOnCompletion = false
        anim.fillMode = .both
        pill.add(anim, forKey: "captionWindow")

        parentLayer.addSublayer(pill)
    }

    static func addCaption(
        _ caption: CaptionWindow, to parentLayer: CALayer, renderSize: CGSize,
        showAuthorMark: Bool
    ) {
        if caption.label != nil || !caption.hasCameraStamp {
            addDayPill(caption, to: parentLayer, renderSize: renderSize)
        }
        let duration = max(caption.end - caption.start, 0.1)
        let edge = min(0.2 / duration, 0.15)
        addStampDecor(
            for: caption,
            to: parentLayer,
            renderSize: renderSize,
            duration: duration,
            edge: edge,
            showAuthorMark: showAuthorMark)
        addOverlayText(
            for: caption,
            to: parentLayer,
            renderSize: renderSize,
            duration: duration,
            edge: edge)
        addEmojiStickers(
            for: caption,
            to: parentLayer,
            renderSize: renderSize,
            duration: duration,
            edge: edge)
        addCommentBubbles(
            for: caption,
            to: parentLayer,
            renderSize: renderSize,
            duration: duration,
            edge: edge)
    }

    private static func addOverlayText(
        for caption: CaptionWindow,
        to parentLayer: CALayer,
        renderSize: CGSize,
        duration: Double,
        edge: Double
    ) {
        for line in caption.captions {
            guard let rawText = line.trimmedText else { continue }

            let text = captionLayer(
                text: rawText, sticker: line.placed,
                in: caption.captionFrame ?? CGRect(origin: .zero, size: renderSize),
                renderSize: renderSize)

            addCaptionFade(text, for: caption, duration: duration, edge: edge)
            parentLayer.addSublayer(text)
        }
    }

    private static func addCaptionFade(
        _ text: CALayer, for caption: CaptionWindow, duration: Double, edge: Double
    ) {
        text.opacity = 0
        let anim = CAKeyframeAnimation(keyPath: "opacity")
        anim.values = [0, 1, 1, 0]
        anim.keyTimes = [0, NSNumber(value: edge), NSNumber(value: 1 - edge), 1]
        anim.beginTime = caption.start <= 0 ? AVCoreAnimationBeginTimeAtZero : caption.start
        anim.duration = duration
        anim.isRemovedOnCompletion = false
        anim.fillMode = .both
        text.add(anim, forKey: "overlayTextWindow")
    }

}
