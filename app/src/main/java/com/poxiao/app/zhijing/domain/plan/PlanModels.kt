package com.poxiao.app.zhijing.domain.plan

import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import java.time.LocalDate

/** 计划项来源：算法自动生成 / 用户手动固定。 */
enum class PlanSourceType {
    AUTO,
    MANUAL,
}

/**
 * 看板展示所需的考试目标元数据。
 *
 * 只做标题/课程/考试日的只读映射，不写入 zj_exam_targets；
 * [dailyMinutes] 仅作为展示参考，容量仍由统一的 [StudyPreferences] 与空档决定。
 */
data class PlanTargetInfo(
    val id: String,
    val title: String,
    val courseName: String,
    val examDate: LocalDate? = null,
    val dailyMinutes: Int = 0,
) {
    init {
        require(id.isNotBlank()) { "target id must not be blank" }
    }

    val displayTitle: String
        get() = title.ifBlank { courseName.ifBlank { id } }

    val displayCourseName: String
        get() = courseName.ifBlank { title.ifBlank { "" } }
}

/**
 * 计划项 v2：带真实时间片、锁定、来源与稳定 id。
 *
 * 与旧 [com.poxiao.app.zhijing.domain.model.PlanItem] 并存，不替换旧模型。
 * 稳定 id 规则固定为 `plan-{targetId}-{sourceId}`，因此重排后 id 不变，
 * 便于拖拽、撤销、跨表引用。
 */
data class PlanItemV2(
    val id: String,
    val targetId: String,
    val sourceId: String,
    val planDate: LocalDate,
    /** 当天分钟，半开区间 [startMinute, endMinute)。 */
    val startMinute: Int,
    val endMinute: Int,
    val locked: Boolean = false,
    val sourceType: PlanSourceType = PlanSourceType.AUTO,
    /** 首次被算法安排的日期；移动后保持不变，用于撤销/统计。 */
    val originDate: LocalDate = planDate,
    val sortKey: Long = 0L,
    val courseName: String = "",
    val kind: PlanItemKind = PlanItemKind.REVIEW,
    val status: PlanItemStatus = PlanItemStatus.PENDING,
    val reason: String = "",
    val priority: Double = 0.0,
) {
    init {
        require(id.isNotBlank()) { "plan item v2 id must not be blank" }
        require(targetId.isNotBlank()) { "targetId must not be blank" }
        require(sourceId.isNotBlank()) { "sourceId must not be blank" }
        require(startMinute in 0..1439) { "startMinute must be 0..1439" }
        require(endMinute in startMinute + 1..1440) { "endMinute must be startMinute+1..1440" }
    }

    val minutes: Int get() = endMinute - startMinute

    val isCompleted: Boolean get() = status == PlanItemStatus.DONE

    /** replaceAutoPlan 的保护条件：MANUAL / 锁定 / 已完成一律保留。 */
    val isFixedForReplan: Boolean
        get() = locked || sourceType == PlanSourceType.MANUAL || status == PlanItemStatus.DONE

    /** 移动到同一目标日的另一个开始时间。 */
    fun movedTo(targetDate: LocalDate, targetStartMinute: Int): PlanItemV2 {
        require(targetStartMinute in 0..(1440 - minutes)) {
            "targetStartMinute leaves the day"
        }
        return copy(
            planDate = targetDate,
            startMinute = targetStartMinute,
            endMinute = targetStartMinute + minutes,
        )
    }

    companion object {
        /** 稳定 id：重排、拖拽、撤销均不改变。 */
        fun stableId(targetId: String, sourceId: String): String = "plan-$targetId-$sourceId"

        fun create(
            targetId: String,
            sourceId: String,
            planDate: LocalDate,
            startMinute: Int,
            minutes: Int,
            locked: Boolean = false,
            sourceType: PlanSourceType = PlanSourceType.AUTO,
            originDate: LocalDate = planDate,
            sortKey: Long = 0L,
            courseName: String = "",
            kind: PlanItemKind = PlanItemKind.REVIEW,
            status: PlanItemStatus = PlanItemStatus.PENDING,
            reason: String = "",
            priority: Double = 0.0,
        ): PlanItemV2 {
            require(minutes in 1..1440) { "minutes must be 1..1440" }
            require(startMinute in 0..(1440 - minutes)) { "item leaves the day" }
            return PlanItemV2(
                id = stableId(targetId, sourceId),
                targetId = targetId,
                sourceId = sourceId,
                planDate = planDate,
                startMinute = startMinute,
                endMinute = startMinute + minutes,
                locked = locked,
                sourceType = sourceType,
                originDate = originDate,
                sortKey = sortKey,
                courseName = courseName,
                kind = kind,
                status = status,
                reason = reason,
                priority = priority,
            )
        }
    }
}

/**
 * 用户拖拽/移动的审计记录。
 *
 * [sequence] 单调递增，用于"撤销最近一次"；[undoneAt] 非空表示已撤销。
 * 计划项 id 可由 targetId + sourceId 重新推导。
 */
data class PlanOverride(
    val targetId: String,
    val sourceId: String,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val fromStartMinute: Int,
    val toStartMinute: Int,
    val sequence: Long,
    val undoneAt: Long? = null,
) {
    init {
        require(targetId.isNotBlank()) { "targetId must not be blank" }
        require(sourceId.isNotBlank()) { "sourceId must not be blank" }
        require(fromStartMinute in 0..1440) { "fromStartMinute out of day" }
        require(toStartMinute in 0..1440) { "toStartMinute out of day" }
        require(sequence >= 0L) { "sequence must be >= 0" }
    }

    val isActive: Boolean get() = undoneAt == null

    val planItemId: String get() = PlanItemV2.stableId(targetId, sourceId)
}
