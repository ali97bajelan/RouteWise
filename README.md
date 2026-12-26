# RouteWise

RouteWise is an early Android prototype for planning journeys in Tehran using walking and the metro. The intended experience is to help a traveler choose an origin and destination, compare practical journeys, and understand the walking, train and transfer portions of a trip.

## Design brief

Design for someone navigating Tehran who needs a clear route from one place to another. Prioritize legibility, quick comparison and confidence at decision points: where to enter, which direction to travel, where to transfer and where to exit. Persian with right-to-left layout is primary; English is secondary.

### Suggested journey and screens

The intended real-data experience includes these screens; the app currently offers a mapped station directory and a separate fictional route comparison:

1. **Plan a trip:** choose origin and destination, with a map or location search if available.
2. **Compare routes:** show walking, metro and transfer information for available alternatives. Make missing or incomplete information visible.
3. **Journey details:** present the sequence of walking legs, station access, metro lines and directions, stops, transfers and exit walking. A map and a step-by-step view are possible approaches.
4. **Feedback states:** cover loading, no route, incomplete results, unavailable location or network, and routing-provider errors.

Explore accessible typography, contrast, touch targets and clear non-color cues for lines and route segments. Consider narrow screens, long Persian station names and mixed Persian/Latin text. Follow the [RouteWise design system](docs/DESIGN_SYSTEM.md) for colors, typography and components.

## Current state and constraints

- The app launches a searchable directory of 148 mapped Tehran and Karaj station candidates and their recorded entrances from the 2026-12-23 OSM snapshot. It does not provide real origin selection, a map, or a connected walking-routing service. A separately labeled fictional route demo remains available.
- The prototype can select candidate stations based on supplied walking results and evaluate directed metro paths, including transfers. Its data and outputs are suitable for development fixtures only.
- The user reviewed the mapped entrances; exact source observations, current access, service and timing remain incomplete. Station names and entrance associations are candidates, not guarantees of current operation. Walking routes, accessibility and provider availability also need verification. Do not present fixture routes as real directions.
- The demo does not provide complete journey times or fastest-route comparisons because its waiting times are unknown; it does not invent estimates.
- MapLibre, map styles and pedestrian routing services are research candidates, not established integrations. See [the feasibility study](docs/FEASIBILITY.md) for evidence and outstanding checks.

## Handoff decisions

Please propose the core trip-planning flow, route comparison and detail screens, key states, and a reusable visual system. Identify assumptions and questions for the product team, especially language, map interaction, location permissions, accessibility information and which route attributes matter most. Realistic sample content should be clearly labeled as illustrative.

## Project notes

The project has one Android module (`:app`), uses Kotlin for its routing logic, and targets Android API 28 and above. Open the project in Android Studio and sync Gradle, or run `./gradlew :app:assembleDebug :app:testDebugUnitTest` to build and test. The station directory and launchable demo are not a real journey planner. Routing logic is under `app/src/main/java/com/example/routewise/routing/`, with corresponding unit tests under `app/src/test/`.


## Station directory data

The bundled directory is derived from the [Tehran metro OSM research extract](docs/data/tehran-metro-osm/README.md), snapshot 2026-12-23 21:21:27 UTC. Map data © OpenStreetMap contributors, available under the [Open Database License](https://www.openstreetmap.org/copyright); retain attribution and review ODbL obligations before distribution. The directory excludes the developing Chahardangeh candidate, merges the user-confirmed Karaj/Shahid Soltani station identity, and preserves reviewed name aliases. The app does not infer current service, transfer links, entrance access or directions from the directory.

Regenerate and verify the bundled data after reviewing source changes:

```sh
python3 tools/build_station_directory.py
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tools -p 'test_build_station_directory.py' -v
```
