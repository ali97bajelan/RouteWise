#!/usr/bin/env python3
"""Build the app's review-only station directory from the recorded OSM extract."""
import csv
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "docs/data/tehran-metro-osm"
OUTPUT = ROOT / "app/src/main/assets/metro/station-directory.json"
# User-confirmed Karaj line 5/line 2 interchange; preserve both names and entrances.
MERGED_NODES = {"node/13127975089": "node/5607263132"}
# The checklist records Chahardangeh as a developing project.
EXCLUDED = {"way/1574727404"}
ALIASES = {"node/14059828792": ["میدان شهید محلاتی"], "node/14075053790": ["باقرخان"]}


def rows(name):
    with (SOURCE / name).open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def build():
    stations = {}
    for row in rows("station-identity-review.csv"):
        key = row["osm_type"] + "/" + row["osm_id"]
        if key in EXCLUDED or key in MERGED_NODES:
            continue
        if key in stations or not row["station_name_fa"].strip():
            raise ValueError(f"Invalid or duplicate station: {key}")
        stations[key] = {"id": key, "nameFa": row["station_name_fa"],
                         "nameEn": row["station_name_en"], "aliases": list(ALIASES.get(key, [])),
                         "entrances": []}
    for row in rows("station-identity-review.csv"):
        key = row["osm_type"] + "/" + row["osm_id"]
        if key in MERGED_NODES:
            stations[MERGED_NODES[key]]["aliases"].extend(
                name for name in (row["station_name_fa"], row["station_name_en"]) if name)

    entrances = {key: {} for key in stations}

    def add(station, entrance_id, name_fa, name_en, latitude, longitude):
        station = MERGED_NODES.get(station, station)
        if not entrance_id or station in EXCLUDED:
            return
        if station not in stations:
            raise ValueError(f"Entrance references missing station: {station}")
        lat, lon = float(latitude), float(longitude)
        if not (math.isfinite(lat) and math.isfinite(lon) and -90 <= lat <= 90 and -180 <= lon <= 180):
            raise ValueError(f"Invalid entrance coordinates: {entrance_id}")
        entry = {"id": entrance_id, "nameFa": name_fa, "nameEn": name_en, "latitude": lat, "longitude": lon}
        old = entrances[station].get(entrance_id)
        if old is not None and (old["latitude"], old["longitude"]) != (lat, lon):
            raise ValueError(f"Conflicting entrance coordinates: {entrance_id}")
        if old is None:
            entrances[station][entrance_id] = entry

    for filename in ("station-entrance-review.csv", "additional-station-entrance-review.csv"):
        for row in rows(filename):
            add("node/" + row["station_osm_id"], row["entrance_osm_id"], row["entrance_name_fa"],
                row["entrance_name_en"], row["entrance_latitude"], row["entrance_longitude"])
    for row in rows("station-way-entrance-candidates.csv"):
        add("way/" + row["osm_way_id"], row["node_osm_id"], row["node_name_fa"],
            row["node_name_en"], row["latitude"], row["longitude"])
    for key, station in stations.items():
        station["aliases"] = sorted(set(station["aliases"]) - {station["nameFa"], station["nameEn"]})
        station["entrances"] = sorted(entrances[key].values(), key=lambda item: item["id"])
    return {"snapshot": "2026-12-23T21:21:27Z", "attribution": "© OpenStreetMap contributors",
            "licenseUrl": "https://www.openstreetmap.org/copyright",
            "stations": sorted(stations.values(), key=lambda item: item["id"])}


if __name__ == "__main__":
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(build(), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
