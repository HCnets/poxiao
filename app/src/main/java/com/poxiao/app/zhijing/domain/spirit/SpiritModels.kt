package com.poxiao.app.zhijing.domain.spirit

/**
 * 晓灵成长层模型。
 *
 * 设计原则：
 * - 纯 Kotlin，不依赖 Android / Compose / Room，便于单测；
 * - 经验只能来自真实学习事件（复习完成、答对、连续天数、考试计划完成），
 *   [SpiritProgress.experience] 只应由 [SpiritEventReducer] 写入；
 * - 同一个 identitySeed 永远生成同一个基因组，学习行为只影响成长强度，
 *   不会重掷种族、体型、配色等形态特征。
 */

/** 由真实学习记录折算出的成长指标，只用于心情/建议，不直接产生经验。 */
data class SpiritMetrics(
    val reviewsCompleted: Int = 0,
    val correctReviews: Int = 0,
    val incorrectReviews: Int = 0,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val examPlansCompleted: Int = 0,
    val planItemsCompleted: Int = 0,
    val todayPlanTotal: Int = 0,
    val todayPlanDone: Int = 0,
    val lastActivityAt: Long? = null,
) {
    /** 正确率（整数百分比），没有作答记录时为 0。 */
    val accuracyPercent: Int
        get() = if (reviewsCompleted <= 0) {
            0
        } else {
            (correctReviews.toLong() * 100L / reviewsCompleted.toLong())
                .toInt()
                .coerceIn(0, 100)
        }

    /** 今日计划剩余项，永不为负。 */
    val todayPlanRemaining: Int
        get() = (todayPlanTotal - todayPlanDone).coerceAtLeast(0)

    /** 今日仍未完成的真实计划项（来自日课同步，不产生经验）。 */
    val dueToday: Int
        get() = todayPlanRemaining

    /** 已答错、值得回看的真实复习次数；只作提醒依据，不折算经验。 */
    val overdueReviews: Int
        get() = incorrectReviews.coerceAtLeast(0)

    /** 是否已经有任何真实学习行为。 */
    val hasActivity: Boolean
        get() = reviewsCompleted > 0 || currentStreakDays > 0 || examPlansCompleted > 0
}

/**
 * 灵宠成长账本，可被数据层持久化。
 *
 * 注意：这里没有“时间衰减”和“自动增长”。所有字段的增量都来自
 * [SpiritEventReducer] 对真实事件的归约，避免凭空发 XP。
 */
data class SpiritProgress(
    val experience: Int = 0,
    val reviewsCompleted: Int = 0,
    val correctReviews: Int = 0,
    val incorrectReviews: Int = 0,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    /** 已发放过连续天数经验的最高天数，用于防止重复发奖/刷 XP。 */
    val awardedStreakDays: Int = 0,
    val examPlansCompleted: Int = 0,
    val planItemsCompleted: Int = 0,
    /** 已发放过完成经验的考试目标 id，按最近完成时间去重。 */
    val completedExamTargetIds: List<String> = emptyList(),
    /** 今日计划快照，由网关在加载日课时同步，不产生经验。 */
    val todayPlanTotal: Int = 0,
    val todayPlanDone: Int = 0,
    val lastEventAt: Long? = null,
) {
    /** 同步今日计划快照；只影响心情/建议，不改变经验。 */
    fun withTodayPlan(total: Int, done: Int): SpiritProgress {
        val safeTotal = total.coerceAtLeast(0)
        val safeDone = done.coerceAtLeast(0).coerceAtMost(safeTotal)
        return copy(todayPlanTotal = safeTotal, todayPlanDone = safeDone)
    }

    /** 转成只读指标，供心情/建议 Planner 使用。 */
    fun toMetrics(): SpiritMetrics = SpiritMetrics(
        reviewsCompleted = reviewsCompleted.coerceAtLeast(0),
        correctReviews = correctReviews.coerceAtLeast(0),
        incorrectReviews = incorrectReviews.coerceAtLeast(0),
        currentStreakDays = currentStreakDays.coerceAtLeast(0),
        bestStreakDays = bestStreakDays.coerceAtLeast(0),
        examPlansCompleted = examPlansCompleted.coerceAtLeast(0),
        planItemsCompleted = planItemsCompleted.coerceAtLeast(0),
        todayPlanTotal = todayPlanTotal.coerceAtLeast(0),
        todayPlanDone = todayPlanDone.coerceAtLeast(0).coerceAtMost(todayPlanTotal.coerceAtLeast(0)),
        lastActivityAt = lastEventAt,
    )
}

/** 心情：一个可读标签 + 一句原因，直接用于日课首页/答题反馈。 */
data class SpiritMood(
    val label: String,
    val reason: String,
)

/** 提醒类型，全部来自真实学习记录。 */
enum class SpiritReminderKind {
    WAKE_UP,
    DUE_TODAY,
    OVERDUE_REVIEW,
    KEEP_STREAK,
    PLAN_DONE,
    STEADY,
}

/**
 * 温和提醒：标题 + 一句可执行的小提示。
 *
 * 只由 [SpiritReminderPlanner] 生成，不携带经验/奖励字段，
 * 从结构上保证提醒不会虚构 XP。
 */
data class SpiritReminder(
    val kind: SpiritReminderKind,
    val label: String,
    val detail: String,
) {
    companion object {
        val Default: SpiritReminder = SpiritReminder(
            kind = SpiritReminderKind.STEADY,
            label = "安静陪伴",
            detail = "学习记录正在积累，晓灵会继续陪着你。",
        )
    }
}

/** 下一步建议的落点，由 UI/ViewModel 决定具体跳转或动作。 */
enum class SpiritActionTarget {
    START_REVIEW,
    CONTINUE_REVIEW,
    REVIEW_MISTAKES,
    CONTINUE_TODAY_PLAN,
    VIEW_PROGRESS,
}

/** 建议：标题 + 为什么 + 按钮文案 + 动作落点。 */
data class SpiritSuggestion(
    val headline: String,
    val growthReason: String,
    val actionLabel: String,
    val actionTarget: SpiritActionTarget,
)

/**
 * 晓灵对外暴露的只读状态。
 *
 * [visualSeed] 只由 identitySeed + 阶段 + 基因组版本组成，同输入永远同输出；
 * [assetKey] / [spriteName] 是稳定命名锚点，[illustrationName] 对应真实 PNG。
 */
data class SpiritState(
    val identitySeed: String,
    val genome: SpiritGenome,
    val name: String = DEFAULT_NAME,
    val level: Int,
    val experience: Int,
    val metrics: SpiritMetrics,
    val stage: Int,
    val stageName: String,
    val stageProgressPercent: Int,
    val evolutionReady: Boolean,
    val evolutionFeedback: String,
    val moodLabel: String,
    val moodReason: String,
    val energy: Int,
    val maxEnergy: Int,
    val bond: Int,
    val maxBond: Int,
    val suggestion: String,
    val reason: String,
    val primaryActionLabel: String,
    val primaryActionTarget: SpiritActionTarget,
    val visualSeed: String,
    val species: String,
    val elementName: String,
    val personalityName: String,
    val assetKey: String,
    val spriteName: String,
    val reminder: SpiritReminder = SpiritReminder.Default,
) {
    /** 兼容简写：exp == experience。 */
    val exp: Int get() = experience

    /** 兼容简写：mood == moodLabel。 */
    val mood: String get() = moodLabel

    /** 与领域资源目录一致的插画名，可直接映射到 drawable。 */
    val illustrationName: String
        get() = SpiritIllustrationCatalog.illustrationFor(genome.familyKey, stage).drawableName

    /** 用于紧凑展示的一行摘要。 */
    val stageSummary: String get() = "$stageName · $stageProgressPercent%"

    companion object {
        const val DEFAULT_NAME: String = "晓灵"
    }
}

/**
 * 把可能损坏的持久化数据夹紧到合法范围。
 *
 * 只做防御性归一化，不产生任何经验。
 */
internal fun SpiritProgress.normalized(): SpiritProgress {
    val safeTotal = todayPlanTotal.coerceAtLeast(0)
    return copy(
        experience = experience.coerceAtLeast(0),
        reviewsCompleted = reviewsCompleted.coerceAtLeast(0),
        correctReviews = correctReviews.coerceAtLeast(0),
        incorrectReviews = incorrectReviews.coerceAtLeast(0),
        currentStreakDays = currentStreakDays.coerceAtLeast(0),
        bestStreakDays = bestStreakDays.coerceAtLeast(0),
        awardedStreakDays = awardedStreakDays.coerceAtLeast(0),
        examPlansCompleted = examPlansCompleted.coerceAtLeast(0),
        planItemsCompleted = planItemsCompleted.coerceAtLeast(0),
        todayPlanTotal = safeTotal,
        todayPlanDone = todayPlanDone.coerceAtLeast(0).coerceAtMost(safeTotal),
    )
}

/**
 * 资源名映射，不依赖 Android R。
 *
 * [DAWNFOX_SPRITES] 是早期固定 sprite 命名，保留用于兼容旧数据；
 * 实际 PNG 资源由 [SpiritIllustrationCatalog] 选择，并通过
 * `drawable-nodpi/spirit_*.png` + `painterResource` 渲染。
 */
object SpiritAssetCatalog {

    val DAWNFOX_SPRITES: List<String> = listOf(
        "dawnfox_stage_0_egg",
        "dawnfox_stage_1_tiny",
        "dawnfox_stage_2_studyling",
        "dawnfox_stage_3_partner",
        "dawnfox_stage_4_advanced",
        "dawnfox_stage_5_guardian",
        "dawnfox_stage_6_starlit",
        "dawnfox_stage_7_mythic",
    )

    /** 8 个阶段对应的稳定图片名；未知家族使用通用命名。 */
    fun spriteName(familyKey: String, stage: Int): String {
        val normalizedStage = stage.coerceIn(0, SpiritStagePlanner.MAX_STAGE)
        return when (familyKey) {
            "dawnfox" -> DAWNFOX_SPRITES[normalizedStage]
            else -> "${familyKey}_stage_$normalizedStage"
        }
    }
}
