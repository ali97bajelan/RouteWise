import json
import unittest
from pathlib import Path

from extract_line7_timetable import ROOT, extract


class Line7TimetableTest(unittest.TestCase):
    def test_bundled_data_matches_source_and_graph(self):
        source = ROOT / "docs/data/metro-timetables/line-7/source.xlsx"
        asset = ROOT / "app/src/main/assets/metro/timetables/line-7.json"
        actual = json.loads(asset.read_text(encoding="utf-8"))
        self.assertEqual(extract(source), actual)

        graph = json.loads((ROOT / "app/src/main/assets/metro/tehran/graph.json").read_text(encoding="utf-8"))
        route = next(route for route in graph["routes"] if route["id"] == "tehran:route:line-7-main")
        stops = [stop["stationId"] for stop in route["stops"]]
        self.assertEqual([85, 73, 67, 85, 73, 67], [len(s["trips"]) for s in actual["schedules"]])
        for schedule in actual["schedules"]:
            self.assertIn(schedule["stations"], (stops, stops[::-1]))
            for trip in schedule["trips"]:
                self.assertEqual(len(stops), len(trip))
                self.assertEqual(trip, sorted(trip))
                self.assertTrue(all(0 <= value < 86400 for value in trip))


if __name__ == "__main__":
    unittest.main()
