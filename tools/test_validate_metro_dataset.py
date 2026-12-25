import copy
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from jsonschema import Draft202012Validator
from validate_metro_dataset import SCHEMA, load_json, validate

ROOT = Path(__file__).resolve().parents[1]
FIXTURE = ROOT / "tools/fixtures/metro-dataset-synthetic-v1.json"
CLI = ROOT / "tools/validate_metro_dataset.py"


class DatasetValidationTest(unittest.TestCase):
    def setUp(self):
        self.data = load_json(FIXTURE)

    def assertInvalid(self, fragment):
        self.assertTrue(any(fragment in error for error in validate(self.data)), validate(self.data))

    def test_schema_and_synthetic_fixture(self):
        Draft202012Validator.check_schema(load_json(SCHEMA))
        self.assertEqual([], validate(self.data))

    def test_station_aliases_are_optional_and_validate_contents(self):
        station = self.data["stations"][0]
        station["aliases"] = ["Old name", "نام قدیمی"]
        self.assertEqual([], validate(self.data))
        for aliases in ([""], ["same", "same"], None):
            with self.subTest(aliases=aliases):
                station["aliases"] = aliases
                self.assertTrue(validate(self.data))

    def test_requires_explicit_nullable_fields_and_supported_version(self):
        del self.data["stations"][0]["nameEn"]
        self.data["metadata"]["schemaVersion"] = 2
        self.assertTrue(validate(self.data))

    def test_checks_cross_references_and_ride_direction(self):
        self.data["stations"][0]["sourceIds"] = ["missing"]
        self.data["rides"][0]["fromStationId"] = "b"
        self.data["rides"][0]["toStationId"] = "a"
        self.assertInvalid("unknown source")
        self.assertInvalid("consecutive directed stops")

    def test_rejects_duplicate_ids_and_edges(self):
        self.data["stations"].append(copy.deepcopy(self.data["stations"][0]))
        self.data["rides"].append(copy.deepcopy(self.data["rides"][0]))
        self.assertInvalid("duplicate ID")
        self.assertInvalid("duplicate edge")

    def test_rejects_invalid_dates_duration_and_coordinates(self):
        self.data["stations"][0]["coordinate"]["latitude"] = 91
        self.data["timings"][0]["validFrom"] = "2026-02-30"
        self.data["rides"][0]["duration"] = {"seconds": 10, "kind": "ESTIMATED", "sourceIds": ["fixture"], "explanation": None}
        self.assertGreaterEqual(len(validate(self.data)), 3)

    def test_equal_times_in_different_forms_are_ambiguous(self):
        self.data["timings"][0]["window"] = {"start": "01:00", "end": "01:00:00.000000000"}
        self.assertInvalid("ambiguous service window")

    def test_rejects_unrepresentable_timestamp_precision_and_offset(self):
        for timestamp in ("2026-01-01T00:00:00.1234567890Z", "2026-01-01T00:00:00+18:01", "0000-01-01T00:00:00Z"):
            with self.subTest(timestamp=timestamp):
                self.data["metadata"]["generatedAt"] = timestamp
                self.assertTrue(validate(self.data))

    def test_nan_and_duplicate_keys_are_rejected_by_cli(self):
        for contents in ('{"metadata": NaN}', '{"metadata": {}, "metadata": {}}'):
            with self.subTest(contents=contents), tempfile.TemporaryDirectory() as directory:
                path = Path(directory) / "invalid.json"
                path.write_text(contents, encoding="utf-8")
                result = subprocess.run([sys.executable, str(CLI), str(path)], capture_output=True, text=True)
                self.assertEqual(2, result.returncode)
                self.assertIn("Cannot read JSON", result.stderr)

    def test_cli_returns_nonzero_for_invalid_dataset(self):
        self.data["patterns"][0]["lineId"] = "missing"
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "invalid.json"
            path.write_text(json.dumps(self.data), encoding="utf-8")
            result = subprocess.run([sys.executable, str(CLI), str(path)], capture_output=True, text=True)
            self.assertEqual(1, result.returncode)
            self.assertIn("unknown line", result.stderr)


if __name__ == "__main__":
    unittest.main()
