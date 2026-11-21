package com.poxiao.app.reports

import com.poxiao.app.notes.CourseNote
import com.poxiao.app.review.ReviewItem
import com.poxiao.app.ui.ScheduleExtraEvent
import com.poxiao.app.ui.isAcademicPressureEvent
import com.poxiao.app.ui.execution.ExecutionLoopStats
import com.poxiao.app.ui.study.StudySessionRecord
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * AcademicOutput 组装器：从既有域数据派生结构化输出（Markdown）。
 *
 * v1.30.0 Apex AO-01：
 * - 只做组装，不做执行
 * - 输出喂给既有 executeAssistantAction("generate_document") 链
 * - 不新增第二套文档生成器
 *
 * 数据来源（纯函数输入，不自行加载）：
 * - [ExecutionLoopStats]（执行汇总）
 * - [StudySessionRecord] 列表（学习会话）
 * - [CourseNote] 列表（课程笔记）
 * - [ReviewItem] 列表（复习项）
 * - [ScheduleExtraEvent] 列表（考试/作业事件）
 */
internal object AcademicOutputAssembler {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * 组装学习日报（Markdown）。
     * 所有章节固定出现；数据为空时显示诚实空态文案。
     *
     * @param stats 执行汇总统计
     * @param studySessions 今日学习会话
     * @param recentNotes 近期课程笔记
     * @param reviewItems 复习项列表
     * @param pressureEvents 近期待办考试/作业事件
     */
    fun assembleDailyReport(
        stats: ExecutionLoopStats?,
        studySessions: List<StudySessionRecord>,
        recentNotes: List<CourseNote>,
        reviewItems: List<ReviewItem>,
        pressureEvents: List<ScheduleExtraEvent> = emptyList(),
    ): String = buildString {
        val today = LocalDate.now().format(dateFormatter)

        appendLine("# 学习日报 — $today")
        appendLine()
        appendLine("> 由南工破晓全域伴读智能体自动生成")
        appendLine()

        // —— 1. 执行概览 ——
        appendLine("## 📊 执行概览")
        appendLine()
        if (stats != null) {
            appendLine("- **完成率**：${(stats.completionRate * 100).toInt()}%（${stats.completedTodoCount}/${stats.totalTodoCount}）")
            appendLine("- **专注时长**：${stats.totalFocusMinutes} 分钟（${stats.totalFocusSessions} 次）")
            appendLine("- **成就进度**：${stats.unlockedAchievementCount}/${stats.totalAchievementCount}（${(stats.achievementRate * 100).toInt()}%）")
            appendLine("- **当前等级**：Lv.${stats.currentLevel} ${stats.currentLevelName}（${stats.currentXp} XP）")
            appendLine("- **连续天数**：${stats.currentStreak} 天")
        } else {
            appendLine("*暂无执行数据。完成待办和专注后将在此展示。*")
        }
        appendLine()

        // —— 2. 学习/专注记录 ——
        appendLine("## 📖 学习/专注记录")
        appendLine()
        if (studySessions.isNotEmpty()) {
            studySessions.take(10).forEach { session ->
                val typeLabel = when (session.type) {
                    "focus" -> "专注"
                    "review" -> "复习"
                    "vocab" -> "单词"
                    else -> session.type
                }
                appendLine("- **${session.courseName}**（${typeLabel}，${session.durationMinutes} 分钟）")
            }
        } else {
            appendLine("*暂无专注记录。打开番茄钟开始专注后将在此展示。*")
        }
        appendLine()

        // —— 3. 复习与考试压力 ——
        appendLine("## 🔄 复习与考试压力")
        appendLine()
        val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val todayReviewed = reviewItems.filter { item ->
            item.lastReviewedAt >= todayStart && item.reviewCount > 0
        }
        if (todayReviewed.isNotEmpty()) {
            todayReviewed.take(10).forEach { item ->
                val masteryStr = "${(item.mastery * 100).toInt()}%"
                appendLine("- **${item.noteTitle}**（掌握度 $masteryStr，复习 ${item.reviewCount} 次）")
            }
        }
        val upcomingPressure = pressureEvents
            .filter { it.isAcademicPressureEvent() }
            .filter { event ->
                val eventDate = runCatching { LocalDate.parse(event.date) }.getOrNull()
                eventDate != null && !eventDate.isBefore(LocalDate.now()) && !eventDate.isAfter(LocalDate.now().plusDays(14))
            }
        if (upcomingPressure.isNotEmpty()) {
            if (todayReviewed.isEmpty()) appendLine("*今日无复习记录。*")
            appendLine()
            appendLine("**近期待办考试/作业：**")
            upcomingPressure.forEach { event ->
                val eventDate = LocalDate.parse(event.date)
                val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), eventDate)
                val tag = if (event.type.contains("考试") || event.note.contains("考试")) "📝" else "📄"
                appendLine("- $tag **${event.title}**（${event.date}，剩余 ${daysLeft} 天）")
            }
        }
        if (todayReviewed.isEmpty() && upcomingPressure.isEmpty()) {
            val overdueCount = reviewItems.count { it.nextReviewAt < todayStart && it.reviewCount > 0 }
            if (overdueCount > 0) {
                appendLine("- ${overdueCount} 项复习逾期，建议尽快完成复习计划。")
            } else {
                appendLine("*暂无考试或复习压力。*")
            }
        }
        appendLine()

        // —— 4. 近期课程/任务线索 ——
        appendLine("## 📝 近期课程/任务线索")
        appendLine()
        if (recentNotes.isNotEmpty()) {
            recentNotes.take(10).forEach { note ->
                val preview = note.content.take(80).replace("\n", " ")
                appendLine("- **${note.title}**（${note.courseName}）")
                appendLine("  ${preview}...")
            }
        } else {
            appendLine("*暂无课程笔记。在课程笔记中添加记录后将在此展示。*")
        }
        appendLine()

        // —— 5. 导出/归档/下一步建议 ——
        appendLine("## 💡 导出/归档/下一步建议")
        appendLine()
        val suggestions = mutableListOf<String>()
        if (stats == null || (stats.totalTodoCount == 0 && stats.totalFocusMinutes == 0)) {
            suggestions.add("- 创建待办任务，规划今日学习目标")
            suggestions.add("- 打开番茄钟，开始专注学习")
        }
        if (todayReviewed.isEmpty() && reviewItems.any { it.nextReviewAt < todayStart + 86400000L }) {
            suggestions.add("- 查看复习计划，完成到期复习项")
        }
        if (upcomingPressure.isNotEmpty()) {
            suggestions.add("- 查看考试作战板，了解近期考试安排")
        }
        if (recentNotes.isEmpty()) {
            suggestions.add("- 记录课程笔记，积累学习资料")
        }
        suggestions.add("- 在指挥中心执行跨域编排，获取个性化行动建议")
        suggestions.forEach { appendLine(it) }
        appendLine()

        appendLine("---")
        appendLine("*生成时间：${LocalDate.now().format(dateFormatter)}*")
    }
}
