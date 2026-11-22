package com.poxiao.app.zhijing.spirit

import com.poxiao.app.zhijing.domain.spirit.SpiritIllustrationCatalog
import com.poxiao.app.zhijing.ui.spirit.SpiritBadgeLayout
import com.poxiao.app.zhijing.ui.spirit.formatSpiritExperience
import com.poxiao.app.zhijing.ui.spirit.spiritIllustrationDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritBadgeFormatTest {

    @Test
    fun `xp label never shows a negative number`() {
        assertEquals("0 XP", formatSpiritExperience(-1))
        assertEquals("0 XP", formatSpiritExperience(Int.MIN_VALUE))
        assertEquals("0 XP", formatSpiritExperience(0))
        assertEquals("760 XP", formatSpiritExperience(760))
    }

    @Test
    fun `large xp labels stay compact for a narrow badge`() {
        assertEquals("12.3k XP", formatSpiritExperience(12_345))
        assertEquals("100.0k XP", formatSpiritExperience(100_000))
        assertTrue(formatSpiritExperience(999_999).length <= 9)
    }

    @Test
    fun `375dp screen still leaves at least 180dp for badge text`() {
        // 375dp - 18dp*2 list padding = 339dp badge width.
        val badgeWidth = 375 - 18 * 2
        val contentWidth = SpiritBadgeLayout.contentWidthDp(badgeWidth)
        assertTrue("content width was $contentWidth dp", contentWidth >= 180)
        assertEquals(185, contentWidth)
    }

    @Test
    fun `every catalog illustration has a compiled drawable mapping`() {
        val names = SpiritIllustrationCatalog.allDrawableNames()
        assertEquals(56, names.size)
        names.forEach { name ->
            assertNotNull("missing R.drawable mapping for $name", spiritIllustrationDrawable(name))
        }
        assertNull(spiritIllustrationDrawable("spirit_unknown_stage_9"))
        assertNull(spiritIllustrationDrawable(""))
    }
}
