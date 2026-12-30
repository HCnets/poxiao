package com.poxiao.app.schedule

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicAdapterTest {

    @Test
    fun `registry exposes undergraduate and manual adapters`() {
        val ids = AcademicAdapterRegistry.all().map { it.id }
        assertTrue("undergraduate" in ids)
        assertTrue("manual" in ids)
    }

    @Test
    fun `registry switches adapter and rejects unknown id`() {
        val original = AcademicAdapterRegistry.currentId()
        try {
            assertFalse(AcademicAdapterRegistry.select("missing"))
            assertTrue(AcademicAdapterRegistry.select("manual"))
            assertEquals("manual", AcademicAdapterRegistry.currentId())
            assertEquals("manual", AcademicAdapterRegistry.current().id)
        } finally {
            AcademicAdapterRegistry.select(original)
        }
    }

    @Test
    fun `manual adapter returns imported schedule and day courses`() = runBlocking {
        val adapter = ManualAcademicAdapter()
        val session = adapter.login("", "")
        val terms = adapter.fetchTerms(session)
        val weeks = adapter.fetchWeeks(session, terms.first())
        val schedule = adapter.fetchWeekSchedule(session, terms.first(), weeks.first())

        assertEquals(AcademicSchedulePreview.schedule.term, terms.first())
        assertEquals(AcademicSchedulePreview.schedule.courses, schedule.courses)
        assertTrue(adapter.capabilities.manualImport)
        assertEquals(
            AcademicSchedulePreview.schedule.courses.filter { it.dayOfWeek == 1 },
            adapter.fetchDaySchedule(session, "2026-03-09"),
        )
    }
}
