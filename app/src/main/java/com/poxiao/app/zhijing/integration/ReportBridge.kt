package com.poxiao.app.zhijing.integration

import com.poxiao.app.zhijing.domain.model.CardEvidence
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.service.ZhijingService
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 日课 → 学习日报/周报 桥。
 *
 * 分三层，全部可单测：
 * - 纯数据模型 [DailyReport]/[WeeklyReport]：只装"今日三件事、完成率、掌握度、真题覆盖"；
 * - 文本导出 [dailyToText]/[weeklyToText]：Markdown，可直接进现有日报/剪贴板；
 * - JSON 导出 [dailyToJson]/[weeklyToJson]：不依赖 Android 的 org.json，JVM 单测可断言。
 *
 * 旧的 [buildSections]/[buildSectionLines]/[buildMarkdown] 保持不变，
 * [com.poxiao.app.reports.AcademicOutputAssembler] 等现有调用方无需改动。
 */
object ReportBridge {

    /** 一个日报章节：标题 + Markdown 行。 */
    data class ReportSection(
        val heading: String,
        val lines: List<String>,
    )

    const val PLAN_HEADING: String = "知径日课"
    const val EVIDENCE_HEADING: String = "知径证据"
    const val DAILY_REPORT_HEADING: String = "学习日报"
    const val WEEKLY_REPORT_HEADING: String = "学习周报"

    /** 掌握度低于该值的卡进入"待加强知识点"。 */
    private const val WEAK_MASTERY_THRESHOLD = 0.7
    private const val MAX_WEAK_CARDS = 3

    // ── 纯数据模型 ─────────────────────────────────────────────

    /**
     * 一天的学习日报数据。
     *
     * 所有展示字段都有空态语义：没有数据时用 null/0，不伪造百分比。
     */
    data class DailyReport(
        val date: LocalDate,
        val targetTitle: String?,
        val examDate: LocalDate?,
        val countdownDays: Long?,
        val threeThings: List<String>,
        val todayDone: Int,
        val todayTotal: Int,
        val mastery: Double?,
        val coveredPoints: Int,
        val totalPoints: Int,
        val coverage: Double?,
        val streakDays: Int,
        /** 原始输入，便于现有报表继续复用章节组装；导出时不重复展开。 */
        val plan: DailyPlan? = null,
        val evidence: ZhijingService.EvidenceResult? = null,
    ) {
        val completionRate: Double
            get() = if (todayTotal <= 0) 0.0 else todayDone.toDouble() / todayTotal

        val completionText: String
            get() = if (todayTotal <= 0) {
                "暂无（0/0）"
            } else {
                "$todayDone/$todayTotal（${percentText(completionRate)}）"
            }

        val masteryText: String get() = mastery?.let(::percentText) ?: "暂无"

        val coverageText: String
            get() = coverage?.let { "${percentText(it)}（$coveredPoints/$totalPoints）" } ?: "暂无"

        val hasPlan: Boolean get() = (plan?.items?.isNotEmpty() == true) || todayTotal > 0

        val isEmpty: Boolean get() = plan == null && evidence == null

        /** 例如：距微积分期末还有 7 天（2026-11-28）。 */
        val countdownText: String
            get() {
                val title = targetTitle ?: return "还没有考试目标"
                val days = countdownDays ?: return "考试日期待定"
                val datePart = examDate?.let { "（$it）" }.orEmpty()
                return when {
                    days > 0 -> "距${title}还有 $days 天$datePart"
                    days == 0L -> "${title}今天开考$datePart"
                    else -> "${title}已考完 ${-days} 天"
                }
            }
    }

    /** 一周学习日报聚合；[days] 按日期升序。 */
    data class WeeklyReport(
        val startDate: LocalDate?,
        val endDate: LocalDate?,
        val days: List<DailyReport>,
    ) {
        val totalDone: Int get() = days.sumOf { it.todayDone }
        val totalPlanned: Int get() = days.sumOf { it.todayTotal }

        val completionRate: Double
            get() = if (totalPlanned <= 0) 0.0 else totalDone.toDouble() / totalPlanned

        val completionText: String
            get() = if (totalPlanned <= 0) {
                "暂无（0/0）"
            } else {
                "$totalDone/$totalPlanned（${percentText(completionRate)}）"
            }

        val averageMastery: Double?
            get() = days.mapNotNull { it.mastery }
                .takeIf { it.isNotEmpty() }
                ?.average()

        val averageMasteryText: String
            get() = averageMastery?.let(::percentText) ?: "暂无"

        val totalCoveredPoints: Int get() = days.sumOf { it.coveredPoints }
        val totalPoints: Int get() = days.sumOf { it.totalPoints }

        val coverage: Double?
            get() = if (totalPoints <= 0) null else totalCoveredPoints.toDouble() / totalPoints

        val coverageText: String
            get() = coverage?.let { "${percentText(it)}（$totalCoveredPoints/$totalPoints）" } ?: "暂无"

        val activeDays: Int get() = days.count { it.todayTotal > 0 }

        val isEmpty: Boolean get() = days.all { it.isEmpty }
    }

    // ── 数据组装 ───────────────────────────────────────────────

    /**
     * 从今日计划与证据快照组装日报。两条输入都可以为空：
     * 空输入得到"暂无"数值，而不是伪造 0% 掌握度。
     */
    fun buildDailyReport(
        plan: DailyPlan?,
        evidence: ZhijingService.EvidenceResult?,
        today: LocalDate = LocalDate.now(),
    ): DailyReport {
        val target = evidence?.target
        val examDate = target?.examDate
        val countdown = examDate?.let { ChronoUnit.DAYS.between(today, it) }
        val planDone = plan?.items?.count { it.status == PlanItemStatus.DONE } ?: 0
        val planTotal = plan?.items?.size ?: 0
        val done = evidence?.todayDone ?: planDone
        val total = evidence?.todayTotal ?: planTotal
        return DailyReport(
            date = today,
            targetTitle = target?.title,
            examDate = examDate,
            countdownDays = countdown,
            threeThings = plan?.let(HomeBridge::buildTodayThreeThings).orEmpty(),
            todayDone = done,
            todayTotal = total,
            mastery = evidence
                ?.takeIf { it.cards.isNotEmpty() }
                ?.averageMastery,
            coveredPoints = evidence?.coverage?.coveredPoints ?: 0,
            totalPoints = evidence?.coverage?.totalPoints ?: 0,
            coverage = evidence?.coverage
                ?.takeIf { it.totalPoints > 0 }
                ?.coverage,
            streakDays = evidence?.streakDays ?: 0,
            plan = plan,
            evidence = evidence,
        )
    }

    /** 把若干天的日报聚合成周报；空列表也会得到可导出的空周报。 */
    fun buildWeeklyReport(days: List<DailyReport>): WeeklyReport {
        val sorted = days.sortedBy { it.date }
        return WeeklyReport(
            startDate = sorted.firstOrNull()?.date,
            endDate = sorted.lastOrNull()?.date,
            days = sorted,
        )
    }

    // ── 文本导出 ───────────────────────────────────────────────

    /** Markdown 日报，包含今日三件事/完成率/掌握度/真题覆盖/连续学习/倒计时。 */
    fun dailyToText(report: DailyReport): String = buildString {
        appendLine("# $DAILY_REPORT_HEADING · ${report.date}")
        appendLine()
        appendLine("## 今日三件事")
        if (report.threeThings.isEmpty()) {
            appendLine("- 今天没有日课安排，保持节奏即可。")
        } else {
            report.threeThings.forEachIndexed { index, line ->
                appendLine("${index + 1}. $line")
            }
        }
        appendLine()
        appendLine("## 学习数据")
        appendLine("- 完成率：${report.completionText}")
        appendLine("- 平均掌握度：${report.masteryText}")
        appendLine("- 真题覆盖：${report.coverageText}")
        appendLine("- 连续学习：${report.streakDays} 天")
        appendLine("- 考试倒计时：${report.countdownText}")
    }.trimEnd()

    /** Markdown 周报，包含每日明细与汇总。 */
    fun weeklyToText(report: WeeklyReport): String = buildString {
        val range = when {
            report.startDate != null && report.endDate != null -> "${report.startDate} → ${report.endDate}"
            else -> "暂无日期"
        }
        appendLine("# $WEEKLY_REPORT_HEADING · $range")
        appendLine()
        appendLine("## 周汇总")
        appendLine("- 完成率：${report.completionText}")
        appendLine("- 平均掌握度：${report.averageMasteryText}")
        appendLine("- 真题覆盖：${report.coverageText}")
        appendLine("- 活跃天数：${report.activeDays}/${report.days.size}")
        appendLine()
        appendLine("## 每日明细")
        if (report.days.isEmpty()) {
            appendLine("- 本周还没有日课数据。")
        } else {
            report.days.forEach { day ->
                appendLine(
                    "- ${day.date.format(shortDateFormatter)}：完成 ${day.completionText}" +
                        " · 掌握 ${day.masteryText} · 覆盖 ${day.coverageText}",
                )
            }
        }
    }.trimEnd()

    // ── JSON 导出 ──────────────────────────────────────────────

    /** 日报 JSON；字段名与 [DailyReport] 对齐，可直接被外部脚本消费。 */
    fun dailyToJson(report: DailyReport): String = jsonObject(
        listOf(
            "date" to jsonString(report.date.toString()),
            "threeThings" to jsonArray(report.threeThings.map(::jsonString)),
            "todayDone" to report.todayDone.toString(),
            "todayTotal" to report.todayTotal.toString(),
            "completionRate" to jsonNumber(report.completionRate),
            "mastery" to jsonNumber(report.mastery),
            "coveredPoints" to report.coveredPoints.toString(),
            "totalPoints" to report.totalPoints.toString(),
            "coverage" to jsonNumber(report.coverage),
            "streakDays" to report.streakDays.toString(),
            "targetTitle" to jsonString(report.targetTitle),
            "examDate" to jsonString(report.examDate?.toString()),
            "countdownDays" to jsonNumber(report.countdownDays),
        ),
    )

    /** 周报 JSON；`days` 内嵌日报数组。 */
    fun weeklyToJson(report: WeeklyReport): String = jsonObject(
        listOf(
            "startDate" to jsonString(report.startDate?.toString()),
            "endDate" to jsonString(report.endDate?.toString()),
            "totalDone" to report.totalDone.toString(),
            "totalPlanned" to report.totalPlanned.toString(),
            "completionRate" to jsonNumber(report.completionRate),
            "averageMastery" to jsonNumber(report.averageMastery),
            "totalCoveredPoints" to report.totalCoveredPoints.toString(),
            "totalPoints" to report.totalPoints.toString(),
            "coverage" to jsonNumber(report.coverage),
            "activeDays" to report.activeDays.toString(),
            "days" to jsonArray(report.days.map(::dailyToJson)),
        ),
    )

    // ── 现有章节 API（保持不变） ───────────────────────────────

    /** 两个数据源都可为空：空数据源直接不产生章节。 */
    fun buildSections(
        today: DailyPlan?,
        evidence: ZhijingService.EvidenceResult?,
    ): List<ReportSection> = buildList {
        today?.let { add(buildPlanSection(it)) }
        evidence?.let { add(buildEvidenceSection(it)) }
    }

    /** Markdown 行（含 `## 标题` 与空行），可直接追加到日报末尾。 */
    fun buildSectionLines(
        today: DailyPlan?,
        evidence: ZhijingService.EvidenceResult?,
    ): List<String> = buildList {
        buildSections(today, evidence).forEach { section ->
            add("## ${section.heading}")
            add("")
            addAll(section.lines)
            add("")
        }
    }.dropLastWhile { it.isEmpty() }

    /** 同 [buildSectionLines] 的字符串版本。 */
    fun buildMarkdown(
        today: DailyPlan?,
        evidence: ZhijingService.EvidenceResult?,
    ): String = buildSectionLines(today, evidence).joinToString("\n")

    fun buildPlanSection(today: DailyPlan): ReportSection {
        val done = today.items.count { it.status == PlanItemStatus.DONE }
        val lines = mutableListOf<String>()
        lines += "- **日期**：${today.date}"
        lines += "- **总量**：${today.items.size} 项 · ${today.totalMinutes} 分钟"
        lines += "- **用时分配**：新学 ${today.newMinutes} 分钟 / 复习 ${today.reviewMinutes} 分钟 / " +
            "刷题 ${today.practiceMinutes} 分钟"
        if (today.bufferMinutes > 0) {
            lines += "- **预留缓冲**：${today.bufferMinutes} 分钟"
        }
        if (today.minimumMode) {
            lines += "- **模式**：5 分钟最低版"
        }
        if (today.overloaded) {
            lines += "- **提醒**：今日安排偏多，优先完成高优先级项。"
        }
        if (today.deferredReviews > 0) {
            lines += "- **顺延**：${today.deferredReviews} 张到期卡已顺延"
        }
        if (today.bufferMinutes > 0 || today.minimumMode || today.overloaded || today.deferredReviews > 0) {
            lines += ""
        }

        if (today.items.isEmpty()) {
            lines += "*今天没有日课安排，保持节奏即可。*"
        } else {
            if (done > 0) {
                lines += "- **完成**：$done/${today.items.size}"
                lines += ""
            }
            lines += "**今日清单：**"
            today.items
                .sortedWith(compareByDescending<PlanItem> { it.priority }
                    .thenByDescending { it.minutes }
                    .thenBy { it.id })
                .take(ZhijingService.FOCUS_ITEM_LIMIT)
                .forEach { item ->
                    val label = planItemKindLabel(item.kind)
                    val reason = item.reason.trim()
                    if (reason.isEmpty()) {
                        lines += "- $label：${item.minutes} 分钟"
                    } else {
                        lines += "- $label：${item.minutes} 分钟 · $reason"
                    }
                }
            val hidden = today.items.size - ZhijingService.FOCUS_ITEM_LIMIT
            if (hidden > 0) {
                lines += "- 另有 $hidden 项未展开"
            }
        }
        return ReportSection(heading = PLAN_HEADING, lines = lines)
    }

    fun buildEvidenceSection(evidence: ZhijingService.EvidenceResult): ReportSection {
        val target = evidence.target
        val lines = mutableListOf<String>()
        lines += "- **考试目标**：${target.title}（${target.courseName}）"
        lines += "- **考试日期**：${target.examDate}"
        lines += "- **今日完成**：${evidence.todayDone}/${evidence.todayTotal}"
        lines += "- **平均掌握度**：${percentText(evidence.averageMastery)}"
        if (evidence.coverage.totalPoints > 0) {
            lines += "- **真题覆盖**：${evidence.coverage.coveredPoints}/${evidence.coverage.totalPoints}" +
                "（${percentText(evidence.coverage.coverage)}）"
            if (evidence.coverage.weakPoints.isNotEmpty()) {
                lines += "- **待覆盖考点**：${evidence.coverage.weakPoints.size} 个"
            }
        } else {
            lines += "- **真题覆盖**：尚未录入真题考点"
        }
        lines += "- **连续学习**：${evidence.streakDays} 天"

        val weakCards = evidence.cards
            .filter { it.mastery < WEAK_MASTERY_THRESHOLD }
            .sortedWith(compareBy<CardEvidence> { it.mastery }
                .thenBy { it.cardId })
            .take(MAX_WEAK_CARDS)
        if (weakCards.isNotEmpty()) {
            lines += ""
            lines += "**待加强知识点：**"
            weakCards.forEach { card ->
                lines += "- ${card.title}（掌握 ${percentText(card.mastery)}，复习 ${card.reps} 次）"
            }
        }
        return ReportSection(heading = EVIDENCE_HEADING, lines = lines)
    }

    // ── JSON 工具（不依赖 org.json，保证 JVM 单测可跑） ────────

    private fun jsonObject(fields: List<Pair<String, String>>): String =
        fields.joinToString(separator = ",", prefix = "{", postfix = "}") { (key, value) ->
            "${jsonString(key)}:$value"
        }

    private fun jsonArray(values: List<String>): String =
        values.joinToString(separator = ",", prefix = "[", postfix = "]")

    private fun jsonNumber(value: Double?): String {
        if (value == null || !value.isFinite()) return "null"
        return BigDecimal.valueOf(value)
            .setScale(4, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    private fun jsonNumber(value: Long?): String = value?.toString() ?: "null"

    private fun jsonString(value: String?): String {
        if (value == null) return "null"
        return buildString {
            append('"')
            value.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch < ' ') {
                        append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        append(ch)
                    }
                }
            }
            append('"')
        }
    }
}
