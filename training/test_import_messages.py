from contextlib import redirect_stdout
from datetime import datetime, timedelta
from io import StringIO
from pathlib import Path
from subprocess import CompletedProcess
from tempfile import TemporaryDirectory
import sqlite3
import unittest
from unittest.mock import patch

from import_messages import split_messages, whatsapp_export, write_sample
from signal_text import OUTGOING_SQL, decode_rows, signal_messages


class SignalQueryTest(unittest.TestCase):
    def test_author_filter_and_round_trip(self):
        db = sqlite3.connect(":memory:")
        db.execute("CREATE TABLE messages(type TEXT, sent_at INTEGER, body TEXT, json TEXT)")
        valid = "first:END\nKBDROW:🌍"
        db.executemany("INSERT INTO messages VALUES (?, 1000, ?, ?)", [
            ("outgoing", valid, "{}"),
            ("incoming", "other", "{}"),
            ("outgoing", None, "{}"),
            ("outgoing", " ", "{}"),
            ("outgoing", "deleted", '{"deletedForEveryone":true}'),
            ("outgoing", "expired", '{"expireTimer":60}'),
            ("outgoing", "removed", '{"isErased":true}'),
            ("outgoing", "once", '{"isViewOnce":true}'),
        ])
        rows = [value.encode() for value, in db.execute(OUTGOING_SQL)]
        db.close()
        self.assertEqual(decode_rows(b"tool log\n" + b"\n".join(rows)), [(datetime.fromtimestamp(1), valid)])

    def test_reject_incomplete_or_duplicate_results(self):
        for data in (b"", b"KBDROW:2:1000:41:END", b"KBDROW:1:1000:41:END" * 2,
                     b"KBDROW:2:1000:41:END KBDROW:1:1000:41:END"):
            with self.assertRaises(ValueError):
                decode_rows(data)

    @patch("signal_text.subprocess.run")
    def test_closed_profile_and_diagnostics(self, run):
        with TemporaryDirectory() as path:
            profile = Path(path)
            with self.assertRaises(ValueError):
                signal_messages(profile)
            (profile / "config.json").touch()
            (profile / "sql").mkdir()
            (profile / "sql/db.sqlite").touch()
            wal = profile / "sql/db.sqlite-wal"
            wal.touch()
            with self.assertRaises(ValueError):
                signal_messages(profile)
            run.assert_not_called()
            wal.unlink()
            run.return_value = CompletedProcess([], 0, b"KBDROW:1:1000:41:END", b"")
            self.assertEqual(signal_messages(profile)[0][1], "A")
            run.return_value = CompletedProcess([], 0, b"", b"[Error] private diagnostic")
            with self.assertRaisesRegex(RuntimeError, "^Signal Desktop query failed$"):
                signal_messages(profile)


class MessageSplitTest(unittest.TestCase):
    def test_plain_export_only(self):
        with TemporaryDirectory() as path:
            root = Path(path)
            sample = "23/07/2025, 00:07 - Author: hi"
            for suffix in (".txt", ".zip"):
                (root / ("example" + suffix)).write_text(sample, encoding="utf-8-sig")
            self.assertEqual(whatsapp_export(root, "Author"), [(datetime(2025, 7, 23, 0, 7), "hi")])

    def test_chronological_filtering(self):
        now = datetime(2026, 1, 1)
        removed = ["<Media omitted>", "visit example.org", "x@y", "1234", "verification code", "https://local"]
        records = [(now, "test"), (now - timedelta(days=30), "train\nagain")]
        records.extend((now, text) for text in removed)
        self.assertEqual(split_messages(records), (["train\nagain"], ["test"]))
        for empty in ([], [(now, "1234")]):
            with self.assertRaises(ValueError):
                split_messages(empty)

    def test_output_is_private_and_separate_for_each_run(self):
        with TemporaryDirectory() as path, redirect_stdout(StringIO()) as log:
            root = Path(path) / "samples"
            for _ in range(2):
                write_sample(root, "test", [(datetime.now(), "example message")])
            self.assertNotIn("example message", log.getvalue())
            self.assertEqual(2, len(list(root.iterdir())))
            for folder in root.iterdir():
                self.assertEqual(0, folder.stat().st_mode & 0o077)
                self.assertEqual("example message\n", (folder / "test.txt").read_text())
                self.assertEqual("", (folder / "train.txt").read_text())
