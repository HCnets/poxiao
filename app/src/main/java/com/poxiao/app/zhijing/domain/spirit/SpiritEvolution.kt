package com.poxiao.app.zhijing.domain.spirit

/**
 * 一次“阶段跃迁”的只读记录。
 *
 * 只在经验跨过阶段阈值的那一次归约中产生：
 * - 同一事件重复上报（例如连续天数没有变化）不会再次产生；
 * - 批量重放时由 [SpiritReduction.stageUps] 保序返回；
 * - 不参与经验计算，只用于一次性进化动画和反馈文案。
 */
data class SpiritStageUp(
    val fromStage: Int,
    val toStage: Int,
    val fromStageName: String,
    val toStageName: String,
    val atMillis: Long = 0L,
) {
    init {
        require(toStage > fromStage) { "stage up must move forward" }
    }

    /** 给 UI 的一句话过渡文案，不承诺任何虚构奖励。 */
    val feedback: String
        get() = "晓灵从${fromStageName}成长为${toStageName}了。"
}
