# RouteWise task board

Reviewed 2026-12-27 against the [README](../README.md), Kotlin sources and test files. This was a static review. No app, build or tests were run.

**Current milestone — Tehran metro snapshot MVP.** Riders can plan station trips offline. Map tiles and new walking estimates depend on online services. Keep the snapshot date, schematic paths and estimated costs visible. Live service, verified entrance access and production provider approval remain out of scope for claims about this build.

**Start with P0.** Reproduce the selection edge case with a fake walking provider while gathering release evidence in parallel. P1 improves existing journeys. P2 contains proposed features for product review. Check a task only when its acceptance criteria are met and link the test, review or field record.

## Implemented baseline

| Area | Behavior in source | Reference |
| --- | --- | --- |
| Metro network | The bundled Metto Data snapshot `2026.10.22` contains 151 stations, 7 lines, 9 route records and 163 segments. Routing uses source-marked operational records and infers changes at shared station IDs. | [Snapshot provenance](data/tehran-metro-community-snapshot/README.md) |
| Trip planning | Select stations or map points, swap endpoints and cancel searches. Map points yield up to three candidates per side. The first connected pair appears before the remaining paths and walking estimates finish. | [Planner screen](../app/src/main/java/com/example/routewise/ui/TehranMetroPlannerScreen.kt) |
| Walking | Unique name or alias matches supply entrances within 200 m. Bustan-e Laleh has a supplied entrance. The nearest mapped entrance is chosen by straight-line distance. Missing entrances leave walking unknown. | [Coverage review](data/tehran-metro-osm/validation-review-2026-12-25.md) |
| Requests | Selecting a map or address point starts one directional walking matrix for up to three nearby stations; the metro search reuses successful recent matrices. Details request unique walking routes when opened. The Valhalla demo is the default; provider requests are serialized at least one second apart per instance. | [Walking matrices](../app/src/main/java/com/example/routewise/routing/DirectionalWalkingMatrix.kt) |
| Comparison | Estimated effort adds both walks, 2 minutes per stop and 8 minutes per transfer. The planner deduplicates paths and takes up to 10 by effort. Walking, transfers and balanced order rerank that list locally. Missing walks sort last for effort, walking and balanced order. | [Location planner](../app/src/main/java/com/example/routewise/routing/LocationJourneyPlanner.kt) · [Worked example](route-ranking-example.md) |
| Timing | Tehran departure date, time and manual holiday selection support eligible rides and same-day connections on [Line 6](data/metro-timetables/line-6/README.md) and [Line 7](data/metro-timetables/line-7/README.md). Station access uses estimates of 5 minutes at Tajrish, 4 at Teatr-e Shahr and Meydan-e Hazrat Vali Asr, and 2 elsewhere in each direction. Connections assume four minutes per transfer. Final arrival needs both walks. Schedules do not affect ranking. | [Timetable logic](../app/src/main/java/com/example/routewise/data/MetroTimetable.kt) |
| Local storage | Favorites and up to 25 saved summaries persist locally without precise endpoints. A separate no-backup walking cache keeps up to 1,000 detailed paths, including exact endpoints, for 30 days; users can inspect and delete them in Settings. Expired entries are removed when accessed. | [Current capabilities](../README.md#current-state-and-constraints) |

## P0 — Protect route selection and resolve release blockers

### Engineering and verification

- [x] **P0-1 · Keep the selected route identifiable during updates.** The screen looks up a chosen path in `allJourneys` while comparison uses the capped list. Simulate late walks pushing a chosen route to position 11. Keep it visibly identified outside the list or explain a change of selection. The map, details and saved summary must always refer to the same path.
- [x] **P0-2 · Cover progressive results and cancellation.** Use delayed fake responses to exercise first result, partial failure, no entrance, disconnected pairs and final order. Cancel search A and start B. Assert that late A results cannot replace B, sorting issues no requests and reversed legs never reuse forward geometry. Coverage in [planner tests](../app/src/test/java/com/example/routewise/routing/LocationJourneyPlannerTest.kt) and [walking cache tests](../app/src/test/java/com/example/routewise/routing/OsrmWalkingProviderTest.kt) passed on 2026-12-28.
- [ ] **P0-3 · Add planner UI coverage.** The [instrumented test](../app/src/androidTest/java/com/example/routewise/ExampleInstrumentedTest.kt) checks only the package name. Cover station and map selection, swap, compare, details, back, save and offline reopen. Verify store retry and confirmed reset without deleting favorites.
- [ ] **P0-4 · Record release checks per revision.** Run unit tests, lint, debug assembly and device tests. Record SDK, device, warnings and failures. Check Persian RTL and English, both themes, large text, TalkBack, narrow screens, rotation, line labels and attribution against the [design system](DESIGN_SYSTEM.md).

### Evidence required before production distribution

- [ ] **P0-5 · Decide which online services can ship.** Document OSRM app-use permission, aggregate traffic, logging and cache terms. Review OpenFreeMap attribution, tile caching and viewed-area disclosure. Check both services on representative Iranian networks and inspect Persian map labels. If approval or reachability fails, use an approved alternative or disable the affected integration. See the [provider review](FEASIBILITY.md#provider-terms-review-2026-12-27).
- [ ] **P0-6 · Validate pedestrian access.** Record dated observations for the entrance, Tabiat Bridge and short-walk cases. Compare actual access, barriers, connector distances and timed walks with OSRM geometry. The recorded 19 m snap came from Valhalla. Document whether the 75 m OSRM cutoff needs revision. See [walking follow-up](FEASIBILITY.md#walking-validation-follow-up-2026-12-27).
- [ ] **P0-7 · Audit transit coverage and rights.** Reconcile branches, suburban extensions, closures, transfers and the six omitted OSM candidates with dated sources. Record redistribution and attribution obligations for Metto Data, OSM and both timetable sets. Keep unsupported service times unknown and exclude data without distribution rights.

## P1 — Improve existing features

- [ ] **P1-1 · Rank before limiting results.** Apply the selected preference to all deduplicated candidates found by the bounded search, then display up to 10. Test a route ranked 11th by effort that wins on walking. Keep ties deterministic, align scores and explanations with the same candidate set and disclose truncated searches. Preserve P0-1 without refetching.
- [ ] **P1-2 · Make journey steps actionable.** Pair each walk with its entrance and any unverified connector. Show the boarding station, sourced direction or next stop, intermediate stops, transfer lines and exit in travel order. Test reverse rides, branches and missing direction data. Distinguish schematic rail paths from returned walking geometry.
- [ ] **P1-3 · Explain timetable gaps.** Distinguish unsupported routes, missing walks and no remaining train on the chosen day. Test holiday selection, last departure and midnight in Asia/Tehran. Next-day calculations require sourced calendars and service windows; transfer times are four-minute estimates. Reserve fastest-arrival claims for comparable complete times.
- [ ] **P1-4 · Keep offline planning usable.** With tiles and routing unavailable, let riders select stations, compare metro paths and open saved steps. Preserve results on network failure and distinguish missing entrance, no pedestrian path and temporary provider failure. Coverage added in [planner tests](../app/src/test/java/com/example/routewise/routing/LocationJourneyPlannerTest.kt) and [saved-journey tests](../app/src/test/java/com/example/routewise/ui/SavedMetroJourneyStoreTest.kt); execution and offline device verification remain outstanding.
- [ ] **P1-5 · Make dataset upgrades recoverable.** The [v1 staging contract](METRO_DATASET.md) is separate from launch assets. Generate versioned data reproducibly, validate references, coordinates, branches and connectivity, and review disconnected services. Test atomic Room import, migration and rollback with corrupt and interrupted updates. Retain the last valid graph and reconcile favorite IDs.

## P2 — Proposed new features

- [ ] **P2-1 · Replan a saved trip.** Open a saved station pair in the planner with a fresh departure time. Resolve IDs against the current snapshot and prompt for missing stations. Keep the original summary intact and never reconstruct private map points.
- [ ] **P2-2 · Set a walking limit.** Offer a maximum combined walking duration with a clear reset. Apply it before the result cap in P1-1. Separate unknown walks from matches and offer to relax the limit when no route qualifies.
- [ ] **P2-3 · Choose another entrance.** Let riders inspect mapped entrances and change one leg without recalculating the opposite walk. Show access uncertainty and request only the selected direction. Require P0-5 and P0-6 before enabling online comparisons.
- [ ] **P2-4 · Refine trip endpoints.** Add draggable pins and optional foreground current location. Request permission on demand, preserve manual selection on denial and explain coordinate sharing before search. Keep precise history off by default.
- [ ] **P2-5 · Search by address.** Use a permitted geocoder with Persian and English queries, explicit result confirmation and a map fallback. Keep public Nominatim out of client-side autocomplete. The device geocoder flow is implemented; backend terms, language coverage and availability on representative devices remain to be verified, along with [unit coverage](../app/src/test/java/com/example/routewise/ui/AddressSearchTest.kt).

## Deferred until supporting data or infrastructure exists

- [ ] Evaluate an approved matrix service or offline walking engine with asymmetric routes, unreachable cells, snap evidence, bounded fallback and cancellation. Test against fixtures before any permitted load test.
- [ ] Revisit bus/BRT, live arrivals, disruptions, step-free routing, carriage guidance, opt-in crowding and stop reminders when each has a reliable data source or delivery mechanism.

## Verification history

The board recorded 132 passing unit tests, successful lint with warnings and a successful debug assembly on 2026-12-27 after configuring the SDK. The 2026-12-28 run on revision `d58dc81` plus the working-tree route-selection regression passed `app:testDebugUnitTest` (151 tests), `app:lintDebug`, and `app:assembleDebug`. P0-1 and P0-2 are covered by planner, directional-cache, and saved-summary tests. Device journeys beyond the UI backlog verification, field observations and production approvals remain open.
