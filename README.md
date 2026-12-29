# RouteWise

RouteWise provides offline metro-topology routing for Tehran using a bundled community network snapshot. The planner uses a persistent map with a responsive route panel and selectable alternatives. Choose a start and destination on the map to compare metro routes across the three nearest routable stations to each point. The first connected station pair appears while the remaining metro paths and walking estimates are calculated. Options are reranked as walking results arrive. Successful walking paths are reused within the current search and cached on the device for up to 30 days, with a maximum of 1,000 paths. Initial route ranking adds estimated walking time, two minutes per metro stop and eight minutes per transfer. The planner shows up to 10 options, which can be reordered by estimated effort, walking time, transfer count, or a balanced score without another request. Reordering compares only those selected options. Routes with missing walking estimates follow the scored routes for estimated effort, walking time, and balanced order. Metro paths are drawn schematically from station points. It does not provide live metro service information or verified station access.

## Design brief

Design for someone navigating Tehran who needs a clear route from one place to another. Prioritize legibility, quick comparison and confidence at decision points: where to enter, which direction to travel, where to transfer and where to exit. Persian with right-to-left layout is primary; English is secondary.

### Suggested journey and screens

The app has map-based endpoint selection, optional station selection, ranked metro alternatives, and walking details for the selected route.

1. **Plan a trip:** select the start and destination points on the map, then find routes.
2. **Compare routes:** show walking, metro and transfer information for available alternatives. Make missing or incomplete information visible.
3. **Journey details:** present the sequence of walking legs, station access, metro lines and directions, stops, transfers and exit walking. A map and a step-by-step view are possible approaches.
4. **Settings:** choose Persian, English, or the system language, and light, dark, or the system theme. Choices persist across launches.
5. **Feedback states:** the planner reports loading, incomplete results, unavailable walking routes, and provider errors.

Explore accessible typography, contrast, touch targets and clear non-color cues for lines and route segments. Consider narrow screens, long Persian station names and mixed Persian/Latin text. Follow the [RouteWise design system](docs/DESIGN_SYSTEM.md) for colors, typography and components.

## Current state and constraints

- The app launches an offline Tehran metro planner with map-based origin and destination selection and mapped route alternatives. It shows station sequences, line changes, stop counts and transfer counts.
- The station directory lets users save favorite station IDs locally and filter to favorites. The planner's station picker can show favorites with a unique match to a routable snapshot station. This does not save trip endpoints or location history.
- Users can explicitly save up to 25 selected metro-route summaries for offline viewing. Saved summaries include station and line steps and walking totals, but not precise endpoints, walking geometry, or train schedules. A separate walking-path cache stores exact endpoints and geometry on the device; Settings lets users inspect its file sizes and delete individual paths or all paths.
- The planner bundles a community snapshot with 151 station records, 7 lines, 9 ordered route records and 163 segments. Metto Data reports dataset version `2026.10.22`, generated at `2026-09-11T14:35:21.093Z`. The app uses only source-marked operational stops and segments. These labels are not operator-verified.
- Line changes are inferred where distinct route records reuse the same station ID; actual transfer times are unknown. There are no live departures or closure updates.
- Bundled, user-supplied schedules cover eligible rides and same-day connections on lines 6 and 7. Select a departure date and time in Tehran time and manually mark public holidays. For a matching route, the app can show scheduled boarding and alighting times and, when both walking estimates are available, an estimated final arrival. Station access assumes five minutes at Tajrish, four at Teatr-e Shahr and Meydan-e Hazrat Vali Asr, and two elsewhere, in each direction. Connections assume four minutes per transfer and wait for a scheduled train; actual transfer times may differ. It does not search the following day. Times are not live, and source dates and redistribution terms are uncertain; see the [Line 6](docs/data/metro-timetables/line-6/README.md) and [Line 7](docs/data/metro-timetables/line-7/README.md) notes. Route ranking still uses proxy metro costs rather than these schedules.
- After a map or address point is selected, its exact coordinates and nearby station entrances are sent to a walking service to estimate walking before the metro search: all builds default to the public Valhalla demo unless configured otherwise. The app shows attribution, estimated time/distance, and returned walking geometry. Public demos have no production SLA; availability from Iran and app-use permission remain unverified. For each station, walking legs use the mapped entrance closest to the relevant trip endpoint by straight-line distance. Walking estimates are unavailable when no entrance can be matched. Snap connectors and current pedestrian access remain unverified.
- The planner matches entries from the 2026-12-23 OpenStreetMap station and entrance directory to the metro snapshot by normalized names and aliases. It accepts unique matches with a mapped entrance within 200 m of the snapshot station point. The planner also uses the supplied Bustan-e Laleh entrance coordinates, which are linked directly to that station.
- This is a real-data metro topology MVP, not a production-ready or complete journey planner. Current service, topology completeness, transfer usability, station access, and dataset freshness still need operator or ground-truth validation. See [the metro dataset provenance](docs/data/tehran-metro-community-snapshot/README.md) and [feasibility study](docs/FEASIBILITY.md).

## Handoff decisions

Next product work should validate the community metro snapshot against current operator information, review unmatched metro and OpenStreetMap station identities, review the Valhalla demo’s app-use guidance and availability from Iran, and ground-check walking access and geometry. Keep unsupported times and access information unknown until verified.

## Project notes

The project has one Android module (`:app`), uses Kotlin for its routing logic, and targets Android API 28 and above. Open the project in Android Studio and sync Gradle, or run `./gradlew :app:assembleDebug :app:testDebugUnitTest` to build and test. Routing logic is under `app/src/main/java/com/example/routewise/routing/`; snapshot and timetable loaders are under `app/src/main/java/com/example/routewise/data/`, and Compose screens are under `app/src/main/java/com/example/routewise/ui/`. Unit tests are under `app/src/test/`.


### Valhalla walking matrices

Set the Gradle property `valhallaBaseUrl` to the HTTPS base URL of a Valhalla service you are authorized to use, then sync or build, for example:

```sh
./gradlew :app:assembleDebug -PvalhallaBaseUrl=https://your-valhalla-server.example
```

For Android Studio, put `valhallaBaseUrl=https://your-valhalla-server.example` in your Gradle user properties (`~/.gradle/gradle.properties`) and sync the project.

The configured endpoint must support pedestrian `sources_to_targets` and `route` requests, cover Tehran, and permit the app's traffic. The build embeds this URL in the app; do not put credentials in it. No Valhalla server is bundled. All builds default to the public Valhalla demo. Its maintainers ask developers to notify them when publishing an end-user app that uses it; this has not been recorded here.

Selecting each map or address point starts one directional matrix for up to three nearest stations with mapped entrances; an explicitly selected station needs no access walk. The last two successful matrices are retained in memory for up to five minutes and reused for the metro search. Opening a journey fetches the distinct walking legs needed for the first three options and the selected option; up to two route requests may be needed per option. Matrix estimates have no walking geometry and can lack snap evidence; detail requests validate their endpoints before drawing routes. Each screen-scoped provider allows one request at a time, at least one second between request starts, and reports HTTP 429 without automatic retries. This is not an app-wide or cross-device limit.

### Walking path cache

Successful detailed walking paths are stored in the app's no-backup directory, keyed by provider and exact directional endpoints. Paths expire after 30 days and are removed the next time the cache is accessed; the oldest fetched paths are evicted above 1,000 entries. Failures and matrix estimates are not persisted. Open Settings → Walking path cache to view paths, their file sizes and total file size, or delete them.

## Metro network data

The bundled metro graph is pinned to Metto Data commit `89c3d8126a94a4e3e453314fbe5c9abfc87cca52` and licensed under ODbL 1.0. See [the full provenance and app interpretation](docs/data/tehran-metro-community-snapshot/README.md). The bundled machine-readable JSON files are under `app/src/main/assets/metro/tehran/`.

## Station directory data

The bundled directory is derived from the [Tehran metro OSM research extract](docs/data/tehran-metro-osm/README.md), snapshot 2026-12-23 21:21:27 UTC. Map data © OpenStreetMap contributors, available under the [Open Database License](https://www.openstreetmap.org/copyright); retain attribution and review ODbL obligations before distribution. The directory excludes the developing Chahardangeh candidate, merges the user-confirmed Karaj/Shahid Soltani station identity, and preserves reviewed name aliases. The app does not infer current service, transfer links, entrance access or directions from the directory.

Regenerate and verify the bundled data after reviewing source changes:

```sh
python3 tools/build_station_directory.py
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tools -p 'test_build_station_directory.py' -v
```
