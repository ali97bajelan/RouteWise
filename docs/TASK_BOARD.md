# Tehran Transit task board

Last reviewed: 2026-12-26. The project specification is the source of truth; [FEASIBILITY.md](FEASIBILITY.md) records research evidence and unresolved release gates. Check a box only when the entire item is complete and verified.

**Current status:** the app includes a searchable directory based on the reviewed 2026-12-23 OSM station and entrance snapshot and a separate, clearly labeled fictional route comparison. The directory does not establish current service or access. The project has no complete verified service graph or integrated pedestrian provider and is not a usable or production-ready journey planner; never present fixtures as real Tehran directions.

## Next priorities

- [ ] **Validate the metro data:** a [dated research extract and stop-to-station candidate review](data/tehran-metro-osm/README.md) includes six additional line 5 station nodes. Verify physical-station identities and candidate gates, and obtain current authoritative operator information for operational stations, service patterns, branches, transfers, directions, and suburban extensions. Record provenance, completeness, and redistribution rights.
- [ ] **Validate walking routes:** independently check current access, route geometry, and observed walking times for the entrance, barrier, and short-walk cases. Investigate the approximately 19 m entrance snap and define how the app reports or rejects uncertain access.
- [ ] **Resolve provider and map terms:** verify routing and tile permissions, quotas, attribution, caching, coverage, and reachability from Iran before choosing providers for real-data integration.
- [x] **Build fixture-only end-to-end planning:** the synthetic flow feeds a labeled comparison screen with missing-time and truncation disclosures. This fixed demo has no map, real station data, or pedestrian provider.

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
- [ ] Review ODbL and other source obligations; retain URLs, licences, extraction dates, versions, and attribution.
- [ ] Import a validated dataset into Room and implement atomic upgrades with retention of the last valid version; test failed imports and migrations.
- [ ] Store settings in DataStore, favorites and saved journeys locally, and bounded provider-compliant walking caches. Do not retain precise location history by default.

## Routing and timing

- [x] Model directed station/service-pattern states and explicit transfers; add synthetic graph tests for direct, transfer, branch, reverse, disconnected, same-station, cycle, and unknown-time cases.
- [x] Implement geographic shortlisting and selection from supplied directional walking results, including entrance choice, reduced candidate sets, and separate failure/no-route reporting.
- [x] Evaluate the Cartesian product of selected station pairs using precomputed walking results; test all nine pairs when both sides have three candidates.
- [x] Implement pure ranking presets with configurable balanced weights, comparable metrics, and deterministic tie-breaking; disable Fastest when totals are incomplete.
- [x] Replace fixture-oriented path enumeration with bounded Dijkstra and loopless alternative-path searches; collect search-cost, fewest-transfer, and known-metro-duration candidates, deduplicate in the planning session, and disclose exhausted search budgets. Ranking remains over a bounded candidate set, not a guarantee of a globally optimal balanced journey.
- [ ] Implement the walking-provider interface and permitted adapter, typed errors, direction-specific route/matrix requests, geometry decoding, matrix fallback, and entrance snapping policy. Provider-neutral contracts and a configurable Valhalla adapter now cover typed failures, directional requests, polyline6 geometry, bounded fallback, and endpoint-gap assessment; fake-transport tests verify these paths. An approved host, terms review, live connectivity, and a verified entrance-access policy remain.
- [x] Add bounded concurrency, cancellation, timeouts, transient-only retry, rate limiting, and cache reuse; prevent stale searches from replacing newer results. The Valhalla adapter enforces request limits and optional directional cache reuse; the planning coordinator cancels superseded searches. Unit tests cover timeout/error types, Retry-After, cache expiry, and stale-result suppression.
- [x] Compose synthetic access walk, initial wait, ride, transfer walk and waits, and egress walk; retain missing components and require provenance for supplied waits.
- [ ] Add provenance for walking, ride, and transfer values; implement sourced schedules or defensible estimates, timing confidence, and verified service windows in Asia/Tehran. Walking, ride, and transfer durations now carry provenance; timing confidence is surfaced, and dataset-backed Tehran service-window checks return unknown when required timing is unavailable. Verified operating schedules and real-data planner integration remain blocked on authoritative service evidence.
- [x] Connect supplied walking outcomes and planner output to itinerary deduplication and cached reranking; expose incomplete walking coverage and truncated metro searches to callers.
- [x] Add recommendation explanations and connect preferences and disclosures to the UI. The fixture comparison exposes the active preset, compared metrics, the first route's strengths and tradeoffs, score ties, timing confidence, incomplete totals, partial walking coverage, and truncated searches. Production result integration still depends on verified timing and provider data.

## Android experience

Use [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) as the visual and content reference for Android UI work. The supplied component sticker sheets are not yet available.

- [x] Configure Compose, Material 3, and lifecycle dependencies and add a launch activity for the fixture demo.
- [ ] Configure the remaining app architecture, coroutines, persistence, networking, and serialization dependencies as their features are implemented. The fixture save flow now uses Preferences DataStore and Android coroutine support; networking integration remains blocked on provider approval.
- [ ] Build the search screen with a permitted interactive map, map-selected and draggable endpoints, swap, optional current location, search progress, cancellation, and visible errors.
- [ ] Add optional address search only through a permitted service; never use public Nominatim for client-side autocomplete. Explain external coordinate transmission and keep location permission optional.
- [x] Build results with up to five initial alternatives, show-more, actual metrics, timing confidence, partial coverage, missing values, and comparable recommendation labels. The fixture demo shows five routes initially, can reveal the remaining candidates, and labels the top match for the active comparison; all values remain explicitly fictional.
- [ ] Build journey details with ordered legs, intermediate stops, line and verified direction, transfer information, pedestrian geometry, and verified or explicitly schematic metro geometry. The fixture detail view shows ordered sample legs, intermediate stops, sample directions, transfers, and explicit geometry-unavailable notices; verified route geometry remains blocked on validated data.
- [ ] Save journeys for offline viewing; handle permission denial, offline state, unavailable services, and reduced candidate sets. Fictional sample route IDs persist on-device for offline demo viewing; production journey snapshots and provider or permission failure states remain.
- [ ] Support Persian RTL as primary and English as secondary, dark mode, accessible text and touch targets, and line labels that do not rely on color.

## Verification and release

- [ ] Expand unit tests for itinerary deduplication, candidate search profiles, timing components, unknown values, service windows, and ranking explanations.
- [ ] Add integration tests for provider parsing, matrix fallback, rate limiting, partial failures, cancellation, caching, and dataset validation/import/update.
- [ ] Add UI tests for map selection, swap, results and reranking without refetch, journey details, Persian RTL, permission denial, and saved offline journeys.
- [x] Run Gradle build, unit tests, lint, and available device/UI tests; record actual results and blockers. On 2026-12-26, `:app:assembleDebug`, `:app:testDebugUnitTest` (85 passed), and `:app:lintDebug` succeeded. `:app:connectedDebugAndroidTest` previously passed 1 context-only test on the API 36.1 emulator. Persian RTL and journey-flow UI coverage remain unverified.
- [ ] Update [README](../README.md) with setup, architecture, source attribution, provider limits, fixture-only status, and known gaps.
- [ ] Release only when the specified acceptance criteria are met; if external validation remains blocked, deliver a clearly labeled fixture-only prototype with its limitations.

## Later releases

- [ ] Consider bus/BRT and other modes, reliable live arrivals and disruptions, verified accessibility and carriage guidance, consent-based crowding estimates, stop reminders, and full offline pedestrian routing.
