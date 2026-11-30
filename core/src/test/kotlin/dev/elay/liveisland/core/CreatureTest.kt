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
        for (i in 0..1) {
            assertTrue(listOf(arms.handX[i], arms.handY[i], arms.elbowX[i], arms.elbowY[i], arms.prevHandX[i]).all { it.isFinite() })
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
                        c.onTouch(TouchInput(TouchInput.Action.DOWN, rng.range(-3f, 3f), rng.range(-3f, 3f)))
                        down = true
                    }
                    4, 5, 6 -> if (down) {
                        c.onTouch(
                            TouchInput(
                                TouchInput.Action.MOVE, rng.range(-4f, 4f), rng.range(-4f, 4f),
                                rng.range(-15f, 15f), rng.range(-15f, 15f),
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
    fun strandRootsStayPutOutsideTheHoleAndSegmentsKeepTheirLength() {
        val g = Genome.from(4L)
        val c = Creature(g)
        val f = c.strands
        val rootX = FloatArray(f.strandCount) { f.x[f.index(it, 0)] }
        val rootY = FloatArray(f.strandCount) { f.y[f.index(it, 0)] }
        c.setLinearAcceleration(25f, -10f)
        c.run(0.5f)
        c.setLinearAcceleration(0f, 0f)
        c.run(2f)
        for (s in 0 until f.strandCount) {
            val r = f.index(s, 0)
            assertEquals(rootX[s], f.x[r])
            assertEquals(rootY[s], f.y[r])
            assertTrue(hypot(f.x[r], f.y[r]) > 1.1f, "root outside the hole")
            assertTrue(c.anatomy.insideBall(f.x[r], f.y[r]), "root inside the hair ball")
            for (i in 1 until f.perStrand) {
                val a = f.index(s, i - 1)
                val b = f.index(s, i)
                assertEquals(f.segmentLength[s], hypot(f.x[b] - f.x[a], f.y[b] - f.y[a]), 1e-4f)
                assertTrue(hypot(f.x[b], f.y[b]) >= 1f, "no hair in the hole")
            }
        }
    }

    @Test
    fun armsTakeTheirMoodPosesAndSettle() {
        val c = Creature(Genome.DEFAULT)
        c.run(1f)
        val restY = c.arms.handY[1]
        c.setMood(Mood.SURPRISED)
        c.run(0.4f)
        assertEquals(dev.elay.liveisland.core.body.ArmPose.FLAIL, c.arms.pose)
        assertTrue(c.arms.handY[1] < restY - 0.3f, "hands go up when surprised")
        c.setMood(Mood.WORRIED)
        c.run(1.5f)
        val a = c.anatomy
        assertTrue(hypot(c.arms.handX[1] - a.eyeX, c.arms.handY[1] - a.eyeY) < a.eyeRadius, "worried hands cover the eyes")
        // A finger near the right side gets reached for.
        val fx = a.shoulderX + 1.1f
        val fy = a.shoulderY - 0.3f
        c.onTouch(TouchInput(TouchInput.Action.DOWN, fx, fy))
        c.run(0.6f)
        assertEquals(dev.elay.liveisland.core.body.ArmPose.REACH_FINGER, c.arms.pose)
        assertTrue(hypot(c.arms.handX[1] - fx, c.arms.handY[1] - fy) < 0.2f, "the hand reaches the finger")
        c.onTouch(TouchInput(TouchInput.Action.UP, fx, fy))
        // A wave plays once, then the creature settles back to IDLE.
        c.setMood(Mood.HAPPY)
        var t = 0f
        while (c.frameState != FrameState.IDLE && t < 10f) {
            c.step(frame)
            t += frame
        }
        assertEquals(FrameState.IDLE, c.frameState, "settled after the wave ($t s)")
    }

    @Test
    fun elbowsKeepBothBonesTheirLength() {
        for (seed in listOf(1L, 2L, 3L)) {
            val c = Creature(Genome.from(seed))
            val a = c.anatomy
            for (m in Mood.entries) {
                c.setMood(m)
                c.run(0.5f)
                for (i in 0..1) {
                    val arms = c.arms
                    assertEquals(a.upperArm, hypot(arms.elbowX[i] - arms.shoulderX[i], arms.elbowY[i] - arms.shoulderY[i]), 1e-3f)
                    assertEquals(a.foreArm, hypot(arms.handX[i] - arms.elbowX[i], arms.handY[i] - arms.elbowY[i]), 1e-3f)
                }
            }
        }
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
            c.tap(0.6f, 0.3f)
            c.run(0.15f)
        }
        assertEquals(Mood.ANNOYED, c.mood)
        c.run(2f)
        assertEquals(Mood.CONTENT, c.mood)

        // Slow stroke: petted while touching, lingers briefly after.
        c.onTouch(TouchInput(TouchInput.Action.DOWN, -1.8f, -1.6f))
        assertEquals(FrameState.TOUCH, c.frameState)
        var x = -1.8f
        repeat(60) {
            x += 0.06f
            c.onTouch(TouchInput(TouchInput.Action.MOVE, x, -1.6f, vx = 3.6f))
            c.step(frame)
        }
        assertEquals(Mood.PETTED, c.mood)
        c.run(3f)
        assertEquals(Mood.PETTED, c.mood, "still touching")
        c.onTouch(TouchInput(TouchInput.Action.UP, x, -1.6f))
        assertEquals(FrameState.ACTIVE, c.frameState)
        c.run(2f)
        assertEquals(Mood.CONTENT, c.mood)
    }

    @Test
    fun strokingCombsTheFur() {
        val c = Creature(Genome.DEFAULT)
        val restX = c.strands.x.copyOf()
        c.onTouch(TouchInput(TouchInput.Action.DOWN, 2.4f, -1.2f))
        var y = -1.2f
        repeat(30) {
            y += 0.09f
            c.onTouch(TouchInput(TouchInput.Action.MOVE, 2.5f, y, vy = 5.4f))
            c.step(frame)
        }
        var moved = 0f
        for (k in restX.indices) moved = maxOf(moved, abs(c.strands.x[k] - restX[k]))
        assertTrue(moved > 0.02f, "hair moved $moved")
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
