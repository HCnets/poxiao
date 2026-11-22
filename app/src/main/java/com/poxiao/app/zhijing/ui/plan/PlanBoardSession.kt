package com.poxiao.app.zhijing.ui.plan

import com.poxiao.app.zhijing.domain.model.DailyPlan
import java.time.LocalDate

/**
 * 日课页与计划看板之间的当次会话快照。
 *
 * 日课加载 7 天路径后写入这里，计划看板优先读取它，保证两块看到的是同一份计划；
 * 没有日课数据时才退回 [InMemoryPlanBoardRepository] 的演示种子。
 */
data class PlanBoardSnapshot(
    val today: LocalDate,
    val targetId: String,
    val targetTitle: String,
    val courseName: String,
    val examDate: LocalDate,
    val dailyMinutes: Int,
    val plan: List<DailyPlan>,
    val titles: Map<String, String>,
)

object PlanBoardSession {
    @Volatile
    var snapshot: PlanBoardSnapshot? = null
        private set

    fun update(snapshot: PlanBoardSnapshot) {
        this.snapshot = snapshot
    }
}
