package app.swifttv.player

import org.junit.Assert.*
import org.junit.Test

class ChannelGroupingTest {
    private val parsed = M3uParser.parse("""
        #EXTM3U
        #EXTINF:-1 tvg-id="CCTV5体育" group-title="体育",CCTV5体育
        https://example.org/five
        #EXTINF:-1 tvg-id="CCTV5+体育赛事" group-title="体育",CCTV5+体育赛事
        https://example.org/plus
        #EXTINF:-1 group-title="央视",CCTV-6
        https://example.org/six
        #EXTINF:-1 group-title="央视",CCTV5+体育赛事
        https://example.org/plus
        #EXTINF:-1 group-title="央视",CCTV5体育
        https://example.org/five
        #EXTINF:-1 group-title="央视",CCTV-5
        https://example.org/five
        #EXTINF:-1 group-title="央视",CCTV5
        https://example.org/backup
    """.trimIndent())

    @Test fun sameUrlsStayInEachGroupWithIndependentRoutesAndSharedStationIds() {
        val rows = CatalogState(parsed.entries).channels()
        assertEquals(6, parsed.entries.size)
        assertEquals(5, parsed.channelCount(false))
        assertEquals(5, rows.map { it.id }.distinct().size)
        assertEquals(listOf("体育", "体育", "央视", "央视", "央视"), rows.map { it.group })
        assertEquals(listOf("cctv-5", "cctv-5+", "cctv-5", "cctv-5+", "cctv-6"), rows.map { it.stationId })
        assertEquals(listOf(1, 1, 2, 1, 1), rows.map { it.sources.size })
        assertEquals(rows.first(), ChannelNumberPad.resolve("5", rows).matchedChannel)
        assertEquals(rows[2], CatalogSelection.chooseStart(rows, rows[2].id, emptyMap()))
        val selection = SidebarSelection("央视")
        selection.update(rows, emptySet())
        assertEquals(rows.drop(2), selection.shown)
    }

    @Test fun mergeSwitchIsReversibleAcrossRestartsAndKeepsFavorites() {
        val split = CatalogState(parsed.entries)
        val cctv = split.channels()[2]
        val merged = split.toggleFavorite(cctv.id).copy(mergeAcrossGroups = true)
        val restored = CatalogStore.decode(CatalogStore.encode(merged))
        assertEquals(merged, restored)
        assertEquals(3, parsed.channelCount(true))
        assertEquals(3, restored.channels().size)
        val five = restored.channels().first()
        assertEquals("体育", five.group)
        assertEquals(2, five.sources.size)
        assertEquals(setOf("cctv-5"), restored.visibleFavorites)
        assertTrue(restored.toggleFavorite(five.id).favorites.isEmpty())
        val again = restored.copy(mergeAcrossGroups = false)
        assertEquals(setOf(cctv.id), again.visibleFavorites)
        assertEquals(split.channels(), again.channels())
    }

    @Test fun txtAndJsonRetainDuplicateUrlsAcrossGroupsWithPunctuation() {
        val txt = M3uParser.parseTxt("""
            A:1,#genre#
            CCTV5,https://example.org/a
            B,#genre#
            CCTV5,https://example.org/a
        """.trimIndent())
        val json = M3uParser.parseJson("""[{"group":"A:1","name":"CCTV5","urls":["https://example.org/a"]},
            {"group":"B","name":"CCTV5","urls":["https://example.org/a"]}]""")
        for (list in listOf(txt, json)) {
            assertEquals(2, list.channelCount(false))
            assertEquals(1, list.channelCount(true))
            assertEquals(listOf("cctv-5", "cctv-5"), CatalogState(list.entries).channels().map { it.stationId })
        }
    }
}
