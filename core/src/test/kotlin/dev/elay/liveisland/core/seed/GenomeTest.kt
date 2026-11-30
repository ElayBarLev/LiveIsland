package dev.elay.liveisland.core.seed

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GenomeTest {
    @Test
    fun splitMixMatchesTheReferenceSequence() {
        // Reference outputs of SplitMix64 seeded with 0 (Vigna's splitmix64.c). If this changes, every creature does.
        val r = SplitMix64(0L)
        assertEquals(0xE220A8397B1DCDAFuL.toLong(), r.nextLong())
        assertEquals(0x6E789E6AA1B965F4uL.toLong(), r.nextLong())
        assertEquals(0x06C45D188009454FuL.toLong(), r.nextLong())
    }

    @Test
    fun sameSeedSameCreature() {
        for (seed in listOf(0L, 1L, -1L, 42L, Long.MAX_VALUE, Long.MIN_VALUE, 0x5EEDL)) {
            assertEquals(Genome.from(seed), Genome.from(seed))
        }
    }

    @Test
    fun aKnownSeedStaysPinned() {
        // Guards the draw order: reordering or adding draws in the middle of Genome.from would silently change
        // every user's creature. If you change it on purpose, bump CreatureState.VERSION and update these.
        val g = Genome.from(12345L)
        assertEquals(0.89223707f, g.bodyAspect)
        assertEquals(0.19478302f, g.eyeSize)
        assertEquals(0.067337334f, g.furLength)
        assertEquals(17, g.tuftCount)
        assertEquals(Appendage.ANTENNA, g.appendage)
        assertEquals(2, g.feet)
        assertEquals("cocoa", g.palette.name)
        assertEquals(249.37517f, g.temperament.stiffness)
        assertEquals(0.14384729f, g.temperament.curiosity)
    }

    @Test
    fun tenThousandSeedsStayInsideTheClampedRanges() {
        val palettes = HashSet<String>()
        val appendages = HashSet<Appendage>()
        val distinct = HashSet<Genome>()
        for (seed in 0L until 10_000L) {
            val g = Genome.from(seed * 7919L - 5_000_000L)
            assertTrue(g.bodyAspect in GenomeRanges.BODY_ASPECT, "bodyAspect ${g.bodyAspect}")
            assertTrue(g.eyeSize in GenomeRanges.EYE_SIZE, "eyeSize ${g.eyeSize}")
            assertTrue(g.eyeSpacing in GenomeRanges.EYE_SPACING, "eyeSpacing ${g.eyeSpacing}")
            assertTrue(g.eyeLine in GenomeRanges.EYE_LINE, "eyeLine ${g.eyeLine}")
            assertTrue(g.furLength in GenomeRanges.FUR_LENGTH, "furLength ${g.furLength}")
            assertTrue(g.tuftCount in GenomeRanges.TUFT_COUNT, "tuftCount ${g.tuftCount}")
            assertTrue(g.feet == 0 || g.feet == 2, "feet ${g.feet}")
            val t = g.temperament
            assertTrue(t.stiffness in GenomeRanges.STIFFNESS)
            assertTrue(t.damping in GenomeRanges.DAMPING)
            assertTrue(t.blinkMeanSec in GenomeRanges.BLINK_MEAN_SEC)
            assertTrue(t.saccadeRate in GenomeRanges.SACCADE_RATE)
            assertTrue(t.curiosity in GenomeRanges.CURIOSITY)
            assertTrue(g.palette in Palettes.ALL, "palette ${g.palette.name} must come from the curated list")
            assertEquals(g, g.clamped())
            palettes += g.palette.name
            appendages += g.appendage
            distinct += g
        }
        assertEquals(Palettes.ALL.size, palettes.size, "every palette shows up")
        assertEquals(Appendage.entries.size, appendages.size, "every appendage shows up")
        assertTrue(distinct.size > 9_990, "seeds give distinct creatures")
    }

    @Test
    fun differentSeedsDiffer() {
        assertNotEquals(Genome.from(1L), Genome.from(2L))
    }

    @Test
    fun clampedPullsWildValuesBack() {
        val wild = Genome.DEFAULT.copy(bodyAspect = 3f, eyeSize = -1f, tuftCount = 99, feet = 7)
        val c = wild.clamped()
        assertEquals(GenomeRanges.BODY_ASPECT.endInclusive, c.bodyAspect)
        assertEquals(GenomeRanges.EYE_SIZE.start, c.eyeSize)
        assertEquals(GenomeRanges.TUFT_COUNT.last, c.tuftCount)
        assertEquals(2, c.feet)
        assertEquals(Genome.DEFAULT, Genome.DEFAULT.clamped())
    }

    @Test
    fun everyPaletteHasReadableEyes() {
        for (p in Palettes.ALL) {
            val ratio = Palettes.contrast(p.eye, p.body)
            assertTrue(ratio >= 4.5, "${p.name}: eye/body contrast $ratio < 4.5")
        }
    }

    @Test
    fun darkPalettesGetLightTips() {
        val dark = Palettes.ALL.filter { Palettes.isDark(it) }
        assertTrue(dark.any { it.name == "soot" } && dark.any { it.name == "charcoal" })
        for (p in dark) {
            assertTrue(Palettes.luminance(p.tip) >= Palettes.MIN_DARK_TIP_LUMINANCE, "${p.name} tips too dark")
            assertTrue(Palettes.luminance(p.tip) > Palettes.luminance(p.body))
        }
    }

    @Test
    fun lightTipRuleLiftsADarkTip() {
        val bad = Palettes.SOOT.copy(tip = 0xFF202020.toInt())
        val fixed = Palettes.applyLightTipRule(bad)
        assertTrue(Palettes.luminance(fixed.tip) >= Palettes.MIN_DARK_TIP_LUMINANCE)
        assertEquals(Palettes.CREAM, Palettes.applyLightTipRule(Palettes.CREAM), "light palettes pass through")
    }
}
