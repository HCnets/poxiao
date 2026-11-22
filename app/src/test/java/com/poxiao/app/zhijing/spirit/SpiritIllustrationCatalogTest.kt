package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.spirit.SpiritGenomePlanner
import com.poxiao.app.zhijing.domain.spirit.SpiritIllustrationCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritIllustrationCatalogTest {

    private val catalog = SpiritIllustrationCatalog

    @Test
    fun `egg and sprout are shared across every family`() {
        SpiritGenomePlanner.FAMILY_KEYS.forEach { family ->
            val egg = catalog.illustrationFor(family, 0)
            assertEquals("spirit_stage_0_egg", egg.drawableName)
            assertEquals(SpiritIllustrationCatalog.SHARED_FAMILY_KEY, egg.familyKey)
            assertFalse(egg.isFamilySpecific)

            val sprout = catalog.illustrationFor(family, 1)
            assertEquals("spirit_stage_1_sprout", sprout.drawableName)
            assertEquals(SpiritIllustrationCatalog.SHARED_FAMILY_KEY, sprout.familyKey)
            assertFalse(sprout.isFamilySpecific)
        }
    }

    @Test
    fun `every family has six distinct illustrations for stages two through seven`() {
        val names = mutableSetOf<String>()
        SpiritGenomePlanner.FAMILY_KEYS.forEach { family ->
            (2..7).forEach { stage ->
                val illustration = catalog.illustrationFor(family, stage)
                assertEquals("spirit_${family}_stage_$stage", illustration.drawableName)
                assertEquals(family, illustration.familyKey)
                assertEquals(stage, illustration.stage)
                assertTrue(illustration.isFamilySpecific)
                names += illustration.drawableName
            }
        }
        assertEquals(8 * 6, names.size)
    }

    @Test
    fun `unknown or blank family falls back to generic stage art`() {
        val blank = catalog.illustrationFor("   ", 4)
        assertEquals("spirit_stage_4_generic", blank.drawableName)
        assertEquals(SpiritIllustrationCatalog.GENERIC_FAMILY_KEY, blank.familyKey)
        assertFalse(blank.isFamilySpecific)

        val unknown = catalog.illustrationFor("phoenix", 7)
        assertEquals("spirit_stage_7_generic", unknown.drawableName)
        assertFalse(unknown.isFamilySpecific)

        val mixedCase = catalog.illustrationFor("DawnFox", 3)
        assertEquals("spirit_dawnfox_stage_3", mixedCase.drawableName)
        assertTrue(mixedCase.isFamilySpecific)
    }

    @Test
    fun `stage is clamped to the eight-stage range`() {
        assertEquals("spirit_stage_0_egg", catalog.illustrationFor("bookcat", -5).drawableName)
        assertEquals("spirit_bookcat_stage_7", catalog.illustrationFor("bookcat", 99).drawableName)
        assertEquals("spirit_stage_7_generic", catalog.illustrationFor("unknown", 99).drawableName)
        assertEquals(0, catalog.illustrationFor("bookcat", Int.MIN_VALUE).stage)
        assertEquals(7, catalog.illustrationFor("bookcat", Int.MAX_VALUE).stage)
    }

    @Test
    fun `catalog names are unique and android resource safe`() {
        val names = catalog.allDrawableNames()
        assertEquals(2 + 6 + 8 * 6, names.size)
        assertEquals(names.size, names.toSet().size)
        val safe = Regex("[a-z0-9_]+")
        names.forEach { name ->
            assertTrue("unsafe Android resource name: $name", safe.matches(name))
            assertFalse(name.contains("stage_8"))
        }
    }

    @Test
    fun `generic fallback exists for every stage`() {
        (0..7).forEach { stage ->
            val name = catalog.genericDrawable(stage)
            assertTrue(name.isNotBlank())
            assertTrue(name in catalog.allDrawableNames())
        }
        assertEquals("spirit_stage_0_egg", catalog.genericDrawable(0))
        assertEquals("spirit_stage_1_sprout", catalog.genericDrawable(1))
    }
}
