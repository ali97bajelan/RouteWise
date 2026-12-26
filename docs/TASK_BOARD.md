# Tehran Transit task board

Last reviewed: 2026-12-26. The project specification is the source of truth; [FEASIBILITY.md](FEASIBILITY.md) records research evidence and unresolved release gates. Check a box only when the entire item is complete and verified.

**Current status:** the launch flow is a metro topology planner backed by a pinned Metto Data community snapshot (version `2026.10.22`, generated 2026-09-11). The dated OSM station directory now feeds routing: unique name/alias matches within 200 m of a routable snapshot station contribute mapped entrances, and Bustan-e Laleh has a supplied entrance; unmatched stations have no mapped entrance for walking estimates. Map-picked endpoints are matched against up to three nearby routable stations per side, and users can also choose stations directly. The planner requests best-effort access/egress routes from the public OSRM foot demo and draws returned geometry. It orders up to 10 options using estimated walking duration plus proxy metro costs of two minutes per stop and eight minutes per transfer; these are not train times. Walking times, station access, the public demo’s availability/terms, and reachability from Iran are not verified. There is no live metro service or timetable. This is a limited prototype, not a production-ready journey planner. See [metro snapshot provenance](data/tehran-metro-community-snapshot/README.md).

## Next priorities

- [ ] **Validate the metro data:** the planner now uses a pinned ODbL community graph, while the [dated OSM extract and stop-to-station review](data/tehran-metro-osm/README.md) still contain six additional line 5 candidates. Verify physical station identities and gates; check operating stations, service patterns, branches, interchanges, directions, and suburban extensions against current operator information. Record provenance, coverage, freshness, and redistribution rights.
- [ ] **Validate walking routes:** independently check current access, route geometry, and observed walking times for the entrance, barrier, and short-walk cases. Investigate the approximately 19 m entrance snap and define how the app reports or rejects uncertain access.
- [ ] **Resolve provider and map terms:** the prototype currently uses the public OSRM FOSSGIS foot demo and OpenFreeMap with attribution, request pacing, and no routing retries/cache. Verify permitted app use, current quotas, tile terms, coverage, and reachability from Iran before release.
- [x] **Build fixture-only end-to-end planning:** synthetic routing fixtures and coverage remain for development. The launcher no longer exposes the fixture comparison; the live app flow uses the bundled metro snapshot.

## Feasibility and external data

- [x] Document initial OSM, operator, GTFS, MapLibre, tile-source, and Valhalla research in [FEASIBILITY.md](FEASIBILITY.md).
- [x] Record reproducible route and matrix responses, including a mapped entrance candidate, Tabiat Bridge, and a short walk; retain source dates and failures.
- [ ] Verify the entrance's association with the station and current access, bridge access, and independent ground truth; compare route durations against dated observations.
- [ ] Confirm pedestrian route and matrix behavior for larger requests, asymmetric journeys, unreachable cells, errors, and rate limits without stressing the public demo.
- [ ] Confirm a permitted walking provider's operating terms and availability in Iran; assess self-hosted or offline alternatives if needed. A demo endpoint is not production approval.
- [ ] Evaluate MapLibre Native with a permitted OSM-derived style and tiles on a device, including Persian text, attribution, caching, offline restrictions, and Iran accessibility.
- [ ] Identify verified segment, dwell, transfer, headway, and service-window sources or document each value as unknown; obtain permission for non-OSM sources.

## Metro dataset and persistence

- [ ] Define versioned station, entrance, line, service-pattern, ride, transfer, timing, and provenance schemas, including operational status and explicit unknowns. A tested Kotlin staging model, JSON v1 schema, development-time validator, and bounded Android stream reader are documented in [METRO_DATASET.md](METRO_DATASET.md); production validation remains.
- [ ] Build reproducible extraction, generation, and validation tooling; check IDs, references, coordinates, ordered stops, branches, connectivity, and legitimate disconnected services. The staging validator now provides a deterministic weak-connectivity and missing-link review; generation and independent review of disconnected services remain.
- [ ] Reconcile the complete operational network, including suburban extensions, and exclude unverified planned or closed stations.
- [ ] Review ODbL and other source obligations; retain URLs, licences, extraction dates, versions, and attribution. Metto Data's ODbL terms, pin, source links, and attribution are now recorded; separate OSM and any future provider obligations still need review.
- [ ] Import a validated dataset into Room and implement atomic upgrades with retention of the last valid version; test failed imports and migrations. The pinned JSON snapshot is currently bundled and read directly from assets; production validation, Room, and atomic refresh are not implemented.
- [ ] Store settings in DataStore, favorites and saved journeys locally, and bounded provider-compliant walking caches. Do not retain precise location history by default.

## Routing and timing

- [x] Model directed station/service-pattern states and explicit transfers; add synthetic graph tests for direct, transfer, branch, reverse, disconnected, same-station, cycle, and unknown-time cases.
- [x] Implement geographic shortlisting and selection from supplied directional walking results, including entrance choice, reduced candidate sets, and separate failure/no-route reporting.
- [x] Evaluate the Cartesian product of selected station pairs using precomputed walking results; test all nine pairs when both sides have three candidates.
- [x] Implement pure ranking presets with configurable balanced weights, comparable metrics, and deterministic tie-breaking; disable Fastest when totals are incomplete.
- [x] Replace fixture-oriented path enumeration with bounded Dijkstra and loopless alternative-path searches; collect search-cost, fewest-transfer, and known-metro-duration candidates, deduplicate in the planning session, and disclose exhausted search budgets. Ranking remains over a bounded candidate set, not a guarantee of a globally optimal balanced journey.
- [ ] Implement the walking-provider interface and permitted adapter, typed errors, direction-specific route/matrix requests, geometry decoding, matrix fallback, and entrance snapping policy. Provider-neutral contracts and the configurable Valhalla adapter remain available; the launch planner uses the OSRM foot-route adapter for up to three shared access and three shared egress route requests per search. It enforces bounded GeoJSON responses, typed failures, a 75 m endpoint-snap gap limit, 12-second timeouts, and one-request-per-second pacing. OSRM matrix requests are unsupported, with no retries or cache. Public-use approval, live connectivity from Iran, and verified entrance access remain unresolved.
- [x] Add bounded concurrency, cancellation, timeouts, transient-only retry, rate limiting, and cache reuse; prevent stale searches from replacing newer results. The Valhalla adapter enforces request limits and optional directional cache reuse; the planning coordinator cancels superseded searches. Unit tests cover timeout/error types, Retry-After, cache expiry, and stale-result suppression.
- [x] Compose synthetic access walk, initial wait, ride, transfer walk and waits, and egress walk; retain missing components and require provenance for supplied waits.
- [ ] Add provenance for walking, ride, and transfer values; implement sourced schedules or defensible estimates, timing confidence, and verified service windows in Asia/Tehran. Core timing models carry provenance and service-window checks return unknown when required timing is unavailable. The launch planner separately ranks with OSRM walking estimates and proxy metro costs of two minutes per stop and eight minutes per transfer; it does not show total journey time or timing confidence. Verified operating schedules and real-data service-window integration remain blocked on authoritative service evidence.
- [x] Connect supplied walking outcomes and planner output to itinerary deduplication and cached reranking; expose incomplete walking coverage and truncated metro searches to callers.
- [ ] Add recommendation explanations and connect preferences and disclosures to the UI. The launch flow includes provider and data disclosures, and route cards show walking distance, stop and transfer counts, line segments, and ordered stops. Core ranking types and synthetic fixture coverage exist, but selectable ranking presets and per-route score explanations are not wired into the launch UI.

## Android experience

Use [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) as the visual and content reference for Android UI work. The supplied component sticker sheets are not yet available.

- [x] Configure Compose, Material 3, and lifecycle dependencies and add a launch activity. The launcher now opens the metro-only planner.
- [ ] Configure the remaining app architecture, coroutines, persistence, networking, and serialization dependencies as their features are implemented. The planner reads bundled JSON on an IO dispatcher. DataStore currently stores only fictional sample-journey IDs; real journey persistence and approved network integrations are not implemented.
- [ ] Build the search screen with a permitted interactive map, map-selected and draggable endpoints, optional current location, progress, cancellation, and visible errors. The launch flow has an OpenFreeMap/MapLibre map-center picker, direct station selection, and a searchable OSM-attributed station/entrance directory. Unique directory matches within 200 m contribute entrance candidates; map-picked points are matched to up to three nearby routable stations per side. Best-effort access/egress requests have loading, no-route, failure, data-sharing, attribution, and map-editing UI. Current location, draggable endpoint handles, provider availability from Iran, map-label validation, and release permission remain unverified.
- [ ] Add optional address search only through a permitted service; never use public Nominatim for client-side autocomplete. Explain external coordinate transmission and keep location permission optional.
- [ ] Build results with up to 10 ranked alternatives, actual multimodal metrics, timing confidence, partial coverage, and comparable recommendation labels. The launch flow shows snapshot-based metro alternatives in a responsive map and route panel. Ranking combines returned access/egress walking duration with proxy metro costs (two minutes per stop and eight minutes per transfer); alternatives with incomplete walking estimates sort after fully scored routes. Cards show walking distance, stops, transfers, line segments, and stop sequences. Selecting an alternative updates the schematic metro path, and the map draws returned walking geometry and endpoint markers. Train times, displayed total journey durations, and timing confidence remain unavailable.
- [ ] Build journey details with ordered legs, intermediate stops, line and verified direction, transfer information, pedestrian geometry, and verified or explicitly schematic metro geometry. Metro cards show snapshot stop order and inferred changes; the shared walking preview draws returned pedestrian geometry. Station entrance access and metro geometry are not verified, and full per-journey details remain.
- [ ] Save journeys for offline viewing; handle permission denial, offline state, unavailable services, and reduced candidate sets. The metro graph itself is offline. DataStore currently stores IDs for fictional sample journeys only; selected real planner journeys are not saved. Provider and permission failure states remain.
- [ ] Support Persian RTL as primary and English as secondary, dark mode, accessible text and touch targets, and line labels that do not rely on color.

## Verification and release

- [ ] Expand unit tests for itinerary deduplication, candidate search profiles, timing components, unknown values, service windows, and ranking explanations.
- [ ] Add integration tests for provider parsing, matrix fallback, rate limiting, partial failures, cancellation, caching, and dataset validation/import/update.
- [ ] Add UI tests for map selection, swap, results and reranking without refetch, journey details, Persian RTL, permission denial, and saved offline journeys.
- [x] Run Gradle build, unit tests, lint, and available device/UI tests; record actual results and blockers. On 2026-12-26, the pre-integration build, `:app:testDebugUnitTest` (85 passed), and `:app:lintDebug` succeeded; `:app:connectedDebugAndroidTest` previously passed 1 context-only test on the API 36.1 emulator. After the metro snapshot integration, `:app:assembleDebug` succeeded. Walking integration verification is recorded in the latest task handoff; tests and lint were not rerun for this change. Persian RTL, live provider access from Iran, and journey-flow UI coverage remain unverified.
- [x] Update [README](../README.md) with setup, the current metro snapshot, source attribution, provider limits, and known gaps.
- [ ] Release only when the specified acceptance criteria are met; if external validation remains blocked, deliver a clearly labeled snapshot-based metro MVP with its limitations.

## Later releases

- [ ] Consider bus/BRT and other modes, reliable live arrivals and disruptions, verified accessibility and carriage guidance, consent-based crowding estimates, stop reminders, and full offline pedestrian routing.
