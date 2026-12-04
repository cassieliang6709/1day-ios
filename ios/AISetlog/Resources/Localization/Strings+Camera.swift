import Foundation

extension Strings {
    static var filmMayContinueInBackground: String {
        AppLanguage.effective.resolved == .chinese
            ? "可以切换到其他应用，影片会继续生成。" : "You can use another app while your film is created."
    }

    static var filmKeepOpen: String {
        AppLanguage.effective.resolved == .chinese
            ? "请保持 1Day 在前台，等待影片生成。" : "Keep 1Day open while your film is created."
    }
    static var captureImportFailed: String {
        AppLanguage.effective.resolved == .chinese
            ? "片段尚未导入，请重试。原文件已保留。"
            : "Your clip hasn't been imported. The original is kept. Please retry."
    }
    static var backgroundFilmTitle: String {
        AppLanguage.effective.resolved == .chinese ? "正在生成影片" : "Creating your film"
    }

    static var backgroundFilmPreparing: String {
        AppLanguage.effective.resolved == .chinese ? "正在准备片段" : "Preparing clips"
    }

    static var stopRecording: String {
        AppLanguage.effective.resolved == .chinese ? "结束录制" : "Stop recording"
    }

    static var tapToFilmTwoSeconds: String {
        AppLanguage.effective.resolved == .chinese ? "点一下，拍 2 秒" : "Tap to film 2s"
    }
    static var tapToStop: String { lang == .chinese ? "点按停止" : "Tap to stop" }
    static var holdToFilm: String { lang == .chinese ? "按住拍，松手停" : "Hold to film" }
    static var releaseToStop: String { lang == .chinese ? "松手停止" : "Let go to stop" }
    static func clipCap(_ secondsLabel: String) -> String {
        lang == .chinese ? "最长 \(secondsLabel)" : "Up to \(secondsLabel)"
    }
    static var orientationHeader: String { lang == .chinese ? "画幅" : "Orientation" }
    static var orientationPortrait: String { lang == .chinese ? "竖屏" : "Portrait" }
    static var orientationLandscape: String { lang == .chinese ? "横屏" : "Landscape" }
    static var orientationSquare: String { lang == .chinese ? "正方形" : "Square" }
    static var switchOrientation: String { lang == .chinese ? "切换画幅" : "Switch frame" }
    static var flipCamera: String { lang == .chinese ? "切换前后摄像头" : "Flip camera" }
    static var dualCamera: String { lang == .chinese ? "前后同时拍" : "Front and back together" }
    static var cameraFlash: String { lang == .chinese ? "闪光灯" : "Flash" }
    static var cameraStandard: String { lang == .chinese ? "标准" : "Standard" }
    static var cameraCamcorder: String { lang == .chinese ? "DV 机" : "Camcorder" }
    static var cameraFilm: String { lang == .chinese ? "胶片机" : "Film camera" }
    static var cameraInstant: String { lang == .chinese ? "拍立得" : "Instant" }

    static var customZoom: String { lang == .chinese ? "自定义" : "Custom" }
    static var closeCustomZoom: String { lang == .chinese ? "收起自定义倍数" : "Close custom zoom" }
    static func zoomTo(_ value: String) -> String {
        lang == .chinese ? "缩放 \(value)" : "Zoom \(value)"
    }
    static var zoomSlider: String { lang == .chinese ? "缩放倍数" : "Zoom level" }
    static var cameraUnavailable: String { lang == .chinese ? "相机不可用" : "Camera not available" }
    static var retryCamera: String { lang == .chinese ? "重新打开相机" : "Try camera again" }
    static var cameraDeniedTitle: String {
        lang == .chinese ? "没有相机权限" : "No camera access"
    }
    static var cameraDeniedFootnote: String {
        lang == .chinese
            ? "系统只会问一次。到「设置 → 1Day → 相机」打开就可以接着拍。"
            : "iOS only asks once. Turn it on in Settings → 1Day → Camera and you're back."
    }
    static func useDemoClip(_ title: String) -> String {
        lang == .chinese ? "为「\(title)」使用示例片段" : "Use demo clip for \(title)"
    }
    static var openingCamera: String { lang == .chinese ? "正在打开相机" : "Opening camera" }
    static func captureState(recording: Bool, secondsLabel: String) -> String {
        if lang == .chinese { return recording ? "拍摄中 · \(secondsLabel)" : "轻点拍摄" }
        return recording ? "Recording · \(secondsLabel)" : "Tap to capture"
    }
    static func momentPosition(_ index: Int, of total: Int) -> String {
        lang == .chinese ? "第 \(index) 个瞬间，共 \(total) 个" : "Moment \(index) of \(total)"
    }
    static var addCaption: String { lang == .chinese ? "字幕" : "Caption" }
    static var writeOnMoment: String {
        lang == .chinese ? "给这个瞬间写点什么" : "Write on this moment"
    }
}
