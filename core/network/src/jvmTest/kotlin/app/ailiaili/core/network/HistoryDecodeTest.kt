package app.ailiaili.core.network

import app.ailiaili.core.model.historyProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HistoryDecodeTest {
    @Test
    fun watchLaterTracksTheSelectedPartAndItsOwnDuration() {
        val row = JSONObject("""{"bvid":"BV7","cid":2,"progress":24,"duration":360,"add_at":1200,
            "pages":[{"cid":1,"duration":300},{"cid":2,"duration":60}]}""")
        val video = assertNotNull(parseWatchLater(row))
        assertEquals(2L, video.cid)
        assertEquals(60, video.durationSec)
        assertEquals(24, video.historyProgressSec)
        assertEquals(1200L, video.watchLaterAddedAt)
        assertEquals(1L, parseWatchLater(row.put("cid", 0))?.cid)
    }

    private fun parse(fields: String) = assertNotNull(parseVideoHistory(JSONObject("""{"bvid":"BV123","view_at":1700000000$fields}""")))

    @Test
    fun distinguishesMissingZeroAndFinishedProgress() {
        assertNull(parse(""","duration":120""").historyProgress())
        assertNull(parse(""","duration":120,"progress":null""").historyProgress())
        val start = assertNotNull(parse(""","duration":120,"progress":0""").historyProgress())
        val finished = assertNotNull(parse(""","duration":120,"progress":-1""").historyProgress())
        assertEquals(0f, start.fraction)
        assertEquals("已看 0:00 / 2:00", start.label)
        assertEquals(1f, finished.fraction)
        assertEquals("已看完 · 2:00", finished.label)
    }

    @Test
    fun showsElapsedTimeWhenDurationIsMissingAndKeepsTheBarInRange() {
        val partial = assertNotNull(parse(""","duration":120,"progress":"30"""").historyProgress())
        val capped = assertNotNull(parse(""","duration":120,"progress":130""").historyProgress())
        val unknown = assertNotNull(parse(""","progress":30""").historyProgress())
        assertEquals(0.25f, partial.fraction)
        assertEquals(1f, capped.fraction)
        assertEquals("已看 2:00 / 2:00", capped.label)
        assertNull(unknown.fraction)
        assertEquals("已看 0:30", unknown.label)
    }
}
