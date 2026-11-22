package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.plan.BusyBlock
import com.poxiao.app.zhijing.domain.plan.CourseSlot
import com.poxiao.app.zhijing.domain.plan.PeriodTable
import com.poxiao.app.zhijing.domain.plan.TermCalendar
import com.poxiao.app.zhijing.plugin.adapters.ClassPluginAdapter
import com.poxiao.app.zhijing.plugin.api.ClassSchedule
import com.poxiao.app.zhijing.plugin.api.ClassScheduleSource
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassPluginAdapterTest {

    private val today = LocalDate.of(2026, 11, 23)

    @Test
    fun `schedule and courses map from source`() = runBlocking {
        val calendar = TermCalendar(firstDayOfTerm = today, totalWeeks = 16)
        val slots = listOf(
            CourseSlot.weekly(
                id = "c1",
                courseName = "高等数学 A",
                dayOfWeek = 1,
                startPeriod = 1,
                endPeriod = 2,
                startWeek = 1,
                endWeek = 16,
                classroom = "T2301",
                teacher = "王老师",
            ),
            CourseSlot.weekly(
                id = "c2",
                courseName = "大学物理",
                dayOfWeek = 2,
                startPeriod = 3,
                endPeriod = 4,
                startWeek = 1,
                endWeek = 16,
                classroom = "G1102",
                teacher = "李老师",
            ),
        )
        val schedule = ClassSchedule(
            slots = slots,
            busyBlocks = listOf(BusyBlock(today, 8 * 60 + 30, 10 * 60 + 15, label = "高等数学 A")),
            calendar = calendar,
            periodTable = PeriodTable.Default,
            dates = listOf(today),
        )
        val adapter = ClassPluginAdapter(
            source = object : ClassScheduleSource {
                override suspend fun load(totalWeeksHint: Int?): ClassSchedule = schedule
            },
        )

        val loaded = adapter.schedule()

        assertTrue(loaded.isAvailable)
        assertEquals(listOf("大学物理", "高等数学 A"), loaded.courseNames)
        assertEquals(1, loaded.busyBlocksOn(today).size)

        val courses = adapter.courses()
        assertEquals(listOf("大学物理", "高等数学 A"), courses.map { it.name })
        assertEquals("T2301", courses.first { it.name == "高等数学 A" }.classroom)
    }

    @Test
    fun `source failure degrades to fallback snapshot`() = runBlocking {
        val adapter = ClassPluginAdapter(
            source = object : ClassScheduleSource {
                override suspend fun load(totalWeeksHint: Int?): ClassSchedule {
                    throw IllegalStateException("no cache")
                }
            },
        )

        val loaded = adapter.schedule()

        assertTrue(!loaded.isAvailable)
        assertEquals("no cache", loaded.fallbackReason)
        assertTrue(loaded.slots.isEmpty())
    }
}
