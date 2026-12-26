import json
import unittest
from build_station_directory import OUTPUT, build


class StationDirectoryBuildTest(unittest.TestCase):
    def test_bundled_directory_matches_reviewed_sources(self):
        self.assertEqual(build(), json.loads(OUTPUT.read_text(encoding="utf-8")))

    def test_identity_and_exclusions(self):
        stations = {station["id"]: station for station in build()["stations"]}
        self.assertEqual(148, len(stations))
        self.assertNotIn("way/1574727404", stations)
        self.assertNotIn("node/13127975089", stations)
        self.assertIn("شهید سلطانی", stations["node/5607263132"]["aliases"])
        self.assertIn("14118531905", {entry["id"] for entry in stations["node/5607263132"]["entrances"]})
        for key in ("node/11528229167", "node/10701601167", "node/10701601168"):
            self.assertTrue(stations[key]["entrances"])


if __name__ == "__main__":
    unittest.main()
