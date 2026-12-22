#!/usr/bin/env python3
"""Fail if any iOS string declaration is missing on Android, or its zh/en text differs.

Compares, per declaration name, the multiset of string literals (interpolations as `{}`).
"""

import re
import sys
from collections import Counter

from swift_strings import LANGUAGE_FLAGS, REPO, all_decls, literals

KOTLIN_DIR = REPO / "android/app/src/main/java/com/cassie/oneday/i18n"
# Literals that exist only on Android: formatter patterns iOS gets from Date.formatted /
# ByteCountFormatter, and enum raw values Android matches on as strings.
ANDROID_ONLY_LITERALS = {
    "captionTintName": "black blue cyan mint butter coral rose lavender violet blush ink".split(),
    "captionPlateName": ["band", "solid", "light"],
    "orientationName": ["portrait", "landscape"],
    "dayPlanTitle": ["MMM d"],
    "byTimeTitle": ["M月d日", "MMMM d"],
    "draftSize": ["{} KB", "%.1f", "$text MB"],
}

KOTLIN_DECL = re.compile(r"^(?:private |internal )?(?:val|fun) Strings\.(\w+)", re.M)


def kotlin_decls() -> dict[str, str]:
    out = {}
    for path in sorted(KOTLIN_DIR.glob("Strings*.kt")):
        text = path.read_text()
        starts = [(m.start(), m[1]) for m in KOTLIN_DECL.finditer(text)]
        for idx, (start, name) in enumerate(starts):
            end = starts[idx + 1][0] if idx + 1 < len(starts) else len(text)
            key = f"{path.name}:{name}" if text[start:].startswith("private") else name
            out[key] = text[start:end]
    return out


def main() -> int:
    ios = [d for d in all_decls() if not d.private and d.name not in LANGUAGE_FLAGS]
    kotlin = kotlin_decls()
    problems = []
    for d in ios:
        k = kotlin.get(d.name)
        if k is None:
            problems.append(f"missing on Android: {d.name} ({d.file})")
            continue
        want = Counter(literals(d.body)) + Counter(ANDROID_ONLY_LITERALS.get(d.name, []))
        got = Counter(literals(k))
        if want != got:
            problems.append(
                f"text differs: {d.name}\n  iOS only: {list((want - got).elements())}"
                f"\n  Android only: {list((got - want).elements())}"
            )
    public_kotlin = [n for n in kotlin if ":" not in n]
    extra = sorted(set(public_kotlin) - {d.name for d in ios})
    for name in extra:
        problems.append(f"Android-only declaration: {name}")
    print(f"iOS: {len(ios)} public strings · Android: {len(public_kotlin)}")
    for p in problems:
        print(p)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
