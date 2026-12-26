package app.swifttv.player

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RouteSelectionTest {
    private val routes = (1..3).map {
        Entry("cctv-5", "CCTV-5", "央视", "https://example.org/$it.m3u8")
    }
    private val channel = CatalogState(entries = routes).channels().single()

    @Test fun wrapsInBothDirectionsUsingThePlayingUrlAndInspectorOrder() {
        for (i in routes.indices) {
            assertEquals(routes[(i + 1) % 3], RouteSelection.step(routes, routes[i].url, true))
            assertEquals(routes[(i + 2) % 3], RouteSelection.step(routes, routes[i].url, false))
        }
        assertEquals("IPv4 线路 2/3", RouteSelection.label(routes, routes[1]))
        assertEquals("IPv4 线路 1/3", RouteSelection.label(routes, routes[0]))
    }

    @Test fun singleOrEmptyChannelNeverRetunesAndMissingUrlStartsAtEitherEnd() {
        assertNull(RouteSelection.step(emptyList(), null, false))
        assertNull(RouteSelection.step(routes.take(1), routes.first().url, true))
        assertEquals(routes.first(), RouteSelection.step(routes, null, true))
        assertEquals(routes.last(), RouteSelection.step(routes, "old", false))
    }

    @Test fun preferenceSurvivesRestartAndReorderingAndStaysInsideItsGroup() {
        val state = CatalogState(entries = routes, preferredSourceIds = mapOf(channel.id to sourceId(routes.last().url)))
        val restored = CatalogStore.decode(CatalogStore.encode(state))
        val reordered = channel.copy(sources = routes.reversed())
        assertEquals(routes.last(), RouteSelection.remembered(reordered, restored, 0L))
        val sports = CatalogState(routes.map { it.copy(group = "体育") }).channels().single()
        assertNull(RouteSelection.remembered(sports, restored, 0L))
        val old = JSONObject(CatalogStore.encode(state)).apply { remove("preferredSourceIds") }
        assertTrue(CatalogStore.decode(old.toString()).preferredSourceIds.isEmpty())
    }

    @Test fun missingOrCoolingPreferenceLeavesAutomaticSelectionAvailable() {
        val id = sourceId(routes[1].url)
        val state = CatalogState(entries = routes, preferredSourceIds = mapOf(channel.id to id),
            stats = mapOf(id to SourceStat(cooldownUntil = 100)))
        assertNull(RouteSelection.remembered(channel, state, 99))
        assertNull(RouteSelection.remembered(channel.copy(sources = listOf(routes[0])), state, 100))
        assertEquals(routes[1], RouteSelection.remembered(channel, state, 100))
        val ranked = SourceRoutes.rank(routes, state.stats, 100, RoutingMode.AUTO,
            RouteSelection.remembered(channel, state, 100))
        assertEquals(routes[1], ranked.first())
        assertEquals(routes.toSet(), ranked.toSet())
    }
}
