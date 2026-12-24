# RouteWise

RouteWise is an early Android prototype for planning journeys in Tehran using walking and the metro. The intended experience is to help a traveler choose an origin and destination, compare practical journeys, and understand the walking, train and transfer portions of a trip.

## Design brief

Design for someone navigating Tehran who needs a clear route from one place to another. Prioritize legibility, quick comparison and confidence at decision points: where to enter, which direction to travel, where to transfer and where to exit. Persian language and right-to-left layouts are important considerations; language support and visual direction still need product decisions.

### Suggested journey and screens

These are a starting point for design exploration, not implemented screens or finalized requirements:

1. **Plan a trip:** choose origin and destination, with a map or location search if available.
2. **Compare routes:** show walking, metro and transfer information for available alternatives. Make missing or incomplete information visible.
3. **Journey details:** present the sequence of walking legs, station access, metro lines and directions, stops, transfers and exit walking. A map and a step-by-step view are possible approaches.
4. **Feedback states:** cover loading, no route, incomplete results, unavailable location or network, and routing-provider errors.

Explore accessible typography, contrast, touch targets and clear non-color cues for lines and route segments. Consider narrow screens, long Persian station names and mixed Persian/Latin text. The existing project does not establish a brand palette, typography or component system; these remain open for design.

## Current state and constraints

- The repository contains routing-domain code and tests, but **no launch activity, usable screens, map or connected routing service** yet. There is no existing UI to use as a visual baseline.
- The prototype can select candidate stations based on supplied walking results and evaluate directed metro paths, including transfers. Its data and outputs are suitable for development fixtures only.
- Current Tehran station, entrance, service and timing data have not been validated. Walking routes, accessibility and provider availability also need verification. Do not present fixture routes as real directions.
- Complete journey times and fastest-route comparisons are not available: waiting and other timing information are unknown. Designs should handle unknown values without inventing estimates.
- MapLibre, map styles and pedestrian routing services are research candidates, not established integrations. See [the feasibility study](docs/FEASIBILITY.md) for evidence and outstanding checks.

## Handoff decisions

Please propose the core trip-planning flow, route comparison and detail screens, key states, and a reusable visual system. Identify assumptions and questions for the product team, especially language, map interaction, location permissions, accessibility information and which route attributes matter most. Realistic sample content should be clearly labeled as illustrative.

## Project notes

The project has one Android module (`:app`), uses Kotlin for its routing logic, and targets Android API 28 and above. Open the project in Android Studio and sync Gradle to inspect the code; the app is not yet launchable as a journey planner. Routing logic is under `app/src/main/java/com/example/routewise/routing/`, with corresponding unit tests under `app/src/test/`.
