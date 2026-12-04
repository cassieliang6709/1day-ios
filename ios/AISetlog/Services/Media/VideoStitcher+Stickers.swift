import AVFoundation
import UIKit

extension VideoStitcher {

    static func addEmojiStickers(
        for caption: CaptionWindow,
        to parentLayer: CALayer,
        renderSize: CGSize,
        duration: Double,
        edge: Double
    ) {
        var seen = Set<String>()
        let emoji = caption.emoji.filter { seen.insert($0).inserted }.prefix(5)
        guard !emoji.isEmpty else { return }

        let target = CGRect(origin: .zero, size: renderSize)
        let minEdge = min(target.width, target.height)
        let size = max(minEdge * 0.11, 26)
        let spacing = size * 1.15
        let leftX = target.minX + minEdge * 0.07
        let baseY = renderSize.height - target.maxY + target.height * 0.28

        for (i, glyph) in emoji.enumerated() {
            let layer = CATextLayer()
            layer.string = NSAttributedString(
                string: glyph,
                attributes: [
                    .font: UIFont.systemFont(ofSize: size * 0.82)
                ])
            layer.alignmentMode = .center
            layer.contentsScale = 2
            layer.frame = CGRect(
                x: leftX,
                y: baseY + CGFloat(i) * spacing,
                width: size, height: size)

            let stagger = min(Double(i) * 0.12, max(duration - 0.4, 0))
            let begin =
                caption.start <= 0
                ? AVCoreAnimationBeginTimeAtZero + stagger
                : caption.start + stagger
            let life = max(duration - stagger, 0.2)

            layer.opacity = 0
            let fade = CAKeyframeAnimation(keyPath: "opacity")
            fade.values = [0, 1, 1, 0]
            let e = min(0.18 / life, 0.2)
            fade.keyTimes = [0, NSNumber(value: e), NSNumber(value: 1 - edge), 1]
            fade.beginTime = begin
            fade.duration = life
            fade.isRemovedOnCompletion = false
            fade.fillMode = .both
            layer.add(fade, forKey: "emojiFade")

            let pop = CAKeyframeAnimation(keyPath: "transform.scale")
            pop.values = [0.2, 1.18, 1.0]
            pop.keyTimes = [0, 0.6, 1]
            pop.duration = min(0.35, life)
            pop.beginTime = begin
            pop.timingFunctions = [
                CAMediaTimingFunction(name: .easeOut),
                CAMediaTimingFunction(name: .easeInEaseOut),
            ]
            pop.isRemovedOnCompletion = false
            pop.fillMode = .both
            layer.add(pop, forKey: "emojiPop")

            parentLayer.addSublayer(layer)
        }
    }

    static func addCommentBubbles(
        for caption: CaptionWindow,
        to parentLayer: CALayer,
        renderSize: CGSize,
        duration: Double,
        edge: Double
    ) {
        let lines = Array(caption.comments.suffix(3))
        guard !lines.isEmpty else { return }

        let minEdge = min(renderSize.width, renderSize.height)
        let fontSize = max(minEdge * 0.026, 11)
        let padH = fontSize * 0.8
        let padV = fontSize * 0.45
        let spacing = fontSize * 0.5
        let leftX = renderSize.width * 0.045
        let maxWidth = renderSize.width * 0.62

        var y = renderSize.height * 0.028 + fontSize * 1.6

        for (i, line) in lines.enumerated() {
            var size = fontSize
            var attributed: NSAttributedString
            repeat {
                attributed = NSAttributedString(
                    string: line,
                    attributes: [
                        .font: roundedFont(size: size, weight: .semibold),
                        .foregroundColor: UIColor.white,
                    ])
                if attributed.size().width + padH * 2 <= maxWidth { break }
                size *= 0.92
            } while size > 8
            let textSize = attributed.size()
            let bubbleSize = CGSize(
                width: textSize.width + padH * 2,
                height: textSize.height + padV * 2)

            let bubble = CALayer()
            bubble.frame = CGRect(x: leftX, y: y, width: bubbleSize.width, height: bubbleSize.height)
            bubble.backgroundColor = UIColor.black.withAlphaComponent(0.38).cgColor
            bubble.cornerRadius = bubbleSize.height / 2

            let text = CATextLayer()
            text.string = attributed
            text.alignmentMode = .center
            text.contentsScale = 2
            text.frame = CGRect(
                x: 0, y: (bubbleSize.height - textSize.height) / 2,
                width: bubbleSize.width, height: textSize.height)
            bubble.addSublayer(text)

            let stagger = min(Double(i) * 0.25, max(duration - 0.5, 0))
            let begin =
                caption.start <= 0
                ? AVCoreAnimationBeginTimeAtZero + stagger
                : caption.start + stagger
            let life = max(duration - stagger, 0.2)

            bubble.opacity = 0
            let fade = CAKeyframeAnimation(keyPath: "opacity")
            fade.values = [0, 1, 1, 0]
            let e = min(0.18 / life, 0.2)
            fade.keyTimes = [0, NSNumber(value: e), NSNumber(value: 1 - edge), 1]
            fade.beginTime = begin
            fade.duration = life
            fade.isRemovedOnCompletion = false
            fade.fillMode = .both
            bubble.add(fade, forKey: "commentFade")

            parentLayer.addSublayer(bubble)
            y += bubbleSize.height + spacing
        }
    }

    static func addStampDecor(
        for caption: CaptionWindow,
        to parentLayer: CALayer,
        renderSize: CGSize,
        duration: Double,
        edge: Double,
        showAuthorMark: Bool
    ) {
        guard showAuthorMark else {
            if caption.hasCameraStamp { return }
            addTimestampPill(
                for: caption, to: parentLayer, renderSize: renderSize,
                duration: duration, edge: edge)
            return
        }

        let identityColor = Identity.uiColor(for: caption.authorName)
        let target = CGRect(origin: .zero, size: renderSize)
        let minEdge = min(target.width, target.height)
        let stampWidth = max(minEdge * 0.34, 118)
        let stampHeight = stampWidth * 0.33

        let origin = CGPoint(
            x: renderSize.width - stampWidth - renderSize.width * 0.075,
            y: renderSize.height - stampHeight - renderSize.height * 0.075)

        let group = CALayer()
        group.frame = CGRect(origin: origin, size: CGSize(width: stampWidth, height: stampHeight))

        let backing = CALayer()
        backing.frame = group.bounds
        backing.cornerRadius = stampHeight / 2
        backing.backgroundColor = UIColor.black.withAlphaComponent(0.36).cgColor
        backing.borderColor = identityColor.withAlphaComponent(0.95).cgColor
        backing.borderWidth = max(stampHeight * 0.035, 1.5)
        group.addSublayer(backing)

        let markSize = stampHeight * 0.72
        let mark = CALayer()
        mark.frame = CGRect(
            x: stampHeight * 0.14,
            y: (stampHeight - markSize) / 2,
            width: markSize,
            height: markSize)
        mark.cornerRadius = markSize / 2
        mark.backgroundColor = UIColor.white.cgColor
        mark.borderColor = identityColor.cgColor
        mark.borderWidth = max(markSize * 0.06, 2)
        group.addSublayer(mark)

        if let authorName = caption.authorName, !authorName.isEmpty {
            let markText = CATextLayer()
            let markFontSize = markSize * 0.38
            markText.string = NSAttributedString(
                string: Identity.initial(for: authorName),
                attributes: [
                    .font: roundedFont(size: markFontSize, weight: .black),
                    .foregroundColor: UIColor.black,
                ])
            markText.alignmentMode = .center
            markText.contentsScale = 2
            markText.frame = CGRect(
                x: mark.frame.minX,
                y: mark.frame.minY + (markSize - markFontSize * 1.25) / 2,
                width: markSize,
                height: markFontSize * 1.25)
            group.addSublayer(markText)
        } else if let mascot = UIImage(named: "OneDayMascot")?.cgImage {
            mark.contents = mascot
            mark.contentsGravity = .resizeAspectFill
            mark.contentsScale = 2
            mark.masksToBounds = true
        }

        let dateText = formattedStampDate(caption.recordedAt)
        let timeText = formattedStampTime(caption.recordedAt)
        let textX = mark.frame.maxX + stampWidth * 0.055
        let textWidth = stampWidth - textX - stampHeight * 0.18

        let date = CATextLayer()
        let dateFontSize = stampHeight * 0.2
        date.string = NSAttributedString(
            string: dateText.uppercased(),
            attributes: [
                .font: roundedFont(size: dateFontSize, weight: .heavy),
                .foregroundColor: UIColor.white.withAlphaComponent(0.82),
                .kern: dateFontSize * 0.05,
            ])
        date.contentsScale = 2
        date.frame = CGRect(
            x: textX,
            y: stampHeight * 0.51,
            width: textWidth,
            height: dateFontSize * 1.25)
        group.addSublayer(date)

        let time = CATextLayer()
        let timeFontSize = stampHeight * 0.28
        time.string = NSAttributedString(
            string: timeText,
            attributes: [
                .font: roundedFont(size: timeFontSize, weight: .black),
                .foregroundColor: UIColor.white,
            ])
        time.contentsScale = 2
        time.frame = CGRect(
            x: textX,
            y: stampHeight * 0.18,
            width: textWidth,
            height: timeFontSize * 1.25)
        group.addSublayer(time)

        group.opacity = 0
        let anim = CAKeyframeAnimation(keyPath: "opacity")
        anim.values = [0, 1, 1, 0]
        anim.keyTimes = [0, NSNumber(value: edge), NSNumber(value: 1 - edge), 1]
        anim.beginTime = caption.start <= 0 ? AVCoreAnimationBeginTimeAtZero : caption.start
        anim.duration = duration
        anim.isRemovedOnCompletion = false
        anim.fillMode = .both
        group.add(anim, forKey: "stickerWindow")

        parentLayer.addSublayer(group)
    }

    private static func addTimestampPill(
        for caption: CaptionWindow,
        to parentLayer: CALayer,
        renderSize: CGSize,
        duration: Double,
        edge: Double
    ) {
        let target = CGRect(origin: .zero, size: renderSize)
        let minEdge = min(target.width, target.height)

        let text = "\(formattedStampDateShort(caption.recordedAt))  ·  \(formattedStampTime(caption.recordedAt))"
        let fontSize = max(minEdge * 0.032, 12)
        let attributed = NSAttributedString(
            string: text,
            attributes: [
                .font: roundedFont(size: fontSize, weight: .heavy),
                .foregroundColor: UIColor.white,
                .kern: fontSize * 0.02,
            ])
        let textSize = attributed.size()
        let padH = fontSize * 0.72
        let padV = fontSize * 0.42
        let pillSize = CGSize(width: textSize.width + padH * 2, height: textSize.height + padV * 2)

        let origin = CGPoint(
            x: renderSize.width - pillSize.width - renderSize.width * 0.06,
            y: renderSize.height - pillSize.height - renderSize.height * 0.06)

        let pill = CALayer()
        pill.frame = CGRect(origin: origin, size: pillSize)
        pill.backgroundColor = UIColor.black.withAlphaComponent(0.32).cgColor
        pill.cornerRadius = pillSize.height / 2

        let textLayer = CATextLayer()
        textLayer.string = attributed
        textLayer.alignmentMode = .center
        textLayer.contentsScale = 2
        textLayer.frame = CGRect(
            x: 0, y: (pillSize.height - textSize.height) / 2,
            width: pillSize.width, height: textSize.height)
        pill.addSublayer(textLayer)

        pill.opacity = 0
        let anim = CAKeyframeAnimation(keyPath: "opacity")
        anim.values = [0, 1, 1, 0]
        anim.keyTimes = [0, NSNumber(value: edge), NSNumber(value: 1 - edge), 1]
        anim.beginTime = caption.start <= 0 ? AVCoreAnimationBeginTimeAtZero : caption.start
        anim.duration = duration
        anim.isRemovedOnCompletion = false
        anim.fillMode = .both
        pill.add(anim, forKey: "timestampWindow")

        parentLayer.addSublayer(pill)
    }

    private static func formattedStampDate(_ date: Date?) -> String {
        let formatter = DateFormatter()
        formatter.locale = AppLanguage.effective.locale
        formatter.dateFormat = "MMM d, yyyy"
        return formatter.string(from: date ?? .now)
    }

    private static func formattedStampDateShort(_ date: Date?) -> String {
        let formatter = DateFormatter()
        formatter.locale = AppLanguage.effective.locale
        formatter.dateFormat = "MMM d"
        return formatter.string(from: date ?? .now)
    }

    private static func formattedStampTime(_ date: Date?) -> String {
        let formatter = DateFormatter()
        formatter.locale = AppLanguage.effective.locale
        formatter.timeStyle = .short
        formatter.dateStyle = .none
        return formatter.string(from: date ?? .now)
    }

}
