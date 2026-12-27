import copy
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from jsonschema import Draft202012Validator
from validate_metro_dataset import SCHEMA, connectivity_report, load_json, validate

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

    def test_connectivity_reports_gaps_without_inventing_transfers(self):
        pattern = copy.deepcopy(self.data["patterns"][0])
        pattern["id"] = "q"
        pattern["orderedStationIds"] = ["b", "a"]
        self.data["patterns"].append(pattern)
        station = copy.deepcopy(self.data["stations"][0])
        station["id"] = "c"
        self.data["stations"].append(station)
        self.assertEqual([], validate(self.data))
        report = connectivity_report(self.data)
        self.assertEqual(3, len(report["weakComponents"]))
        self.assertEqual(["c"], report["stationsWithoutPattern"])
        self.assertEqual([{"patternId": "q", "fromStationId": "b", "toStationId": "a"}], report["missingRideRecords"])
        self.assertEqual(4, len(report["unlinkedSameStationPatternPairs"]))
        shuffled = copy.deepcopy(self.data)
        shuffled["patterns"].reverse()
        shuffled["stations"].reverse()
        self.assertEqual(report, connectivity_report(shuffled))

        self.data["rides"].append({"patternId": "q", "fromStationId": "b", "toStationId": "a", "duration": None, "sourceIds": ["fixture"]})
        self.data["transfers"].append({"from": {"stationId": "b", "patternId": "p"},
            "to": {"stationId": "a", "patternId": "q"}, "duration": None,
            "accessibility": "UNKNOWN", "sourceIds": ["fixture"]})
        self.assertEqual([], validate(self.data))
        report = connectivity_report(self.data)
        self.assertEqual(1, len(report["weakComponents"]))
        self.assertEqual([], report["missingRideRecords"])
        # A cross-station transfer does not imply either same-station direction.
        self.assertEqual(4, len(report["unlinkedSameStationPatternPairs"]))
        self.data["transfers"].append({"from": {"stationId": "b", "patternId": "p"},
            "to": {"stationId": "b", "patternId": "q"}, "duration": None,
            "accessibility": "UNKNOWN", "sourceIds": ["fixture"]})
        pairs = connectivity_report(self.data)["unlinkedSameStationPatternPairs"]
        self.assertNotIn({"stationId": "b", "fromPatternId": "p", "toPatternId": "q"}, pairs)
        self.assertIn({"stationId": "b", "fromPatternId": "q", "toPatternId": "p"}, pairs)

    def test_directed_components_reflect_one_way_and_return_transfers(self):
        reverse = copy.deepcopy(self.data["patterns"][0])
        reverse["id"] = "q"
        reverse["orderedStationIds"] = ["b", "a"]
        self.data["patterns"].append(reverse)
        self.data["rides"].append({"patternId": "q", "fromStationId": "b", "toStationId": "a",
                                   "duration": None, "sourceIds": ["fixture"]})
        def transfer(station, source, target):
            return {"from": {"stationId": station, "patternId": source},
                    "to": {"stationId": station, "patternId": target},
                    "duration": None, "accessibility": "UNKNOWN", "sourceIds": ["fixture"]}
        self.data["transfers"].append(transfer("b", "p", "q"))
        self.assertEqual([], validate(self.data))
        report = connectivity_report(self.data)
        self.assertEqual(1, len(report["weakComponents"]))
        self.assertEqual(4, len(report["strongComponents"]))
        self.data["transfers"].append(transfer("a", "q", "p"))
        report = connectivity_report(self.data)
        self.assertEqual(1, len(report["strongComponents"]))
        self.assertEqual(4, len(report["strongComponents"][0]))
        shuffled = copy.deepcopy(self.data)
        shuffled["patterns"].reverse()
        shuffled["rides"].reverse()
        shuffled["transfers"].reverse()
        self.assertEqual(report, connectivity_report(shuffled))

    def test_connectivity_cli_only_reports_structurally_valid_data(self):
        result = subprocess.run([sys.executable, str(CLI), str(FIXTURE), "--connectivity-report"], capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr)
        report = json.loads(result.stdout)
        self.assertEqual("synthetic-1", report["datasetVersion"])
        self.assertEqual(1, len(report["weakComponents"]))
        self.data["patterns"][0]["lineId"] = "missing"
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "invalid.json"
            path.write_text(json.dumps(self.data), encoding="utf-8")
            result = subprocess.run([sys.executable, str(CLI), str(path), "--connectivity-report"], capture_output=True, text=True)
            self.assertEqual(1, result.returncode)
            self.assertEqual("", result.stdout)

    def test_nonfinite_numbers_and_duplicate_keys_are_rejected_by_cli(self):
        for contents in ('{"metadata": NaN}', '{"metadata": 1e400}',
                         '{"metadata": -1e400}', '{"metadata": {}, "metadata": {}}'):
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
