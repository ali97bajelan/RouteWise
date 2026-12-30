# Route effort and route ordering

This document describes the current location-to-location metro planner. The **Fastest** option is the UI name for the estimated-effort order. Its score is a duration estimate in seconds; it is not a live travel time or a guarantee of the earliest arrival.

## 1. Select candidate routes

The planner shortlists up to three stations near each endpoint unless the user explicitly selects a station. It evaluates different origin and destination station pairs. For each connected pair, the metro router searches for up to ten paths; the combined results are deduplicated and the best ten are shown. A bounded search can be truncated, so this is not an exhaustive comparison of every possible route.

The metro search uses directed service patterns and ride or transfer edges. It orders candidate paths by a two-part cost: first the number of ride edges without a timetable interval, then the sum of known ride intervals and four minutes per transfer. Thus paths with complete metro estimates are preferred to paths with missing intervals. It uses an A*-style search with a reverse shortest-path lower bound, subject to an expansion limit.

## 2. Calculate a typical time between neighboring stations

The app reads its bundled timetable schedules and builds a dictionary keyed by:

```text
(route ID, origin station ID, destination station ID)
```

For every pair of consecutive stations in a schedule, it subtracts their recorded times for each trip. Positive differences are collected across available trips and day types. After sorting the samples, the app uses the element at index `count / 2`: the middle sample, or the upper middle sample when the count is even. Direction and route ID are part of the lookup; reversing the stations does not reuse the forward time automatically.

There is **no fixed two-minute ride time per station**. If an exact directed interval is missing, that ride's typical duration is unknown.

## 3. Calculate estimated effort

For a route with all required data:

```text
walking = access walk + egress walk
metro   = sum of typical directed ride intervals + 240 seconds × transfers
effort  = walking + metro
```

- Access walking goes from the origin to the boarding station; egress walking goes from the exit station to the destination. The walking provider supplies the estimates. A user-selected station has a zero-length walking leg at that endpoint.
- Each transfer contributes a default **four minutes**. This is an assumption, not a measured transfer duration.
- If either walking leg or any required metro interval is unavailable, the total effort is unknown; missing data is not treated as zero.

For example, if access walking is 7 minutes, the timetable intervals sum to 16 minutes, there is one transfer, and egress walking is 4 minutes, the effort is **31 minutes**: `7 + 16 + 4 + 4`. These numbers are illustrative.

## 4. Order the displayed routes

The initial **Fastest** order sorts known effort values from lowest to highest. Routes with unknown effort come afterward. Ties and unknown values are resolved in this order: known metro estimate first, shorter metro estimate, shorter walking time, shorter walking distance, fewer transfers, then origin and destination station IDs.

Other controls reorder the already selected set of up to ten routes; they do not search all possible routes again:

- **Least walking time** sorts by total walking time, with unknown walking estimates last.
- **Fewest transfers** sorts by transfer count.
- **Balanced** compares only routes with complete walking and effort estimates. For each metric it computes `(value - minimum) / (maximum - minimum)` across those routes; if all values are equal, the normalized value is zero. The score is `0.50 × normalized effort + 0.30 × normalized walking + 0.20 × normalized transfers`. Lower scores rank first, and routes with incomplete estimates follow. Walking therefore contributes both to effort and separately to walking.

Ordering uses the underlying unrounded values. Displayed minutes are rounded up, so two values that look equal can have different ordering. The displayed walking total adds the separately rounded access and egress minutes.

## 5. Effort versus the displayed timetable journey

The route card's departure, arrival and journey minutes use a **separate timetable calculation**. Starting with the selected departure time, the app adds the access walk and an estimated station entrance-to-platform time, finds the first available train for each uninterrupted ride, and allows four minutes before finding the next train at each transfer. It then adds the station exit estimate and egress walk. The default station access estimate is two minutes in each direction, with overrides for some stations. Train waiting time is included in this displayed timetable journey when a connection is found.

The effort score instead uses typical station intervals, walking and the transfer allowance. It **does not include train waits or station entrance/exit time**, and selecting a departure time does not currently change the Fastest ranking. The screen initializes its departure time to the current Tehran time rounded up to a minute. Consequently, a route shown later in the list can have an earlier scheduled arrival than a route above it. A missing or unavailable timetable connection can also prevent a scheduled arrival from being displayed.

## Implementation references

- [Timetable intervals and scheduled trips](../app/src/main/java/com/example/routewise/data/MetroTimetable.kt)
- [Metro path search](../app/src/main/java/com/example/routewise/routing/MetroGraph.kt)
- [Journey effort, candidate selection and ordering](../app/src/main/java/com/example/routewise/routing/LocationJourneyPlanner.kt)
- [Balanced ranking](../app/src/main/java/com/example/routewise/routing/JourneyRanking.kt)
- [Route card timing and display rounding](../app/src/main/java/com/example/routewise/ui/RouteCards.kt)

The older [route-ranking example](route-ranking-example.md) records a historical calculation using a previous formula; its route counts and scores do not describe the current algorithm.
