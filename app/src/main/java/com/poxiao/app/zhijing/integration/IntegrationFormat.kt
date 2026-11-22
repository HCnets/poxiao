package com.poxiao.app.zhijing.integration

import com.poxiao.app.zhijing.domain.model.PlanItemKind
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * 整合层共用的格式化工具。
 *
 * 这里只放纯函数/不可变常量，不依赖 Android，方便各桥接文件与单测共用，
 * 避免 HomeBridge / ReportBridge / TodoFocusBridge 各写一套中文标签。
 */

/** "2026-11-21" -> "11月21日"。 */
internal val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")

/** 0.823 -> "82%"。 */
internal fun percentText(value: Double): String = "${(value * 100).roundToInt()}%"

/** 计划项类型的中文标签，与 ZhijingScreen 现有文案保持一致。 */
internal fun planItemKindLabel(kind: PlanItemKind): String = when (kind) {
    PlanItemKind.REVIEW -> "复习"
    PlanItemKind.PRACTICE -> "练习"
    PlanItemKind.EXAM_SIM -> "考前模拟"
}
