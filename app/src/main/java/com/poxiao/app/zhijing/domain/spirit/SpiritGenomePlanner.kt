package com.poxiao.app.zhijing.domain.spirit

/**
 * 晓灵基因组：一次孵化后终身不变的外观身份。
 *
 * [identitySeed] 是唯一输入；学习行为只能解锁/强化表现，不能重掷形态。
 */
data class SpiritGenome(
    val version: Int,
    val identitySeed: String,
    val familyKey: String,
    val elementKey: String,
    val temperamentKey: String,
    val paletteKey: String,
    val bodyShapeKey: String,
    val faceStyleKey: String,
    val earShapeKey: String,
    val hornShapeKey: String,
    val tailShapeKey: String,
    val wingShapeKey: String,
    val auraKey: String,
    val markingKey: String,
    val accessoryKey: String,
    val assetFamilyKey: String,
)

/**
 * 稳定种子基因组 Planner。
 *
 * 8 大家族：dawnfox / bookcat / cloudrabbit / dawndragon /
 * wisdomdeer / moonjelly / circuitbird / sproutling。
 * 同一 seed 在任何设备、任何进程都会得到同一份 [SpiritGenome]。
 */
class SpiritGenomePlanner {

    fun hatch(identitySeed: String): SpiritGenome {
        val seed = identitySeed.ifBlank { DEFAULT_IDENTITY_SEED }
        val familyKey = if (seed.startsWith("xiaoling")) {
            "dawnfox"
        } else {
            SpiritStableSeed.pick(seed, "family", FAMILY_KEYS)
        }
        val elementKey = SpiritStableSeed.pick(seed, "element", ELEMENT_KEYS)
        val temperamentKey = SpiritStableSeed.pick(seed, "temperament", TEMPERAMENT_KEYS)
        val paletteKey = paletteFor(seed, elementKey)

        return SpiritGenome(
            version = GENOME_VERSION,
            identitySeed = seed,
            familyKey = familyKey,
            elementKey = elementKey,
            temperamentKey = temperamentKey,
            paletteKey = paletteKey,
            bodyShapeKey = SpiritStableSeed.pick(seed, "body", bodyOptions(familyKey)),
            faceStyleKey = SpiritStableSeed.pick(
                seed,
                "face",
                faceOptions(familyKey, temperamentKey),
            ),
            earShapeKey = SpiritStableSeed.pick(seed, "ears", earOptions(familyKey)),
            hornShapeKey = SpiritStableSeed.pick(seed, "horns", hornOptions(familyKey, elementKey)),
            tailShapeKey = SpiritStableSeed.pick(seed, "tail", tailOptions(familyKey, elementKey)),
            wingShapeKey = SpiritStableSeed.pick(seed, "wings", wingOptions(familyKey, elementKey)),
            auraKey = SpiritStableSeed.pick(seed, "aura", auraOptions(elementKey)),
            markingKey = SpiritStableSeed.pick(seed, "marking", markingOptions(elementKey)),
            accessoryKey = SpiritStableSeed.pick(seed, "accessory", accessoryOptions(familyKey)),
            assetFamilyKey = "spirit/$familyKey",
        )
    }

    private fun paletteFor(seed: String, elementKey: String): String {
        val options = when (elementKey) {
            "dawn" -> listOf("sunrise", "aurora")
            "forest" -> listOf("forest", "sunrise")
            "moon" -> listOf("moon", "mist")
            "water" -> listOf("ocean", "mist")
            "circuit" -> listOf("circuit", "aurora")
            "flame" -> listOf("ember", "sunrise")
            else -> listOf("mist", "aurora")
        }
        return SpiritStableSeed.pick(seed, "palette", options)
    }

    private fun bodyOptions(familyKey: String): List<String> {
        return when (familyKey) {
            "dawnfox" -> listOf("fox_compact", "fox_fluffy", "fox_sleek")
            "bookcat" -> listOf("cat_round", "cat_compact", "cat_sleek")
            "cloudrabbit" -> listOf("rabbit_round", "rabbit_cloud", "rabbit_pear")
            "dawndragon" -> listOf("dragon_compact", "dragon_pear", "dragon_sleek")
            "wisdomdeer" -> listOf("deer_compact", "deer_sleek", "deer_fawn")
            "moonjelly" -> listOf("jelly_bell", "jelly_orb", "jelly_drop")
            "circuitbird" -> listOf("bird_round", "bird_drop", "bird_compact")
            else -> listOf("sprout_round", "sprout_leaf", "sprout_seed")
        }
    }

    private fun faceOptions(familyKey: String, temperamentKey: String): List<String> {
        val familyFace = when (familyKey) {
            "moonjelly" -> "luminous"
            "circuitbird" -> "sharp"
            "dawndragon" -> "brave"
            else -> temperamentKey
        }
        return listOf("${familyFace}_a", "${familyFace}_b", "${familyFace}_c")
    }

    private fun earOptions(familyKey: String): List<String> {
        return when (familyKey) {
            "dawnfox" -> listOf("fox_star", "fox_soft", "fox_tall")
            "bookcat" -> listOf("cat_round", "cat_fold", "cat_page")
            "cloudrabbit" -> listOf("rabbit_long", "rabbit_cloud", "rabbit_fold")
            "wisdomdeer" -> listOf("deer_leaf", "deer_soft", "deer_tall")
            "circuitbird" -> listOf("bird_crest", "bird_signal")
            "moonjelly" -> listOf("none")
            else -> listOf("spirit_soft", "spirit_leaf", "none")
        }
    }

    private fun hornOptions(familyKey: String, elementKey: String): List<String> {
        val elemental = "${elementKey}_horn"
        return when (familyKey) {
            "dawndragon" -> listOf("dragon_crystal", elemental, "dragon_crown")
            "wisdomdeer" -> listOf("deer_branch", "deer_path", elemental)
            "circuitbird" -> listOf("signal_antenna", elemental)
            "moonjelly" -> listOf("none")
            else -> listOf("none", "small_crystal", elemental)
        }
    }

    private fun tailOptions(familyKey: String, elementKey: String): List<String> {
        val elemental = "${elementKey}_tail"
        return when (familyKey) {
            "dawnfox" -> listOf("fox_page", "fox_star", elemental)
            "bookcat" -> listOf("cat_bookmark", "cat_ribbon", elemental)
            "cloudrabbit" -> listOf("rabbit_cloud", "rabbit_puff", elemental)
            "dawndragon" -> listOf("dragon_crystal", "dragon_ribbon", elemental)
            "wisdomdeer" -> listOf("deer_leaf", "deer_light", elemental)
            "moonjelly" -> listOf("jelly_tendrils", "jelly_ribbons", elemental)
            "circuitbird" -> listOf("bird_signal", "bird_cable", elemental)
            else -> listOf("sprout_leaf", "sprout_vine", elemental)
        }
    }

    private fun wingOptions(familyKey: String, elementKey: String): List<String> {
        val elemental = "${elementKey}_wings"
        return when (familyKey) {
            "dawndragon" -> listOf("dragon_light", "dragon_page", elemental)
            "circuitbird" -> listOf("bird_mecha", "bird_light", elemental)
            "moonjelly" -> listOf("jelly_fin", "jelly_light", elemental)
            else -> listOf("page_wings", "light_wings", elemental)
        }
    }

    private fun auraOptions(elementKey: String): List<String> {
        return listOf("${elementKey}_halo", "${elementKey}_orbit", "${elementKey}_mist")
    }

    private fun markingOptions(elementKey: String): List<String> {
        return listOf("${elementKey}_runes", "${elementKey}_stars", "${elementKey}_traces")
    }

    private fun accessoryOptions(familyKey: String): List<String> {
        return when (familyKey) {
            "dawnfox" -> listOf("page_ribbon", "dawn_charm", "knowledge_bell")
            "bookcat" -> listOf("bookmark_charm", "page_collar", "knowledge_bell")
            "cloudrabbit" -> listOf("memory_charm", "cloud_scarf", "page_ribbon")
            "dawndragon" -> listOf("crystal_bell", "challenge_badge", "page_ribbon")
            "wisdomdeer" -> listOf("path_charm", "leaf_badge", "knowledge_bell")
            "moonjelly" -> listOf("dream_charm", "star_orbit", "page_ribbon")
            "circuitbird" -> listOf("logic_badge", "circuit_charm", "page_ribbon")
            else -> listOf("leaf_badge", "growth_charm", "page_ribbon")
        }
    }

    companion object {
        const val GENOME_VERSION: Int = 1
        const val DEFAULT_IDENTITY_SEED: String = "xiaoling-local-v1"

        val FAMILY_KEYS: List<String> = listOf(
            "dawnfox",
            "bookcat",
            "cloudrabbit",
            "dawndragon",
            "wisdomdeer",
            "moonjelly",
            "circuitbird",
            "sproutling",
        )

        private val ELEMENT_KEYS = listOf(
            "dawn",
            "forest",
            "moon",
            "water",
            "circuit",
            "flame",
            "mist",
        )

        private val TEMPERAMENT_KEYS = listOf(
            "curious",
            "quiet",
            "brave",
            "gentle",
            "focused",
            "playful",
        )
    }
}

/**
 * 稳定伪随机：只依赖字符串 hashCode，不依赖平台/进程/时间。
 *
 * 与 v2.0 的 StableSeed 行为一致，保证旧账号的形态不漂移。
 */
internal object SpiritStableSeed {

    fun number(seed: String, salt: String): Long {
        val value = "$seed|$salt".hashCode().toLong()
        return value and 0x7fffffffL
    }

    fun index(seed: String, salt: String, size: Int): Int {
        if (size <= 0) return 0
        return (number(seed, salt) % size.toLong()).toInt()
    }

    fun <T> pick(seed: String, salt: String, options: List<T>): T {
        require(options.isNotEmpty()) { "options must not be empty" }
        return options[index(seed, salt, options.size)]
    }
}
