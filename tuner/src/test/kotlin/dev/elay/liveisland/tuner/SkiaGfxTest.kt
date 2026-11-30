package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.paint.CreaturePainter
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SkiaGfxTest {
    @Test
    fun bundledShaderCompilesAndBrokenReloadKeepsTheOldOne() {
        val off = Offscreen()
        val good = off.gfx.source
        val error = off.gfx.setSource(good.replace("half4 main(", "half4 mian("))
        assertNotNull(error, "a broken shader must report an error, not throw")
        assertTrue(off.gfx.source === good)
        assertNull(off.gfx.setSource(CreaturePainter.readShaderResource()))
        val image = off.render(Creature(Genome.from(7)), 0.5f, 120, 120, Background.BLACK)
        assertTrue(image.width == 120)
    }
}
