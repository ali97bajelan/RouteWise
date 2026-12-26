# Tehran metro coordinates: OSM research extract

**This is not a complete or verified list of operational stations or entrances.** A reviewed snapshot is bundled as a searchable station directory. The planner uses matched entrance coordinates for best-effort walking estimates. Coordinates and labels are mapped observations, not proof of current service, accessible entry, or a walkable connection.

The source is © OpenStreetMap contributors, distributed under the [Open Database License](https://www.openstreetmap.org/copyright); the raw Iran extract is supplied by [Geofabrik](https://download.geofabrik.de/asia/iran/). The OSM replication timestamp is **2026-12-23 21:21:27 UTC**. [metadata.json](metadata.json) records the source URL, SHA-256, generation time, and extraction bounds. Review ODbL attribution and share-alike obligations before distributing a derived database.

All coordinate columns are WGS84 decimal degrees, in **latitude, longitude** order. A blank value means unavailable under this extraction, not that a station or entrance has no coordinate.

The [2026-12-25 validation review](validation-review-2026-12-25.md) records a limited comparison of line 5 candidates, source dependencies, and remaining operational and entrance evidence gaps.

The [station identity comparison](station-identity-review.md) separates straightforward map/name matches from cases deferred for follow-up. The [interchange review](interchange-review.md) compares shared station candidates and schematic transfer symbols. Operational status and access remain unverified. The [coordinate verification checklist](coordinate-verification-checklist.md) lists the map cases and separate deferred station candidates for field review.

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
- [station-ways.csv](station-ways.csv): six additional in-bounds station-tagged OSM ways, including names, OSM versions, and references. These are candidate station areas, not independently verified operational stations.
- [station-way-vertices.csv](station-way-vertices.csv): the original 53 geometry vertices for those ways, in order. A vertex is part of an area boundary, **not a station entrance or a representative station coordinate**.
- [station-way-entrance-candidates.csv](station-way-entrance-candidates.csv) and [station-way-stop-candidates.csv](station-way-stop-candidates.csv): separate lists of tagged gate and route-stop points that share a mapped stop area with a station way or lie within 200 m of one of its vertices. Both types of association require verification; distances are straight-line distance to the nearest vertex, not a walking route. Five of the six ways have at least one candidate in each file; the sixth has none under these rules.
- [station-way-node-candidates.csv](station-way-node-candidates.csv): matching station-node candidates based on shared Wikidata identifiers or 200 m vertex proximity. No candidate pairs were found in this snapshot; this does not prove that none of the ways duplicates another mapped object.
- [station-tagged-relations-iran.csv](station-tagged-relations-iran.csv) and [relation members](station-tagged-relation-members-iran.csv): no relations in the Iran extract matched the same `railway=station/halt` and subway-tag criteria. This check does not cover relations tagged only as stop areas, other station geometries, or missing map data. [station-area-metadata.json](station-area-metadata.json) records the way extraction.

- [route-stop-station-candidates.csv](route-stop-station-candidates.csv) and [route-stop-reconciliation-review.csv](route-stop-reconciliation-review.csv): review-only associations between the selected route-stop nodes and station nodes or ways. A shared stop-area relation or a 200 m proximity test supplies the evidence; neither confirms a physical station, operating service, or a walkable route. For a way, the distance is to its nearest recorded vertex and the station-coordinate columns are blank rather than invented.
- [additional-stop-area-station-nodes.csv](additional-stop-area-station-nodes.csv): six additional OSM station nodes found in stop areas of route stops. All six carry `station=light_rail` and were omitted by the original subway-only station filter; their station coordinates remain mapped, unverified data. [additional-station-entrance-review.csv](additional-station-entrance-review.csv) lists their candidate gates, also unverified.
- [route-stop-reconciliation-metadata.json](route-stop-reconciliation-metadata.json): source hash, counts, and limitations for this review. Of the **233 selected route-stop nodes**, all have a single candidate among the extracted station objects in the same OSM stop area. This does not establish network completeness: several stop nodes can map to the same station object, and station objects outside the selected inputs or missing from OSM cannot be ruled out.

The review table has **253 rows** covering the 138 station nodes. It includes 252 of the 264 tagged entrance nodes through at least one candidate match; the full entrance file retains the other 12. These are object counts, not verified counts of physical stations or gates. The chosen radius is an investigation aid and can omit a valid entrance or suggest an unrelated one. Shared stop-area membership can also be incomplete or wrong. No field establishes current operations or wheelchair access.

For example, the mapped Saadi station node is at 35.6933311, 51.4244398, and OSM lists a western entrance at 35.6934074, 51.4243224 and an eastern entrance at 35.6933453, 51.4246939. Both share an OSM stop area with the station node; their current access remains unverified. The [walking feasibility study](../../FEASIBILITY.md) describes the western-entrance snapping issue.

## Reproduce

Use Python with `osmium==4.4.0`, obtain the same public Geofabrik Iran PBF, and compare its SHA-256 with [metadata.json](metadata.json). The `latest` URL changes, so retain the exact PBF or locate the matching dated archive; using a newer extract will change results.

```sh
python -m pip install osmium==4.4.0
python tools/extract_tehran_osm.py iran.osm.pbf docs/data/tehran-metro-osm
python tools/extract_tehran_station_areas.py iran.osm.pbf docs/data/tehran-metro-osm
python tools/reconcile_tehran_stops.py iran.osm.pbf docs/data/tehran-metro-osm
```

Run the command from the repository root. It overwrites the output files. It reads network route-master/route relations, tagged route stop nodes, tagged station nodes, tagged entrance nodes, and stop-area relations. It checks that referenced route stop nodes exist, keeps all nearby candidate pairings, and records provenance. The second command requires the same PBF hash as the node inventory and retains way geometry and candidate links separately. The third checks the source hash, input object versions and coordinates, way vertices, names, and route-stop line membership before generating the review candidates. It discovers additional station-tagged nodes only through shared stop areas with selected route stops. None of the commands verifies physical-station identity, operational status or entrance accessibility; data mapped with other tags, relations, and ways that cross the bounds without an in-bounds vertex can be missed.
