"""Build offline keyboard search data from Unicode Emoji 16.0 and English CLDR 47."""
import hashlib
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

SOURCES = {
    "emoji-test.txt": "24f0c534e86cf142e2496953e8f0e46a3e702392911eddcd29c6cced85139697",
    "annotations.xml": "b33e2e88ed2fb8c438c1efa9747b9d845e8d7d74ef0c32342a805c0f46fdd7ec",
    "derived.xml": "4f93a6780bcf83f85bf727af80ca18525b290910c378da169d5cb2ce938d765d",
}
VARIATION_SELECTOR = "\ufe0f"
ALIASES = {
    "😂": "lol lmao laughing", "🤣": "rofl lol laughing", "❤️": "love red heart",
    "👍": "yes ok like +1", "👎": "no dislike -1", "🙏": "thanks thank you please",
    "🇬🇧": "uk britain british united kingdom", "🔥": "lit hot", "💩": "poo poop",
    "✅": "tick done yes", "🎉": "party congratulations congrats", "🤦": "facepalm",
}


def read_source(directory, name):
    data = (directory / name).read_bytes()
    if hashlib.sha256(data).hexdigest() != SOURCES[name]:
        raise ValueError(f"Unexpected Unicode file {name}")
    return data.decode("utf-8")


def keywords(directory):
    terms = {}
    for name in ("annotations.xml", "derived.xml"):
        root = ET.fromstring(read_source(directory, name))
        for annotation in root.iter("annotation"):
            if annotation.get("type") != "tts" and annotation.text:
                terms[annotation.attrib["cp"]] = annotation.text.replace(" | ", " ")
    return terms


def catalogue(directory):
    lookup = keywords(directory)
    for line in read_source(directory, "emoji-test.txt").splitlines():
        code, _, description = line.partition("#")
        if code.partition(";")[2].strip() != "fully-qualified":
            continue
        glyph, _, name = description.strip().split(maxsplit=2)
        # CLDR omits variation selectors. Android needs them in the actual inserted text.
        terms = lookup.get(glyph.replace(VARIATION_SELECTOR, ""), "")
        yield "\t".join((glyph, name, (terms + " " + ALIASES.get(glyph, "")).strip() or name))


if __name__ == "__main__":
    destination = Path(__file__).resolve().parents[1] / "app/assets/emoji.tsv"
    destination.write_text("\n".join(catalogue(Path(sys.argv[1]))) + "\n", encoding="utf-8")
