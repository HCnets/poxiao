package com.poxiao.app.campus

import java.time.LocalTime

/**
 * 地点热度模型：基于时段、课程、专注意图派生的空间活动等级。
 *
 * 域归属：地图域
 * - 只做热度计算，不做实时定位
 * - 不进 UnifiedDomainSnapshot
 * - 数据来源：当前时间、周课表、学期事件
 *
 * 热度等级计算规则：
 * - High：当前为课间/午间/课余高峰期
 * - Medium：常规活动时段
 * - Low：非活跃时段
 */
data class CampusHeatPoint(
    val locationName: String,
    val category: CampusLocationCategory,
    val heatLevel: HeatLevel,
    val recommendation: String,
)

enum class CampusLocationCategory { Study, Dining, Service, Academic }

enum class HeatLevel { Low, Medium, High }

/**
 * 基于当前时段生成地点热度。
 *
 * 模拟决策树：
 * - 7:00-8:00 → 早餐热度（食堂 High）
 * - 8:00-11:30 → 上午课程（教学楼 Medium）
 * - 11:30-13:00 → 午餐热度（食堂 High）
 * - 13:00-17:00 → 下午课程（图书馆/空教室 Medium）
 * - 17:00-19:00 → 晚餐热度（食堂 High）
 * - 19:00-22:00 → 晚间专注（图书馆/自习室 High）
 * - 22:00+ → 休息
 */
object CampusHeatCalculator {

    private fun currentHour(): Int = LocalTime.now().hour

    fun calculate(): List<CampusHeatPoint> {
        val hour = currentHour()
        return when (hour) {
            in 7..8 -> listOf(
                CampusHeatPoint("食堂", CampusLocationCategory.Dining, HeatLevel.High, "早餐时间，建议前往食堂"),
                CampusHeatPoint("教学楼", CampusLocationCategory.Academic, HeatLevel.Medium, "上午课程即将开始"),
            )
            in 8..11 -> listOf(
                CampusHeatPoint("空教室", CampusLocationCategory.Academic, HeatLevel.Medium, "课间可前往空教室自习"),
                CampusHeatPoint("图书馆", CampusLocationCategory.Study, HeatLevel.Medium, "适合早间专注学习"),
            )
            in 11..13 -> listOf(
                CampusHeatPoint("食堂", CampusLocationCategory.Dining, HeatLevel.High, "午餐时间，建议前往食堂"),
                CampusHeatPoint("图书馆", CampusLocationCategory.Study, HeatLevel.Low, "午间人流较少"),
            )
            in 13..17 -> listOf(
                CampusHeatPoint("空教室", CampusLocationCategory.Academic, HeatLevel.Medium, "下午课时，可查询空闲教室"),
                CampusHeatPoint("图书馆", CampusLocationCategory.Study, HeatLevel.Medium, "适合下午专注学习"),
                CampusHeatPoint("校园服务", CampusLocationCategory.Service, HeatLevel.Medium, "可办理校园业务"),
            )
            in 17..19 -> listOf(
                CampusHeatPoint("食堂", CampusLocationCategory.Dining, HeatLevel.High, "晚餐时间，建议前往食堂"),
                CampusHeatPoint("图书馆", CampusLocationCategory.Study, HeatLevel.Medium, "晚间专注前可先补给"),
            )
            in 19..22 -> listOf(
                CampusHeatPoint("图书馆", CampusLocationCategory.Study, HeatLevel.High, "晚间黄金专注时段"),
                CampusHeatPoint("空教室", CampusLocationCategory.Academic, HeatLevel.Medium, "晚间教学楼可供自习"),
            )
            else -> listOf(
                CampusHeatPoint("校园", CampusLocationCategory.Service, HeatLevel.Low, "当前非活跃时段"),
            )
        }
    }

    /**
     * 基于当前时段和意图生成空间建议。
     * @param intentHint 任务意图（"focus" / "study" / "dining" / null）
     */
    fun suggestByIntent(intentHint: String?): String {
        val hour = currentHour()
        return when (intentHint) {
            "focus" -> when (hour) {
                in 19..22 -> "建议前往图书馆进行晚间专注"
                in 8..11 -> "建议前往空教室进行早间专注"
                in 13..17 -> "建议查询空教室后进行专注"
                else -> "当前时段适合安排专注"
            }
            "study" -> when (hour) {
                in 8..17 -> "建议前往空教室或图书馆自习"
                in 19..22 -> "图书馆晚间开放，适合自习"
                else -> "可查看空闲教室安排自习"
            }
            "dining" -> when (hour) {
                in 7..8 -> "早餐时间，建议前往食堂"
                in 11..13 -> "午餐时间，建议前往食堂"
                in 17..19 -> "晚餐时间，建议前往食堂"
                else -> "当前非用餐高峰"
            }
            else -> {
                val points = calculate()
                points.firstOrNull { it.heatLevel == HeatLevel.High }?.recommendation
                    ?: "查看校园地图或服务"
            }
        }
    }
}
