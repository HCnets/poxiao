package com.poxiao.app.campus

/**
 * CampusIntelligence 聚合快照——三域数据的统一推荐输出。
 *
 * 三域来源：
 * - 地图域：CampusHeatPoint（时段热度、位置建议）
 * - 空教室/教务域：EmptyClassroomSlot（空闲教室查询）
 * - 校园服务域：服务入口建议
 *
 * 不进 UnifiedDomainSnapshot。
 *
 * 消费方：
 * - WorkflowCenterScreen CampusSuggestionCard（展示 + 导航）
 * - Reactor（通过 CampusSpaceSignal 间接消费）
 */
data class CampusIntelligenceSnapshot(
    val heatPoints: List<CampusHeatPoint>,
    val emptyClassrooms: List<EmptyClassroomSlot>,
    val currentRecommendation: String,
    val suggestedActions: List<CampusSuggestedAction>,
    val hasServiceReminder: Boolean,
)

/**
 * 校园建议动作——从建议到真实操作链的映射。
 */
data class CampusSuggestedAction(
    val label: String,
    val actionType: CampusActionType,
    val description: String = "",
)

enum class CampusActionType {
    /** 打开地图 */
    OpenMap,
    /** 打开空教室页面 */
    OpenEmptyClassroom,
    /** 打开校园服务 */
    OpenServices,
    /** 打开专注页 */
    OpenPomodoro,
    /** 创建待办后打开专注 */
    CreateTodoAndFocus,
}

/**
 * CampusIntelligence 聚合器：从既有数据派生推荐。
 *
 * 纯函数，不调用外部 API。
 * 数据来源：
 * - CampusHeatCalculator.calculate()（时段热度）
 * - 外部传入的 EmptyClassroomSlot 列表
 * - 当前任务意图（由调用方传入）
 */
object CampusIntelligenceAggregator {

    fun aggregate(
        intentHint: String? = null,
        emptyClassrooms: List<EmptyClassroomSlot> = emptyList(),
    ): CampusIntelligenceSnapshot {
        val heatPoints = CampusHeatCalculator.calculate()
        val recommendation = CampusHeatCalculator.suggestByIntent(intentHint)
        val hasService = heatPoints.any { it.category == CampusLocationCategory.Dining || it.category == CampusLocationCategory.Service }

        val actions = buildList {
            // 地图域：查看地图
            if (heatPoints.any { it.heatLevel == HeatLevel.High }) {
                add(CampusSuggestedAction("查看地图", CampusActionType.OpenMap, "查看校园地点"))
            }
            // 空教室/教务域：查询空闲教室
            if (emptyClassrooms.isNotEmpty()) {
                add(CampusSuggestedAction("查看空教室", CampusActionType.OpenEmptyClassroom, "查询空闲教室"))
            }
            // 校园服务域：食堂补给
            if (hasService) {
                add(CampusSuggestedAction("校园服务", CampusActionType.OpenServices, "食堂/跑腿/服务"))
            }
            // 校园 + 专注写回链：去图书馆专注（真实写回既有系统）
            if (intentHint == "focus" || heatPoints.any { it.category == CampusLocationCategory.Study }) {
                add(CampusSuggestedAction("去图书馆专注", CampusActionType.CreateTodoAndFocus, "创建待办并进入专注"))
            }
        }

        return CampusIntelligenceSnapshot(
            heatPoints = heatPoints,
            emptyClassrooms = emptyClassrooms,
            currentRecommendation = recommendation,
            suggestedActions = actions,
            hasServiceReminder = hasService,
        )
    }
}
