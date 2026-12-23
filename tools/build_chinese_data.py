#!/usr/bin/env python3
"""Builds the data files in languages/chinese/data from their upstream sources.

Usage:
    python3 tools/build_chinese_data.py --mmah <dir> --hsk <dir>

--mmah  a directory with graphics.txt and dictionary.txt from
        https://github.com/skishore/makemeahanzi
--hsk   a directory with complete.json from
        https://github.com/drkameleon/complete-hsk-vocabulary

Outputs (formats are read by languages/chinese, see StrokeArchive.kt and ChineseDictionary.kt):
    strokes.idx / strokes.bin  stroke outlines and centre lines, one record per character
    medians.bin                simplified centre lines of all characters, for handwriting search
    characters.tsv             one row per character
    words.tsv                  example words
    courses.tsv                the ordered characters of each course level
"""

import argparse
import collections
import json
import pathlib
import re
import struct
import unicodedata

OUT = pathlib.Path(__file__).resolve().parent.parent / "languages" / "chinese" / "data"
OPS = {"M": (0, 1), "L": (1, 1), "Q": (2, 2), "C": (3, 3), "Z": (4, 0)}
# Particles are read with a neutral tone, which the word statistics cannot rank.
READING_OVERRIDES = {
    "的": ["de", "dì", "dí"],
    "了": ["le", "liǎo"],
    "着": ["zhe", "zháo", "zhuó"],
    "得": ["de", "dé", "děi"],
    "们": ["men"],
    "吗": ["ma"],
    "呢": ["ne", "ní"],
    "吧": ["ba"],
    "么": ["me"],
}
TONES = "\u0304\u0301\u030c\u0300"


def varint(value):
    """Zigzag varint, the same encoding as protocol buffers' sint32."""
    value = (value << 1) ^ (value >> 31)
    out = bytearray()
    while value > 0x7F:
        out.append(value & 0x7F | 0x80)
        value >>= 7
    out.append(value)
    return bytes(out)


def flip(x, y):
    """Upstream uses a 1024 box with y up and the baseline at 124. We use y down from the top."""
    return round(x), round(900 - y)


def encode_path(path):
    out = bytearray()
    px = py = 0
    tokens = re.findall(r"[A-Z]|-?[\d.]+", path)
    i = 0
    count = 0
    while i < len(tokens):
        code, points = OPS[tokens[i]]
        i += 1
        out.append(code)
        count += 1
        for _ in range(points):
            x, y = flip(float(tokens[i]), float(tokens[i + 1]))
            i += 2
            out += varint(x - px) + varint(y - py)
            px, py = x, y
    return varint(count) + bytes(out)


def encode_points(points):
    out = bytearray(varint(len(points)))
    px = py = 0
    for point in points:
        x, y = flip(*point)
        out += varint(x - px) + varint(y - py)
        px, py = x, y
    return bytes(out)


def is_hanzi(char):
    code = ord(char)
    return 0x4E00 <= code <= 0x9FFF or 0x3400 <= code <= 0x4DBF


def syllables(form):
    return form["transcriptions"]["pinyin"].replace("'", " ").replace("’", " ").split()


def clean(text):
    return re.sub(r"\s+", " ", text.replace("\xa0", " ")).strip()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--mmah", type=pathlib.Path, required=True)
    parser.add_argument("--hsk", type=pathlib.Path, required=True)
    args = parser.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)

    def lines(name):
        with open(args.mmah / name, encoding="utf-8") as file:
            return [json.loads(line) for line in file]

    graphics = {g["character"]: g for g in lines("graphics.txt")}
    dictionary = {d["character"]: d for d in lines("dictionary.txt")}
    vocabulary = json.loads((args.hsk / "complete.json").read_text(encoding="utf-8"))
    chars = sorted(graphics, key=ord)

    # Strokes: index of (code point, offset), then the records.
    index, blob, medians = bytearray(), bytearray(), bytearray()
    index += struct.pack(">i", len(chars))
    medians += struct.pack(">i", len(chars))
    for char in chars:
        entry = graphics[char]
        index += struct.pack(">ii", ord(char), len(blob))
        blob += varint(len(entry["strokes"]))
        medians += struct.pack(">iB", ord(char), len(entry["medians"]))
        for path, median in zip(entry["strokes"], entry["medians"], strict=True):
            blob += encode_path(path) + encode_points(median)
            medians += struct.pack("B", len(median))
            for point in median:
                x, y = flip(*point)
                medians += struct.pack("BB", min(max(x // 4, 0), 255), min(max(y // 4, 0), 255))
    (OUT / "strokes.idx").write_bytes(index)
    (OUT / "strokes.bin").write_bytes(blob)
    (OUT / "medians.bin").write_bytes(medians)

    # Readings: how often each syllable is used for a character across the vocabulary.
    readings = collections.defaultdict(collections.Counter)
    traditional = collections.defaultdict(collections.Counter)
    frequency = {}
    for word in vocabulary:
        simplified = word["simplified"]
        for char in simplified:
            if is_hanzi(char):
                frequency[char] = min(frequency.get(char, 10**9), word["frequency"])
        for form in word["forms"]:
            parts = syllables(form)
            if len(parts) == len(simplified) == len(form["traditional"]):
                proper_noun = form["transcriptions"]["pinyin"][:1].isupper()
                for char, trad, part in zip(simplified, form["traditional"], parts):
                    if not is_hanzi(char):
                        continue
                    # A one-character entry is listed for each of its readings, so it adds no weight.
                    weight = 1 if len(simplified) == 1 or proper_noun else 3
                    part = part.lower()
                    neutral = not any(t in unicodedata.normalize("NFD", part) for t in TONES)
                    readings[char][part] += 0 if neutral else weight
                    if trad != char and trad in graphics:
                        traditional[char][trad] += 1

    levels = {"hsk3": "newest", "hsk2": "old"}
    level_of = collections.defaultdict(dict)
    courses = []
    for course, prefix in levels.items():
        seen = set()
        for level in range(1, 8):
            tag = f"{prefix}-{level}"
            words = sorted((w for w in vocabulary if tag in w["level"]), key=lambda w: w["frequency"])
            ordered = []
            for word in words:
                for char in word["simplified"]:
                    if is_hanzi(char) and char in graphics and char not in seen:
                        seen.add(char)
                        ordered.append(char)
                        level_of[char][course] = level
            if ordered:
                courses.append(f"{course}\t{level}\t{''.join(ordered)}")
    (OUT / "courses.tsv").write_text("\n".join(courses) + "\n", encoding="utf-8")

    rows = []
    for char in chars:
        entry = dictionary[char]
        used = [r for r, n in readings[char].most_common() if n >= 1]
        base = [clean(p) for p in entry["pinyin"]]
        pinyin = list(dict.fromkeys(used[:4] + base))
        pinyin = READING_OVERRIDES.get(char, pinyin)
        etymology = entry.get("etymology", {})
        hint = clean(etymology.get("hint", ""))
        semantic = clean(etymology.get("semantic") or "")
        phonetic = clean(etymology.get("phonetic") or "")
        if etymology.get("type") == "pictophonetic" and semantic:
            meaning = f" ({hint})" if hint else ""
            hint = f"{semantic}{meaning} suggests the meaning"
            if phonetic:
                hint += f", {phonetic} suggests the sound"
        elif hint:
            hint = hint[0].upper() + hint[1:]
        trad = "".join(t for t, _ in traditional[char].most_common(3))
        rows.append(
            "\t".join(
                [
                    char,
                    str(len(graphics[char]["strokes"])),
                    ",".join(pinyin),
                    clean(entry.get("definition") or ""),
                    clean(entry["radical"]),
                    clean(entry["decomposition"]).replace("？", ""),
                    hint,
                    trad,
                    str(frequency.get(char, 0)),
                    str(level_of[char].get("hsk3", 0)),
                    str(level_of[char].get("hsk2", 0)),
                ]
            )
        )
    assert all(row.count("\t") == 10 and "\n" not in row for row in rows)
    (OUT / "characters.tsv").write_text("\n".join(rows) + "\n", encoding="utf-8")

    # Example words: the most common multi-character words, enough to cover every course character.
    per_char = collections.Counter()
    word_rows = []
    for word in sorted(vocabulary, key=lambda w: w["frequency"]):
        simplified = word["simplified"]
        if not 2 <= len(simplified) <= 4 or not all(is_hanzi(c) for c in simplified):
            continue
        if all(per_char[c] >= 6 for c in simplified):
            continue
        # Prefer an ordinary reading over a proper noun such as a surname.
        form = min(word["forms"], key=lambda f: f["transcriptions"]["pinyin"][:1].isupper())
        meaning = clean("; ".join(form["meanings"][:2]))
        if len(meaning) > 90:
            meaning = clean(form["meanings"][0])[:90].rsplit(";", 1)[0]
        for char in set(simplified):
            per_char[char] += 1
        word_rows.append(f"{simplified}\t{form['traditional']}\t{form['transcriptions']['pinyin']}\t{meaning}")
    (OUT / "words.tsv").write_text("\n".join(word_rows) + "\n", encoding="utf-8")

    for path in sorted(OUT.iterdir()):
        print(f"{path.name:16} {path.stat().st_size:>10,}")
    print(f"{len(chars)} characters, {len(word_rows)} words")


if __name__ == "__main__":
    main()
