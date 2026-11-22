package com.poxiao.app.zhijing.integration

import com.poxiao.app.zhijing.domain.model.CardEvidence
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamCoverage
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportBridgeTest {

    private val today = LocalDate.of(2026, 11, 21)

    @Test
    fun `daily plan section reports totals and completion`() {
        val section = ReportBridge.buildPlanSection(plan())

        assertEquals(ReportBridge.PLAN_HEADING, section.heading)
        assertTrue(section.lines.any { it.contains("2 项 · 13 分钟") })
        assertTrue(section.lines.any { it.contains("完成") && it.contains("1/2") })
        assertTrue(section.lines.any { it.contains("到期复习：R=60%") })
        assertTrue(section.lines.any { it.contains("预留缓冲") && it.contains("2 分钟") })
    }

    @Test
    fun `evidence section reports mastery coverage and weak cards`() {
        val section = ReportBridge.buildEvidenceSection(evidence())

        assertEquals(ReportBridge.EVIDENCE_HEADING, section.heading)
        assertTrue(section.lines.any { it.contains("平均掌握度") && it.contains("65%") })
        assertTrue(section.lines.any { it.contains("真题覆盖") && it.contains("2/4") && it.contains("50%") })
        assertTrue(section.lines.any { it.contains("连续学习") && it.contains("3 天") })
        assertTrue(section.lines.any { it.contains("导数") && it.contains("40%") })
    }

    @Test
    fun `section lines render markdown headings for both sources`() {
        val lines = ReportBridge.buildSectionLines(plan(), evidence())
        val markdown = ReportBridge.buildMarkdown(plan(), evidence())

        assertTrue(lines.contains("## ${ReportBridge.PLAN_HEADING}"))
        assertTrue(lines.contains("## ${ReportBridge.EVIDENCE_HEADING}"))
        assertTrue(markdown.contains("## ${ReportBridge.PLAN_HEADING}"))
        assertTrue(markdown.contains("## ${ReportBridge.EVIDENCE_HEADING}"))
    }

    @Test
    fun `missing data produces no sections`() {
        assertTrue(ReportBridge.buildSections(null, null).isEmpty())
        assertTrue(ReportBridge.buildSectionLines(null, null).isEmpty())
        assertEquals("", ReportBridge.buildMarkdown(null, null))
    }

    @Test
    fun `daily report carries three things completion mastery and coverage`() {
        val report = ReportBridge.buildDailyReport(plan(), evidence(), today)

        assertEquals(today, report.date)
        assertEquals("微积分期末", report.targetTitle)
        assertEquals(7L, report.countdownDays)
        assertEquals(1, report.threeThings.size)
        assertTrue(report.threeThings.single().contains("到期复习"))
        assertEquals(1, report.todayDone)
        assertEquals(2, report.todayTotal)
        assertEquals("1/2（50%）", report.completionText)
        assertEquals("65%", report.masteryText)
        assertEquals("50%（2/4）", report.coverageText)
        assertEquals(3, report.streakDays)
        assertFalse(report.isEmpty)
    }

    @Test
    fun `daily text export contains required report sections`() {
        val text = ReportBridge.dailyToText(ReportBridge.buildDailyReport(plan(), evidence(), today))

        assertTrue(text.contains("# ${ReportBridge.DAILY_REPORT_HEADING} · 2026-11-21"))
        assertTrue(text.contains("## 今日三件事"))
        assertTrue(text.contains("## 学习数据"))
        assertTrue(text.contains("完成率：1/2（50%）"))
        assertTrue(text.contains("平均掌握度：65%"))
        assertTrue(text.contains("真题覆盖：50%（2/4）"))
        assertTrue(text.contains("连续学习：3 天"))
        assertTrue(text.contains("距微积分期末还有 7 天"))
    }

    @Test
    fun `daily json export is compact valid json with required keys`() {
        val json = ReportBridge.dailyToJson(
            ReportBridge.buildDailyReport(plan(), evidence(), today),
        )

        assertTrue(json.startsWith("{\"date\":\"2026-11-21\""))
        assertTrue(json.endsWith("}"))
        assertTrue(json.contains("\"todayDone\":1"))
        assertTrue(json.contains("\"todayTotal\":2"))
        assertTrue(json.contains("\"completionRate\":0.5"))
        assertTrue(json.contains("\"mastery\":0.65"))
        assertTrue(json.contains("\"coverage\":0.5"))
        assertTrue(json.contains("\"coveredPoints\":2"))
        assertTrue(json.contains("\"totalPoints\":4"))
        assertTrue(json.contains("\"countdownDays\":7"))
        assertTrue(json.contains("\"threeThings\":[\"复习 8 分钟"))
    }

    @Test
    fun `json export escapes quotes and newlines`() {
        val report = ReportBridge.buildDailyReport(plan(), evidence(), today)
            .copy(threeThings = listOf("第一行\n第二行 \"引号\"", "反斜杠\\结尾"))

        val json = ReportBridge.dailyToJson(report)

        assertTrue(json.contains("第一行\\n第二行 \\\"引号\\\""))
        assertTrue(json.contains("反斜杠\\\\结尾"))
    }

    @Test
    fun `empty daily report exports honest empty state`() {
        val report = ReportBridge.buildDailyReport(null, null, today)

        assertTrue(report.isEmpty)
        assertEquals("暂无（0/0）", report.completionText)
        assertEquals("暂无", report.masteryText)
        assertEquals("暂无", report.coverageText)
        assertEquals("还没有考试目标", report.countdownText)
        assertTrue(ReportBridge.dailyToText(report).contains("今天没有日课安排"))
        val json = ReportBridge.dailyToJson(report)
        assertTrue(json.contains("\"mastery\":null"))
        assertTrue(json.contains("\"coverage\":null"))
        assertTrue(json.contains("\"targetTitle\":null"))
        assertTrue(json.contains("\"countdownDays\":null"))
    }

    @Test
    fun `weekly report aggregates done mastery and coverage`() {
        val first = ReportBridge.buildDailyReport(plan(), evidence(), today)
        val second = ReportBridge.buildDailyReport(null, null, today.plusDays(1))
        val weekly = ReportBridge.buildWeeklyReport(listOf(second, first))

        assertEquals(today, weekly.startDate)
        assertEquals(today.plusDays(1), weekly.endDate)
        assertEquals(1, weekly.totalDone)
        assertEquals(2, weekly.totalPlanned)
        assertEquals(0.5, weekly.completionRate, 0.0001)
        assertEquals(0.65, weekly.averageMastery!!, 0.0001)
        assertEquals(0.5, weekly.coverage!!, 0.0001)
        assertEquals(1, weekly.activeDays)

        val text = ReportBridge.weeklyToText(weekly)
        assertTrue(text.contains("# ${ReportBridge.WEEKLY_REPORT_HEADING} · 2026-11-21 → 2026-11-22"))
        assertTrue(text.contains("## 周汇总"))
        assertTrue(text.contains("## 每日明细"))
        assertTrue(text.contains("完成率：1/2（50%）"))
        assertTrue(text.contains("平均掌握度：65%"))
        val json = ReportBridge.weeklyToJson(weekly)
        assertTrue(json.contains("\"totalDone\":1"))
        assertTrue(json.contains("\"totalPlanned\":2"))
        assertTrue(json.contains("\"averageMastery\":0.65"))
        assertTrue(json.contains("\"days\":[{"))
    }

    @Test
    fun `empty weekly report stays exportable`() {
        val weekly = ReportBridge.buildWeeklyReport(emptyList())

        assertTrue(weekly.isEmpty)
        assertNull(weekly.startDate)
        assertEquals(0, weekly.activeDays)
        assertTrue(ReportBridge.weeklyToText(weekly).contains("本周还没有日课数据"))
        assertTrue(ReportBridge.weeklyToJson(weekly).contains("\"startDate\":null"))
    }

    private fun plan(): DailyPlan = DailyPlan(
        date = today,
        items = listOf(
            PlanItem(
                id = "p1",
                planDate = today,
                cardId = "c1",
                questionId = null,
                kind = PlanItemKind.REVIEW,
                minutes = 8,
                priority = 2.0,
                reason = "到期复习：R=60%",
                status = PlanItemStatus.PENDING,
            ),
            PlanItem(
                id = "p2",
                planDate = today,
                cardId = "c2",
                questionId = null,
                kind = PlanItemKind.PRACTICE,
                minutes = 5,
                priority = 1.0,
                reason = "新卡：先建立第一遍记忆",
                status = PlanItemStatus.DONE,
            ),
        ),
        totalMinutes = 13,
        overloaded = false,
        bufferMinutes = 2,
        newMinutes = 5,
        reviewMinutes = 8,
        practiceMinutes = 0,
    )

    private fun evidence(): ZhijingService.EvidenceResult = ZhijingService.EvidenceResult(
        target = ExamTarget(
            id = "exam_1",
            title = "微积分期末",
            courseName = "微积分",
            examDate = LocalDate.of(2026, 11, 28),
            dailyMinutes = 20,
        ),
        cards = listOf(
            CardEvidence(cardId = "c1", title = "导数", mastery = 0.4, reps = 2, lapses = 1, nextDueAt = null),
            CardEvidence(cardId = "c2", title = "极限", mastery = 0.9, reps = 3, lapses = 0, nextDueAt = null),
        ),
        coverage = ExamCoverage(
            examTargetId = "exam_1",
            totalPoints = 4,
            coveredPoints = 2,
            coverage = 0.5,
            weakPoints = emptyList(),
        ),
        averageMastery = 0.65,
        todayDone = 1,
        todayTotal = 2,
        streakDays = 3,
    )
}
