# Tehran metro coordinates: OSM research extract

**This is not a complete or verified list of operational stations or entrances. Do not bundle it in the app or use it to provide real directions.** Coordinates and labels are mapped observations, not proof of current service, accessible entry, or a walkable connection.

The source is © OpenStreetMap contributors, distributed under the [Open Database License](https://www.openstreetmap.org/copyright); the raw Iran extract is supplied by [Geofabrik](https://download.geofabrik.de/asia/iran/). The OSM replication timestamp is **2026-12-23 21:21:27 UTC**. [metadata.json](metadata.json) records the source URL, SHA-256, generation time, and extraction bounds. Review ODbL attribution and share-alike obligations before distributing a derived database.

All coordinate columns are WGS84 decimal degrees, in **latitude, longitude** order. A blank value means unavailable under this extraction, not that a station or entrance has no coordinate.

## Files

- [station-entrance-review.csv](station-entrance-review.csv): convenient station-and-gate review table. Each row contains a mapped station-node coordinate and a candidate entrance-node coordinate when a candidate exists. Multiple rows for a station represent multiple *possible* entrances. Join evidence is labeled:
  - `shared_stop_area_unverified`: both nodes belong to an OSM stop-area relation. This is a mapped relationship, not independently verified access.
  - `within_200m_unverified`: the nodes are within 200 m straight-line distance. This is a broad review candidate, **not a confirmed gate**, walking distance, or proof they are connected.
  - `no_tagged_candidate_included`: no candidate matched the rules; this does not mean the station has no entrances.
- [station-nodes.csv](station-nodes.csv): **138** nodes in the geographic bounds tagged as subway station/halt candidates. Some may be duplicates, non-operational, or unrelated to the selected network; station ways and relations are not included.
- [route-stop-nodes.csv](route-stop-nodes.csv): **233** stop-position nodes referenced by routes under [Tehran Metro network relation 21175029](https://www.openstreetmap.org/relation/21175029), including mapped line references. These are separate track/platform stop positions, not 233 physical stations; multiple nodes can represent one station. Their membership does not prove current service.
- [entrance-nodes.csv](entrance-nodes.csv): **264** nodes tagged `railway=subway_entrance` within the documented bounds. They may include unrelated or closed entrances; entrances mapped with other tags or outside the bounds are omitted.
- [shared-stop-area-links.csv](shared-stop-area-links.csv): mapped station-node and entrance-node pairs in the same stop-area relation. Some pairs may repeat across relations.
- [entrance-station-candidates.csv](entrance-station-candidates.csv): every tagged station-node/entrance-node pair within 200 m, without any claim of a real association.

The review table has **253 rows** covering the 138 station nodes. It includes 252 of the 264 tagged entrance nodes through at least one candidate match; the full entrance file retains the other 12. These are object counts, not verified counts of physical stations or gates. The chosen radius is an investigation aid and can omit a valid entrance or suggest an unrelated one. Shared stop-area membership can also be incomplete or wrong. No field establishes current operations or wheelchair access.

For example, the mapped Saadi station node is at 35.6933311, 51.4244398, and OSM lists a western entrance at 35.6934074, 51.4243224 and an eastern entrance at 35.6933453, 51.4246939. Both share an OSM stop area with the station node; their current access remains unverified. The [walking feasibility study](../../FEASIBILITY.md) describes the western-entrance snapping issue.

## Reproduce

Use Python with `osmium==4.4.0`, obtain the same public Geofabrik Iran PBF, and compare its SHA-256 with [metadata.json](metadata.json). The `latest` URL changes, so retain the exact PBF or locate the matching dated archive; using a newer extract will change results.

```sh
python -m pip install osmium==4.4.0
python tools/extract_tehran_osm.py iran.osm.pbf docs/data/tehran-metro-osm
```

Run the command from the repository root. It overwrites the output files. It reads network route-master/route relations, tagged route stop nodes, tagged station nodes, tagged entrance nodes, and stop-area relations. It checks that referenced route stop nodes exist, keeps all nearby candidate pairings, and records provenance. It does not reconcile station ways, station relations, stop positions into physical stations, operational status, or entrance accessibility.
