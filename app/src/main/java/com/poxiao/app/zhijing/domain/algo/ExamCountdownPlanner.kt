package com.poxiao.app.zhijing.domain.algo

import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.MemoryState
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemKind
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.model.ZhijingConfig
import com.poxiao.app.zhijing.domain.plan.PlanItemV2
import com.poxiao.app.zhijing.domain.plan.PlanSourceType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 考试倒排规划器。
 *
 * 输入：考试日期、每日可用时长、每张卡的状态与权重。
 * 输出：从今天到考前的每一天"做什么、为什么、多少分钟"。
 *
 * 设计约束（按优先级）：
 * 1. 到期复习是硬约束：到期卡必须排进当天，排不下就标记超载，不偷偷减量；
 * 2. 真题高频考点加权；
 * 3. 单课程每天不超过 [ZhijingConfig.maxCourseSharePerDay]；
 * 4. 新卡每天不超过 [ZhijingConfig.maxNewCardShare]；
 * 5. 考前 [ZhijingConfig.examSprintDays] 天只排到期卡 + 高频真题 + 错题；
 * 6. 同输入必须同输出：所有排序都有稳定的 id 兜底。
 */
class ExamCountdownPlanner(
    private val config: ZhijingConfig = ZhijingConfig(),
    private val zone: ZoneId = ZoneId.systemDefault(),
) {

    data class PlannerCard(
        val card: KnowledgeCard,
        /** null 表示新卡。 */
        val state: MemoryState?,
        /** 真题考点权重：1.0 普通，1.5 高频，2.0 必考。 */
        val examWeight: Double = 1.0,
        val lastGrade: ReviewGrade? = null,
        /** 是否已有可判分的题；没有题就只能排"读卡"任务。 */
        val hasQuestions: Boolean = true,
    )

    data class PlanResult(
        val plans: List<DailyPlan>,
        val overloadedDays: List<LocalDate>,
        val totalItems: Int,
    )

    fun plan(
        today: LocalDate,
        target: ExamTarget,
        cards: List<PlannerCard>,
        now: Long = System.currentTimeMillis(),
    ): PlanResult {
        if (cards.isEmpty()) {
            return PlanResult(
                plans = listOf(
                    DailyPlan(
                        date = today,
                        items = emptyList(),
                        totalMinutes = 0,
                        overloaded = false,
                        summary = "还没有知识卡。先在一页笔记里生成记忆卡。",
                    ),
                ),
                overloadedDays = emptyList(),
                totalItems = 0,
            )
        }

        val examDate = target.examDate
        val days = buildList {
            var cursor = today
            while (cursor < examDate) {
                add(cursor)
                cursor = cursor.plusDays(1)
            }
            if (isEmpty()) add(today)
        }

        val plans = days.map { date -> planDay(date, target, cards, now) }
        return PlanResult(
            plans = plans,
            overloadedDays = plans.filter { it.overloaded }.map { it.date },
            totalItems = plans.sumOf { it.items.size },
        )
    }

    fun planToday(
        today: LocalDate,
        target: ExamTarget,
        cards: List<PlannerCard>,
        now: Long = System.currentTimeMillis(),
    ): DailyPlan = plan(today, target, cards, now).plans.firstOrNull()
        ?: DailyPlan(today, emptyList(), 0, false, "暂无计划")

    /**
     * D3 兼容：把旧计划项转换为 v2 计划项，供课表空档/容量重排接管。
     *
     * 旧 [PlanItem] 没有真实时间片，这里按调用方给定的开始分钟打包，
     * 稳定 id 与 [PlanItemV2.stableId] 一致，不改变旧数据。
     */
    fun toPlanItemV2(
        item: PlanItem,
        targetId: String,
        startMinute: Int,
        sourceType: PlanSourceType = PlanSourceType.AUTO,
        sortKey: Long = 0L,
    ): PlanItemV2 {
        require(targetId.isNotBlank()) { "targetId must not be blank" }
        val minutes = item.minutes.coerceIn(1, 1440)
        val start = startMinute.coerceIn(0, 1440 - minutes)
        return PlanItemV2(
            id = PlanItemV2.stableId(targetId, item.cardId),
            targetId = targetId,
            sourceId = item.cardId,
            planDate = item.planDate,
            startMinute = start,
            endMinute = start + minutes,
            locked = false,
            sourceType = sourceType,
            originDate = item.planDate,
            sortKey = sortKey,
            courseName = "",
            kind = item.kind,
            status = item.status,
            reason = item.reason,
            priority = item.priority,
        )
    }

    private fun planDay(
        date: LocalDate,
        target: ExamTarget,
        cards: List<PlannerCard>,
        now: Long,
    ): DailyPlan {
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val capacity = max(5, (target.dailyMinutes * config.dailyCapacityFactor).roundToInt())
        val daysLeft = max(0L, target.examDate.toEpochDay() - date.toEpochDay()).toInt()
        val sprint = daysLeft <= config.examSprintDays

        val scored = cards.map { it to score(it, target, dayEnd) }
        val due = scored
            .filter { (c, _) -> c.state?.dueAt?.let { it <= dayEnd } == true }
            .sortedWith(compareByDescending<Pair<PlannerCard, Double>> { it.second }
                .thenBy { it.first.card.id })
        val learning = scored
            .filter { (c, _) -> c.state == null || c.state.mastery < config.masteryThreshold }
            .filter { (c, _) -> !sprint || c.examWeight >= 1.2 || c.lastGrade == ReviewGrade.AGAIN }
            .sortedWith(compareByDescending<Pair<PlannerCard, Double>> { it.second }
                .thenBy { it.first.card.id })

        val items = mutableListOf<PlanItem>()
        val courseCount = cards.map { it.card.courseName }.distinct().size
        val courseMinutes = mutableMapOf<String, Int>()
        var totalMinutes = 0
        var newMinutes = 0
        var overloaded = false

        fun tryAdd(pair: PlannerCard, dueItem: Boolean) {
            val card = pair.card
            val minutes = estimateMinutes(pair)
            val course = card.courseName.ifBlank { "未分类" }
            val courseUsed = courseMinutes[course] ?: 0
            val isNew = pair.state == null

            if (!dueItem) {
                if (totalMinutes + minutes > capacity) return
                // 单课程时不做“单课程占比”限制，否则一门课永远排不进一天。
                if (courseCount > 1 && courseUsed + minutes > (capacity * config.maxCourseSharePerDay).roundToInt()) return
                // 第一张新卡必须放行：否则 20 分钟/天的新用户会被“新卡占比”卡成 0 项。
                if (isNew && newMinutes > 0 && newMinutes + minutes > (capacity * config.maxNewCardShare).roundToInt()) return
            }

            items += PlanItem(
                id = "plan-${date}-${card.id}",
                planDate = date,
                cardId = card.id,
                questionId = null,
                kind = when {
                    sprint && pair.examWeight >= 1.5 -> PlanItemKind.EXAM_SIM
                    isNew -> PlanItemKind.PRACTICE
                    else -> PlanItemKind.REVIEW
                },
                minutes = minutes,
                priority = score(pair, target, dayEnd),
                reason = reasonOf(pair, daysLeft, sprint),
                status = PlanItemStatus.PENDING,
            )
            totalMinutes += minutes
            courseMinutes[course] = courseUsed + minutes
            if (isNew) newMinutes += minutes
            if (dueItem && totalMinutes > capacity) overloaded = true
        }

        // 到期优先（硬约束：即使超载也排进去）
        due.forEach { (card, _) -> tryAdd(card, dueItem = true) }
        // 学习卡填满剩余容量
        learning.forEach { (card, _) ->
            if (totalMinutes < capacity) tryAdd(card, dueItem = false)
        }

        if (due.isEmpty() && items.isEmpty()) {
            return DailyPlan(
                date = date,
                items = emptyList(),
                totalMinutes = 0,
                overloaded = false,
                summary = if (cards.all { it.state != null && it.state.mastery >= config.masteryThreshold }) {
                    "今天没有到期任务。可以休息，或提前看看明天的卡。"
                } else {
                    "今天没有到期任务，去笔记里多生成几张卡吧。"
                },
            )
        }

        return DailyPlan(
            date = date,
            items = items,
            totalMinutes = totalMinutes,
            overloaded = overloaded || totalMinutes > capacity * 1.5,
            summary = buildSummary(items.size, totalMinutes, overloaded, sprint, daysLeft),
        )
    }

    private fun buildSummary(
        count: Int,
        minutes: Int,
        overloaded: Boolean,
        sprint: Boolean,
        daysLeft: Int,
    ): String {
        if (count == 0) return "今天没有安排，保持节奏即可。"
        val prefix = if (sprint) "考前${daysLeft}天 · " else ""
        val base = "${prefix}今日 $count 项 · 约 $minutes 分钟"
        return if (overloaded) "$base · 已超载，建议加 15 分钟或顺延非到期项" else base
    }

    private fun score(pair: PlannerCard, target: ExamTarget, dayEnd: Long): Double {
        val card = pair.card
        val mastery = pair.state?.mastery ?: 0.0
        val courseMatch = if (card.courseName == target.courseName) 1.3 else 1.0
        val importance = card.importance.coerceIn(1, 3).toDouble()
        val difficulty = 1.0 + (card.difficulty.coerceIn(1, 5) - 1) * 0.12
        val dueBonus = if (pair.state != null && pair.state.dueAt <= dayEnd) 1.25 else 1.0
        val forgetBonus = if (pair.lastGrade == ReviewGrade.AGAIN) 1.2 else 1.0
        return courseMatch * importance * (1.0 - mastery + 0.15) * difficulty * pair.examWeight * dueBonus * forgetBonus
    }

    private fun reasonOf(pair: PlannerCard, daysLeft: Int, sprint: Boolean): String {
        val card = pair.card
        val mastery = pair.state?.mastery
        return when {
            pair.state == null && pair.examWeight >= 1.5 ->
                "新卡练习：真题高频考点，先建立第一遍记忆"
            pair.state == null -> "新卡练习：先建立第一遍记忆"
            sprint && pair.examWeight >= 1.5 -> "考前模拟：${daysLeft} 天后考试，优先高频考点"
            pair.lastGrade == ReviewGrade.AGAIN -> "错题回炉：上次答错，今天再试一次"
            pair.examWeight >= 1.5 -> "真题高频：考过的考点，加权复习"
            mastery != null && mastery < 0.4 -> "薄弱考点：掌握度 ${(mastery * 100).roundToInt()}%"
            pair.state != null -> "到期复习：按遗忘曲线安排"
            else -> "保持手感"
        }
    }

    private fun estimateMinutes(pair: PlannerCard): Int {
        val card = pair.card
        val mastery = pair.state?.mastery ?: 0.0
        val raw = 3.0 + 1.2 * card.difficulty + 4.0 * (1.0 - mastery)
        return raw.roundToInt().coerceIn(config.minCardMinutes, config.maxCardMinutes)
    }

    companion object {
        /** 供 UI 展示：把计划按日期分组，保持顺序。 */
        fun groupByDate(plans: List<DailyPlan>): Map<LocalDate, DailyPlan> =
            plans.associateBy { it.date }
    }
}
