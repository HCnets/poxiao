package com.poxiao.app.zhijing.integration

import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 日课 → 首页 桥。
 *
 * 纯函数，不读数据库、不依赖 Compose：
 * - [buildTodayThreeThings] 给首页"今天只做三件事"卡片；
 * - [buildSummary] 产出结构化 [HomeZhijingSummary]（倒计时/今日完成/掌握度/覆盖/连续天数）；
 * - [buildCardSpec] 产出可直接渲染的 [HomeCardSpec]；
 * - [buildHomeSummary] 保留旧字符串 API，供现有调用方无缝迁移。
 *
 * 首页文件（HomeScreen/HomeTopSections/HomeModuleCards）保持只读。
 * 编排层一行接入：
 * `val zhijingCard = HomeBridge.buildCardSpec(evidence, todayPlan, LocalDate.now())`
 */
object HomeBridge {

    /** 首页最多展示三件事。 */
    const val MAX_THINGS: Int = 3

    const val EMPTY_HEADLINE: String = "还没有考试目标，先为最近的考试建一个学习计划吧"

    /**
     * 结构化首页摘要。所有百分比使用 0..1 的小数；
     * 没有考试目标时 [examTitle]/[countdownDays]/[mastery]/[coverage] 为 null。
     */
    data class HomeZhijingSummary(
        val examTitle: String? = null,
        val examDate: LocalDate? = null,
        val countdownDays: Long? = null,
        val todayDone: Int = 0,
        val todayTotal: Int = 0,
        val mastery: Double? = null,
        val coveredPoints: Int = 0,
        val totalPoints: Int = 0,
        val coverage: Double? = null,
        val streakDays: Int = 0,
    ) {
        val isEmpty: Boolean get() = examTitle == null

        val completionRate: Double
            get() = if (todayTotal <= 0) 0.0 else todayDone.toDouble() / todayTotal

        /** 倒计时单独一句，空态也有可展示文案。 */
        val countdownText: String
            get() {
                val title = examTitle ?: return "还没有考试目标"
                val days = countdownDays ?: return "考试日期待定"
                return when {
                    days > 0 -> "距${title}还有 $days 天"
                    days == 0L -> "${title}今天开考"
                    else -> "${title}已考完 ${-days} 天"
                }
            }

        /** 首页一行摘要，格式与旧 [buildHomeSummary] 完全一致。 */
        val headline: String
            get() {
                if (isEmpty) return EMPTY_HEADLINE
                val parts = mutableListOf<String>()
                parts += countdownText
                parts += "今日完成 $todayDone/$todayTotal"
                parts += "平均掌握 ${percentText(mastery ?: 0.0)}"
                if (totalPoints > 0) {
                    parts += "真题覆盖 ${percentText(coverage ?: 0.0)}"
                }
                if (streakDays > 0) {
                    parts += "连续 $streakDays 天"
                }
                return parts.joinToString(" · ")
            }

        companion object {
            /** 无考试目标/无证据时的空态。 */
            fun empty(today: LocalDate = LocalDate.now()): HomeZhijingSummary =
                HomeZhijingSummary(countdownDays = null)

            fun from(
                evidence: ZhijingService.EvidenceResult?,
                today: LocalDate = LocalDate.now(),
            ): HomeZhijingSummary {
                if (evidence == null) return empty(today)
                val target = evidence.target
                val daysLeft = ChronoUnit.DAYS.between(today, target.examDate)
                return HomeZhijingSummary(
                    examTitle = target.title,
                    examDate = target.examDate,
                    countdownDays = daysLeft,
                    todayDone = evidence.todayDone,
                    todayTotal = evidence.todayTotal,
                    mastery = evidence.averageMastery,
                    coveredPoints = evidence.coverage.coveredPoints,
                    totalPoints = evidence.coverage.totalPoints,
                    coverage = evidence.coverage
                        .takeIf { it.totalPoints > 0 }
                        ?.coverage,
                    streakDays = evidence.streakDays,
                )
            }
        }
    }

    /** 首页卡片上的一个指标。 */
    data class HomeStatSpec(
        val label: String,
        val value: String,
        val unit: String = "",
    )

    /**
     * 首页日课卡片规格。`isEmpty=true` 时只展示引导文案与"去建立学习计划"。
     */
    data class HomeCardSpec(
        val title: String,
        val subtitle: String,
        val stats: List<HomeStatSpec>,
        val threeThings: List<String>,
        val actionLabel: String,
        val actionTarget: String,
        val isEmpty: Boolean,
    ) {
        companion object {
            fun empty(): HomeCardSpec = HomeCardSpec(
                title = "今日学习",
                subtitle = "还没有考试目标",
                stats = emptyList(),
                threeThings = emptyList(),
                actionLabel = "去建立学习计划",
                actionTarget = "zhijing",
                isEmpty = true,
            )
        }
    }

    /**
     * 取当天优先级最高的三件待完成事项。
     *
     * 已完成/跳过的项不占位；排序固定为 priority 降序、分钟数降序、id 升序，
     * 保证同一份计划每次渲染顺序一致。
     */
    fun buildTodayThreeThings(today: DailyPlan): List<String> {
        return today.items
            .asSequence()
            .filter { it.status == PlanItemStatus.PENDING }
            .sortedWith(
                compareByDescending<PlanItem> { it.priority }
                    .thenByDescending { it.minutes }
                    .thenBy { it.id },
            )
            .take(MAX_THINGS)
            .map { it.thingLine() }
            .toList()
    }

    /** 结构化摘要；[evidence] 为空时返回空态而不是抛错。 */
    fun buildSummary(
        evidence: ZhijingService.EvidenceResult?,
        today: LocalDate = LocalDate.now(),
    ): HomeZhijingSummary = HomeZhijingSummary.from(evidence, today)

    /**
     * 首页卡片：倒计时 + 今日完成 + 掌握度 + 覆盖 + 连续天数 + 今日三件事。
     *
     * 空态（无考试目标）返回 [HomeCardSpec.empty]，页面只需按字段渲染。
     */
    fun buildCardSpec(
        evidence: ZhijingService.EvidenceResult?,
        plan: DailyPlan? = null,
        today: LocalDate = LocalDate.now(),
    ): HomeCardSpec {
        val summary = buildSummary(evidence, today)
        if (summary.isEmpty) return HomeCardSpec.empty()
        val stats = buildList {
            add(HomeStatSpec(label = "今日完成", value = "${summary.todayDone}/${summary.todayTotal}"))
            add(HomeStatSpec(label = "平均掌握", value = percentText(summary.mastery ?: 0.0)))
            if (summary.totalPoints > 0) {
                add(HomeStatSpec(label = "真题覆盖", value = percentText(summary.coverage ?: 0.0)))
            }
            add(HomeStatSpec(label = "连续", value = summary.streakDays.toString(), unit = "天"))
        }
        return HomeCardSpec(
            title = "今日学习",
            subtitle = summary.countdownText,
            stats = stats,
            threeThings = plan?.let(::buildTodayThreeThings).orEmpty(),
            actionLabel = "查看今日学习",
            actionTarget = "zhijing",
            isEmpty = false,
        )
    }

    /**
     * 旧字符串摘要，例如：
     * `距微积分期末还有 7 天 · 今日完成 2/6 · 平均掌握 68% · 真题覆盖 55% · 连续 3 天`
     *
     * [today] 显式传入便于单测；页面调用时用默认值即可。
     */
    fun buildHomeSummary(
        evidence: ZhijingService.EvidenceResult,
        today: LocalDate = LocalDate.now(),
    ): String = buildSummary(evidence, today).headline

    private fun PlanItem.thingLine(): String {
        val label = planItemKindLabel(kind)
        val reason = reason.trim()
        return if (reason.isEmpty()) {
            "$label ${minutes} 分钟"
        } else {
            "$label ${minutes} 分钟 · $reason"
        }
    }
}
