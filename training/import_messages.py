"""Prepare separate, local text samples for prediction tests without logging input."""

import argparse
from datetime import datetime, timedelta
import os
from pathlib import Path
import re
import tempfile

from signal_text import signal_messages
from whatsapp_text import whatsapp_messages

PRIVATE = Path(__file__).resolve().parents[1] / "private"
HOLDOUT = timedelta(days=30)
# Omit the whole message to avoid inventing transitions across a removed span.
SKIP = re.compile(
    r"<media omitted>|https?://|www\.|\S+@\S+|\b[\w-]+(?:\.[\w-]+)*\.[a-z]{2,}\b"
    r"|(?:\d[ ()+.-]*){4,}|\b(?:password|passphrase|passcode|otp|verification code|recovery key)\b",
    re.IGNORECASE,
)


def whatsapp_export(folder: Path, sender: str) -> list[tuple[datetime, str]]:
    # Extracted TXT and its original ZIP often coexist. Read only plain exports.
    records = []
    for path in sorted(folder.glob("*.txt")):
        if path.is_symlink() or not path.is_file():
            continue
        with path.open(encoding="utf-8-sig") as lines:
            records.extend(whatsapp_messages(lines, sender))
    return records


def split_messages(records: list[tuple[datetime, str]]) -> tuple[list[str], list[str]]:
    if not records:
        raise ValueError("No matching outgoing messages")
    cutoff = max(sent for sent, _ in records) - HOLDOUT
    train, test = [], []
    for sent, text in sorted(records, key=lambda record: record[0]):
        if not text.strip() or SKIP.search(text):
            continue
        # Preserve hard line boundaries. Every line in a message belongs to the same split.
        (test if sent > cutoff else train).append(text.strip())
    if not train and not test:
        raise ValueError("No usable messages")
    return train, test


def write_sample(root: Path, source: str, records: list[tuple[datetime, str]]) -> None:
    train, test = split_messages(records)
    root.mkdir(mode=0o700, parents=True, exist_ok=True)
    directory = Path(tempfile.mkdtemp(prefix=source + "-", dir=root))
    for name, messages in (("train", train), ("test", test)):
        with (directory / (name + ".txt")).open("x", encoding="utf-8") as output:
            for body in messages:
                print(body, file=output)
    print(f"{directory.name} selected={len(records)} train={len(train)} test={len(test)} "
          f"skipped={len(records) - len(train) - len(test)}")


def main() -> int:
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    sources = parser.add_subparsers(dest="source", required=True)
    whatsapp = sources.add_parser("whatsapp")
    whatsapp.add_argument("folder", type=Path)
    whatsapp.add_argument("--sender", required=True)
    signal = sources.add_parser("signal")
    signal.add_argument("profile", type=Path)
    args = parser.parse_args()
    try:
        if args.source == "whatsapp":
            records = whatsapp_export(args.folder, args.sender)
        else:
            records = signal_messages(args.profile)
        write_sample(PRIVATE / "samples", args.source, records)
    except (OSError, RuntimeError, ValueError, OverflowError) as error:
        # Even filenames and decoding errors can contain private data.
        print(f"{args.source} import failed ({type(error).__name__}). Check the source, "
              "sender or closed Desktop profile and installed tools.")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
