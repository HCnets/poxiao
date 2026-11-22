package com.poxiao.app.zhijing.domain.spirit

/**
 * 一张晓灵插画的稳定描述。
 *
 * [drawableName] 直接对应 `res/drawable-nodpi/` 中的 PNG 文件名，
 * 由 UI 层映射成 `R.drawable.*`，领域层不依赖 Android R。
 */
data class SpiritIllustration(
    val drawableName: String,
    val familyKey: String,
    val stage: Int,
    val isFamilySpecific: Boolean,
)

/**
 * 8 阶段 × 8 家族的插画目录。
 *
 * 资源策略：
 * - 阶段 0 统一是“初醒蛋”，阶段 1 统一是“新芽幼灵”；
 * - 阶段 2..7 每个家族各有 6 张专属插画；
 * - 未知/空白家族回退到同阶段的通用形象，保证永远有图可渲染。
 *
 * 所有名称只包含小写字母、数字和下划线，可直接作为 Android 资源名。
 */
object SpiritIllustrationCatalog {

    const val MIN_STAGE: Int = 0
    const val MAX_STAGE: Int = SpiritStagePlanner.MAX_STAGE

    const val SHARED_FAMILY_KEY: String = "shared"
    const val GENERIC_FAMILY_KEY: String = "generic"

    const val EGG_DRAWABLE: String = "spirit_stage_0_egg"
    const val SPROUT_DRAWABLE: String = "spirit_stage_1_sprout"

    /** 一项插画：阶段越界会被夹紧，家族未知会回退到通用图。 */
    fun illustrationFor(familyKey: String, stage: Int): SpiritIllustration {
        val safeStage = stage.coerceIn(MIN_STAGE, MAX_STAGE)
        val family = familyKey.trim().lowercase()
        return when {
            safeStage == 0 -> SpiritIllustration(
                drawableName = EGG_DRAWABLE,
                familyKey = SHARED_FAMILY_KEY,
                stage = 0,
                isFamilySpecific = false,
            )
            safeStage == 1 -> SpiritIllustration(
                drawableName = SPROUT_DRAWABLE,
                familyKey = SHARED_FAMILY_KEY,
                stage = 1,
                isFamilySpecific = false,
            )
            family in SpiritGenomePlanner.FAMILY_KEYS -> SpiritIllustration(
                drawableName = "spirit_${family}_stage_$safeStage",
                familyKey = family,
                stage = safeStage,
                isFamilySpecific = true,
            )
            else -> SpiritIllustration(
                drawableName = genericDrawable(safeStage),
                familyKey = GENERIC_FAMILY_KEY,
                stage = safeStage,
                isFamilySpecific = false,
            )
        }
    }

    /** 通用回退图名称，阶段 2..7 均有独立形象。 */
    fun genericDrawable(stage: Int): String {
        val safeStage = stage.coerceIn(MIN_STAGE, MAX_STAGE)
        return when (safeStage) {
            0 -> EGG_DRAWABLE
            1 -> SPROUT_DRAWABLE
            else -> "spirit_stage_${safeStage}_generic"
        }
    }

    /** 完整资源清单，供资源完整性测试与打包校验使用。 */
    fun allDrawableNames(): List<String> {
        val names = LinkedHashSet<String>()
        names += EGG_DRAWABLE
        names += SPROUT_DRAWABLE
        (2..MAX_STAGE).forEach { stage -> names += genericDrawable(stage) }
        SpiritGenomePlanner.FAMILY_KEYS.forEach { family ->
            (2..MAX_STAGE).forEach { stage ->
                names += "spirit_${family}_stage_$stage"
            }
        }
        return names.toList()
    }
}
