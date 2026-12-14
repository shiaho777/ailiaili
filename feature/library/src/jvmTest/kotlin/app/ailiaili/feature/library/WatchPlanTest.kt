package app.ailiaili.feature.library

import app.ailiaili.core.data.ResumePlayback
import app.ailiaili.core.data.TimeNote
import app.ailiaili.core.model.VideoItem
import kotlin.random.Random
import kotlin.test.*

class WatchPlanTest {
    private fun video(id: Int, seconds: Int) = VideoItem(bvid = "BV$id", durationSec = seconds)

    @Test
    fun planMaximizesTimeWithoutReorderingOrDuplicating() {
        val random = Random(19)
        repeat(48) {
            val items = List(9) { video(it, random.nextInt(1, 750)) }
            val plan = watchPlan(items, 10, emptySet())
            val optimum = (0 until (1 shl items.size)).maxOf { mask ->
                items.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.sumOf { it.durationSec }.takeIf { it <= 600 } ?: 0
            }
            assertEquals(optimum, plan.sumOf { it.durationSec })
            assertEquals(items.filter { it in plan }, plan)
        }
    }

    @Test
    fun excludesUnknownCompleteLiveAndSkipped() {
        val valid = video(1, 256)
        val candidates = listOf(valid, video(2, 600), video(3, 0), video(4, 600).copy(historyProgressSec = -1),
            video(5, 600).copy(historyProgressSec = 600), video(6, 600).copy(roomId = 123))
        assertEquals(listOf(valid), watchPlan(candidates, 10, setOf("BV2")))
        assertEquals(WatchStage.Started, valid.copy(historyProgressSec = 45).stage())
        assertEquals(WatchStage.New, valid.copy(historyProgressSec = 0).stage())
        assertEquals(WatchStage.Finished, valid.copy(historyProgressSec = -1).stage())
    }

    @Test
    fun notesMatchWordsAcrossDifferentFields() {
        val note = TimeNote(ResumePlayback(video(1, 120).copy(author = "Alice"), "副歌", 0, 84000, 120000), "转调")
        assertTrue(note.matches("alice 副歌 转调 1:24"))
        assertFalse(note.matches("alice 前奏"))
    }
}
