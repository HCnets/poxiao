package com.poxiao.app.ui.reactor

import com.poxiao.app.ui.unified.UnifiedDomainSnapshot
import com.poxiao.app.ui.workflow.WorkflowStatus
import java.time.LocalDate

/**
 * 域信号映射器：从 [UnifiedDomainSnapshot] 派生标准信号。
 *
 * v1.25.0 标准化：
 * - 补齐跨域共享字段（doneCount / totalReviewCount / todayFocusMinutes / pendingWorkflowCount）
 * - 映射规则与 [ReactorSignalDetectors] 保持一致
 * - 信号只携带元数据，判定逻辑由消费方负责
 *
 * v1.30.0 Apex CI-05：新增 CampusSpaceSignal 映射（纯时间派生，不调外部 API）。
 */
internal object DomainSignalMapper {

    /**
     * 从快照派生全部标准信号。
     *
     * 返回 [SignalSnapshot]，包含 6 类域信号（5 类原有 + campusSpace）。
     * 每个信号的阈值与 [ReactorSignalDetectors.detectReplanReasons] 保持一致。
     */
    fun map(snapshot: UnifiedDomainSnapshot): SignalSnapshot {
        return SignalSnapshot(
            todoBacklog = mapTodoBacklog(snapshot),
            reviewPressure = mapReviewPressure(snapshot),
            workflowBlock = mapWorkflowBlock(snapshot),
            focusGap = mapFocusGap(snapshot),
            courseExamDensity = mapCourseExamDensity(snapshot),
            campusSpace = mapCampusSpace(),
        )
    }

    private fun mapTodoBacklog(snapshot: UnifiedDomainSnapshot): TodoBacklogSignal {
        val pendingCount = snapshot.pendingTodoCount
        val severity = when {
            pendingCount >= 20 -> SignalSeverity.Critical
            pendingCount >= 10 -> SignalSeverity.Warning
            else -> SignalSeverity.None
        }
        return TodoBacklogSignal(
            pendingCount = pendingCount,
            doneCount = snapshot.doneTodoCount,
            highPriorityTitle = snapshot.highPriorityTodo?.title,
            severity = severity,
        )
    }

    private fun mapReviewPressure(snapshot: UnifiedDomainSnapshot): ReviewPressureSignal {
        val overdueCount = snapshot.overdueReviewCount
        val now = System.currentTimeMillis()
        val threeDaysMillis = 3L * 24 * 60 * 60 * 1000
        val sevenDaysMillis = 7L * 24 * 60 * 60 * 1000

        val highImportanceNearDue = snapshot.reviewItems.count { item ->
            val isHighImportance = item.importance.name == "Core" || item.importance.name == "Important"
            val isNearDue = item.nextReviewAt <= now + threeDaysMillis
            isHighImportance && isNearDue
        }

        val nearDueThisWeek = snapshot.reviewItems.count { item ->
            item.nextReviewAt > now && item.nextReviewAt <= now + sevenDaysMillis
        }

        val severity = when {
            overdueCount >= 10 -> SignalSeverity.Critical
            overdueCount >= 5 || highImportanceNearDue >= 3 -> SignalSeverity.Warning
            nearDueThisWeek >= 5 -> SignalSeverity.Warning
            else -> SignalSeverity.None
        }

        return ReviewPressureSignal(
            overdueCount = overdueCount,
            highImportanceNearDueCount = highImportanceNearDue,
            nearDueThisWeekCount = nearDueThisWeek,
            totalReviewCount = snapshot.reviewItems.size,
            mostUrgentTitle = snapshot.mostUrgentReview?.noteTitle,
            severity = severity,
        )
    }

    private fun mapWorkflowBlock(snapshot: UnifiedDomainSnapshot): WorkflowBlockSignal {
        val stuckWorkflows = snapshot.activeWorkflows.filter { it.status == WorkflowStatus.Failed }
        val severity = if (stuckWorkflows.isNotEmpty()) SignalSeverity.Warning else SignalSeverity.None
        // pendingWorkflowCount: 活跃工作流中，当前步骤处于 Pending 状态（等待用户继续/启动）的数量
        val pendingWorkflowCount = snapshot.activeWorkflows.count {
            it.status == WorkflowStatus.Running && it.currentStep?.status == WorkflowStatus.Pending
        }
        return WorkflowBlockSignal(
            stuckWorkflowTitles = stuckWorkflows.map { it.intent.title },
            activeWorkflowCount = snapshot.activeWorkflowCount,
            pendingWorkflowCount = pendingWorkflowCount,
            severity = severity,
        )
    }

    private fun mapFocusGap(snapshot: UnifiedDomainSnapshot): FocusGapSignal {
        val days = snapshot.daysSinceLastFocus
        val severity = when {
            days >= 7 -> SignalSeverity.Critical
            days >= 3 -> SignalSeverity.Warning
            else -> SignalSeverity.None
        }
        return FocusGapSignal(
            daysSinceLastFocus = days,
            weekFocusMinutes = snapshot.weekFocusMinutes,
            todayFocusMinutes = snapshot.todayFocusMinutes,
            severity = severity,
        )
    }

    private fun mapCourseExamDensity(snapshot: UnifiedDomainSnapshot): CourseExamDensitySignal {
        val scheduleJson = snapshot.scheduleJson
        val weekSchedule = scheduleJson?.optJSONObject("weekSchedule")
        val courses = weekSchedule?.optJSONArray("courses")

        val coursesPerDay = mutableMapOf<Int, Int>()
        if (courses != null) {
            for (i in 0 until courses.length()) {
                val course = courses.optJSONObject(i) ?: continue
                val dow = course.optInt("dayOfWeek")
                coursesPerDay[dow] = (coursesPerDay[dow] ?: 0) + 1
            }
        }

        val todayDow = LocalDate.now().dayOfWeek.value
        val todayCourseCount = coursesPerDay[todayDow] ?: 0
        val highDensityDays = coursesPerDay.count { (_, count) -> count >= 4 }

        val pressureTypes = setOf("考试", "作业", "复习")
        val today = LocalDate.now()
        val sevenDaysLater = today.plusDays(7)
        val pressureEvents = snapshot.scheduleEvents.filter { event ->
            event.type.trim() in pressureTypes &&
                runCatching { LocalDate.parse(event.date) }.getOrNull()?.let { eventDate ->
                    !eventDate.isBefore(today) && !eventDate.isAfter(sevenDaysLater)
                } == true
        }
        val upcomingPressureEventCount = pressureEvents.size
        val eventsByDate = pressureEvents.groupBy { it.date }
        val highPressureEventDays = eventsByDate.count { (_, events) -> events.size >= 2 }

        val courseDensityTrigger = todayCourseCount >= 4 || highDensityDays >= 3
        val eventDensityTrigger = upcomingPressureEventCount >= 5 || highPressureEventDays >= 2

        val severity = if (courseDensityTrigger || eventDensityTrigger) SignalSeverity.Warning else SignalSeverity.None

        return CourseExamDensitySignal(
            todayCourseCount = todayCourseCount,
            highDensityDays = highDensityDays,
            upcomingPressureEventCount = upcomingPressureEventCount,
            highPressureEventDays = highPressureEventDays,
            severity = severity,
        )
    }

    // v1.30.0 Apex CI-05：校园空间信号映射（纯时间派生，不调外部 API）
    private fun mapCampusSpace(): CampusSpaceSignal {
        val points = com.poxiao.app.campus.CampusHeatCalculator.calculate()
        val hasHighHeat = points.any { it.heatLevel == com.poxiao.app.campus.HeatLevel.High }
        val hasFocus = points.any { it.category == com.poxiao.app.campus.CampusLocationCategory.Study }
        val hasDining = points.any { it.category == com.poxiao.app.campus.CampusLocationCategory.Dining }
        val suggestion = com.poxiao.app.campus.CampusHeatCalculator.suggestByIntent(null)
        val severity = if (hasHighHeat) SignalSeverity.Warning else SignalSeverity.None
        return CampusSpaceSignal(
            suggestionText = suggestion,
            hasHeatPoint = hasHighHeat,
            hasFocusSuggestion = hasFocus,
            hasDiningSuggestion = hasDining,
            severity = severity,
        )
    }
}
