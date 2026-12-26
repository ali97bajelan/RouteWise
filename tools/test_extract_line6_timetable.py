import json
import unittest

from extract_line6_timetable import ROOT, extract


class Line6TimetableTest(unittest.TestCase):
    def test_workbook_asset_and_graph_mapping(self):
        source = ROOT / "docs/data/metro-timetables/line-6/source.xlsx"
        asset = json.loads((ROOT / "app/src/main/assets/metro/timetables/line-6.json").read_text(encoding="utf-8"))
        self.assertEqual(extract(source), asset)
        graph = json.loads((ROOT / "app/src/main/assets/metro/tehran/graph.json").read_text(encoding="utf-8"))
        route = next(route for route in graph["routes"] if route["id"] == "tehran:route:line-6-main")
        stops = [stop["stationId"] for stop in route["stops"]]
        # The workbook ends at Dowlat Abad and omits 17 Shahrivar, marked under construction in the snapshot.
        omitted = "tehran:station:shohada-ye-hefdah-e-shahrivar"
        stops = stops[:stops.index("tehran:station:shohada-ye-dowlat-abad") + 1]
        stops.remove(omitted)
        self.assertEqual([96, 78, 66, 94, 78, 66], [len(s["trips"]) for s in asset["schedules"]])
        for schedule in asset["schedules"]:
            self.assertIn(schedule["stations"], (stops, stops[::-1]))
            for trip in schedule["trips"]:
                self.assertEqual(len(stops), len(trip))
                self.assertEqual(trip, sorted(trip))
                self.assertTrue(all(0 <= value < 172800 for value in trip))
        self.assertEqual(86520, asset["schedules"][1]["trips"][-1][-1])


if __name__ == "__main__":
    unittest.main()
