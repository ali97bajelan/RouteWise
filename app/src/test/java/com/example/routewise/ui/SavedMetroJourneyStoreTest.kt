package com.example.routewise.ui

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.routewise.data.TehranMetroLine
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroGraph
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroState
import com.example.routewise.routing.ServicePattern
import com.example.routewise.routing.StationPair
import com.example.routewise.routing.WalkingLeg
import com.example.routewise.routing.WalkingRoute
import com.example.routewise.routing.WalkingRouteResult
import com.example.routewise.routing.orderLocationJourneys
import com.google.gson.Gson
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedMetroJourneyStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private fun journey(id: String) = SavedMetroJourney(
        id, 1_000, SavedStationName("a", "مبدأ", "Origin"), SavedStationName("b", "مقصد", "Destination"),
        listOf(SavedMetroStep("ride", "1", null,
            listOf(SavedStationName("a", "مبدأ", "Origin"), SavedStationName("b", "مقصد", "Destination")))),
        1, 0, 120.0, 150.0,
    )

    @Test fun reopensOlderSummaryWithoutWalkingLegs() = runBlocking {
        val file = File(temporaryFolder.root, "older.preferences_pb")
        val firstJob = Job()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + firstJob), produceFile = { file },
        )
        val oldJourney = Gson().toJsonTree(journey("older")).asJsonObject
        oldJourney.remove("walkingLegs")
        val collection = com.google.gson.JsonObject().apply {
            addProperty("version", 1)
            add("journeys", com.google.gson.JsonArray().apply { add(oldJourney) })
        }
        dataStore.edit { it[stringPreferencesKey("journeys_v1")] = collection.toString() }
        firstJob.cancelAndJoin()
        val secondJob = Job()
        try {
            val reopened = SavedMetroJourneyStore(PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + secondJob), produceFile = { file },
            ))
            assertEquals(SavedMetroJourneyState.Ready(listOf(journey("older"))), reopened.state.first())
        } finally {
            secondJob.cancelAndJoin()
        }
    }

    @Test fun routeSnapshotKeepsStepsAndWalkingTotalsWithoutCoordinates() {
        val pattern = ServicePattern("p", "line", "forward", listOf("a", "b"))
        val edge = MetroEdge.Ride(MetroState("a", "p"), MetroState("b", "p"), null, 1)
        val snapshot = TehranMetroSnapshot(
            "test", "test", listOf(
                TehranMetroStation("a", "مبدأ", "Origin", "operational", 35.0, 51.0),
                TehranMetroStation("b", "مقصد", "Destination", "operational", 35.1, 51.1),
            ).associateBy { it.id },
            mapOf("line" to TehranMetroLine("line", "1", "خط", "Line", null)),
            MetroGraph(listOf(pattern), listOf(edge)),
        )
        val walk = WalkingRouteResult.Success(WalkingRoute(
            WalkingLeg(60.0, 100.0), listOf(Coordinate(35.1234567, 51.1234567), Coordinate(35.0, 51.0)),
        ))
        val saved = snapshotMetroJourney(LocationJourney(StationPair("a", "b"), MetroPath(listOf(edge)), walk, walk), snapshot)

        assertEquals(listOf("a", "b"), saved.steps.single().stations.map { it.id })
        assertEquals(120.0, saved.walkingSeconds!!, 0.0)
        assertEquals(200.0, saved.walkingMeters!!, 0.0)
        assertEquals(SavedWalkingLegs(SavedWalkingLeg(60.0, 100.0), SavedWalkingLeg(60.0, 100.0)), saved.walkingLegs)
        val partial = snapshotMetroJourney(LocationJourney(StationPair("a", "b"), MetroPath(listOf(edge)), walk, null), snapshot)
        assertEquals(SavedWalkingLegs(SavedWalkingLeg(60.0, 100.0), null), partial.walkingLegs)
        assertEquals(null, partial.walkingSeconds)
        assertTrue(!Gson().toJson(saved).contains("35.1234567"))
        assertTrue(!Gson().toJson(saved).contains("51.1234567"))
    }

    @Test fun displacedSelectionFeedsMapDetailsAndSavedSummaryFromOneJourney() {
        val pattern = ServicePattern("p", "line", "forward", listOf("a", "b"))
        val edge = MetroEdge.Ride(MetroState("a", "p"), MetroState("b", "p"), null, 1)
        val snapshot = TehranMetroSnapshot(
            "test", "test", listOf(
                TehranMetroStation("a", "مبدأ", "Origin", "operational", 35.0, 51.0),
                TehranMetroStation("b", "مقصد", "Destination", "operational", 35.1, 51.1),
            ).associateBy { it.id },
            mapOf("line" to TehranMetroLine("line", "1", "خط", "Line", null)),
            MetroGraph(listOf(pattern), listOf(edge)),
        )
        val access = WalkingRouteResult.Success(WalkingRoute(
            WalkingLeg(90.0, 120.0), listOf(Coordinate(35.0, 50.99), Coordinate(35.0, 51.0)),
        ))
        val egress = WalkingRouteResult.Success(WalkingRoute(
            WalkingLeg(150.0, 200.0), listOf(Coordinate(35.1, 51.1), Coordinate(35.1, 51.11)),
        ))
        val displaced = LocationJourney(StationPair("a", "b"), MetroPath(listOf(edge)), access, egress)
        val visible = List(10) { index ->
            LocationJourney(StationPair("other-$index", "destination-$index"), MetroPath(emptyList()), null, null)
        }
        val plan = LocationJourneyPlan(
            journeys = visible,
            hasTruncatedMetroSearch = false,
            hasIncompleteWalking = false,
            originCandidates = 2,
            destinationCandidates = 2,
            connectedOrigins = 2,
            connectedDestinations = 2,
            hasReducedShortlist = false,
            allJourneys = visible + displaced,
        )

        val selected = requireNotNull(selectedPlannerJourney(
            plan, displaced.metro, orderLocationJourneys(plan.journeys, LocationJourneyOrder.LEAST_WALKING),
        ))
        val map = RoutePage.MAP.content(plan, selected) as RoutePageContent.Details
        val details = RoutePage.STEPS.content(plan, selected) as RoutePageContent.Details
        val saved = snapshotMetroJourney(details.journey, snapshot)

        assertSame(displaced, selected)
        assertSame(selected, map.journey)
        assertSame(selected, details.journey)
        assertSame(access.route, map.journey.accessRoute)
        assertSame(egress.route, map.journey.egressRoute)
        assertEquals("a", saved.origin.id)
        assertEquals("b", saved.destination.id)
        assertEquals(listOf("a", "b"), saved.steps.single().stations.map { it.id })
        assertEquals(SavedWalkingLegs(SavedWalkingLeg(90.0, 120.0), SavedWalkingLeg(150.0, 200.0)), saved.walkingLegs)
    }

    @Test fun savesReopensAndRemovesRoutes() = runBlocking {
        val file = File(temporaryFolder.root, "saved.preferences_pb")
        val firstJob = Job()
        val firstStore = SavedMetroJourneyStore(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + firstJob), produceFile = { file },
        ))
        firstStore.save(journey("first"))
        val partial = journey("second").copy(walkingSeconds = null, walkingMeters = null,
            walkingLegs = SavedWalkingLegs(SavedWalkingLeg(60.0, 100.0), null))
        firstStore.save(partial)
        assertEquals(SavedMetroJourneyState.Ready(listOf(journey("first"), partial)), firstStore.state.first())
        firstJob.cancelAndJoin()

        val secondJob = Job()
        try {
            val reopened = SavedMetroJourneyStore(PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + secondJob), produceFile = { file },
            ))
            assertEquals(SavedMetroJourneyState.Ready(listOf(journey("first"), partial)), reopened.state.first())
            reopened.remove("first")
            assertEquals(SavedMetroJourneyState.Ready(listOf(partial)), reopened.state.first())
        } finally {
            secondJob.cancelAndJoin()
        }
    }

    @Test fun refusesToOverwriteInvalidStoredData() = runBlocking {
        val job = Job()
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { File(temporaryFolder.root, "invalid.preferences_pb") },
            )
            val key = stringPreferencesKey("journeys_v1")
            val unrelated = stringPreferencesKey("unrelated")
            dataStore.edit { it[key] = "{invalid"; it[unrelated] = "preserved" }
            val store = SavedMetroJourneyStore(dataStore)
            assertEquals(SavedMetroJourneyState.Unavailable, store.state.first())
            assertTrue(runCatching { store.save(journey("new")) }.exceptionOrNull() is IOException)
            assertEquals("{invalid", dataStore.data.first()[key])
            store.clear()
            assertEquals(SavedMetroJourneyState.Ready(emptyList()), store.state.first())
            assertEquals("preserved", dataStore.data.first()[unrelated])
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test fun refusesToEvictRoutesWhenLimitIsReached() = runBlocking {
        val job = Job()
        try {
            val store = SavedMetroJourneyStore(PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { File(temporaryFolder.root, "limit.preferences_pb") },
            ))
            repeat(25) { store.save(journey("route-$it")) }
            assertTrue(runCatching { store.save(journey("overflow")) }.exceptionOrNull() is SavedMetroJourneyLimitException)
            assertEquals(25, (store.state.first() as SavedMetroJourneyState.Ready).journeys.size)
        } finally {
            job.cancelAndJoin()
        }
    }
}
