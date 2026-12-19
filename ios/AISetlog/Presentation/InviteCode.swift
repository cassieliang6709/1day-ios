import Foundation

enum InviteCode {
    static let length = 6
    static let universalLinkHost = "1day.cassieliang.com"

    static let alphabet = Array("ABCDEFGHJKLMNPQRSTUVWXYZ23456789")
    private static let allowed = Set(alphabet)

    static func make() -> String {
        // alphabet 是非空常量，randomElement 不会是 nil。
        // swift-format-ignore: NeverForceUnwrap
        String((0..<length).map { _ in alphabet.randomElement()! })
    }

    static func isValid(_ raw: String) -> Bool {
        raw.count == length && raw.allSatisfy(allowed.contains)
    }

    static func normalize(_ raw: String) -> String {
        String(
            raw.uppercased()
                .filter { $0.isASCII && ($0.isLetter || $0.isNumber) }
                .prefix(length))
    }

    static func isComplete(_ raw: String) -> Bool {
        normalize(raw).count == length
    }

    static func universalLink(for code: String) -> URL? {
        let normalized = normalize(code)
        guard isValid(normalized) else { return nil }
        return URL(string: "https://\(universalLinkHost)/join/\(normalized)")
    }

    static func universalLinkString(for code: String) -> String {
        let normalized = normalize(code)
        guard isValid(normalized) else { return code }
        return "https://\(universalLinkHost)/join/\(normalized)"
    }

    static func extract(from text: String) -> String? {
        let upper = text.uppercased()

        for marker in ["CODE=", "/JOIN/"] {
            if let range = upper.range(of: marker) {
                let candidate = String(
                    upper[range.upperBound...].prefix {
                        $0.isASCII && ($0.isLetter || $0.isNumber)
                    })
                if isValid(candidate) { return candidate }
            }
        }

        var run = ""
        for character in upper + " " {
            if character.isASCII && (character.isLetter || character.isNumber) {
                run.append(character)
            } else {
                if isValid(run) { return run }
                run = ""
            }
        }
        return nil
    }

    static func fromDeepLink(_ url: URL) -> String? {
        guard let scheme = url.scheme?.lowercased(),
            let host = url.host?.lowercased()
        else { return nil }

        let segments = url.pathComponents.filter { $0 != "/" }
        let raw: String?

        if scheme == "oneday", host == "join" {
            if segments.isEmpty {
                raw = queryCode(from: url)
            } else if segments.count == 1 {
                raw = segments[0]
            } else {
                return nil
            }
        } else if scheme == "https", host == universalLinkHost {
            let trimmed: [String]
            if let first = segments.first?.lowercased(), first == "zh" || first == "en" {
                trimmed = Array(segments.dropFirst())
            } else {
                trimmed = segments
            }
            guard trimmed.first?.lowercased() == "join" else { return nil }
            if trimmed.count == 1 {
                raw = queryCode(from: url)
            } else if trimmed.count == 2 {
                raw = trimmed[1]
            } else {
                return nil
            }
        } else {
            return nil
        }

        guard let raw else { return nil }
        let code = raw.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        return isValid(code) ? code : nil
    }

    private static func queryCode(from url: URL) -> String? {
        URLComponents(url: url, resolvingAgainstBaseURL: false)?
            .queryItems?
            .first(where: { $0.name.lowercased() == "code" })?
            .value
    }
}
