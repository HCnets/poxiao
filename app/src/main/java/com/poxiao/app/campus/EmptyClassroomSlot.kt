package com.poxiao.app.campus

import com.poxiao.app.data.FeedCard

/**
 * 空教室时段模型——教务域轻量模型。
 *
 * 域归属：空教室/教务域
 * - 属于 AcademicGateway 输出，不属于 CampusMapGateway
 * - 不进 UnifiedDomainSnapshot
 * - 数据来源：HitaAcademicGateway.getEmptyClassrooms()
 *
 * 消费方：
 * - CampusIntelligenceSnapshot（聚合）
 * - CampusMapScreen（展示入口）
 * - CampusSuggestionCard（决策输入）
 */
data class EmptyClassroomSlot(
    val roomId: String,
    val roomName: String,
    val buildingName: String,
    val availableDescription: String,
    val features: String,
)

/**
 * 将 HitaAcademicGateway 返回的 FeedCard 列表转换为 EmptyClassroomSlot 列表。
 */
fun List<FeedCard>.toEmptyClassroomSlots(): List<EmptyClassroomSlot> = mapNotNull { card ->
    val parts = card.description.split("，")
    EmptyClassroomSlot(
        roomId = card.id,
        roomName = card.title,
        buildingName = card.source,
        availableDescription = parts.firstOrNull() ?: card.description,
        features = parts.getOrNull(1) ?: "",
    )
}
