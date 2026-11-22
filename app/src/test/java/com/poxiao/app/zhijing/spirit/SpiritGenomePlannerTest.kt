package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.spirit.SpiritGenomePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritGenomePlannerTest {

    private val planner = SpiritGenomePlanner()

    @Test
    fun `same seed always hatches the same genome`() {
        val first = planner.hatch("student-42")
        val second = planner.hatch("student-42")

        assertEquals(first, second)
        assertEquals(first.familyKey, second.familyKey)
        assertEquals(first.elementKey, second.elementKey)
        assertEquals(first.paletteKey, second.paletteKey)
        assertEquals(first.bodyShapeKey, second.bodyShapeKey)
        assertEquals(first.faceStyleKey, second.faceStyleKey)
        assertEquals(first.auraKey, second.auraKey)
    }

    @Test
    fun `default seed keeps dawnfox family for reference art`() {
        val genome = planner.hatch(SpiritGenomePlanner.DEFAULT_IDENTITY_SEED)
        assertEquals("dawnfox", genome.familyKey)
        assertEquals("spirit/dawnfox", genome.assetFamilyKey)
        assertEquals(SpiritGenomePlanner.GENOME_VERSION, genome.version)
    }

    @Test
    fun `blank seed falls back to the default identity`() {
        assertEquals(
            planner.hatch(SpiritGenomePlanner.DEFAULT_IDENTITY_SEED),
            planner.hatch("   "),
        )
    }

    @Test
    fun `eight families are declared in stable order`() {
        assertEquals(
            listOf(
                "dawnfox",
                "bookcat",
                "cloudrabbit",
                "dawndragon",
                "wisdomdeer",
                "moonjelly",
                "circuitbird",
                "sproutling",
            ),
            SpiritGenomePlanner.FAMILY_KEYS,
        )
    }

    @Test
    fun `non dawnfox seeds can reach all eight families`() {
        val seen = mutableSetOf<String>()
        for (index in 0 until 2_000) {
            seen += planner.hatch("learner-$index").familyKey
        }
        assertTrue(
            "expected all families but saw $seen",
            seen.containsAll(SpiritGenomePlanner.FAMILY_KEYS),
        )
    }

    @Test
    fun `different seeds keep identity but may share family`() {
        val first = planner.hatch("seed-a")
        val second = planner.hatch("seed-b")

        assertEquals("seed-a", first.identitySeed)
        assertEquals("seed-b", second.identitySeed)
        assertTrue(first.identitySeed != second.identitySeed)
    }
}
