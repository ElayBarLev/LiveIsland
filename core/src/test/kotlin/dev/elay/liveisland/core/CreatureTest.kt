package dev.elay.liveisland.core

import dev.elay.liveisland.core.frame.FrameState
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CreatureTest {
    private val frame = 1f / 60f

    private fun Creature.assertFinite() {
        assertTrue(face.values.all { it.isFinite() }, "face ${face.values.toList()}")
        assertTrue(listOf(body.offsetX, body.offsetY, body.scaleX, body.scaleY, body.tilt, body.breath).all { it.isFinite() })
        assertTrue(body.scaleX > 0f && body.scaleY > 0f)
        for (k in 0 until strands.size) {
            assertTrue(strands.x[k].isFinite() && strands.y[k].isFinite())
            assertTrue(strands.prevX[k].isFinite() && strands.prevY[k].isFinite())
        }
        assertTrue(alpha in 0f..1f && alpha.isFinite())
    }

    private fun Creature.run(seconds: Float, dt: Float = frame) {
        var t = 0f
        while (t < seconds) {
            step(dt)
            t += dt
        }
    }

    private fun Creature.tap(x: Float = 0f, y: Float = 0f) {
        onTouch(TouchInput(TouchInput.Action.DOWN, x, y))
        step(frame)
        onTouch(TouchInput(TouchInput.Action.UP, x, y))
    }

    @Test
    fun sixtySecondsOfTouchesAndShakesStayFinite() {
        for (seed in listOf(0L, 1L, 77L, -3L)) {
            val c = Creature(Genome.from(seed))
            val rng = SplitMix64(seed + 100)
            var t = 0f
            var down = false
            while (t < 60f) {
                // Uneven frame times, like a real display: 8–40 ms, with the odd 250 ms hitch.
                val dt = if (rng.chance(0.01f)) 0.25f else rng.range(0.008f, 0.04f)
                when (rng.nextInt(40)) {
                    0 -> c.setLinearAcceleration(rng.range(-30f, 30f), rng.range(-30f, 30f))
                    1 -> c.setLinearAcceleration(0f, 0f)
                    2 -> c.setGravity(rng.range(-9.8f, 9.8f), rng.range(-9.8f, 9.8f))
                    3 -> if (!down) {
                        c.onTouch(TouchInput(TouchInput.Action.DOWN, rng.range(-1f, 1f), rng.range(-1f, 1f)))
                        down = true
                    }
                    4, 5, 6 -> if (down) {
                        c.onTouch(
                            TouchInput(
                                TouchInput.Action.MOVE, rng.range(-1.3f, 1.3f), rng.range(-1.3f, 1.3f),
                                rng.range(-5f, 5f), rng.range(-5f, 5f),
                            ),
                        )
                    }
                    7 -> if (down) {
                        c.onTouch(TouchInput(if (rng.chance(0.8f)) TouchInput.Action.UP else TouchInput.Action.CANCEL, 0f, 0f))
                        down = false
                    }
                    8 -> c.setMood(Mood.entries[rng.nextInt(Mood.entries.size)])
                    9 -> c.glance(rng.range(-1f, 1f), rng.range(-1f, 1f))
                    10 -> if (rng.chance(0.1f)) c.setHidden(rng.chance(0.5f))
                    else -> Unit
                }
                c.step(dt)
                c.assertFinite()
                t += dt
            }
            c.step(Float.NaN)
            c.step(-1f)
            c.setGravity(Float.NaN, 0f)
            c.setLinearAcceleration(Float.POSITIVE_INFINITY, 0f)
            c.step(frame)
            c.assertFinite()
        }
    }

    @Test
    fun strandRootsStayOnTheRimAndSegmentsKeepTheirLength() {
        val g = Genome.from(4L)
        val c = Creature(g)
        c.setLinearAcceleration(25f, -10f)
        c.run(0.5f)
        c.setLinearAcceleration(0f, 0f)
        c.run(2f)
        val f = c.strands
        for (s in 0 until f.strandCount) {
            val r = f.index(s, 0)
            assertEquals(1f, f.x[r] * f.x[r] + (f.y[r] * g.bodyAspect) * (f.y[r] * g.bodyAspect), 1e-4f)
            for (i in 1 until f.perStrand) {
                val a = f.index(s, i - 1)
                val b = f.index(s, i)
                assertEquals(f.segmentLength, hypot(f.x[b] - f.x[a], f.y[b] - f.y[a]), 1e-5f)
            }
        }
        assertEquals(g.furLength, f.segmentLength * (f.perStrand - 1), 1e-6f)
    }

    @Test
    fun breathesAndBlinksWhileIdle() {
        val c = Creature(Genome.DEFAULT)
        var minOpen = 1f
        var minSy = 10f
        var maxSy = 0f
        repeat(60 * 12) {
            c.step(frame)
            minOpen = minOf(minOpen, c.face.leftOpen)
            minSy = minOf(minSy, c.body.scaleY)
            maxSy = maxOf(maxSy, c.body.scaleY)
            // Squash keeps the documented sx = 1/√sy relation (on top of the mood's uniform scale).
            val sy = c.body.scaleY / c.face.bodyScale
            assertEquals(c.face.bodyScale, c.body.scaleX * kotlin.math.sqrt(sy), 1e-4f)
        }
        assertTrue(minOpen < 0.2f, "it blinked")
        assertTrue(maxSy - minSy > 0.02f, "it breathes")
        assertEquals(FrameState.IDLE, c.frameState)
    }

    @Test
    fun shakeIsSurprisedAndActiveThenSettlesAndSleeps() {
        val c = Creature(Genome.DEFAULT)
        c.sleepAfterIdleSec = 5f
        c.setLinearAcceleration(20f, 5f)
        assertEquals(Mood.SURPRISED, c.mood)
        assertEquals(FrameState.ACTIVE, c.frameState)
        c.run(0.2f)
        c.setLinearAcceleration(0f, 0f)
        var t = 0f
        while (c.frameState == FrameState.ACTIVE && t < 15f) {
            c.step(frame)
            t += frame
        }
        assertEquals(FrameState.IDLE, c.frameState, "settled after $t s")
        assertEquals(Mood.CONTENT, c.mood, "surprise wore off")
        t = 0f
        while (c.frameState == FrameState.IDLE && t < 30f) {
            c.step(frame)
            t += frame
        }
        assertEquals(FrameState.SLEEP, c.frameState)
        assertTrue(c.face.leftOpen < 0.2f, "dozed off with its eyes closed, not staring")
        assertEquals(1f, c.alpha)
        // A boop wakes it.
        c.tap()
        assertEquals(FrameState.ACTIVE, c.frameState)
        assertEquals(Mood.HAPPY, c.mood)
    }

    @Test
    fun touchMoods() {
        val c = Creature(Genome.DEFAULT)
        // Boop.
        c.tap()
        assertEquals(Mood.HAPPY, c.mood)
        c.run(3f)
        assertEquals(Mood.CONTENT, c.mood)

        // Rapid pokes: annoyed, then forgiven.
        repeat(3) {
            c.tap(0.2f, 0.1f)
            c.run(0.15f)
        }
        assertEquals(Mood.ANNOYED, c.mood)
        c.run(2f)
        assertEquals(Mood.CONTENT, c.mood)

        // Slow stroke: petted while touching, lingers briefly after.
        c.onTouch(TouchInput(TouchInput.Action.DOWN, -0.6f, -0.5f))
        assertEquals(FrameState.TOUCH, c.frameState)
        var x = -0.6f
        repeat(60) {
            x += 0.02f
            c.onTouch(TouchInput(TouchInput.Action.MOVE, x, -0.5f, vx = 1.2f))
            c.step(frame)
        }
        assertEquals(Mood.PETTED, c.mood)
        c.run(3f)
        assertEquals(Mood.PETTED, c.mood, "still touching")
        c.onTouch(TouchInput(TouchInput.Action.UP, x, -0.5f))
        assertEquals(FrameState.ACTIVE, c.frameState)
        c.run(2f)
        assertEquals(Mood.CONTENT, c.mood)
    }

    @Test
    fun strokingCombsTheFur() {
        val c = Creature(Genome.DEFAULT)
        val restX = c.strands.x.copyOf()
        c.onTouch(TouchInput(TouchInput.Action.DOWN, 0.9f, -0.4f))
        var y = -0.4f
        repeat(30) {
            y += 0.03f
            c.onTouch(TouchInput(TouchInput.Action.MOVE, 0.95f, y, vy = 1.8f))
            c.step(frame)
        }
        var moved = 0f
        for (k in restX.indices) moved = maxOf(moved, abs(c.strands.x[k] - restX[k]))
        assertTrue(moved > 0.005f, "fur moved $moved")
    }

    @Test
    fun hiddenFreezesEverythingAndUnhidesToIdle() {
        val c = Creature(Genome.DEFAULT)
        c.setLinearAcceleration(20f, 0f)
        c.run(0.1f)
        c.setHidden(true)
        assertEquals(FrameState.HIDDEN, c.frameState)
        val snapshot = c.strands.x.copyOf()
        val face = c.face.values.copyOf()
        c.onTouch(TouchInput(TouchInput.Action.DOWN, 0f, 0f))
        c.setLinearAcceleration(30f, 0f)
        c.setMood(Mood.DIZZY)
        c.run(2f)
        assertEquals(FrameState.HIDDEN, c.frameState)
        assertTrue(snapshot.contentEquals(c.strands.x))
        assertTrue(face.contentEquals(c.face.values))
        c.setHidden(false)
        assertEquals(FrameState.IDLE, c.frameState)
        assertEquals(Mood.DIZZY, c.baseMood)
    }

    @Test
    fun moodTransitionGoesActiveAndTheFaceFollows() {
        val c = Creature(Genome.DEFAULT)
        c.run(1f)
        c.setMood(Mood.HUNGRY)
        assertEquals(FrameState.ACTIVE, c.frameState)
        c.run(4f)
        assertTrue(c.face.bodyScale < 0.97f, "hungry shrinks")
        assertTrue(c.face.furLift < -0.4f, "fur goes flat")
        assertNotEquals(FrameState.TOUCH, c.frameState)
    }

    @Test
    fun interpolationAlphaTracksTheAccumulator() {
        val c = Creature(Genome.DEFAULT)
        c.setLinearAcceleration(5f, 0f)
        c.step(frame * 0.5f)
        assertEquals(0.5f, c.alpha, 0.01f)
        c.step(frame * 0.25f)
        assertEquals(0.75f, c.alpha, 0.01f)
        c.step(frame * 0.5f)
        assertEquals(0.25f, c.alpha, 0.01f)
    }
}
