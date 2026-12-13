"""Read outgoing text without creating a temporary Android recipient table."""

from datetime import datetime
from pathlib import Path
import re
import subprocess

# Hex keeps embedded newlines and delimiters out of the tool's line-oriented format.
# The count lets us reject partial exports even if the tool exits successfully.
OUTGOING_SQL = """
SELECT 'KBDROW:' || count(*) OVER () || ':' || sent_at || ':' || hex(body) || ':END'
FROM messages
WHERE type = 'outgoing' AND length(trim(body)) > 0 AND sent_at > 0
  AND coalesce(json_extract(json, '$.expireTimer'), 0) = 0
  AND coalesce(json_extract(json, '$.isErased'), 0) = 0
  AND coalesce(json_extract(json, '$.deletedForEveryone'), 0) = 0
  AND coalesce(json_extract(json, '$.isViewOnce'), 0) = 0
ORDER BY sent_at, rowid
"""
ROW = re.compile(rb"KBDROW:([0-9]+):([0-9]+):([0-9A-F]+):END")
MILLIS_PER_SECOND = 1000


def decode_rows(output: bytes) -> list[tuple[datetime, str]]:
    records = []
    expected = None
    for match in ROW.finditer(output):
        count, millis, encoded = match.groups()
        if expected is None:
            expected = int(count)
        if expected != int(count):
            raise ValueError("Inconsistent Signal row counts")
        sent = datetime.fromtimestamp(int(millis) / MILLIS_PER_SECOND)
        records.append((sent, bytes.fromhex(encoded.decode('ascii')).decode('utf-8')))
    if not records or len(records) != expected:
        raise ValueError("Empty or incomplete Signal export")
    return records


def signal_messages(profile: Path) -> list[tuple[datetime, str]]:
    database = profile / "sql" / "db.sqlite"
    if not database.is_file() or not (profile / "config.json").is_file():
        raise ValueError("Missing Signal Desktop profile")
    if database.with_name("db.sqlite-wal").exists():
        raise ValueError("Close Signal Desktop before importing")
    # Diagnostics may contain identifiers. Never forward either stream to the terminal.
    result = subprocess.run(
        ["signalbackup-tools", "--desktopdir", str(profile), "--rundtsqlquery", OUTGOING_SQL],
        stdin=subprocess.DEVNULL, capture_output=True,
    )
    if result.returncode or b"[Error]" in result.stderr or b"[Error]" in result.stdout:
        raise RuntimeError("Signal Desktop query failed")
    return decode_rows(result.stdout)
