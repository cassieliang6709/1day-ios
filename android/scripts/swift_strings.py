"""Parse iOS `Strings+*.swift` into declarations, and translate the simple ones to Kotlin.

Shared by port-strings.py (generator) and check-strings.py (parity check).
"""

import re
from dataclasses import dataclass
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]

# Private Swift helpers that only answer "is the UI Chinese?"; Android's Strings.isChinese replaces them.
LANGUAGE_FLAGS = {"zh", "isChinese", "lang"}
IOS_DIR = REPO / "ios/AISetlog/Resources/Localization"

DECL = re.compile(
    r"^(?P<indent>\s*)(?P<private>private )?static (?P<kind>var|func|let) (?P<name>\w+)", re.M
)

# Swift constructs the translator doesn't handle; declarations using them are hand-ported.
MANUAL_MARKERS = re.compile(
    r"\bguard\b|\bswitch\b|\blet\b|\bvar \w+ =|\bfor\b|\bwhile\b|\.map\b|\.joined\b|"
    r"\.formatted\b|Formatter\b|\.prefix\b|\.isEmpty\b|\.count\b|\?\?|\$0|\.first\b|\.last\b|"
    r"\.lowercased\b|\.uppercased\b|\bmax\(|\bmin\(|Locale\b|\.localizedDescription\b|"
    r"\bif \w|\bcase\b|\bas\?"
)


@dataclass
class Decl:
    file: str
    name: str
    private: bool
    kind: str
    header: str
    body: str

    @property
    def manual(self) -> bool:
        return bool(MANUAL_MARKERS.search(strip_literals(self.body))) or "." in self.signature_types()

    def signature_types(self) -> str:
        sig = self.header.split("(", 1)[1] if "(" in self.header else ""
        return re.sub(r"\[String\]|String\?|String|Int64|Int|Bool|Double", "", sig.split("->")[0])


def strip_literals(code: str) -> str:
    out, i = [], 0
    while i < len(code):
        if code[i] == '"':
            i = skip_string(code, i)
            out.append('""')
            continue
        out.append(code[i])
        i += 1
    return "".join(out)


def skip_string(text: str, i: int) -> int:
    """i points at an opening quote; return index just past the closing quote."""
    i += 1
    while i < len(text):
        c = text[i]
        if c == "\\":
            if text[i + 1] == "(":
                i = match_paren(text, i + 1) + 1
                continue
            i += 2
            continue
        if c == '"':
            return i + 1
        i += 1
    raise ValueError("unterminated string")


def match_paren(text: str, i: int) -> int:
    """i points at an opening bracket; return index of its partner."""
    pairs = {"(": ")", "[": "]", "{": "}"}
    stack = [pairs[text[i]]]
    i += 1
    while i < len(text):
        c = text[i]
        if c == '"':
            i = skip_string(text, i)
            continue
        if c in pairs:
            stack.append(pairs[c])
        elif c in ")]}":
            stack.pop()
            if not stack:
                return i
        i += 1
    raise ValueError("unbalanced")


def parse_file(path: Path) -> list[Decl]:
    text = path.read_text()
    decls = []
    for m in DECL.finditer(text):
        brace = text.index("{", m.end())
        end = match_paren(text, brace)
        header = text[m.start() : brace].strip()
        body = text[brace + 1 : end].strip()
        decls.append(
            Decl(path.name, m["name"], bool(m["private"]), m["kind"], header, body)
        )
    return decls


def all_decls() -> list[Decl]:
    out = []
    for path in sorted(IOS_DIR.glob("Strings+*.swift")):
        out.extend(parse_file(path))
    return out


def literals(code: str) -> list[str]:
    """Every string literal in a Swift or Kotlin snippet, interpolations replaced by `{}`."""
    out = []
    i = 0
    while i < len(code):
        if code[i] == '"':
            end = skip_any_string(code, i)
            out.append(normalize_literal(code[i + 1 : end - 1]))
            i = end
            continue
        i += 1
    return out


def skip_any_string(code: str, i: int) -> int:
    i += 1
    while i < len(code):
        c = code[i]
        if c == "\\":
            if code[i + 1] == "(":
                i = match_paren(code, i + 1) + 1
                continue
            i += 2
            continue
        if c == "$" and code[i + 1] == "{":
            i = match_paren(code, i + 1) + 1
            continue
        if c == '"':
            return i + 1
        i += 1
    raise ValueError("unterminated")


def normalize_literal(raw: str) -> str:
    raw = re.sub(r"\\u\{([0-9A-Fa-f]+)\}", lambda m: chr(int(m[1], 16)), raw)
    raw = re.sub(r"\\u([0-9A-Fa-f]{4})", lambda m: chr(int(m[1], 16)), raw)
    out, i = [], 0
    while i < len(raw):
        if raw.startswith("\\(", i):
            i = match_paren(raw, i + 1) + 1
            out.append("{}")
        elif raw.startswith("${", i):
            i = match_paren(raw, i + 1) + 1
            out.append("{}")
        elif raw.startswith("\\$", i):
            out.append("$")
            i += 2
        elif raw.startswith("\\", i):
            out.append(raw[i : i + 2])
            i += 2
        else:
            out.append(raw[i])
            i += 1
    return "".join(out)


# ---------- Swift → Kotlin for simple declarations ----------

TYPE_MAP = [("[String]", "List<String>"), ("Int64", "Long"), ("Bool", "Boolean")]


def kotlin_type(t: str) -> str:
    t = t.strip()
    for a, b in TYPE_MAP:
        t = t.replace(a, b)
    return t


def kotlin_params(params: str) -> str:
    out = []
    for p in split_top(params, ","):
        p = p.strip()
        if not p:
            continue
        names, typ = p.split(":", 1)
        internal = names.split()[-1]
        out.append(f"{kotlin_name(internal)}: {kotlin_type(typ)}")
    return ", ".join(out)


def split_top(s: str, sep: str) -> list[str]:
    parts, depth, cur, i = [], 0, "", 0
    while i < len(s):
        c = s[i]
        if c == '"':
            end = skip_string(s, i)
            cur += s[i:end]
            i = end
            continue
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        if c == sep and depth == 0:
            parts.append(cur)
            cur = ""
        else:
            cur += c
        i += 1
    parts.append(cur)
    return parts


def convert_literal(lit: str) -> str:
    """lit includes quotes."""
    inner = lit[1:-1]
    out, i = [], 0
    while i < len(inner):
        if inner.startswith("\\(", i):
            end = match_paren(inner, i + 1)
            out.append("${" + convert_expr(inner[i + 2 : end]) + "}")
            i = end + 1
        elif inner.startswith("\\u{", i):
            end = inner.index("}", i)
            out.append("\\u" + inner[i + 3 : end].rjust(4, "0"))
            i = end + 1
        elif inner[i] == "\\":
            out.append(inner[i : i + 2])
            i += 2
        elif inner[i] == "$":
            out.append("\\$")
            i += 1
        else:
            out.append(inner[i])
            i += 1
    return '"' + "".join(out) + '"'


KOTLIN_KEYWORDS = {"when", "in", "is", "object", "fun", "val", "typealias"}


def kotlin_name(name: str) -> str:
    return f"`{name}`" if name in KOTLIN_KEYWORDS else name


def convert_expr(code: str) -> str:
    code = re.sub(r"\.lowercased\(\)", ".lowercase()", code)
    code = re.sub(r'String\(format: ("[^"]*"), ', r"String.format(java.util.Locale.ROOT, \1, ", code)
    for kw in KOTLIN_KEYWORDS:
        code = re.sub(rf"\\\(({kw})\)", rf"\\(`\1`)", code)
    code = convert_literals_and_arrays(code)
    code = convert_ternaries(code)
    code = re.sub(r"(?<=[(,])(\s*)(\w+): ", r"\1\2 = ", code)
    code = re.sub(r"\blang == \.chinese\b", "isChinese", code)
    code = re.sub(r"AppLanguage\.effective\.resolved == \.chinese", "isChinese", code)
    code = re.sub(r"\bzh\b(?=\s*(\?|$|\)|\s*\n))", "isChinese", code)
    return code


def convert_literals_and_arrays(code: str) -> str:
    out, i = [], 0
    while i < len(code):
        c = code[i]
        if c == '"':
            end = skip_string(code, i)
            out.append(convert_literal(code[i:end]))
            i = end
        elif c == "[" and not re.search(r"[\w)\]]$", "".join(out)):
            end = match_paren(code, i)
            out.append("listOf(" + convert_literals_and_arrays(code[i + 1 : end]) + ")")
            i = end + 1
        else:
            out.append(c)
            i += 1
    return "".join(out)


def find_ternary(code: str) -> int:
    """Index of the last top-level-or-nested ternary `?`, outside strings."""
    last, i = -1, 0
    while i < len(code):
        c = code[i]
        if c == '"':
            i = skip_any_string(code, i)
            continue
        if c == "?" and i > 0 and code[i - 1].isspace() and i + 1 < len(code) and code[i + 1].isspace():
            last = i
        i += 1
    return last


def convert_ternaries(code: str) -> str:
    while (q := find_ternary(code)) != -1:
        # else-colon: first ` : ` after q at the same depth, outside strings
        depth, i, colon = 0, q + 1, -1
        while i < len(code):
            c = code[i]
            if c == '"':
                i = skip_any_string(code, i)
                continue
            if c in "([{":
                depth += 1
            elif c in ")]}":
                depth -= 1
            elif c == ":" and depth == 0 and code[i - 1].isspace():
                colon = i
                break
            i += 1
        # condition start: scan back to an opener / separator at depth 0
        depth, j = 0, q - 1
        while j >= 0:
            c = code[j]
            if c in ")]}":
                depth += 1
            elif c in "([{":
                if depth == 0:
                    break
                depth -= 1
            elif depth == 0 and (c == "," or (c == "=" and code[j - 1] not in "=!<>" and code[j + 1] != "=")):
                break
            elif depth == 0 and code[: j + 1].endswith("return"):
                break
            j -= 1
        start = j + 1
        cond = code[start:q].strip()
        lead = code[start:q][: len(code[start:q]) - len(code[start:q].lstrip())]
        code = code[:start] + lead + f"if ({cond})" + code[q + 1 : colon] + "else" + code[colon + 1 :]
    return code


SIMPLE_PICK = re.compile(r'^if \(isChinese\)\s*("(?:[^"\\]|\\.)*")\s*else\s*("(?:[^"\\]|\\.)*")$', re.S)


def to_kotlin(d: Decl) -> str:
    vis = "private " if d.private else ""
    body = convert_expr(d.body)
    if m := SIMPLE_PICK.match(body.strip()):
        body = f"pick({m[1]}, {m[2]})"
    if d.kind in ("var", "let"):
        typ = kotlin_type(d.header.split(":", 1)[1])
        head = f"{vis}val Strings.{d.name}: {typ}\n    get()"
    else:
        params = d.header[d.header.index("(") + 1 : d.header.rindex(")")]
        ret = kotlin_type(d.header.split("->")[1])
        head = f"{vis}fun Strings.{d.name}({kotlin_params(params)}): {ret}"
    if "return " in body:
        return f"{head} {{\n    {body}\n}}"
    return f"{head} =\n    {body}"
