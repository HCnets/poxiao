package com.poxiao.app.zhijing.domain.spirit

/**
 * 8 阶段解析结果。
 *
 * 阈值与 v2.0 保持一致：0 / 24 / 60 / 120 / 220 / 360 / 540 / 760。
 * [stageProgressPercent] 是当前阶段内的进度（0..100），满级固定 100。
 */
data class SpiritStageState(
    val stage: Int,
    val stageName: String,
    val stageProgressPercent: Int,
    val evolutionReady: Boolean,
    val evolutionFeedback: String,
    val currentFloor: Int,
    val nextFloor: Int?,
) {
    val isMaxStage: Boolean get() = nextFloor == null
}

/**
 * 经验 → 阶段 Planner，纯函数、无副作用。
 *
 * 单元测试覆盖所有 8 个阶段的边界，避免数值调参时出现越界或进度回退。
 */
class SpiritStagePlanner {

    fun plan(experience: Int): SpiritStageState {
        val normalizedExperience = experience.coerceAtLeast(0)
        val stage = THRESHOLDS.indexOfLast { normalizedExperience >= it }.coerceAtLeast(0)
        val stageName = STAGE_NAMES.getOrElse(stage) { STAGE_NAMES.last() }
        val currentFloor = THRESHOLDS.getOrElse(stage) { THRESHOLDS.last() }
        val nextFloor = THRESHOLDS.getOrNull(stage + 1)
        val progressPercent = if (nextFloor == null) {
            100
        } else {
            val span = (nextFloor - currentFloor).coerceAtLeast(1)
            (((normalizedExperience - currentFloor) * 100) / span).coerceIn(0, 100)
        }
        val evolutionReady = nextFloor != null && progressPercent >= EVOLUTION_READY_PERCENT
        val evolutionFeedback = when {
            nextFloor == null -> "晓灵已经抵达传说形态，会继续陪你守住学习节奏。"
            progressPercent >= EVOLUTION_READY_PERCENT ->
                "晓灵快要进入下一阶段了，再完成一小段学习就会有变化。"
            progressPercent >= 50 -> "晓灵正在稳定成长，今天的积累已经开始起作用。"
            else -> "继续完成真实学习行动，晓灵会一点点被唤醒。"
        }
        return SpiritStageState(
            stage = stage,
            stageName = stageName,
            stageProgressPercent = progressPercent,
            evolutionReady = evolutionReady,
            evolutionFeedback = evolutionFeedback,
            currentFloor = currentFloor,
            nextFloor = nextFloor,
        )
    }

    companion object {
        const val MAX_STAGE: Int = 7
        const val EVOLUTION_READY_PERCENT: Int = 85

        val THRESHOLDS: List<Int> = listOf(0, 24, 60, 120, 220, 360, 540, 760)

        val STAGE_NAMES: List<String> = listOf(
            "初醒蛋",
            "幼灵期",
            "伴读期",
            "同行期",
            "进阶期",
            "守护期",
            "星辉期",
            "传说期",
        )
    }
}
