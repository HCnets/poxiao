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

class HomeBridgeTest {

    private val today = LocalDate.of(2026, 11, 21)

    @Test
    fun `three things picks top pending items by priority then minutes`() {
        val plan = plan(
            item(id = "p1", priority = 0.5, minutes = 10),
            item(id = "p2", priority = 2.5, minutes = 5),
            item(id = "p3", priority = 1.2, minutes = 9),
            item(id = "p4", priority = 1.9, minutes = 7),
            item(id = "p5", priority = 2.5, minutes = 10),
        )

        val things = HomeBridge.buildTodayThreeThings(plan)

        assertEquals(3, things.size)
        assertTrue(things[0].startsWith("复习 10 分钟"))
        assertTrue(things[1].startsWith("复习 5 分钟"))
        assertTrue(things[2].startsWith("复习 7 分钟"))
    }

    @Test
    fun `three things excludes done items and can be empty`() {
        val donePlan = plan(
            item(id = "p1", priority = 2.5, status = PlanItemStatus.DONE),
            item(id = "p2", priority = 1.5, status = PlanItemStatus.SKIPPED),
        )

        assertTrue(HomeBridge.buildTodayThreeThings(donePlan).isEmpty())
        assertTrue(HomeBridge.buildTodayThreeThings(plan()).isEmpty())
    }

    @Test
    fun `home summary combines countdown completion mastery and streak`() {
        val summary = HomeBridge.buildHomeSummary(evidence(), today)

        assertEquals(
            "距微积分期末还有 7 天 · 今日完成 1/2 · 平均掌握 65% · 真题覆盖 50% · 连续 3 天",
            summary,
        )
    }

    @Test
    fun `home summary handles exam day and finished exam`() {
        val onExamDay = HomeBridge.buildHomeSummary(
            evidence().copy(target = target(examDate = LocalDate.of(2026, 11, 21))),
            today,
        )
        val afterExam = HomeBridge.buildHomeSummary(
            evidence().copy(target = target(examDate = LocalDate.of(2026, 11, 19))),
            today,
        )

        assertEquals(
            "微积分期末今天开考 · 今日完成 1/2 · 平均掌握 65% · 真题覆盖 50% · 连续 3 天",
            onExamDay,
        )
        assertEquals(
            "微积分期末已考完 2 天 · 今日完成 1/2 · 平均掌握 65% · 真题覆盖 50% · 连续 3 天",
            afterExam,
        )
    }

    @Test
    fun `summary exposes structured countdown completion mastery coverage and streak`() {
        val summary = HomeBridge.buildSummary(evidence(), today)

        assertFalse(summary.isEmpty)
        assertEquals("微积分期末", summary.examTitle)
        assertEquals(LocalDate.of(2026, 11, 28), summary.examDate)
        assertEquals(7L, summary.countdownDays)
        assertEquals(1, summary.todayDone)
        assertEquals(2, summary.todayTotal)
        assertEquals(0.65, summary.mastery!!, 0.0001)
        assertEquals(2, summary.coveredPoints)
        assertEquals(4, summary.totalPoints)
        assertEquals(0.5, summary.coverage!!, 0.0001)
        assertEquals(3, summary.streakDays)
    }

    @Test
    fun `summary countdown handles exam day and finished exam`() {
        val onExamDay = HomeBridge.buildSummary(
            evidence().copy(target = target(examDate = LocalDate.of(2026, 11, 21))),
            today,
        )
        val afterExam = HomeBridge.buildSummary(
            evidence().copy(target = target(examDate = LocalDate.of(2026, 11, 19))),
            today,
        )

        assertEquals("微积分期末今天开考", onExamDay.countdownText)
        assertEquals(0L, onExamDay.countdownDays)
        assertEquals("微积分期末已考完 2 天", afterExam.countdownText)
        assertEquals((-2L), afterExam.countdownDays)
    }

    @Test
    fun `summary without evidence is a non-crashing empty state`() {
        val summary = HomeBridge.buildSummary(null, today)

        assertTrue(summary.isEmpty)
        assertEquals(HomeBridge.EMPTY_HEADLINE, summary.headline)
        assertEquals("还没有考试目标", summary.countdownText)
        assertNull(summary.examTitle)
        assertNull(summary.countdownDays)
        assertNull(summary.mastery)
        assertNull(summary.coverage)
        assertEquals(0, summary.todayTotal)
        assertEquals(0.0, summary.completionRate, 0.0001)
    }

    @Test
    fun `card spec carries stats and today three things`() {
        val spec = HomeBridge.buildCardSpec(
            evidence = evidence(),
            plan = plan(
                item(id = "p1", priority = 2.5, minutes = 10),
                item(id = "p2", priority = 1.2, minutes = 6),
                item(id = "p3", priority = 0.4, minutes = 5, status = PlanItemStatus.DONE),
            ),
            today = today,
        )

        assertFalse(spec.isEmpty)
        assertEquals("今日学习", spec.title)
        assertEquals("距微积分期末还有 7 天", spec.subtitle)
        assertEquals("zhijing", spec.actionTarget)
        assertEquals("查看今日学习", spec.actionLabel)
        assertEquals(2, spec.threeThings.size)
        assertTrue(spec.stats.any { it.label == "今日完成" && it.value == "1/2" })
        assertTrue(spec.stats.any { it.label == "平均掌握" && it.value == "65%" })
        assertTrue(spec.stats.any { it.label == "真题覆盖" && it.value == "50%" })
        assertTrue(spec.stats.any { it.label == "连续" && it.value == "3" && it.unit == "天" })
    }

    @Test
    fun `card spec without evidence is empty and has no fabricated stats`() {
        val spec = HomeBridge.buildCardSpec(evidence = null, plan = null, today = today)

        assertTrue(spec.isEmpty)
        assertEquals("去建立学习计划", spec.actionLabel)
        assertTrue(spec.stats.isEmpty())
        assertTrue(spec.threeThings.isEmpty())
    }

    @Test
    fun `coverage and streak are hidden when absent`() {
        val noCoverage = evidence().copy(
            coverage = ExamCoverage(
                examTargetId = "exam_1",
                totalPoints = 0,
                coveredPoints = 0,
                coverage = 0.0,
                weakPoints = emptyList(),
            ),
            streakDays = 0,
        )

        val summary = HomeBridge.buildSummary(noCoverage, today)
        val spec = HomeBridge.buildCardSpec(noCoverage, today = today)

        assertNull(summary.coverage)
        assertFalse(summary.headline.contains("真题覆盖"))
        assertFalse(summary.headline.contains("连续"))
        assertTrue(spec.stats.none { it.label == "真题覆盖" })
    }

    private fun plan(vararg items: PlanItem): DailyPlan = DailyPlan(
        date = today,
        items = items.toList(),
        totalMinutes = items.sumOf { it.minutes },
        overloaded = false,
    )

    private fun item(
        id: String,
        priority: Double,
        minutes: Int = 8,
        status: PlanItemStatus = PlanItemStatus.PENDING,
    ): PlanItem = PlanItem(
        id = id,
        planDate = today,
        cardId = "card-$id",
        questionId = null,
        kind = PlanItemKind.REVIEW,
        minutes = minutes,
        priority = priority,
        reason = "到期复习：R=60%",
        status = status,
    )

    private fun target(examDate: LocalDate): ExamTarget = ExamTarget(
        id = "exam_1",
        title = "微积分期末",
        courseName = "微积分",
        examDate = examDate,
        dailyMinutes = 20,
    )

    private fun evidence(): ZhijingService.EvidenceResult = ZhijingService.EvidenceResult(
        target = target(examDate = LocalDate.of(2026, 11, 28)),
        cards = listOf(
            CardEvidence(cardId = "c1", title = "导数", mastery = 0.4, reps = 2, lapses = 1, nextDueAt = null),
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
