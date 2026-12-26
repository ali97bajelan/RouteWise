# Tehran Transit feasibility study

Research date: 2026-12-25 Asia/Tehran. The specification is the project source of truth. This is an assessment, not approval to ship real transit directions.

## Decision and gates

**Feasible as an offline metro-topology MVP; real service validation and multimodal integration are not yet approved.** The app now bundles a dated ODbL community metro graph and returns mapped stop sequences, but this is not an operator-verified service graph. The OSM entrance/barrier and walking-time ground-truth checks remain incomplete, no verified source for current segment times, headways, transfer times or operating windows was located, and the public Valhalla instance has no established production availability commitment. Keep those values unknown until sourced and do not present the community snapshot as live or authoritative service.

The repository contains a single `:app` module. The launcher now provides offline station-to-station metro topology routing from a pinned community snapshot. It still lacks walking routing, map selection, live schedules and verified station access.

## Transit data candidates

* RouteWise now bundles Metto Data's normalized Tehran snapshot at commit [`89c3d8126a94a4e3e453314fbe5c9abfc87cca52`](https://github.com/aliinreallife/metto-data/tree/89c3d8126a94a4e3e453314fbe5c9abfc87cca52/data/cities/tehran), licensed under [ODbL 1.0](https://github.com/aliinreallife/metto-data/blob/89c3d8126a94a4e3e453314fbe5c9abfc87cca52/DATA_LICENSE.md). Its metadata reports version `2026.10.22`, generated at `2026-09-11T14:35:21.093Z`, with 151 stations, 7 lines, 9 route records and 163 segments. These are community records, not an official operator feed or evidence of current service. The app uses source-marked operational stop/segment topology, infers line-change links where route records share a station ID, and keeps all travel and transfer times unknown. Full provenance and interpretation are recorded in [tehran-metro-community-snapshot](data/tehran-metro-community-snapshot/README.md).

* [OSM Tehran Metro wiki](https://wiki.openstreetmap.org/wiki/Tehran_Metro), last edited 2026-08-12, identifies network relation [21175029](https://www.openstreetmap.org/relation/21175029) and line relations. It claims seven active lines mapped in 2026. This is a community index, not evidence that every current station, branch, transfer, service direction or suburban extension is complete and operational. Its line table itself merits reconciliation against relation members and current operator information.
* OSM objects can provide station positions, `railway=subway_entrance` nodes, route relation members, stop order and some names; availability and station-to-entrance/transfer associations must be checked object by object. Route relations do not by themselves establish present-day train service patterns, platform access, verified transfer walking times or schedules. Distinguish lifecycle tags and abandoned/construction elements from operational ones, and manually investigate ambiguous memberships and branch directions.
* An Overpass test for entrances in bbox `(35.70,51.38,35.71,51.40)` returned HTTP 502 from `overpass-api.de`; the same query against `overpass.kumi.systems` timed out after 25 seconds. Neither result proves absence of data. Reproduce with `https://overpass-api.de/api/interpreter` and query `[out:json][timeout:25];node["railway"="subway_entrance"](35.70,51.38,35.71,51.40);out 3;`. Use a dated regional extract or retry a suitable Overpass endpoint, save raw OSM IDs, versions and timestamps, then verify topology and coverage independently.
* [Tehran municipal metro URL](https://metro.tehran.ir/) returned HTTP 200 but served the general municipality portal during this check, not a usable station inventory, licence or timetable. An [operator-branded schematic hosted by a third party](https://iraniju.ir/wp-content/uploads/metrotehran.pdf) may assist manual cross-checking but its currency and redistribution licence were not established; it is not authority to copy coordinates or schedules. Obtain a current operator source and permission before importing any non-OSM data.
* A community [TehranMetro GTFS repository](https://github.com/nokhbeh100/TehranMetro) exists, but freshness, provenance, schedule reliability and a clear reusable data licence were not established. Do not treat it as an official or openly licensed feed.
* OSM database data is under [ODbL](https://www.openstreetmap.org/copyright). Attribute contributors, retain provenance, and assess share-alike and distribution obligations for any derived database with the project's legal/licensing reviewer. The wiki page has a separate content licence; it is not the database licence.

There is no defensible Tehran-specific segment, dwell, headway or transfer estimate from these checks. Treat all as unknown; synthetic timing values may be used only in conspicuously synthetic development fixtures. Unknown components prohibit a complete duration or fastest comparison as specified.

## Pedestrian routing

[Valhalla](https://github.com/valhalla/valhalla) is an OSM-based routing engine with pedestrian costing. Its [route API](https://valhalla.github.io/valhalla/api/turn-by-turn/api-reference/) accepts named `lat` and `lon` fields, and returns `trip.summary.time` in seconds, `length` in requested distance units, and per-leg encoded geometry and maneuvers. Its [matrix API](https://valhalla.github.io/valhalla/api/matrix/api-reference/) accepts ordered `sources` and `targets`; returned `sources_to_targets` is row-ordered with indices, time in seconds and distance in requested units. Handle unreachable cells, no-route errors, rate limiting, transient service failures and cancellation distinctly. Use the direction-specific matrix (origin to entrances, exits to destination) and request route geometry separately. Encode/decode geometry using the documented Valhalla precision, not an assumed Google polyline precision.

The [upstream README](https://github.com/valhalla/valhalla) describes `valhalla1.openstreetmap.de` as a FOSSGIS public demo under fair-use/rate limits and requests an identifying `X-Client-Id` plus maintainer notification when publishing an end-user app. Exact durable quotas, permitted app traffic, caching terms, coverage guarantees and availability from users' Iranian networks remain unverified. Do not infer production permission or an SLA from successful probes. Self-hosting on a current regional OSM extract or an appropriately permitted hosted/offline engine are alternatives, subject to cost, maintenance, licence and coverage evaluation.

### Actual exploratory probes

At 2026-12-24 22:49 UTC (2026-12-25 Tehran), `/status` returned HTTP 200, version `3.9.3-478164b`, and `tileset_last_modified` 1798141204 (2026-12-24 19:40:04 UTC); this is the routing tileset timestamp, not proof of current ground conditions or OSM data completeness. Run `python3 docs/feasibility/probe.py` to repeat. Full requests and actual raw JSON responses are saved in [feasibility/valhalla-responses.json](feasibility/valhalla-responses.json); rerunning overwrites that file. Lat/lon in the following table are WGS84 degrees. Distances are meters, durations seconds, as returned after conversion from kilometers.

| Case | From (lat, lon) | To (lat, lon) | HTTP | Distance | Duration |
|---|---|---|---:|---:|---:|
| Short central walk | 35.7000, 51.4000 | 35.7010, 51.4010 | 200 | 173 | 125.282 |
| Candidate station-area walk | 35.6990, 51.3880 | 35.7005, 51.3895 | 200 | 306 | 237.172 |
| Candidate barrier-area walk | 35.7310, 51.4020 | 35.7310, 51.4080 | 200 | 645 | 485.216 |

Each response includes a nonempty encoded leg shape and multiple street/walkway maneuvers. The short route names شهدای ژاندارمری and ابوریحان and a walkway; the second and third also name multiple roads. This supports that the response follows the provider's mapped network rather than merely returning a straight-line calculation. It does **not** independently verify that the mapped route is walkable on the ground, that the middle case reaches a station entrance, that the last crosses a real pedestrian barrier, or that the times are accurate. Snapping changes endpoints; review the returned location coordinates and geometry before drawing conclusions. These exploratory case labels are not verified geographic claims.

A one-source/one-target matrix for the short route returned HTTP 200, 0.173 km and 125 seconds, consistent with the route's 0.173 km and 125.282 seconds after rounding. This validates a basic response shape, not larger matrices, inaccessible cells, quotas, asymmetry or error handling. No measured human walking times or independent geometry comparison were available.

**Still required:** obtain a verifiable mapped entrance and documented pedestrian barrier, rerun those cases plus a short walk, inspect decoded geometry against a permitted map and on-the-ground or independently verified crossings, and compare durations to dated observations. Test failure/no-route and asymmetric matrices without stressing the service. Assess provider terms, Iran reachability and capacity before choosing an integration.

## Map rendering and tiles

[MapLibre Native](https://maplibre.org/) is a renderer, not a tile source. The current MVP uses the [OpenFreeMap dark style](https://openfreemap.org/quick_start/) with provider and data attribution. [OpenFreeMap’s terms](https://openfreemap.org/tos/) provide the public service as-is without an availability warranty; this app requests online viewport tiles and does not download offline areas. Runtime rendering, Tehran coverage, Persian labels, cache behavior, and availability from Iranian networks remain unverified. Recheck current terms before release.

If evaluating standard OSM raster tiles, follow the [OSMF tile policy](https://operations.osmfoundation.org/policies/tiles/) including visible attribution, identifying requests and HTTP caching; do not bulk-download or prefetch for offline use. Map style, fonts and tile provider may impose additional attribution or licence requirements. MapLibre Native with the OpenFreeMap dark style is now integrated in the Android map picker. The app uses the public service for online map tiles and shows provider/data attribution; it does not download tiles for offline use. Runtime rendering, Persian labels, Tehran coverage, and availability from Iranian networks remain unverified. OpenFreeMap describes its public service as available without an SLA, so confirm current terms before release.

## Next work

1. Acquire and audit a dated OSM extract and independently current operator information; reconcile all operational stations, entrances, ordered directed service patterns, branches, transfer complexes and suburban services. Track omissions and licences.
2. Complete the verified entrance, barrier and timing tests and establish permission and service limits for a provider. Capture reproducible request/response evidence and test network reachability from Iran.
3. The app now uses the pinned community graph only for offline metro topology; keep its date, attribution, inferred-transfer basis and unknown times visible. Validate service status, route completeness and interchanges against current operator information before claiming operational routing. Continue walking/map/provider work only after their licensing, coverage and ground-truth gates pass.

## Follow-up: mapped entrance and documented barrier

On 2026-12-24 22:59 UTC (2026-12-25 Tehran), the OSM main API returned an entrance in the vicinity of Saadi station: [node 13202656116](https://www.openstreetmap.org/node/13202656116), version 1, last edited 2025-10-08, tagged `railway=subway_entrance` and `name:en=Western`, at 35.6934074, 51.4243224. A [2024 photo described as a Saadi station entrance](https://commons.wikimedia.org/wiki/File:Saadi_Metro_Station_1.jpg) corroborates the station area but does not independently identify this exact node. Association, current operation and entrance accessibility still require verification.

[Tabiat Bridge](https://www.memar.io/en/projects/tabiat-bridge-tehran) is documented as a pedestrian connection across Modarres Highway. [OSM way 327418796](https://www.openstreetmap.org/way/327418796), version 19, dated 2026-05-19, is tagged `highway=footway`, `bridge=yes`, and named Tabiat Bridge. Its first and last mapped nodes are the test endpoints. This is a useful crossing test of a known highway barrier; its opening hours and current access were not verified.

Run `python3 docs/feasibility/verified_cases.py` to repeat the following; it overwrites [feasibility/verified-cases-responses.json](feasibility/verified-cases-responses.json), which preserves the full URLs and raw results from this run. The name of the script refers to traceable mapped cases, not verified current access or measured travel times.

| Case | From (lat, lon) | To (lat, lon) | HTTP | Route distance | Duration |
|---|---|---|---:|---:|---:|
| Approach OSM-tagged western entrance | 35.6940, 51.4228 | 35.6934074, 51.4243224 | 200 | 208 m | 143.297 s |
| Cross via mapped Tabiat Bridge | 35.7541002, 51.4186978 | 35.7543086, 51.4216967 | 200 | 282 m | 215.830 s |
| Short central walk | 35.7000, 51.4000 | 35.7010, 51.4010 | 200 | 173 m | 125.282 s |

The bridge response instructs walking along پل طبیعت. Decoding its polyline at 1e-6 degrees produces 22 points, from (35.754100, 51.418698) to (35.754309, 51.421697), with a midpoint at (35.754471, 51.420518); those coordinates correspond to nodes of the mapped bridge way, evidence the route follows the mapped crossing. This is a comparison with the same underlying OSM-based network, not an independent field verification.

The entrance response lists خیابان جمهوری اسلامی and سعدی شمالی but its decoded polyline ends at (35.693378, 51.424531), approximately 19 m from the requested mapped entrance. Its decoded first point is also approximately 28 m from the requested origin. The API's `trip.locations` echoes input locations here; it must not be mistaken for snapped geometry. In particular, success does not establish that the entrance is directly connected to the route graph or that the missing access segment is walkable. Surface this limitation rather than inventing a connector. The short response has several turns and a walkway; independent ground checks remain necessary.

These three cases improve geographic coverage of the feasibility study, but do not validate walking-time accuracy, route accessibility, current bridge and station access, or operation inside Iran. They do not establish a complete metro dataset. Field observations or another independently verified reference, a snapping/entrance policy, and provider permissions are still required before production integration.
