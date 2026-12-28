# UI and UX refactoring backlog

Reviewed 2026-12-28 against the current Compose source and [design system](DESIGN_SYSTEM.md). The initial pass was static; implementation and follow-up emulator verification are recorded below. The existing [task board](TASK_BOARD.md) remains the source of truth for product priorities, release blockers, and routing correctness; resolve its P0 items before lower-priority cleanup here.

Recent work established shared theme tokens, controls, feedback, route components, typed route pages, and map-view setup. The items below concern remaining opportunities. A repeated value or a screen-specific component is not, by itself, a reason to abstract it: preserve meaningful differences in behavior and accessibility.

## P0: Establish a safe baseline

- [x] **Verify the current UI and map changes before further structural work.** Run the repository's unit tests, lint, and debug build in a configured environment. Exercise a device or emulator in both themes and languages, including rotation, large text, TalkBack, map loading and failure, and entering and leaving map screens. Check that map layers update after a theme change and that labels and marker outlines remain legible. Record environment, results, and any failures against the revision under test. This is also covered by task board P0-3 and P0-4.
- [x] **Cover route selection during progressive updates.** Before changing planner state ownership, use controlled walking-provider results to verify cancellation, partial results, sorting, selected-path retention, and agreement between the map, details, and saved summary. Follow task board P0-1 and P0-2; do not silently change ranking or request behavior during a UI refactor.

## P1: Simplify state and navigation

- [x] **Separate planner orchestration from rendering.** [TehranMetroPlannerScreen.kt](../app/src/main/java/com/example/routewise/ui/TehranMetroPlannerScreen.kt) delegates planner transitions to a state holder, loading and search to data/controller classes, and endpoint, departure, and search controls to focused sections. Preserve cancellation, partial updates, current result selection, saveable state, and existing data/error handling. Endpoint changes, swap, repeated search, cancellation, and rotation were checked in unit and emulator verification.
- [x] **Review top-level navigation state.** [RouteWiseApp.kt](../app/src/main/java/com/example/routewise/ui/RouteWiseApp.kt) resolves secondary screens through one explicit screen state while retaining compatibility with the prior saved-state slots. Planner state, settings changes, back behavior, and keyboard/accessibility focus were checked.
- [x] **Clarify endpoint and save action ownership.** `PlannerUiState` owns endpoint and save transitions. Selecting an unchanged map point continues to preserve the search; canceled station pickers leave endpoints unchanged. Successful save feedback and saved-route removal were checked, and the test route was removed after verification.
- [x] **Replace route-page fallback paths with explicit states where justified.** [RoutePage.kt](../app/src/main/java/com/example/routewise/ui/RoutePage.kt) resolves planner, compare, and selected-details content explicitly. Missing results or selections resolve safely, and persisted page values remain compatible.

## P1: Improve consistency and accessibility

- [x] **Audit status and uncertainty presentation.** Unavailable scheduled arrivals and unknown waits remain explicit in route cards, unknown values are not presented as live facts, and warning surfaces wrap at enlarged text. Shared polite live-region and error semantics were checked in the UI code. The offline map picker timeout was not reached because map style and tiles stayed cached; see the verification note below.
- [x] **Audit interactive semantics and focus.** Selected sort options expose checked state; route tabs and picker actions are focusable; station picker cancellation, map zoom labels, save action, and Back → Steps → Map → Save focus order were checked. English and Persian RTL directional arrows were reviewed. The TalkBack map description identifies two-finger pan and pinch gestures.
- [x] **Review both themes and contrast in context.** Light and dark planner, route-card, warning, line-chip, and map-marker views were inspected. Marker halos and line identifiers remained distinguishable against the rendered map tiles and route colors. Disabled save feedback was checked after saving.
- [x] **Review responsive and large-text layouts.** Planner and compare screens were checked in portrait and landscape, and with 1.5× font scale. Picker and warning content wrapped and remained scrollable; planner actions remained reachable.

## P2: Consolidate remaining visual code

- [ ] **Review remaining spacing and shape literals.** [RouteWiseTheme.kt](../app/src/main/java/com/example/routewise/ui/RouteWiseTheme.kt) provides the documented spacing scale and shapes, but some layout padding, chip spacing, sheet corners, and control dimensions are still local. Use shared tokens when they represent the same design decision; retain map geometry, borders, icon dimensions, and intentional exceptions where appropriate. Resolve the design document's 12 dp versus 14 dp input/button corner wording before changing the existing 14 dp token.
- [ ] **Review route-card variants.** [RouteCards.kt](../app/src/main/java/com/example/routewise/ui/RouteCards.kt) contains suggested and detailed route cards with different interactions and content. Identify genuinely shared pieces such as metrics, line badges, or walking chips; keep selected, clickable, and read-only semantics distinct. Compare the rendered cards and TalkBack output before and after any extraction.
- [ ] **Organize shared components by responsibility.** [RouteWiseComponents.kt](../app/src/main/java/com/example/routewise/ui/RouteWiseComponents.kt) contains controls, feedback, dialog and list layouts, and map overlays. Split it into cohesive files if continued growth makes ownership difficult, preserving existing APIs unless a real inconsistency warrants a change. Keep the [design-system implementation notes](DESIGN_SYSTEM.md#android-compose-implementation) current.
- [ ] **Review typography coverage.** Check the use of IBM Plex Mono for standalone line identifiers and numeric treatments, while preserving legibility and font fallback for Persian text. Verify tabular numerals where supported; do not force a Latin-only font onto localized station names.
- [ ] **Review map-specific shared setup.** [RouteWiseMapView.kt](../app/src/main/java/com/example/routewise/ui/RouteWiseMapView.kt) centralizes MapLibre initialization, HTTP configuration, and lifecycle handling. Verify lifecycle transitions, disposal, simultaneous map views, configuration changes, and theme updates before changing the implementation. Review global HTTP-client ownership and map error/loading feedback without changing provider behavior or attribution.

## Static review update (2026-12-28)

- Shared feedback now lives in `RouteWiseFeedback.kt`; its APIs and semantics are unchanged. The documented input/button radius now agrees with the existing 14 dp token, and two 12 dp paddings use the matching spacing token.
- Route ordering chips expose Material selected state and a 48 dp minimum height. Detailed route cards use radio selection semantics; suggested cards are independently clickable. Their different content and interactions remain separate pending visual and TalkBack comparison.
- Timetable gaps and unknown walks remain explicitly labeled; incomplete-search notices use warning surfaces, while saved-route failures use error text. The saved-route limit warning now has a polite live region, matching other save outcomes; verify its announcement on a device.
- The shared map view configures a global HTTP client when each view is created and handles lifecycle events and disposal. Simultaneous views, lifecycle transitions, theme changes, and loading/failure feedback still require runtime verification before changing ownership.
- The planner, top-level navigation, route-page fallbacks, responsive layouts, contrast, typography, focus and announcements remain open. Static inspection cannot establish the required behavior, rendered contrast, or accessibility results. In particular, task-board P0-1 and P0-2 remain prerequisites for planner state changes.
- No app, Gradle tests, lint, build, emulator, or device checks were run in this review. All backlog checkboxes remain open until their full acceptance criteria are met.

## P1 implementation update (2026-12-28)

- Planner state transitions now live in `PlannerUiState`; snapshot and timetable loading and route searches use `PlannerDataSource` and `PlannerSearchController`. Endpoint, departure, and search controls are separate Compose sections and wrap at narrow widths. Existing `rememberSaveable` call sites and route-page saved strings remain in place.
- Secondary navigation resolves to one explicit screen while retaining the two prior saved-state slots. Route page resolution now produces planner, compare, or selected-details content; missing results or selections resolve to planner or compare. A displaced selected route remains available in details, map, save actions, and as a labeled card outside the visible result list.
- Search warnings and walking uncertainty are announced as grouped polite live regions. Map picker failures now announce politely, walking direction arrows follow RTL, and map markers use a theme-aware halo in addition to the route-color outline.
- Updated the displacement test assertion: an explicitly selected destination station correctly has a zero-length egress leg. Added page fallback, displaced selection, and legacy navigation-state tests.
- `./gradlew testDebugUnitTest` and `./gradlew lintDebug assembleDebug` passed during implementation. At that time, the emulator rejected installation because of low free storage. A later install/run and P1 device review are recorded in the follow-up verification below.

## P1 runtime verification update (2026-12-28)

- Installed and launched `com.example.routewise` on emulator-5554. Unit tests, lint, and debug assembly had passed during implementation.
- Changed and swapped station endpoints, canceled origin and destination picker selections without changing endpoints, repeated route search, and opened route details and the map. Route ordering, line sequence, and saved summary were consistent. The temporary saved route was removed afterward.
- Rotated planner and compare screens, checked 1.5× font scale, switched Persian/English and dark/light/system settings, and restored system appearance and portrait orientation. Map marker and warning contrast remained legible in both themes.
- TalkBack exposed the map pan/zoom description, zoom control labels, and action names. Keyboard focus progressed through Back, Steps, Map, and Save selected route. Polite live-region behavior was inspected in source; spoken announcement timing was not independently captured.
- An offline picker attempt did not show the map failure state because MapLibre kept loading cached map content. Emulator Wi-Fi and mobile data were restored. P0 baseline verification remains open for an uncached map failure; the P1 audit recorded the implemented failure semantics without claiming that runtime case passed.
- The emulator was left with TalkBack off, font scale at 1.0, system language/theme defaults, network enabled, and no test saved route.

## P0 verification update (2026-12-28)

- Verified revision `d58dc81` with the working-tree regression test. `./gradlew app:testDebugUnitTest app:lintDebug app:assembleDebug` passed: 151 unit tests passed, lint completed without emitted warnings, and debug assembly succeeded.
- Added cross-page route-selection coverage in `SavedMetroJourneyStoreTest.displacedSelectionFeedsMapDetailsAndSavedSummaryFromOneJourney`. Existing controlled-provider tests cover delayed partial results, missing entrances, disconnected station pairs, final ordering, route 11 displacement, cancellation/replacement, sorting without provider requests, and directional walking-cache geometry.
- Exercised emulator-5554 (Android 16/API 36, `sdk_gphone64_x86_64`, 1080×2400 at 420 dpi) in English and Persian, light and dark themes, portrait and landscape, and 1.0× and 1.5× font scale. TalkBack was enabled to inspect map, zoom, attribution, and action semantics; spoken announcement timing was not independently captured.
- Online map and selected-route map opened. With MapLibre cache cleared and airplane mode enabled, the picker showed “Map tiles are unavailable. Check your internet connection.” after its 15-second timeout, disabled “Use this point,” and remained dismissible. The selected-route map showed its line, station markers and outlines, legend, and attribution after theme changes.
- Restored emulator Wi-Fi, system theme/language, portrait auto-rotation, 1.0× font scale, and TalkBack off. No test route was saved. No app crash or failed Gradle check occurred.

## Completion criteria for each future refactor

1. State the behavior being preserved and the specific inconsistency or duplication being addressed.
2. Follow [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md), including light/dark themes, RTL, accessible text, touch targets, and transparent treatment of unknown data.
3. Add targeted tests when they protect meaningful state transitions or behavior, then run checks appropriate to the change in a configured environment. Record skipped checks and any remaining uncertainty.
4. Review the diff, avoid unrelated working-tree changes, and provide a Conventional Commit message as required by [AGENTS.md](../AGENTS.md).
