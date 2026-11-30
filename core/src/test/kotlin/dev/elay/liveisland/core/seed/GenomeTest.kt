package dev.elay.liveisland.core.seed

import dev.elay.liveisland.core.body.Anatomy
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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
        // every user's creature. If you change it on purpose, update these.
        val g = Genome.from(12345L)
        assertEquals(PIN_CROWN, g.crownHeight)
        assertEquals(PIN_EYE, g.eyeSize)
        assertEquals(PIN_HAIR, g.hairLength)
        assertEquals(PIN_ARM, g.armLength)
        assertEquals(PIN_HIGHLIGHT, g.highlight)
        assertEquals(PIN_PALETTE, g.palette.name)
        assertEquals(PIN_STIFFNESS, g.temperament.stiffness)
        assertEquals(PIN_CURIOSITY, g.temperament.curiosity)
    }

    @Test
    fun tenThousandSeedsStayInsideTheClampedRanges() {
        val palettes = HashSet<String>()
        val highlights = HashSet<HighlightStyle>()
        val distinct = HashSet<Genome>()
        for (seed in 0L until 10_000L) {
            val g = Genome.from(seed * 7919L - 5_000_000L)
            assertTrue(g.crownHeight in GenomeRanges.CROWN_HEIGHT, "crownHeight ${g.crownHeight}")
            assertTrue(g.chinDepth in GenomeRanges.CHIN_DEPTH)
            assertTrue(g.ballWidth in GenomeRanges.BALL_WIDTH)
            assertTrue(g.hairLength in GenomeRanges.HAIR_LENGTH)
            assertTrue(g.hairDensity in GenomeRanges.HAIR_DENSITY)
            assertTrue(g.hairCurl in GenomeRanges.HAIR_CURL)
            assertTrue(g.hairFrizz in GenomeRanges.HAIR_FRIZZ)
            assertTrue(g.eyeSize in GenomeRanges.EYE_SIZE, "eyeSize ${g.eyeSize}")
            assertTrue(g.eyeDistance in GenomeRanges.EYE_DISTANCE)
            assertTrue(g.eyeAngle in GenomeRanges.EYE_ANGLE)
            assertTrue(g.pupilSize in GenomeRanges.PUPIL_SIZE)
            assertTrue(g.armLength in GenomeRanges.ARM_LENGTH)
            assertTrue(g.armThickness in GenomeRanges.ARM_THICKNESS)
            assertTrue(g.handSize in GenomeRanges.HAND_SIZE)
            assertTrue(g.armAngle in GenomeRanges.ARM_ANGLE)
            val t = g.temperament
            assertTrue(t.stiffness in GenomeRanges.STIFFNESS)
            assertTrue(t.damping in GenomeRanges.DAMPING)
            assertTrue(t.blinkMeanSec in GenomeRanges.BLINK_MEAN_SEC)
            assertTrue(t.saccadeRate in GenomeRanges.SACCADE_RATE)
            assertTrue(t.curiosity in GenomeRanges.CURIOSITY)
            assertTrue(g.palette in Palettes.ALL, "palette ${g.palette.name} must come from the curated list")
            assertEquals(EyeStyle.DEFAULT, g.eyeStyle, "seeds don't pick an eye style yet")
            assertEquals(g, g.clamped())
            palettes += g.palette.name
            highlights += g.highlight
            distinct += g
        }
        assertEquals(Palettes.ALL.size, palettes.size, "every palette shows up")
        assertEquals(HighlightStyle.entries.size, highlights.size, "every highlight style shows up")
        assertTrue(distinct.size > 9_990, "seeds give distinct creatures")
    }

    @Test
    fun everyCornerOfTheRangesFits() {
        // The ranges promise that no combination needs a cross-field fix-up: check all extremes.
        for (size in listOf(GenomeRanges.EYE_SIZE.start, GenomeRanges.EYE_SIZE.endInclusive))
            for (dist in listOf(GenomeRanges.EYE_DISTANCE.start, GenomeRanges.EYE_DISTANCE.endInclusive))
                for (angle in listOf(GenomeRanges.EYE_ANGLE.start, GenomeRanges.EYE_ANGLE.endInclusive))
                    for (crown in listOf(GenomeRanges.CROWN_HEIGHT.start, GenomeRanges.CROWN_HEIGHT.endInclusive))
                        for (chin in listOf(GenomeRanges.CHIN_DEPTH.start, GenomeRanges.CHIN_DEPTH.endInclusive))
                            for (width in listOf(GenomeRanges.BALL_WIDTH.start, GenomeRanges.BALL_WIDTH.endInclusive)) {
                                val g = Genome.DEFAULT.copy(eyeSize = size, eyeDistance = dist, eyeAngle = angle, crownHeight = crown, chinDepth = chin, ballWidth = width)
                                val a = Anatomy(g)
                                assertTrue(dist - size >= 1.15f, "eye clears the hole: $g")
                                assertTrue(a.eyeX - size >= 0.15f, "eyes clear each other: $g")
                                // The whole eye sits inside the hair ball.
                                for (k in 0 until 16) {
                                    val t = k * PI.toFloat() / 8f
                                    assertTrue(a.insideBall(a.eyeX + size * cos(t), a.eyeY + size * sin(t), 0.97f), "eye inside the ball: $g")
                                }
                                // The hole and its rim of hair sit inside the ball.
                                for (k in 0 until 16) {
                                    val t = k * PI.toFloat() / 8f
                                    assertTrue(a.insideBall(1.6f * cos(t), 1.6f * sin(t)), "hole inside the ball: $g")
                                }
                            }
    }

    @Test
    fun differentSeedsDiffer() {
        assertNotEquals(Genome.from(1L), Genome.from(2L))
    }

    @Test
    fun clampedPullsWildValuesBack() {
        val wild = Genome.DEFAULT.copy(crownHeight = 9f, eyeSize = -1f, armLength = 99f, hairCurl = -3f)
        val c = wild.clamped()
        assertEquals(GenomeRanges.CROWN_HEIGHT.endInclusive, c.crownHeight)
        assertEquals(GenomeRanges.EYE_SIZE.start, c.eyeSize)
        assertEquals(GenomeRanges.ARM_LENGTH.endInclusive, c.armLength)
        assertEquals(GenomeRanges.HAIR_CURL.start, c.hairCurl)
        assertEquals(Genome.DEFAULT, Genome.DEFAULT.clamped())
    }

    @Test
    fun everyPaletteHasReadableEyes() {
        for (p in Palettes.ALL) {
            val ratio = Palettes.contrast(p.eyeWhite, p.hair)
            assertTrue(ratio >= 4.5, "${p.name}: eye/hair contrast $ratio < 4.5")
            if (Palettes.hasLightEyes(p)) {
                val pupil = Palettes.contrast(p.pupil, p.eyeWhite)
                assertTrue(pupil >= 7, "${p.name}: pupil/eye contrast $pupil < 7")
            }
            assertTrue(Palettes.contrast(p.highlight, p.pupil) >= 7, "${p.name}: glints must pop")
        }
    }

    @Test
    fun mostCoatsAreDark() {
        val total = Palettes.WEIGHTED.sumOf { it.second }
        val dark = Palettes.WEIGHTED.filter { Palettes.isDark(it.first) }.sumOf { it.second }
        assertTrue(dark >= 0.8 * total, "soot-sprite style: dark coats should be the norm ($dark of $total)")
    }

    @Test
    fun darkPalettesGetLightTips() {
        val dark = Palettes.ALL.filter { Palettes.isDark(it) }
        assertTrue(dark.any { it.name == "soot" } && dark.any { it.name == "charcoal" })
        for (p in dark) {
            assertTrue(Palettes.luminance(p.tip) >= Palettes.MIN_DARK_TIP_LUMINANCE, "${p.name} tips too dark")
            assertTrue(Palettes.luminance(p.tip) > Palettes.luminance(p.hair))
        }
    }

    @Test
    fun lightTipRuleLiftsADarkTip() {
        val bad = Palettes.SOOT.copy(tip = 0xFF202020.toInt())
        val fixed = Palettes.applyLightTipRule(bad)
        assertTrue(Palettes.luminance(fixed.tip) >= Palettes.MIN_DARK_TIP_LUMINANCE)
        assertEquals(Palettes.OAT, Palettes.applyLightTipRule(Palettes.OAT), "light palettes pass through")
    }

    private companion object {
        const val PIN_CROWN = 2.0013688f
        const val PIN_EYE = 0.5914297f
        const val PIN_HAIR = 0.5608221f
        const val PIN_ARM = 1.4555647f
        val PIN_HIGHLIGHT = HighlightStyle.SPARKLE
        const val PIN_PALETTE = "fog"
        const val PIN_STIFFNESS = 238.0385f
        const val PIN_CURIOSITY = 0.34122795f
    }
}
