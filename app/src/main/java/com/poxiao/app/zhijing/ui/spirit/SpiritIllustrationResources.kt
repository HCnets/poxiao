package com.poxiao.app.zhijing.ui.spirit

import com.poxiao.app.R

/**
 * 领域层插画名 → 编译期 drawable 资源 id 的唯一映射。
 *
 * 显式 `when` 而不是 `getIdentifier`：
 * - 资源名在编译期校验，改名会直接编译失败；
 * - 未知名称返回 null，交给 [SpiritAvatar] 的 Canvas 占位回退；
 * - 与 `SpiritIllustrationCatalog.allDrawableNames()` 一一对应。
 */
internal fun spiritIllustrationDrawable(drawableName: String): Int? = when (drawableName) {
    "spirit_stage_0_egg" -> R.drawable.spirit_stage_0_egg
    "spirit_stage_1_sprout" -> R.drawable.spirit_stage_1_sprout
    "spirit_stage_2_generic" -> R.drawable.spirit_stage_2_generic
    "spirit_stage_3_generic" -> R.drawable.spirit_stage_3_generic
    "spirit_stage_4_generic" -> R.drawable.spirit_stage_4_generic
    "spirit_stage_5_generic" -> R.drawable.spirit_stage_5_generic
    "spirit_stage_6_generic" -> R.drawable.spirit_stage_6_generic
    "spirit_stage_7_generic" -> R.drawable.spirit_stage_7_generic
    "spirit_dawnfox_stage_2" -> R.drawable.spirit_dawnfox_stage_2
    "spirit_dawnfox_stage_3" -> R.drawable.spirit_dawnfox_stage_3
    "spirit_dawnfox_stage_4" -> R.drawable.spirit_dawnfox_stage_4
    "spirit_dawnfox_stage_5" -> R.drawable.spirit_dawnfox_stage_5
    "spirit_dawnfox_stage_6" -> R.drawable.spirit_dawnfox_stage_6
    "spirit_dawnfox_stage_7" -> R.drawable.spirit_dawnfox_stage_7
    "spirit_bookcat_stage_2" -> R.drawable.spirit_bookcat_stage_2
    "spirit_bookcat_stage_3" -> R.drawable.spirit_bookcat_stage_3
    "spirit_bookcat_stage_4" -> R.drawable.spirit_bookcat_stage_4
    "spirit_bookcat_stage_5" -> R.drawable.spirit_bookcat_stage_5
    "spirit_bookcat_stage_6" -> R.drawable.spirit_bookcat_stage_6
    "spirit_bookcat_stage_7" -> R.drawable.spirit_bookcat_stage_7
    "spirit_cloudrabbit_stage_2" -> R.drawable.spirit_cloudrabbit_stage_2
    "spirit_cloudrabbit_stage_3" -> R.drawable.spirit_cloudrabbit_stage_3
    "spirit_cloudrabbit_stage_4" -> R.drawable.spirit_cloudrabbit_stage_4
    "spirit_cloudrabbit_stage_5" -> R.drawable.spirit_cloudrabbit_stage_5
    "spirit_cloudrabbit_stage_6" -> R.drawable.spirit_cloudrabbit_stage_6
    "spirit_cloudrabbit_stage_7" -> R.drawable.spirit_cloudrabbit_stage_7
    "spirit_dawndragon_stage_2" -> R.drawable.spirit_dawndragon_stage_2
    "spirit_dawndragon_stage_3" -> R.drawable.spirit_dawndragon_stage_3
    "spirit_dawndragon_stage_4" -> R.drawable.spirit_dawndragon_stage_4
    "spirit_dawndragon_stage_5" -> R.drawable.spirit_dawndragon_stage_5
    "spirit_dawndragon_stage_6" -> R.drawable.spirit_dawndragon_stage_6
    "spirit_dawndragon_stage_7" -> R.drawable.spirit_dawndragon_stage_7
    "spirit_wisdomdeer_stage_2" -> R.drawable.spirit_wisdomdeer_stage_2
    "spirit_wisdomdeer_stage_3" -> R.drawable.spirit_wisdomdeer_stage_3
    "spirit_wisdomdeer_stage_4" -> R.drawable.spirit_wisdomdeer_stage_4
    "spirit_wisdomdeer_stage_5" -> R.drawable.spirit_wisdomdeer_stage_5
    "spirit_wisdomdeer_stage_6" -> R.drawable.spirit_wisdomdeer_stage_6
    "spirit_wisdomdeer_stage_7" -> R.drawable.spirit_wisdomdeer_stage_7
    "spirit_moonjelly_stage_2" -> R.drawable.spirit_moonjelly_stage_2
    "spirit_moonjelly_stage_3" -> R.drawable.spirit_moonjelly_stage_3
    "spirit_moonjelly_stage_4" -> R.drawable.spirit_moonjelly_stage_4
    "spirit_moonjelly_stage_5" -> R.drawable.spirit_moonjelly_stage_5
    "spirit_moonjelly_stage_6" -> R.drawable.spirit_moonjelly_stage_6
    "spirit_moonjelly_stage_7" -> R.drawable.spirit_moonjelly_stage_7
    "spirit_circuitbird_stage_2" -> R.drawable.spirit_circuitbird_stage_2
    "spirit_circuitbird_stage_3" -> R.drawable.spirit_circuitbird_stage_3
    "spirit_circuitbird_stage_4" -> R.drawable.spirit_circuitbird_stage_4
    "spirit_circuitbird_stage_5" -> R.drawable.spirit_circuitbird_stage_5
    "spirit_circuitbird_stage_6" -> R.drawable.spirit_circuitbird_stage_6
    "spirit_circuitbird_stage_7" -> R.drawable.spirit_circuitbird_stage_7
    "spirit_sproutling_stage_2" -> R.drawable.spirit_sproutling_stage_2
    "spirit_sproutling_stage_3" -> R.drawable.spirit_sproutling_stage_3
    "spirit_sproutling_stage_4" -> R.drawable.spirit_sproutling_stage_4
    "spirit_sproutling_stage_5" -> R.drawable.spirit_sproutling_stage_5
    "spirit_sproutling_stage_6" -> R.drawable.spirit_sproutling_stage_6
    "spirit_sproutling_stage_7" -> R.drawable.spirit_sproutling_stage_7
    else -> null
}
