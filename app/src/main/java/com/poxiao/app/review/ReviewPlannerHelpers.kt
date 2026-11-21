package com.poxiao.app.review

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max

/**
 * 复习计划域纯函数 helper 集合。
 *
 * 从 ReviewPlannerScreen.kt 提取，职责：
 * - 考试信号加载与匹配
 * - 空档推荐加载与解析
 * - 优先级评分与归因
 * - 掌握度计算与标签
 * - 趋势/画像/回顾构建
 * - 数据归一化
 *
 * 全部为纯函数，无 UI 依赖，无副作用。
 */
internal object ReviewPlannerHelpers {

    private val REVIEW_SLOT_CLOCK_REGEX = Regex("""(\d{1,2}:\d{2})""")
    private val REVIEW_WHITESPACE_REGEX = Regex("\\s+")

    // ═══════════════════════════════════════════════════════════════
    // 掌握度
    // ═══════════════════════════════════════════════════════════════

    fun effectiveMastery(item: ReviewItem): Float {
        val mastery = item.mastery.takeIf { it.isFinite() } ?: 0f
        val bias = item.masteryBias.takeIf { it.isFinite() } ?: 0f
        return (mastery + bias).coerceIn(0f, 1f)
    }

    fun averageMasteryOf(items: List<ReviewItem>): Float {
        if (items.isEmpty()) return 0f
        return items.map { effectiveMastery(it) }.average().toFloat()
    }

    fun masteryLabel(value: Float): String {
        return when {
            value >= 0.9f -> "稳定"
            value >= 0.65f -> "清晰"
            value >= 0.35f -> "待巩固"
            else -> "易遗忘"
        }
    }

    fun stageLabel(item: ReviewItem): String = "第 ${item.stageIndex + 1} 轮"

    // ═══════════════════════════════════════════════════════════════
    // 到期标签
    // ═══════════════════════════════════════════════════════════════

    fun dueLabel(nextReviewAt: Long): String {
        val today = LocalDate.now()
        val dueDate = Instant.ofEpochMilli(nextReviewAt).atZone(defaultZoneId()).toLocalDate()
        return when {
            dueDate.isBefore(today) -> "已逾期"
            dueDate == today -> "今天"
            dueDate == today.plusDays(1) -> "明天"
            else -> "${ChronoUnit.DAYS.between(today, dueDate)} 天后"
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // 时间格式化
    // ═══════════════════════════════════════════════════════════════

    fun formatDateTime(time: Long): String {
        if (time <= 0L) return "尚未同步"
        return Instant.ofEpochMilli(time).atZone(defaultZoneId()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
    }

    fun formatSyncTime(dateTime: LocalDateTime): String {
        return dateTime.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
    }

    fun defaultZoneId(): ZoneId = ZoneId.systemDefault()

    // ═══════════════════════════════════════════════════════════════
    // 优先级评分
    // ═══════════════════════════════════════════════════════════════

    fun reviewPriorityScore(
        item: ReviewItem,
        examSignals: List<ReviewExamSignal>,
    ): Int {
        val today = LocalDate.now()
        val dueDate = Instant.ofEpochMilli(item.nextReviewAt).atZone(defaultZoneId()).toLocalDate()
        val overdueDays = max(0, ChronoUnit.DAYS.between(dueDate, today).toInt())
        val dueSoonBoost = when {
            dueDate.isBefore(today) -> 30
            dueDate == today -> 22
            dueDate == today.plusDays(1) -> 14
            else -> 6
        }
        val masteryPenalty = ((1f - effectiveMastery(item)).coerceIn(0f, 1f) * 30f).toInt()
        val stageBoost = max(0, 8 - item.stageIndex * 2)
        val importanceBoost = item.importance.score
        val errorBoost = if (item.errorProne) 18 else 0
        val examBoost = examSignals
            .filter {
                item.courseName.contains(it.title, true) ||
                    it.title.contains(item.courseName, true) ||
                    item.noteTitle.contains(it.title, true) ||
                    it.title.contains(item.noteTitle, true)
            }
            .map { signal ->
                val days = ChronoUnit.DAYS.between(today, signal.date).toInt()
                when {
                    days < 0 -> 0
                    days <= 1 -> if (signal.type == "考试") 34 else 26
                    days <= 3 -> if (signal.type == "考试") 24 else 18
                    days <= 7 -> 12
                    else -> 0
                }
            }
            .maxOrNull() ?: 0
        return overdueDays * 12 + dueSoonBoost + masteryPenalty + stageBoost + importanceBoost + errorBoost + examBoost + item.recommendedMinutes / 5
    }

    fun buildReviewPriorityReason(
        item: ReviewItem,
        examSignals: List<ReviewExamSignal>,
    ): String {
        val duePart = when (dueLabel(item.nextReviewAt)) {
            "已逾期" -> "这条知识点已经逾期"
            "今天" -> "这条知识点今天就该复习"
            "明天" -> "这条知识点明天即将到点"
            else -> "这条知识点进入了近期窗口"
        }
        val masteryPart = when {
            effectiveMastery(item) < 0.35f -> "当前记忆仍然偏弱"
            effectiveMastery(item) < 0.65f -> "当前还处在待巩固阶段"
            else -> "当前已经有一定记忆基础"
        }
        val examPart = examSignals.firstOrNull {
            item.courseName.contains(it.title, true) ||
                it.title.contains(item.courseName, true) ||
                item.noteTitle.contains(it.title, true) ||
                it.title.contains(item.noteTitle, true)
        }?.let { signal ->
            val days = ChronoUnit.DAYS.between(LocalDate.now(), signal.date).toInt()
            "，而且 ${signal.type}《${signal.title}》${if (days <= 0) "已进入处理窗口" else "还有 ${days} 天"}。"
        }.orEmpty()
        return "${item.courseName} · ${item.noteTitle}。$duePart，$masteryPart，建议先投入 ${item.recommendedMinutes} 分钟$examPart"
    }

    fun findMatchingExamSignal(
        item: ReviewItem,
        examSignals: List<ReviewExamSignal>,
    ): ReviewExamSignal? {
        return examSignals.firstOrNull {
            item.courseName.contains(it.title, true) ||
                it.title.contains(item.courseName, true) ||
                item.noteTitle.contains(it.title, true) ||
                it.title.contains(item.noteTitle, true)
        }
    }

    fun buildExamSignalLabel(signal: ReviewExamSignal): String {
        val days = ChronoUnit.DAYS.between(LocalDate.now(), signal.date).toInt()
        return when {
            days < 0 -> "已进入窗口"
            days == 0 -> "今天"
            days == 1 -> "明天"
            else -> "$days 天后"
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // 考试信号加载
    // ═══════════════════════════════════════════════════════════════

    fun loadReviewExamSignals(
        context: Context,
        reviewItems: List<ReviewItem>,
    ): List<ReviewExamSignal> {
        val primaryPrefs = context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE)
        val fallbackPrefs = context.getSharedPreferences("schedule_cache", Context.MODE_PRIVATE)
        val raw = primaryPrefs.getString("schedule_extra_events_v1", "").orEmpty()
            .ifBlank { fallbackPrefs.getString("schedule_extra_events_v1", "").orEmpty() }
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            val existingCourses = reviewItems.map { it.courseName }.distinct()
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val type = item.optString("type").orEmpty()
                    if (type != "考试" && type != "作业" && type != "复习") continue
                    val title = item.optString("title").orEmpty()
                    if (title.isBlank()) continue
                    val date = runCatching { LocalDate.parse(item.optString("date")) }.getOrNull() ?: continue
                    val matchesExisting = existingCourses.any { course ->
                        course.contains(title, true) || title.contains(course, true)
                    }
                    if (!matchesExisting) continue
                    add(
                        ReviewExamSignal(
                            title = title,
                            type = type,
                            date = date,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    // ═══════════════════════════════════════════════════════════════
    // 空档推荐
    // ═══════════════════════════════════════════════════════════════

    fun loadReviewFreeSlots(
        primaryPrefs: android.content.SharedPreferences,
        fallbackPrefs: android.content.SharedPreferences,
    ): List<ReviewFreeSlotSuggestion> {
        val raw = primaryPrefs.getString("schedule_cache_v1", "").orEmpty()
            .ifBlank { fallbackPrefs.getString("schedule_cache_v1", "").orEmpty() }
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val root = org.json.JSONObject(raw)
            val schedule = root.optJSONObject("weekSchedule") ?: return@runCatching emptyList()
            val days = schedule.optJSONArray("days") ?: return@runCatching emptyList()
            val timeSlots = schedule.optJSONArray("timeSlots") ?: return@runCatching emptyList()
            val courses = schedule.optJSONArray("courses") ?: return@runCatching emptyList()
            val today = LocalDate.now()
            val occupied = mutableMapOf<String, MutableSet<Int>>()
            for (ci in 0 until courses.length()) {
                val course = courses.optJSONObject(ci) ?: continue
                val dow = course.optInt("dayOfWeek")
                val major = course.optInt("majorIndex")
                occupied.getOrPut(dow.toString()) { mutableSetOf() }.add(major)
            }
            val result = mutableListOf<ReviewFreeSlotSuggestion>()
            for (di in 0 until days.length()) {
                val day = days.optJSONObject(di) ?: continue
                val dow = day.optInt("weekDay")
                val fullDate = day.optString("fullDate").orEmpty().ifBlank { day.optString("date").orEmpty() }
                val date = runCatching { LocalDate.parse(fullDate) }.getOrNull() ?: continue
                if (date.isBefore(today) || date.isAfter(today.plusDays(6))) continue
                val dayLabel = day.optString("label").orEmpty()
                val taken = occupied[dow.toString()].orEmpty()
                for (si in 0 until timeSlots.length()) {
                    val slot = timeSlots.optJSONObject(si) ?: continue
                    val major = slot.optInt("majorIndex")
                    if (major in taken) continue
                    val slotLabel = slot.optString("label").orEmpty()
                    val timeRange = slot.optString("timeRange").orEmpty()
                    result.add(
                        ReviewFreeSlotSuggestion(
                            dayLabel = dayLabel,
                            date = fullDate,
                            slotLabel = slotLabel,
                            timeRange = timeRange,
                        ),
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    fun parseReviewFreeSlotStart(slot: ReviewFreeSlotSuggestion): Long? {
        val date = runCatching { LocalDate.parse(slot.date) }.getOrNull() ?: return null
        val startText = REVIEW_SLOT_CLOCK_REGEX.find(slot.timeRange)?.groupValues?.getOrNull(1) ?: return null
        val (hour, minute) = startText.split(":").mapNotNull { it.toIntOrNull() }.let {
            if (it.size == 2) it[0] to it[1] else return null
        }
        return runCatching {
            date.atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
                .atZone(defaultZoneId())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }

    // ═══════════════════════════════════════════════════════════════
    // 趋势 / 画像 / 回顾
    // ═══════════════════════════════════════════════════════════════

    fun buildReviewTrend(items: List<ReviewItem>): List<ReviewTrendPoint> {
        val today = LocalDate.now()
        return (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val completed = items.count {
                it.lastReviewedAt > 0 && Instant.ofEpochMilli(it.lastReviewedAt).atZone(defaultZoneId()).toLocalDate() == day
            }
            val total = max(
                completed,
                items.count {
                    val dueDate = Instant.ofEpochMilli(it.nextReviewAt).atZone(defaultZoneId()).toLocalDate()
                    dueDate == day
                },
            )
            ReviewTrendPoint(
                label = day.format(DateTimeFormatter.ofPattern("M/d")),
                total = total,
                completed = completed,
            )
        }
    }

    fun buildReviewCalendarDays(items: List<ReviewItem>): List<ReviewCalendarDay> {
        val today = LocalDate.now()
        return (0..13).map { offset ->
            val date = today.plusDays(offset.toLong())
            val dayItems = items.filter {
                Instant.ofEpochMilli(it.nextReviewAt).atZone(defaultZoneId()).toLocalDate() == date
            }
            ReviewCalendarDay(
                date = date,
                dueCount = dayItems.size,
                completedCount = dayItems.count {
                    it.lastReviewedAt > 0 &&
                        Instant.ofEpochMilli(it.lastReviewedAt).atZone(defaultZoneId()).toLocalDate() == date
                },
                overdueCount = dayItems.count {
                    it.nextReviewAt <= System.currentTimeMillis() && it.lastReviewedAt < it.nextReviewAt
                },
            )
        }
    }

    fun buildCoursePortraits(items: List<ReviewItem>): List<ReviewCoursePortrait> {
        val now = System.currentTimeMillis()
        return items.groupBy { it.courseName }
            .map { (courseName, courseItems) ->
                val importantCount = courseItems.count { it.importance != ReviewImportance.Standard }
                val coreCount = courseItems.count { it.importance == ReviewImportance.Core }
                val errorCount = courseItems.count { it.errorProne }
                val qualityScore = courseItems.fold(0) { acc, item ->
                    acc + (item.importance.score / 4) + if (item.errorProne) 8 else 0
                }
                ReviewCoursePortrait(
                    courseName = courseName,
                    totalCount = courseItems.size,
                    dueCount = courseItems.count { it.nextReviewAt <= now },
                    averageMastery = averageMasteryOf(courseItems),
                    plannedMinutes = courseItems.map { it.recommendedMinutes }.sum(),
                    importantCount = importantCount,
                    coreCount = coreCount,
                    errorCount = errorCount,
                    qualityScore = qualityScore,
                )
            }
            .sortedWith(
                compareByDescending<ReviewCoursePortrait> { it.dueCount }
                    .thenByDescending { it.totalCount }
                    .thenBy { it.courseName },
            )
    }

    fun buildCourseRetrospectives(
        items: List<ReviewItem>,
        examSignals: List<ReviewExamSignal>,
    ): List<ReviewCourseRetrospective> {
        val now = System.currentTimeMillis()
        return items.groupBy { it.courseName }
            .map { (courseName, courseItems) ->
                val focusItem = courseItems.maxByOrNull { item ->
                    reviewPriorityScore(item, examSignals)
                }
                ReviewCourseRetrospective(
                    courseName = courseName,
                    dueCount = courseItems.count { it.nextReviewAt <= now },
                    errorCount = courseItems.count { it.errorProne },
                    coreCount = courseItems.count { it.importance == ReviewImportance.Core },
                    plannedMinutes = courseItems.map { it.recommendedMinutes }.sum(),
                    averageMastery = averageMasteryOf(courseItems),
                    focusItem = focusItem,
                )
            }
            .sortedWith(
                compareByDescending<ReviewCourseRetrospective> { it.dueCount + it.errorCount }
                    .thenByDescending { it.coreCount }
                    .thenByDescending { it.plannedMinutes }
                    .thenBy { it.courseName },
            )
            .take(4)
    }

    // ═══════════════════════════════════════════════════════════════
    // 数据归一化
    // ═══════════════════════════════════════════════════════════════

    fun normalizeReviewItems(items: List<ReviewItem>): List<ReviewItem> {
        if (items.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val seenNoteIds = linkedSetOf<String>()
        val usedIds = linkedSetOf<String>()
        return items.mapIndexedNotNull { index, raw ->
            val noteId = raw.noteId.ifBlank { "legacy-note-$index" }
            if (!seenNoteIds.add(noteId)) {
                return@mapIndexedNotNull null
            }
            val baseId = raw.id.ifBlank { "review-$noteId" }
            var resolvedId = baseId
            var suffix = 1
            while (!usedIds.add(resolvedId)) {
                resolvedId = "$baseId-$suffix"
                suffix += 1
            }
            val noteTitle = raw.noteTitle.ifBlank { raw.sourceTitle.ifBlank { "未命名知识点" } }
            val sourceTitle = raw.sourceTitle.ifBlank { noteTitle }
            val courseName = raw.courseName.ifBlank { "未分类课程" }
            val createdAt = raw.createdAt.coerceAtLeast(0L).takeIf { it > 0L } ?: now
            val noteUpdatedAt = raw.noteUpdatedAt.coerceAtLeast(0L).takeIf { it > 0L } ?: createdAt
            raw.copy(
                id = resolvedId,
                noteId = noteId,
                sourceTitle = sourceTitle,
                courseName = courseName,
                noteTitle = noteTitle,
                teacher = raw.teacher.trim(),
                tags = raw.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                excerpt = raw.excerpt.ifBlank { buildExcerpt(noteTitle) },
                noteUpdatedAt = noteUpdatedAt,
                createdAt = createdAt,
                stageIndex = raw.stageIndex.coerceIn(0, ReviewIntervals.lastIndex),
                reviewCount = raw.reviewCount.coerceAtLeast(0),
                lastReviewedAt = raw.lastReviewedAt.coerceAtLeast(0L),
                nextReviewAt = raw.nextReviewAt.coerceAtLeast(0L).takeIf { it > 0L } ?: noteUpdatedAt,
                mastery = raw.mastery.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.12f,
                masteryBias = raw.masteryBias.takeIf { it.isFinite() }?.coerceIn(-0.4f, 0.4f) ?: 0f,
                recommendedMinutes = raw.recommendedMinutes.coerceIn(15, 45),
            )
        }.sortedWith(
            compareBy<ReviewItem> { it.nextReviewAt }
                .thenBy { it.courseName }
                .thenBy { it.noteTitle },
        )
    }

    // ═══════════════════════════════════════════════════════════════
    // 摘要与建议
    // ═══════════════════════════════════════════════════════════════

    fun nextReviewSuggestionText(item: ReviewItem): String {
        return "${formatDateTime(item.nextReviewAt)} 回看《${item.noteTitle}》，建议继续投入 ${item.recommendedMinutes} 分钟。"
    }

    // ═══════════════════════════════════════════════════════════════
    // 内部辅助
    // ═══════════════════════════════════════════════════════════════

    private fun buildExcerpt(content: String): String {
        val normalized = content.replace("\r", "").trim()
        if (normalized.isBlank()) return "这条笔记还没有正文摘要，建议补充课堂重点、概念和易错点。"
        val line = normalized.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim()
        return if (line.length <= 72) line else line.take(72) + "…"
    }
}
