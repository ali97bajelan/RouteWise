#!/usr/bin/env python3
"""Validate staging JSON only; this is not an operational-data approval."""
import argparse
import json
import math
import sys
from pathlib import Path

from jsonschema import Draft202012Validator, FormatChecker

SCHEMA = Path(__file__).resolve().parents[1] / "docs/data/metro-dataset-v1.schema.json"


def _unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"Duplicate JSON object key: {key}")
        result[key] = value
    return result


def _invalid_constant(value):
    raise ValueError(f"Non-finite JSON number: {value}")


def _finite_float(value):
    number = float(value)
    if not math.isfinite(number):
        raise ValueError(f"Non-finite JSON number: {value}")
    return number


def load_json(path):
    with open(path, encoding="utf-8") as file:
        return json.load(file, object_pairs_hook=_unique_object, parse_constant=_invalid_constant,
                         parse_float=_finite_float)


def _time_value(value):
    # Compare up to nanoseconds, including equivalent forms such as 01:00 and 01:00:00.
    fields = value.split(":")
    seconds = fields[2] if len(fields) == 3 else "0"
    whole, _, fraction = seconds.partition(".")
    return (int(fields[0]), int(fields[1]), int(whole), int(fraction.ljust(9, "0")) if fraction else 0)


def validate(data):
    """Return reproducible error messages; schema validation precedes cross-reference checks."""
    schema = load_json(SCHEMA)
    validator = Draft202012Validator(schema, format_checker=FormatChecker())
    schema_errors = sorted(validator.iter_errors(data), key=lambda e: (tuple(map(str, e.absolute_path)), e.message))
    if schema_errors:
        return [f"{'/'.join(map(str, e.absolute_path)) or '<root>'}: {e.message}" for e in schema_errors]

    errors = []
    def fail(message):
        errors.append(message)

    for collection in ("sources", "stations", "entrances", "lines", "patterns"):
        ids = [item["id"] for item in data[collection]]
        if len(ids) != len(set(ids)):
            fail(f"{collection}: duplicate ID")

    source_ids = {s["id"] for s in data["sources"]}
    station_ids = {s["id"] for s in data["stations"]}
    line_ids = {s["id"] for s in data["lines"]}
    patterns = {p["id"]: p for p in data["patterns"]}

    def check_sources(item, where):
        if not set(item["sourceIds"]) <= source_ids:
            fail(f"{where}: unknown source")

    def check_duration(duration, where):
        if duration is not None:
            check_sources(duration, where + " duration")

    for collection in ("stations", "entrances", "lines", "patterns", "rides", "transfers", "timings"):
        for index, item in enumerate(data[collection]):
            where = f"{collection}/{index}"
            check_sources(item, where)
            if collection == "entrances" and item["stationId"] not in station_ids:
                fail(f"{where}: unknown station")
            if collection == "patterns":
                if item["lineId"] not in line_ids:
                    fail(f"{where}: unknown line")
                if not set(item["orderedStationIds"]) <= station_ids:
                    fail(f"{where}: unknown station")
            if collection == "rides":
                stops = patterns.get(item["patternId"], {}).get("orderedStationIds", [])
                if (item["fromStationId"], item["toStationId"]) not in zip(stops, stops[1:]):
                    fail(f"{where}: ride does not follow consecutive directed stops")
                check_duration(item["duration"], where)
            if collection == "transfers":
                for state in (item["from"], item["to"]):
                    if state["stationId"] not in patterns.get(state["patternId"], {}).get("orderedStationIds", []):
                        fail(f"{where}: unknown state")
                if item["from"]["patternId"] == item["to"]["patternId"]:
                    fail(f"{where}: transfer must change pattern")
                check_duration(item["duration"], where)
            if collection == "timings":
                if item["patternId"] not in patterns:
                    fail(f"{where}: unknown pattern")
                if item["validFrom"] and item["validUntil"] and item["validFrom"] > item["validUntil"]:
                    fail(f"{where}: invalid validity dates")
                if item["window"] and _time_value(item["window"]["start"]) == _time_value(item["window"]["end"]):
                    fail(f"{where}: ambiguous service window")
                if item["headway"] is not None and item["headway"]["seconds"] == 0:
                    fail(f"{where}: headway must be positive")
                check_duration(item["headway"], where)

    ride_keys = [(r["patternId"], r["fromStationId"], r["toStationId"]) for r in data["rides"]]
    if len(ride_keys) != len(set(ride_keys)):
        fail("rides: duplicate edge")
    transfer_keys = [(t["from"]["patternId"], t["from"]["stationId"], t["to"]["patternId"], t["to"]["stationId"]) for t in data["transfers"]]
    if len(transfer_keys) != len(set(transfer_keys)):
        fail("transfers: duplicate edge")
    return errors


def connectivity_report(data):
    """Report topology for a structurally valid dataset; never infer a missing edge."""
    states = {(station, pattern["id"]) for pattern in data["patterns"]
              for station in pattern["orderedStationIds"]}
    neighbours = {state: set() for state in states}
    outgoing = {state: set() for state in states}
    incoming = {state: set() for state in states}
    rides = {(ride["patternId"], ride["fromStationId"], ride["toStationId"])
             for ride in data["rides"]}
    transfers = {(transfer["from"]["stationId"], transfer["from"]["patternId"],
                  transfer["to"]["stationId"], transfer["to"]["patternId"])
                 for transfer in data["transfers"]}

    def connect(left, right):
        neighbours[left].add(right)
        neighbours[right].add(left)
        outgoing[left].add(right)
        incoming[right].add(left)

    for pattern, source, target in rides:
        connect((source, pattern), (target, pattern))
    for from_station, from_pattern, to_station, to_pattern in transfers:
        connect((from_station, from_pattern), (to_station, to_pattern))

    remaining = set(states)
    components = []
    while remaining:
        start = min(remaining)
        remaining.remove(start)
        stack = [start]
        component = []
        while stack:
            state = stack.pop()
            component.append(state)
            for neighbour in sorted(neighbours[state]):
                if neighbour in remaining:
                    remaining.remove(neighbour)
                    stack.append(neighbour)
        components.append([{"stationId": station, "patternId": pattern}
                           for station, pattern in sorted(component)])

    # Iterative Kosaraju traversal avoids recursion limits on large networks.
    visited = set()
    finish_order = []
    for start in sorted(states):
        if start in visited:
            continue
        visited.add(start)
        stack = [(start, iter(sorted(outgoing[start])))]
        while stack:
            state, successors = stack[-1]
            successor = next(successors, None)
            if successor is None:
                finish_order.append(state)
                stack.pop()
            elif successor not in visited:
                visited.add(successor)
                stack.append((successor, iter(sorted(outgoing[successor]))))

    visited.clear()
    directed_components = []
    for start in reversed(finish_order):
        if start in visited:
            continue
        visited.add(start)
        stack = [start]
        component = []
        while stack:
            state = stack.pop()
            component.append(state)
            for predecessor in sorted(incoming[state]):
                if predecessor not in visited:
                    visited.add(predecessor)
                    stack.append(predecessor)
        directed_components.append(sorted(component))
    directed_components.sort()

    missing_rides = sorted(
        (pattern["id"], source, target)
        for pattern in data["patterns"]
        for source, target in zip(pattern["orderedStationIds"], pattern["orderedStationIds"][1:])
        if (pattern["id"], source, target) not in rides
    )
    patterns_by_station = {}
    for station, pattern in states:
        patterns_by_station.setdefault(station, set()).add(pattern)
    missing_transfers = sorted(
        (station, source, target)
        for station, patterns in patterns_by_station.items()
        for source in patterns for target in patterns
        if source != target and (station, source, station, target) not in transfers
    )
    return {
        "datasetVersion": data["metadata"]["datasetVersion"],
        "weakComponents": components,
        "strongComponents": [[{"stationId": station, "patternId": pattern}
                              for station, pattern in component]
                             for component in directed_components],
        "stationsWithoutPattern": sorted({station["id"] for station in data["stations"]} - set(patterns_by_station)),
        "missingRideRecords": [{"patternId": pattern, "fromStationId": source, "toStationId": target}
                               for pattern, source, target in missing_rides],
        "unlinkedSameStationPatternPairs": [{"stationId": station, "fromPatternId": source, "toPatternId": target}
                                             for station, source, target in missing_transfers],
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("dataset", type=Path)
    parser.add_argument("--connectivity-report", action="store_true", help="emit a JSON topology review for valid input")
    args = parser.parse_args()
    try:
        data = load_json(args.dataset)
        errors = validate(data)
    except (OSError, ValueError) as exc:
        print(f"Cannot read JSON: {exc}", file=sys.stderr)
        return 2
    if errors:
        for error in errors:
            print(error, file=sys.stderr)
        return 1
    if args.connectivity_report:
        print(json.dumps(connectivity_report(data), ensure_ascii=False, indent=2))
    else:
        print("Structurally valid staging dataset; operational suitability is NOT established.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
