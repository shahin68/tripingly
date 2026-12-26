#!/usr/bin/env python3
"""Checks every app text against English (values/strings.xml is the source).

Fails on: a language missing a text English has (or having one English doesn't),
placeholders that differ from English (%1$s, %d, ...), missing plural forms, and
typos: spaces at either end, double spaces, a stray slash, " ," or " .", ";",
a word written twice, empty texts. Run from the repo root: python3 scripts/check_strings.py
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfxXc%]")
TYPOS = [
    (re.compile(r"^\s|\s$"), "space at the start or end"),
    (re.compile(r" {2,}"), "double space"),
    (re.compile(r"^/|/$|\S/\s|\s/\S|//"), "stray slash"),
    (re.compile(r" [,.!?:](?!\.)"), "space before punctuation"),  # French uses a narrow no-break space (U+202F) there
    (re.compile(r";"), "semicolon"),
    (re.compile(r"\b(\w{2,})\s+\1\b", re.IGNORECASE | re.UNICODE), "word written twice"),
    (re.compile(r"\.\.(?!\.)|,,"), "doubled punctuation"),
]


def texts(path):
    """name -> text, or name -> {quantity: text} for plurals, skipping translatable=false."""
    out = {}
    for el in ET.parse(path).getroot():
        if el.get("translatable") == "false":
            continue
        name = el.get("name")
        if el.tag == "string":
            out[name] = "".join(el.itertext())
        elif el.tag == "plurals":
            out[name] = {item.get("quantity"): "".join(item.itertext()) for item in el}
        elif el.tag == "string-array":
            out[name] = {str(i): "".join(item.itertext()) for i, item in enumerate(el)}
    return out


def placeholders(text):
    return sorted(p for p in PLACEHOLDER.findall(text) if p != "%%")


def leaves(value):
    return value.items() if isinstance(value, dict) else [("", value)]


def main():
    problems = []
    for english_file in sorted(ROOT.glob("**/values/strings.xml")):
        if "/build/" in english_file.as_posix():
            continue
        res = english_file.parent.parent
        english = texts(english_file)
        files = [english_file] + sorted(res.glob("values-*/strings.xml"))
        for path in files:
            rel = path.relative_to(ROOT).as_posix()
            lang = texts(path)
            if path != english_file:
                for name in sorted(english.keys() - lang.keys()):
                    problems.append(f"{rel}: missing {name}")
                for name in sorted(lang.keys() - english.keys()):
                    problems.append(f"{rel}: {name} is not in English")
            for name, value in lang.items():
                source = english.get(name)
                for quantity, text in leaves(value):
                    where = f"{rel}: {name}{'[' + quantity + ']' if quantity else ''}"
                    if not text.strip():
                        problems.append(f"{where}: empty")
                    for pattern, label in TYPOS:
                        if pattern.search(text.replace("\\n", "\n")):
                            problems.append(f"{where}: {label}: {text!r}")
                    if source is None or path == english_file:
                        continue
                    wanted = source.get("other", "") if isinstance(source, dict) else source
                    if isinstance(source, dict) and isinstance(value, dict):
                        if "other" not in value:
                            problems.append(f"{where}: plural has no 'other'")
                        wanted = source.get(quantity, source.get("other", ""))
                        # A form like "one" may spell out the number instead of %d.
                        if set(placeholders(text)) - set(placeholders(wanted)):
                            problems.append(f"{where}: placeholder {placeholders(text)} not in English {placeholders(wanted)}")
                        continue
                    if placeholders(text) != placeholders(wanted):
                        problems.append(f"{where}: placeholders {placeholders(text)} differ from English {placeholders(wanted)}")
    for p in problems:
        print(p)
    print(f"{len(problems)} problem(s)" if problems else "All texts match English.")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
