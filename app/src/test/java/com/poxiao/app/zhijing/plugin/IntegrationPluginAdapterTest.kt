package com.poxiao.app.zhijing.plugin

import com.poxiao.app.zhijing.domain.model.CardEvidence
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamCoverage
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.plugin.adapters.IntegrationPluginAdapter
import com.poxiao.app.zhijing.plugin.api.EvidenceSnapshot
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrationPluginAdapterTest {

    private val today = LocalDate.of(2026, 11, 21)
    private val target = ExamTarget(
        id = "target-1",
        title = "数据结构期末",
        courseName = "数据结构",
        examDate = today.plusDays(7),
        dailyMinutes = 60,
    )
    private val item = PlanItem(
        id = "plan-1",
        planDate = today,
        cardId = "card-1",
        questionId = "q-1",
        kind = PlanItemKind.REVIEW,
        minutes = 20,
        priority = 2.0,
        reason = "复习栈",
        status = PlanItemStatus.PENDING,
    )
    private val plan = DailyPlan(
        date = today,
        items = listOf(item),
        totalMinutes = 20,
        overloaded = false,
        summary = "今日 1 项",
    )
    private val evidence = EvidenceSnapshot(
        target = target,
        cards = listOf(
            CardEvidence(
                cardId = "card-1",
                title = "栈",
                mastery = 0.65,
                reps = 2,
                lapses = 0,
                nextDueAt = null,
            ),
        ),
        coverage = ExamCoverage(
            examTargetId = target.id,
            totalPoints = 2,
            coveredPoints = 1,
            coverage = 0.5,
            weakPoints = emptyList(),
        ),
        averageMastery = 0.65,
        todayDone = 1,
        todayTotal = 2,
        streakDays = 3,
    )

    @Test
    fun `home summary and report markdown reuse existing bridges`() {
        val adapter = IntegrationPluginAdapter()

        val summary = adapter.homeSummary(evidence, today)
        assertEquals(
            "距数据结构期末还有 7 天 · 今日完成 1/2 · 平均掌握 65% · 真题覆盖 50% · 连续 3 天",
            summary,
        )

        val markdown = adapter.reportMarkdown(plan, evidence)
        assertTrue(markdown.contains("## 今日学习"))
        assertTrue(markdown.contains("## 知径证据"))
        assertTrue(markdown.contains("数据结构期末"))
        assertEquals(listOf("复习 20 分钟 · 复习栈"), adapter.todayThreeThings(plan))
    }

    @Test
    fun `todo draft and focus launch map plan item`() {
        val adapter = IntegrationPluginAdapter()

        val draft = adapter.todoDraft(item, today)
        assertEquals("zhijing-plan-1", draft.id)
        assertEquals("复习栈", draft.title)
        assertEquals("今日学习", draft.listName)
        assertTrue(draft.tags.contains("知径"))

        val focus = adapter.focusLaunch(item, boundTaskTitle = "复习栈", autoStart = false)
        assertEquals(20 * 60, focus.presetSeconds)
        assertEquals("复习栈", focus.boundTask)
        assertEquals(item.id, focus.sourceItemId)
        assertEquals(today, focus.sourcePlanDate)
    }

    @Test
    fun `exam weight sync forwards course name`() = runBlocking {
        val calls = mutableListOf<String?>()
        val adapter = IntegrationPluginAdapter(
            examWeightSync = { courseName ->
                calls += courseName
                if (courseName == null) 2 else 5
            },
        )

        assertEquals(5, adapter.syncExamWeights("数据结构").getOrThrow())
        assertEquals(2, adapter.syncExamWeights("  ").getOrThrow())
        assertEquals(listOf("数据结构", null), calls)
    }
}
