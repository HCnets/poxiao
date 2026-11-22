package com.poxiao.app.zhijing.domain.spirit

/**
 * 把成长账本 + 种子组装成 UI 可直接渲染的 [SpiritState]。
 *
 * 这里不累加经验：experience 已经由 [SpiritEventReducer] 根据真实事件写好。
 * StateBuilder 只负责确定性派生（等级、阶段、能量、羁绊、心情、建议、资源名）。
 */
class SpiritStateBuilder(
    private val stagePlanner: SpiritStagePlanner = SpiritStagePlanner(),
    private val moodPlanner: SpiritMoodPlanner = SpiritMoodPlanner(),
    private val suggestionPlanner: SpiritSuggestionPlanner = SpiritSuggestionPlanner(),
    private val genomePlanner: SpiritGenomePlanner = SpiritGenomePlanner(),
    private val reminderPlanner: SpiritReminderPlanner = SpiritReminderPlanner(),
) {

    fun build(
        progress: SpiritProgress,
        identitySeed: String = SpiritGenomePlanner.DEFAULT_IDENTITY_SEED,
    ): SpiritState {
        val normalized = progress.normalized()
        val experience = normalized.experience
        val stageState = stagePlanner.plan(experience)
        val genome = genomePlanner.hatch(identitySeed)
        val metrics = normalized.toMetrics()
        val mood = moodPlanner.plan(metrics)
        val suggestion = suggestionPlanner.plan(metrics)
        val reminder = reminderPlanner.plan(metrics)
        val level = 1 + (experience / EXPERIENCE_PER_LEVEL)
        val maxEnergy = BASE_MAX_ENERGY + stageState.stage * ENERGY_PER_STAGE
        val maxBond = BASE_MAX_BOND + stageState.stage * BOND_PER_STAGE
        val energy = calculateEnergy(metrics).coerceIn(0, maxEnergy)
        val bond = calculateBond(metrics).coerceIn(0, maxBond)

        return SpiritState(
            identitySeed = genome.identitySeed,
            genome = genome,
            name = SpiritState.DEFAULT_NAME,
            level = level,
            experience = experience,
            metrics = metrics,
            stage = stageState.stage,
            stageName = stageState.stageName,
            stageProgressPercent = stageState.stageProgressPercent,
            evolutionReady = stageState.evolutionReady,
            evolutionFeedback = stageState.evolutionFeedback,
            moodLabel = mood.label,
            moodReason = mood.reason,
            energy = energy,
            maxEnergy = maxEnergy,
            bond = bond,
            maxBond = maxBond,
            suggestion = suggestion.headline,
            reason = if (metrics.hasActivity) suggestion.growthReason else mood.reason,
            primaryActionLabel = suggestion.actionLabel,
            primaryActionTarget = suggestion.actionTarget,
            visualSeed = "${genome.identitySeed}|stage:${stageState.stage}|genome:${genome.version}",
            species = speciesName(genome.familyKey),
            elementName = chineseElementName(genome.elementKey),
            personalityName = chinesePersonalityName(genome.temperamentKey),
            assetKey = buildAssetKey(genome, stageState.stage),
            spriteName = SpiritAssetCatalog.spriteName(genome.familyKey, stageState.stage),
            reminder = reminder,
        )
    }

    /** 只读指标，供 ViewModel/测试单独使用。 */
    fun metricsOf(progress: SpiritProgress): SpiritMetrics = progress.normalized().toMetrics()

    private fun calculateEnergy(metrics: SpiritMetrics): Int {
        return metrics.reviewsCompleted +
            metrics.correctReviews * 2 +
            metrics.currentStreakDays * 2 +
            metrics.examPlansCompleted * 5
    }

    private fun calculateBond(metrics: SpiritMetrics): Int {
        return metrics.reviewsCompleted +
            metrics.correctReviews +
            metrics.currentStreakDays +
            metrics.examPlansCompleted * 2
    }

    private fun buildAssetKey(genome: SpiritGenome, stage: Int): String {
        return listOf(
            "spirit/${genome.familyKey}",
            "stage_$stage",
            "body_${genome.bodyShapeKey}",
            "face_${genome.faceStyleKey}",
            "palette_${genome.paletteKey}",
        ).joinToString(separator = "/")
    }

    private fun speciesName(familyKey: String): String {
        return when (familyKey) {
            "dawnfox" -> "晓灵狐系学习灵"
            "bookcat" -> "书猫系学习灵"
            "cloudrabbit" -> "云兔系学习灵"
            "dawndragon" -> "曦龙系学习灵"
            "wisdomdeer" -> "知鹿系学习灵"
            "moonjelly" -> "月水母系学习灵"
            "circuitbird" -> "回路鸟系学习灵"
            else -> "新芽系学习灵"
        }
    }

    private fun chineseElementName(key: String): String {
        return when (key) {
            "dawn" -> "晨光"
            "forest" -> "森息"
            "moon" -> "月影"
            "water" -> "清泉"
            "circuit" -> "灵路"
            "flame" -> "微焰"
            "mist" -> "薄雾"
            else -> "新芽"
        }
    }

    private fun chinesePersonalityName(key: String): String {
        return when (key) {
            "curious" -> "好奇"
            "quiet" -> "安静"
            "brave" -> "勇敢"
            "gentle" -> "温柔"
            "focused" -> "专注"
            "playful" -> "灵动"
            else -> "可靠"
        }
    }

    companion object {
        const val EXPERIENCE_PER_LEVEL: Int = 20
        const val BASE_MAX_ENERGY: Int = 12
        const val ENERGY_PER_STAGE: Int = 6
        const val BASE_MAX_BOND: Int = 10
        const val BOND_PER_STAGE: Int = 8
    }
}
