package com.poxiao.app.zhijing

import com.poxiao.app.zhijing.domain.plan.PlanDragAction
import com.poxiao.app.zhijing.domain.plan.PlanDragEvent
import com.poxiao.app.zhijing.domain.plan.PlanDragReducer
import com.poxiao.app.zhijing.domain.plan.PlanDragSnapshot
import com.poxiao.app.zhijing.domain.plan.PlanDragState
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanDragReducerTest {

    private val day1: LocalDate = LocalDate.of(2026, 3, 9)
    private val day2: LocalDate = day1.plusDays(1)
    private val reducer = PlanDragReducer()

    private fun item(
        source: String,
        day: LocalDate = day1,
        startMinute: Int = 480,
        minutes: Int = 60,
        locked: Boolean = false,
    ): PlanItemV2 = PlanItemV2.create(
        targetId = "t1",
        sourceId = source,
        planDate = day,
        startMinute = startMinute,
        minutes = minutes,
        locked = locked,
        sourceType = PlanSourceType.AUTO,
    )

    @Test
    fun `drag to overloaded day requires explicit confirmation`() {
        val moving = item("c1")
        val occupying = item("c2", day = day2, startMinute = 480, minutes = 30)
        val snapshot = PlanDragSnapshot(
            items = mapOf(moving.id to moving, occupying.id to occupying),
            capacityByDate = mapOf(day1 to 60, day2 to 60),
            nowMillis = 1_000L,
        )

        val preview = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.MoveToDay(moving.id, day2),
            snapshot = snapshot,
        )
        val overloaded = preview.state as PlanDragState.Overloaded
        assertEquals(30, overloaded.overflowMinutes)
        assertEquals(day1, preview.snapshot.items.getValue(moving.id).planDate)
        assertTrue(preview.events.single() is PlanDragEvent.OverloadDetected)

        val confirmed = reducer.reduce(
            state = overloaded,
            action = PlanDragAction.ConfirmOverload,
            snapshot = preview.snapshot,
        )
        assertTrue(confirmed.state is PlanDragState.Idle)
        assertEquals(day2, confirmed.snapshot.items.getValue(moving.id).planDate)
        val override = confirmed.snapshot.overrides.single()
        assertEquals(1L, override.sequence)
        assertNull(override.undoneAt)
        assertTrue(confirmed.events.single() is PlanDragEvent.ItemMoved)
    }

    @Test
    fun `confirmed move can be undone and override is marked`() {
        val moving = item("c1")
        val snapshot = PlanDragSnapshot(
            items = mapOf(moving.id to moving),
            capacityByDate = mapOf(day1 to 120, day2 to 120),
            nowMillis = 2_000L,
        )

        val preview = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.MoveToDay(moving.id, day2),
            snapshot = snapshot,
        )
        assertTrue(preview.state is PlanDragState.DropConfirm)

        val moved = reducer.reduce(
            state = preview.state,
            action = PlanDragAction.ConfirmDrop,
            snapshot = preview.snapshot,
        )
        assertEquals(day2, moved.snapshot.items.getValue(moving.id).planDate)

        val undone = reducer.reduce(
            state = moved.state,
            action = PlanDragAction.Undo,
            snapshot = moved.snapshot,
        )
        assertTrue(undone.state is PlanDragState.Idle)
        assertEquals(day1, undone.snapshot.items.getValue(moving.id).planDate)
        assertEquals(2_000L, undone.snapshot.overrides.single().undoneAt ?: -1L)
        assertTrue(undone.events.single() is PlanDragEvent.MoveUndone)
    }

    @Test
    fun `locked item cannot be moved`() {
        val locked = item("locked", locked = true)
        val snapshot = PlanDragSnapshot(
            items = mapOf(locked.id to locked),
            capacityByDate = mapOf(day1 to 60, day2 to 120),
        )

        val result = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.MoveToDay(locked.id, day2),
            snapshot = snapshot,
        )
        assertTrue(result.state is PlanDragState.Idle)
        assertTrue(result.events.single() is PlanDragEvent.Rejected)
        assertEquals(day1, result.snapshot.items.getValue(locked.id).planDate)
        assertTrue(result.snapshot.items.getValue(locked.id).locked)
    }

    @Test
    fun `lock action sets locked flag and idles`() {
        val unlocked = item("c1")
        val snapshot = PlanDragSnapshot(items = mapOf(unlocked.id to unlocked))

        val result = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.Lock(unlocked.id),
            snapshot = snapshot,
        )
        assertTrue(result.state is PlanDragState.Idle)
        assertTrue(result.snapshot.items.getValue(unlocked.id).locked)
        assertTrue(result.events.single() is PlanDragEvent.ItemLocked)
    }

    @Test
    fun `drag start and hover transition through dragging and hover states`() {
        val moving = item("c1")
        val snapshot = PlanDragSnapshot(items = mapOf(moving.id to moving))

        val dragging = reducer.reduce(
            state = PlanDragState.Idle,
            action = PlanDragAction.StartDrag(moving.id),
            snapshot = snapshot,
        )
        assertTrue(dragging.state is PlanDragState.Dragging)

        val hovering = reducer.reduce(
            state = dragging.state,
            action = PlanDragAction.Hover(day2, 600),
            snapshot = dragging.snapshot,
        )
        val hoverState = hovering.state as PlanDragState.Hover
        assertEquals(day2, hoverState.targetDate)
        assertEquals(600, hoverState.targetStartMinute ?: -1)
        assertTrue(hovering.events.single() is PlanDragEvent.HoverChanged)
    }
}
