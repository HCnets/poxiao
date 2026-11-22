package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.spirit.SpiritMetrics
import com.poxiao.app.zhijing.domain.spirit.SpiritMoodPlanner
import com.poxiao.app.zhijing.domain.spirit.SpiritReminderKind
import com.poxiao.app.zhijing.domain.spirit.SpiritReminderPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritMoodReminderTest {

    private val moodPlanner = SpiritMoodPlanner()
    private val reminderPlanner = SpiritReminderPlanner()

    @Test
    fun `fresh spirit is waiting to wake up`() {
        val metrics = SpiritMetrics()
        val mood = moodPlanner.plan(metrics)
        val reminder = reminderPlanner.plan(metrics)

        assertEquals("等待唤醒", mood.label)
        assertTrue(mood.reason.contains("唤醒") || mood.reason.contains("醒"))
        assertEquals(SpiritReminderKind.WAKE_UP, reminder.kind)
        assertTrue(reminder.detail.contains("真实复习"))
    }

    @Test
    fun `due today items produce a gentle due reminder`() {
        val metrics = SpiritMetrics(
            reviewsCompleted = 2,
            correctReviews = 2,
            todayPlanTotal = 4,
            todayPlanDone = 1,
        )
        val mood = moodPlanner.plan(metrics)
        val reminder = reminderPlanner.plan(metrics)

        assertEquals(3, metrics.dueToday)
        assertEquals("等你开工", mood.label)
        assertTrue(mood.reason.contains("3"))
        assertEquals(SpiritReminderKind.DUE_TODAY, reminder.kind)
        assertTrue(reminder.detail.contains("3"))
        assertTrue(reminder.detail.contains("最小"))
    }

    @Test
    fun `incorrect reviews become an overdue review reminder`() {
        val metrics = SpiritMetrics(
            reviewsCompleted = 5,
            correctReviews = 1,
            incorrectReviews = 4,
        )
        val mood = moodPlanner.plan(metrics)
        val reminder = reminderPlanner.plan(metrics)

        assertEquals(20, metrics.accuracyPercent)
        assertEquals("需要复盘", mood.label)
        assertTrue(mood.reason.contains("4"))
        assertEquals(SpiritReminderKind.OVERDUE_REVIEW, reminder.kind)
        assertTrue(reminder.detail.contains("4"))
        assertTrue(reminder.detail.contains("一次一张"))
    }

    @Test
    fun `real streak produces a keep-rhythm reminder`() {
        val metrics = SpiritMetrics(
            reviewsCompleted = 3,
            correctReviews = 3,
            currentStreakDays = 5,
            bestStreakDays = 5,
        )
        val mood = moodPlanner.plan(metrics)
        val reminder = reminderPlanner.plan(metrics)

        assertEquals("成长很快", mood.label)
        assertEquals(SpiritReminderKind.KEEP_STREAK, reminder.kind)
        assertTrue(reminder.detail.contains("5"))
        assertTrue(reminder.detail.contains("连续"))
    }

    @Test
    fun `completed today plan becomes celebration copy`() {
        val metrics = SpiritMetrics(
            reviewsCompleted = 2,
            correctReviews = 2,
            todayPlanTotal = 3,
            todayPlanDone = 3,
        )
        val mood = moodPlanner.plan(metrics)
        val reminder = reminderPlanner.plan(metrics)

        assertEquals("今日圆满", mood.label)
        assertEquals(SpiritReminderKind.PLAN_DONE, reminder.kind)
        assertTrue(reminder.detail.contains("完成"))
    }

    @Test
    fun `mood and reminder copy never promise xp or check-in rewards`() {
        val scenarios = listOf(
            SpiritMetrics(),
            SpiritMetrics(reviewsCompleted = 1, correctReviews = 1),
            SpiritMetrics(
                reviewsCompleted = 5,
                correctReviews = 1,
                incorrectReviews = 4,
            ),
            SpiritMetrics(
                reviewsCompleted = 3,
                correctReviews = 3,
                todayPlanTotal = 4,
                todayPlanDone = 1,
            ),
            SpiritMetrics(
                reviewsCompleted = 3,
                correctReviews = 3,
                currentStreakDays = 9,
                bestStreakDays = 9,
            ),
            SpiritMetrics(
                reviewsCompleted = 3,
                correctReviews = 3,
                todayPlanTotal = 2,
                todayPlanDone = 2,
            ),
        )
        val forbiddens = listOf("XP", "经验", "奖励", "签到", "领取")
        scenarios.forEach { metrics ->
            val mood = moodPlanner.plan(metrics)
            val reminder = reminderPlanner.plan(metrics)
            val copy = listOf(mood.label, mood.reason, reminder.label, reminder.detail)
            copy.forEach { text ->
                forbiddens.forEach { forbidden ->
                    assertFalse(
                        "copy must not mention fabricated rewards: $text",
                        text.contains(forbidden),
                    )
                }
            }
        }
    }
}
