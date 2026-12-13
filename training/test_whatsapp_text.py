from datetime import datetime
from io import StringIO
import unittest

from whatsapp_text import whatsapp_messages


class WhatsAppMessagesTest(unittest.TestCase):
    def test_exact_sender_and_multiline_text(self):
        export = StringIO(
            "readme\r\n"
            "\ufeff\u200e31/01/2025, 09:12 \u200f-\u200e \u2068Test Sender\u2069:\u200e First: line\r\n"
            "  indented line\r\n"
            "\r\n"
            "Last line\r\n"
            "31/01/2025, 09:13 - Test Sender Extra: prefix match\r\n"
            "31/01/2025, 09:14 - test sender: case mismatch\r\n"
            "31/01/2025, 09:15 - Test\u200e Sender: distinct display name\r\n"
            "31/01/2025, 09:16 - Test Sender joined the group\r\n"
            "orphan continuation\r\n"
            "1/2/2025, 9:17 - Test Sender: Final record"
        )

        self.assertEqual(
            list(whatsapp_messages(export, "Test Sender")),
            [
                (datetime(2025, 1, 31, 9, 12), "First: line\n  indented line\n\nLast line"),
                (datetime(2025, 2, 1, 9, 17), "Final record"),
            ],
        )

    def test_media_marker_discards_the_entire_record(self):
        lines = [
            "01/02/2025, 09:05 - Test Sender: Caption <Media omitted>",
            "caption continued",
            "01/02/2025, 09:06 - Test Sender: Caption before marker",
            "more text",
            "\u200e<Media\u200f omitted>",
            "more caption",
            "01/02/2025, 09:07 - Other Sender: <Media omitted>",
            "other caption",
            "01/02/2025, 09:08 - Test Sender: Kept",
            "01/02/2025, 09:09 - Test Sender: Final caption",
            "<Media omitted>",
        ]

        self.assertEqual(
            list(whatsapp_messages(iter(lines), "Test Sender")),
            [(datetime(2025, 2, 1, 9, 8), "Kept")],
        )

    def test_unsupported_date_boundaries_discard_continuations(self):
        lines = [
            "01/02/2025, 09:05 - Test Sender: Before unsupported header",
            "\u200e[01/02/25, 9:06:00 AM] Other Sender: Unsupported header",
            "other continuation",
            "2025-02-01, 09:07 - Test Sender: Unsupported date order",
            "another continuation",
            "01 / 02 / 2025 09:07:30 Other Sender: Unsupported spacing",
            "third continuation",
            "31/02/2025, 09:08 - Test Sender: Invalid date",
            "invalid record continuation",
            "01/02/2025, 09:09 - Test Sender: After unsupported headers",
        ]

        self.assertEqual(
            list(whatsapp_messages(lines, "Test Sender")),
            [
                (datetime(2025, 2, 1, 9, 5), "Before unsupported header"),
                (datetime(2025, 2, 1, 9, 9), "After unsupported headers"),
            ],
        )

    def test_empty_input_and_blank_messages(self):
        self.assertEqual(list(whatsapp_messages([], "Test Sender")), [])
        self.assertEqual(list(whatsapp_messages(["\n", "\ufeff\n"], "Test Sender")), [])
        self.assertEqual(list(whatsapp_messages(["01/02/2025, 09:05 - : Text"], "")), [])
        self.assertEqual(
            list(whatsapp_messages(["01/02/2025, 09:05 - Test Sender: \n", " \n"], "Test Sender")),
            [],
        )


if __name__ == "__main__":
    unittest.main()
