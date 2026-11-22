package com.poxiao.app.zhijing.domain.spirit

/**
 * 灵宠成长层与日课服务之间的桥接接口。
 *
 * 数据层实现持久化（Room / DataStore / SharedPreferences 均可），
 * [com.poxiao.app.zhijing.ui.ZhijingViewModel] 只在真实学习行为发生后调用：
 *
 * - `ZhijingViewModel.submitAnswer(...)` 成功回调里
 *   `onEvent(SpiritEvent.ReviewCompleted(cardId, grade, submitted.correct))`；
 * - `ZhijingViewModel.loadEvidence(...)` 拿到 `evidence.streakDays` 后
 *   `onEvent(SpiritEvent.StreakAdvanced(streakDays))`，Reducer 自动去重；
 * - `ZhijingViewModel.loadTargetData(...)` 拿到今日计划后
 *   `syncTodayPlan(total = today.items.size, done = today.items.count { it.status == DONE })`；
 * - 考试目标当天计划全部完成或考前模拟完成时
 *   `onEvent(SpiritEvent.ExamPlanCompleted(target.id, doneCount))`，同一 targetId 只发一次。
 *
 * 实现方不要在这里计算经验，全部交给 [SpiritEventReducer]。
 */
interface SpiritGateway {

    /** 永久身份种子；默认使用 [SpiritGenomePlanner.DEFAULT_IDENTITY_SEED]。 */
    val identitySeed: String

    /** 读取当前账本（冷启动/刷新时调用）。 */
    suspend fun loadProgress(): SpiritProgress

    /** 读取当前可渲染状态（内部走 [SpiritStateBuilder]）。 */
    suspend fun loadState(): SpiritState

    /** 归约一条真实事件并持久化，返回新账本、新状态和经验增量。 */
    suspend fun onEvent(event: SpiritEvent): SpiritReduction

    /** 批量重放（事件日志恢复/补交离线事件）。 */
    suspend fun onEvents(events: List<SpiritEvent>): SpiritReduction

    /** 只同步今日计划快照，不产生经验；返回刷新后的状态。 */
    suspend fun syncTodayPlan(totalItems: Int, doneItems: Int): SpiritState

    /** 测试或“重新开始”时清空成长数据。 */
    suspend fun reset()
}
