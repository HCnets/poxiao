package com.poxiao.app.zhijing.domain.model

import java.time.LocalDate

/**
 * 知径领域模型。
 *
 * 设计原则：
 * - 纯 Kotlin，不依赖 Android / Room / Compose，便于单测与未来抽成 :core-memory；
 * - 所有时间统一用 epoch millis（UTC），日期统一用 [LocalDate]（设备本地时区）；
 * - 所有实体都带稳定 String id，便于跨库引用（笔记仍在主库，知径库只存 noteId）。
 */

/** 知识点卡：从一条笔记中抽取出的最小可复习单元。 */
data class KnowledgeCard(
    val id: String,
    val noteId: String,
    val courseName: String,
    val chapter: String?,
    val title: String,
    val summary: String,
    /** 必须能在原文中定位，用于"出处"回跳与题目校验。 */
    val sourceExcerpt: String,
    val sourceStart: Int,
    val sourceEnd: Int,
    /** 1=了解，2=理解，3=掌握；用于排程加权。 */
    val importance: Int = 2,
    /** 1=易，5=难；用于单卡耗时估算。 */
    val difficulty: Int = 3,
    val tags: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    init {
        require(id.isNotBlank()) { "card id must not be blank" }
        require(noteId.isNotBlank()) { "noteId must not be blank" }
        require(sourceStart >= 0 && sourceEnd >= sourceStart) { "invalid source span" }
        require(importance in 1..3) { "importance must be 1..3" }
        require(difficulty in 1..5) { "difficulty must be 1..5" }
        require(sourceExcerpt.isNotBlank()) { "sourceExcerpt must not be blank" }
    }
}

enum class QuestionType { CLOZE, SINGLE_CHOICE, TRUE_FALSE }

/**
 * 题目：答案必须可判分、可在原文定位。
 * [verified] 为 true 才允许进入学习队列；未通过 [QuestionVerifier] 的题一律丢弃。
 */
data class Question(
    val id: String,
    val cardId: String,
    val type: QuestionType,
    val stem: String,
    val answer: String,
    val options: List<String> = emptyList(),
    val explanation: String = "",
    val sourceExcerpt: String,
    val difficulty: Int = 3,
    val verified: Boolean = false,
    val generator: String = "rule-v1",
    val createdAt: Long = System.currentTimeMillis(),
) {
    init {
        require(id.isNotBlank()) { "question id must not be blank" }
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        require(stem.isNotBlank()) { "stem must not be blank" }
        require(answer.isNotBlank()) { "answer must not be blank" }
        require(type != QuestionType.SINGLE_CHOICE || options.size >= 2) {
            "single choice requires at least 2 options"
        }
    }
}

/** 三档反馈：忘了 / 模糊 / 记得（对应 AGAIN / HARD / GOOD；EASY 留给"太简单"）。 */
enum class ReviewGrade(val value: Int) {
    AGAIN(1), HARD(2), GOOD(3), EASY(4);

    companion object {
        fun from(value: Int): ReviewGrade = when (value) {
            1 -> AGAIN
            2 -> HARD
            3 -> GOOD
            else -> EASY
        }
    }
}

/**
 * 记忆状态：FSRS 风格的 DSR 三参数。
 * - stability：记忆稳定度（天），越大越不容易忘；
 * - difficulty：题目难度（1..10），越大越难；
 * - dueAt：下次到期时间（epoch millis）。
 */
data class MemoryState(
    val cardId: String,
    val stability: Double,
    val difficulty: Double,
    val dueAt: Long,
    val lastReviewAt: Long?,
    val reps: Int,
    val lapses: Int,
    val mastery: Double,
    val updatedAt: Long,
    /**
     * 生成该状态的调度器版本。
     * - "fsrs6-v1"：FSRS-6（默认）；
     * - "fsrs45-v1"：旧版 FSRS-4.5 兼容实现。
     *
     * 只做审计与迁移提示，不参与公式计算。
     */
    val schedulerVersion: String = "fsrs6-v1",
) {
    init {
        require(cardId.isNotBlank()) { "cardId must not be blank" }
        require(stability >= 0.0) { "stability must be >= 0" }
        require(difficulty in 1.0..10.0) { "difficulty must be 1..10" }
        require(reps >= 0) { "reps must be >= 0" }
        require(lapses >= 0) { "lapses must be >= 0" }
        require(mastery in 0.0..1.0) { "mastery must be 0..1" }
    }

    fun isDue(now: Long): Boolean = dueAt <= now
}

/** 考试目标：用户输入"11-28 数据结构期末"，系统据此倒排。 */
data class ExamTarget(
    val id: String,
    val title: String,
    val courseName: String,
    val examDate: LocalDate,
    val dailyMinutes: Int = 20,
    val sourceEventId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    init {
        require(id.isNotBlank()) { "exam target id must not be blank" }
        require(title.isNotBlank()) { "title must not be blank" }
        require(courseName.isNotBlank()) { "courseName must not be blank" }
        require(dailyMinutes in 5..240) { "dailyMinutes must be 5..240" }
    }
}

/** 真题来源：公开 / 教师授权 / 自建仿真题。只允许这三档入库。 */
enum class SourceType { PUBLIC, AUTHORIZED, SELF_BUILT }

/**
 * 真题考点映射。
 *
 * 注意：只存"哪一年、哪门课、考了哪个知识点、权重多少、来源是什么"，
 * **不存题面、不存答案**，从设计上规避版权与学术诚信风险。
 */
data class ExamPoint(
    val id: String,
    val examTargetId: String,
    val year: Int,
    val courseName: String,
    val cardId: String?,
    val weight: Double = 1.0,
    val sourceType: SourceType = SourceType.SELF_BUILT,
    val sourceRef: String = "",
) {
    init {
        require(id.isNotBlank()) { "exam point id must not be blank" }
        require(year in 1980..2100) { "year out of range" }
        require(weight > 0.0) { "weight must be > 0" }
    }
}

/** 一次作答记录，用于掌握度与证据链。 */
data class AnswerRecord(
    val id: String,
    val questionId: String,
    val cardId: String,
    val grade: ReviewGrade,
    val correct: Boolean,
    val latencyMs: Long,
    val answeredAt: Long = System.currentTimeMillis(),
    /** 本次作答写入的调度器版本；老数据为 null，读取方按 FSRS-4.5 兼容解释。 */
    val schedulerVersion: String? = null,
) {
    init {
        require(latencyMs >= 0) { "latencyMs must be >= 0" }
    }
}

/** 计划项类型：到期复习 / 新卡练习 / 考前模拟。 */
enum class PlanItemKind { REVIEW, PRACTICE, EXAM_SIM }

enum class PlanItemStatus { PENDING, DONE, SKIPPED }

/** 计划项：一条"今天做什么"，带原因，便于评委/用户理解。 */
data class PlanItem(
    val id: String,
    val planDate: LocalDate,
    val cardId: String,
    val questionId: String?,
    val kind: PlanItemKind,
    val minutes: Int,
    val priority: Double,
    val reason: String,
    val status: PlanItemStatus = PlanItemStatus.PENDING,
) {
    init {
        require(id.isNotBlank()) { "plan item id must not be blank" }
        require(minutes in 1..120) { "minutes must be 1..120" }
    }
}

/** 一天的路径。同输入必须同输出（确定性）。 */
data class DailyPlan(
    val date: LocalDate,
    val items: List<PlanItem>,
    val totalMinutes: Int,
    val overloaded: Boolean,
    val summary: String = "",
    /** 预留的缓冲分钟数；60 分钟基线默认留 10%–15%。 */
    val bufferMinutes: Int = 0,
    /** 新学分钟数，供 UI 展示三类时间分配。 */
    val newMinutes: Int = 0,
    /** 到期复习分钟数。 */
    val reviewMinutes: Int = 0,
    /** 刷题/模拟分钟数。 */
    val practiceMinutes: Int = 0,
    /** 到期复习积压占每日预算的比例；>0.5 时新学暂停。 */
    val backlogRatio: Double = 0.0,
    /** 是否为 5 分钟最低版计划。 */
    val minimumMode: Boolean = false,
    /** 因预算不足被顺延的到期卡数量。 */
    val deferredReviews: Int = 0,
)

/** 单卡证据快照。 */
data class CardEvidence(
    val cardId: String,
    val title: String,
    val mastery: Double,
    val reps: Int,
    val lapses: Int,
    val nextDueAt: Long?,
)

/** 真题覆盖：有多少映射考点已达到掌握阈值。 */
data class ExamCoverage(
    val examTargetId: String,
    val totalPoints: Int,
    val coveredPoints: Int,
    val coverage: Double,
    val weakPoints: List<ExamPoint>,
)

/** 作答聚合，供掌握度计算使用。 */
data class AnswerStats(
    val cardId: String,
    val total: Int,
    val correct: Int,
    val avgLatencyMs: Long,
    val lastAnsweredAt: Long?,
) {
    val accuracy: Double
        get() = if (total == 0) 0.0 else correct.toDouble() / total
}

/** 学习引擎配置。所有参数集中在此，便于测试与产品调参。 */
data class ZhijingConfig(
    /** 目标保持率：越高复习越频繁。默认 0.9，考前会自动提高。 */
    val desiredRetention: Double = 0.9,
    /** 每日容量折损：课表冲突、切换成本。 */
    val dailyCapacityFactor: Double = 0.8,
    /** 单课程每日最多占用比例。 */
    val maxCourseSharePerDay: Double = 0.5,
    /** 单卡耗时下限/上限（分钟）。 */
    val minCardMinutes: Int = 3,
    val maxCardMinutes: Int = 15,
    /** 新卡占比上限（防止一天全是新卡）。 */
    val maxNewCardShare: Double = 0.4,
    /** 掌握阈值：达到后可不上考场？用于真题覆盖统计。 */
    val masteryThreshold: Double = 0.7,
    /** 考前多少天进入"只做真题模拟 + 错题"模式。 */
    val examSprintDays: Int = 2,
) {
    init {
        require(desiredRetention in 0.7..0.99) { "desiredRetention must be 0.7..0.99" }
        require(dailyCapacityFactor in 0.3..1.0) { "dailyCapacityFactor must be 0.3..1.0" }
        require(maxCourseSharePerDay in 0.2..1.0) { "maxCourseSharePerDay must be 0.2..1.0" }
        require(minCardMinutes in 1..30) { "minCardMinutes must be 1..30" }
        require(maxCardMinutes in minCardMinutes..60) { "maxCardMinutes must be >= minCardMinutes" }
        require(maxNewCardShare in 0.0..1.0) { "maxNewCardShare must be 0..1" }
        require(masteryThreshold in 0.0..1.0) { "masteryThreshold must be 0..1" }
        require(examSprintDays in 0..14) { "examSprintDays must be 0..14" }
    }
}
