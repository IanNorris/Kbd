"""Extract one sender's text messages from an Android WhatsApp export."""

from collections.abc import Iterable, Iterator
from datetime import datetime
import re


EXPORT_MARKS = "\ufeff\u061c\u200e\u200f\u202a\u202b\u202c\u202d\u202e\u2066\u2067\u2068\u2069"
REMOVE_EXPORT_MARKS = str.maketrans("", "", EXPORT_MARKS)
DATE_BOUNDARY = re.compile(r"^\s*\[?\s*\d{1,4}\s*[-/.]\s*\d{1,2}\s*[-/.]\s*\d{1,4}(?!\d)")
HEADER_SEPARATOR = re.compile(rf"\s[{EXPORT_MARKS}]*-[{EXPORT_MARKS}]*\s")
SENDER_SEPARATOR = re.compile(rf":[{EXPORT_MARKS}]* ")
TIMESTAMP = re.compile(r"[0-9]{1,2}/[0-9]{1,2}/[0-9]{4},\s+[0-9]{1,2}:[0-9]{2}")
TIMESTAMP_FORMAT = "%d/%m/%Y, %H:%M"
MEDIA_OMITTED = "<Media omitted>"


def _sender_record(line: str, sender: str) -> tuple[datetime, list[str]] | None:
    fields = HEADER_SEPARATOR.split(line, maxsplit=1)
    if len(fields) != 2:
        return None
    stamp, payload = fields
    stamp = stamp.translate(REMOVE_EXPORT_MARKS)
    if not TIMESTAMP.fullmatch(stamp):
        return None
    fields = SENDER_SEPARATOR.split(payload, maxsplit=1)
    if len(fields) != 2:
        return None
    name, body = fields
    if name.strip(EXPORT_MARKS) != sender:
        return None
    if MEDIA_OMITTED in body.translate(REMOVE_EXPORT_MARKS):
        return None
    try:
        return datetime.strptime(stamp, TIMESTAMP_FORMAT), [body.lstrip(EXPORT_MARKS)]
    except ValueError:
        return None


def whatsapp_messages(lines: Iterable[str], sender: str) -> Iterator[tuple[datetime, str]]:
    """Yield local timestamps and nonempty text from complete matching records."""
    if not sender:
        return
    pending = None
    for raw_line in lines:
        line = raw_line.rstrip("\r\n")
        visible = line.translate(REMOVE_EXPORT_MARKS)
        # An unsupported date header still ends the previous record.
        if DATE_BOUNDARY.match(visible):
            if pending is not None:
                timestamp, parts = pending
                body = "\n".join(parts)
                if body.strip():
                    yield timestamp, body
            pending = _sender_record(line, sender)
        elif pending is not None:
            # A marker on any continuation line invalidates the whole record.
            if MEDIA_OMITTED in visible:
                pending = None
            else:
                pending[1].append(line.lstrip(EXPORT_MARKS))
    if pending is not None:
        timestamp, parts = pending
        body = "\n".join(parts)
        if body.strip():
            yield timestamp, body
