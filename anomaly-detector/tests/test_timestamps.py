import unittest
from datetime import datetime, timezone

from app.timestamps import parse_timestamp


class TimestampParsingTests(unittest.TestCase):
    def test_parses_iso_timestamp_to_epoch_seconds(self):
        parsed = parse_timestamp("2024-01-01T00:00:00Z")
        expected = datetime(2024, 1, 1, tzinfo=timezone.utc).timestamp()
        self.assertEqual(parsed, expected)

    def test_invalid_timestamp_falls_back_to_current_time(self):
        before = datetime.now(timezone.utc).timestamp()
        parsed = parse_timestamp("not-a-timestamp")
        after = datetime.now(timezone.utc).timestamp()
        self.assertLessEqual(before, parsed)
        self.assertLessEqual(parsed, after)

    def test_missing_timestamp_falls_back_to_current_time(self):
        before = datetime.now(timezone.utc).timestamp()
        parsed = parse_timestamp(None)
        after = datetime.now(timezone.utc).timestamp()
        self.assertLessEqual(before, parsed)
        self.assertLessEqual(parsed, after)


if __name__ == "__main__":
    unittest.main()
