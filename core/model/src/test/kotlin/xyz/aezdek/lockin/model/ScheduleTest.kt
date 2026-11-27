package xyz.aezdek.lockin.model

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import xyz.aezdek.lockin.model.sync.StudyDoc

class ScheduleTest {
    @Test fun planMatchesWebApp() {
        assertEquals("2026-11-28-0", BLOCKS.first().id)
        assertEquals(LocalDate.of(2026, 12, 16), LAST_DAY)
        assertEquals(19, Schedule.totalDays)
        assertEquals(55, BLOCKS.size)
    }

    @Test fun locatesCurrentAndNext() {
        val p = Schedule.locate(LocalDateTime.of(2026, 11, 28, 10, 30))
        assertEquals("2026-11-28-0", p.current?.id)
        assertEquals("2026-11-28-1", p.next?.id)
        val gap = Schedule.locate(LocalDateTime.of(2026, 11, 28, 12, 30))
        assertNull(gap.current)
        assertEquals("2026-11-28-1", gap.focus?.id)
        assertNull(Schedule.locate(LocalDateTime.of(2026, 12, 17, 9, 0)).focus)
    }

    @Test fun missedSkipsExamsRestAndTicked() {
        val now = LocalDateTime.of(2026, 12, 6, 23, 0)
        var doc = StudyDoc(deviceId = "d")
        doc = Mutations.toggleBlock(doc, BLOCKS.first(), 1)
        val missed = Schedule.missed(now, StudyState(doc))
        assert(missed.none { it.subject == Subject.EXAM || it.subject == Subject.REST || it.id == BLOCKS.first().id })
        assertEquals("2026-11-28-1", missed.first().id)
    }

    @Test fun durationRoundsUpLikeWeb() {
        assertEquals("1 h 30 min", Format.duration(Duration.ofMinutes(89).plusSeconds(1)))
        assertEquals("2 h", Format.duration(Duration.ofHours(2)))
        assertEquals("0 min", Format.duration(Duration.ofMinutes(-3)))
    }

    @Test fun csTrackerCarriesOverOldTicks() {
        val state = StudyState(StudyDoc())
        assertEquals(12, CS_CHAPTERS.size)
        assertEquals(82, CS_CHAPTERS.sumOf { it.subtopics.size })
        val ch3 = CS_CHAPTERS.first { it.number == 3 }
        assertEquals(Concepts.NONE, state.concepts(ch3.subtopics[1]))
        assertEquals(8, state.clearCount(ch3))
        val ch4 = CS_CHAPTERS.first { it.number == 4 }
        assertEquals(Concepts.REVISING, state.concepts(ch4.subtopics[6]))
    }
}
