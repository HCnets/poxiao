package com.poxiao.app.zhijing.integration

import com.poxiao.app.todo.TodoPriority
import com.poxiao.app.todo.TodoQuadrant
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoFocusBridgeTest {

    private val today = LocalDate.of(2026, 11, 21)

    @Test
    fun `plan item maps to todo task fields`() {
        val task = planItem(priority = 2.2).toTodoDraft(today)

        assertEquals("zhijing-dp-2026-11-21-review-c1", task.id)
        assertEquals("到期复习：R=60%", task.title)
        assertEquals("今天", task.dueText)
        assertEquals(listOf("知径", "复习"), task.tags)
        assertEquals("今日学习", task.listName)
        assertEquals(TodoPriority.High, task.priority)
        assertEquals(TodoQuadrant.ImportantUrgent, task.quadrant)
        assertEquals(1, task.focusGoal)
        assertFalse(task.done)
        assertTrue(task.note.contains("8 分钟"))
    }

    @Test
    fun `lower priority maps to lower quadrant and medium priority`() {
        val task = planItem(priority = 1.2).toTodoDraft(today)

        assertEquals(TodoPriority.Medium, task.priority)
        assertEquals(TodoQuadrant.ImportantNotUrgent, task.quadrant)
    }

    @Test
    fun `blank reason falls back to kind and minutes and done state is preserved`() {
        val task = planItem(
            priority = 0.4,
            reason = "   ",
            status = PlanItemStatus.DONE,
        ).toTodoDraft(today)

        assertEquals("复习 · 8 分钟", task.title)
        assertEquals(TodoPriority.Low, task.priority)
        assertEquals(TodoQuadrant.Neither, task.quadrant)
        assertTrue(task.done)
    }

    @Test
    fun `plan item maps to pomodoro launch params`() {
        val params = planItemToFocusSession(planItem(priority = 2.2))

        assertEquals("8 分钟", params.presetTitle)
        assertEquals(8 * 60, params.presetSeconds)
        assertEquals(8 * 60, params.leftSeconds)
        assertTrue(params.running)
        assertEquals("到期复习：R=60%", params.boundTask)
        assertEquals("dp-2026-11-21-review-c1", params.sourceItemId)
        assertEquals(today, params.sourcePlanDate)
    }

    @Test
    fun `mergeTodoDraft replaces same id instead of duplicating`() {
        val draft = planItem(priority = 2.2).toTodoDraft(today)
        val merged = mergeTodoDraft(listOf(draft), draft.copy(title = "更新后的标题"))

        assertEquals(1, merged.size)
        assertEquals("更新后的标题", merged.single().title)
    }

    @Test
    fun `daily sync selects at most three items and stays idempotent`() {
        val plan = DailyPlan(
            date = today,
            items = listOf(
                planItem(id = "p1", priority = 2.5),
                planItem(id = "p2", priority = 2.1),
                planItem(id = "p3", priority = 1.8),
                planItem(id = "p4", priority = 1.2),
                planItem(id = "p5", priority = 0.4),
            ),
            totalMinutes = 40,
            overloaded = false,
        )

        val selected = selectDailyFocusItems(plan)
        assertEquals(listOf("p1", "p2", "p3"), selected.map { it.id })
        assertEquals(3, buildDailyTodoDrafts(plan, today).size)

        val first = mergeDailyPlanTodos(emptyList(), plan, today)
        assertEquals(3, first.createdCount)
        assertEquals(0, first.updatedCount)
        assertEquals(3, first.tasks.size)

        val second = mergeDailyPlanTodos(first.tasks, plan, today)
        assertEquals(0, second.createdCount)
        assertEquals(3, second.updatedCount)
        assertEquals(3, second.tasks.map { it.id }.distinct().size)
    }

    @Test
    fun `daily sync preserves user completion and focus progress`() {
        val plan = DailyPlan(
            date = today,
            items = listOf(planItem(id = "p1", priority = 2.5), planItem(id = "p2", priority = 1.0)),
            totalMinutes = 16,
            overloaded = false,
        )
        val first = mergeDailyPlanTodos(emptyList(), plan, today).tasks
        val progressed = first.map { task ->
            if (task.id.endsWith("p1")) task.copy(focusCount = 2, done = true) else task
        }

        val merged = mergeDailyPlanTodos(progressed, plan, today).tasks
        val doneTask = merged.first { it.id.endsWith("p1") }

        assertTrue("user completion must not be reverted", doneTask.done)
        assertEquals(2, doneTask.focusCount)
    }

    @Test
    fun `focus params round trip through pomodoro session`() {
        val item = planItem(priority = 2.2)
        val params = planItemToFocusSession(item)

        val session = params.toPomodoroSession()
        val restored = session.toFocusLaunchParamsOrNull()

        assertEquals(item.id, session.sourceItemId)
        assertEquals(today, session.sourcePlanDate)
        assertEquals(params, restored)
    }

    @Test
    fun `non-daike session has no focus launch params`() {
        val session = planItemToFocusSession(planItem(priority = 2.2))
            .toPomodoroSession()
            .copy(sourceItemId = "")

        assertNull(session.toFocusLaunchParamsOrNull())
    }

    @Test
    fun `completed daike todo writes back plan item status`() = runBlocking {
        val repo = FakeZhijingRepository()
        val todo = planItem(priority = 2.2).toTodoTask(today).copy(done = true)
        val realToday = LocalDate.now()
        repo.plan += planItem(id = "dp-2026-11-21-review-c1", priority = 2.2)
            .copy(planDate = realToday)
        val service = ZhijingService(repo = repo)

        val changed = writeBackTodoCompletion(service, todo).getOrThrow()

        assertTrue(changed)
        assertEquals(PlanItemStatus.DONE, repo.plan.single().status)
    }

    @Test
    fun `incomplete or foreign todo never writes back`() = runBlocking {
        val repo = FakeZhijingRepository()
        val item = planItem(id = "dp-2026-11-21-review-c1", priority = 2.2)
            .copy(planDate = LocalDate.now())
        repo.plan += item
        val service = ZhijingService(repo = repo)

        val incomplete = item.toTodoTask(today).copy(done = false)
        val foreign = item.toTodoTask(today).copy(id = "todo-user-1", done = true)

        assertFalse(writeBackTodoCompletion(service, incomplete).getOrThrow())
        assertFalse(writeBackTodoCompletion(service, foreign).getOrThrow())
        assertEquals(PlanItemStatus.PENDING, repo.plan.single().status)
    }

    @Test
    fun `plan item id can be restored from generated todo id`() {
        assertEquals("dp-1", planItemIdFromTodoId("zhijing-dp-1"))
        assertNull(planItemIdFromTodoId("todo-1"))
        assertNull(planItemIdFromTodoId("zhijing-"))
    }

    private fun planItem(
        id: String = "dp-2026-11-21-review-c1",
        priority: Double,
        reason: String = "到期复习：R=60%",
        status: PlanItemStatus = PlanItemStatus.PENDING,
        minutes: Int = 8,
    ): PlanItem = PlanItem(
        id = id,
        planDate = today,
        cardId = "c1",
        questionId = null,
        kind = PlanItemKind.REVIEW,
        minutes = minutes,
        priority = priority,
        reason = reason,
        status = status,
    )
}
