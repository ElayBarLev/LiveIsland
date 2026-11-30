package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.TouchInput
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.EyeStyle
import dev.elay.liveisland.core.seed.HighlightStyle
import dev.elay.liveisland.core.seed.Palette
import dev.elay.liveisland.core.seed.Palettes
import dev.elay.liveisland.paint.CreaturePainter
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Rect
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.Color
import java.awt.Cursor
import java.awt.Dimension
import java.awt.Font
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.GridLayout
import java.awt.KeyboardFocusManager
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.ByteArrayInputStream
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.imageio.ImageIO
import javax.swing.BorderFactory
import javax.swing.Box
import javax.swing.ImageIcon
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JComponent
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JSlider
import javax.swing.JSpinner
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.SpinnerNumberModel
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import javax.swing.Timer
import javax.swing.WindowConstants
import javax.swing.text.DefaultCaret
import javax.swing.text.JTextComponent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * The tuner window: a magnified creature (mouse = finger) plus real-size previews on a [SkiaLayer], and a Swing side
 * panel for seed, genome overrides, mood, strands, background, time and the shader. Everything runs on the EDT.
 */
class TunerWindow(initialSeed: Long, startContext: Wallpaper? = null, private val windowSize: Dimension = Dimension(1400, 950)) {

    // --- shader ----------------------------------------------------------------------------------------------
    private val shaderFile: File? = System.getProperty("liveisland.shader")?.let(::File)?.takeIf { it.isFile }
    private val gfx: SkiaGfx
    private val painter: CreaturePainter
    private var shaderStamp = 0L
    private val shaderStatus = JLabel()
    private val shaderError = JTextArea(4, 30)

    // --- creature state ------------------------------------------------------------------------------------------
    private var seed = initialSeed
    private var seedGenome = Genome.from(seed)
    private val numberOverrides = HashMap<String, Float>()
    private var paletteOverride: Palette? = null
    private var highlightOverride: HighlightStyle? = null
    /** Unlike the other overrides, the eye style stays when the seed changes, so you can compare styles across seeds. */
    private var eyeStyleOverride: EyeStyle? = null
    private var genome = seedGenome
    private var children = CreaturePainter.DEFAULT_CHILDREN
    private var showGuides = false
    // The island: on = the hole is a pill of these dimensions (hole radii), animated by the creature.
    private var islandOn = false
    private var pillHalf = HoleShape.TYPICAL_ISLAND_HALF_LENGTH
    private var pillRadius = HoleShape.TYPICAL_ISLAND_RADIUS
    private var pillOffset = 0f
    /** Extra half-width the main view fits (eases toward the pill's extent so the view zooms smoothly). */
    private var fitExtra = 0f
    private lateinit var creature: Creature
    private var hidden = false

    // --- view and time -----------------------------------------------------------------------------------------------
    private var background = Background.BLACK
    private var realSize = true
    private var phoneContext = false
    private var wallpaper = Wallpaper.DARK
    private val context = PhoneContext()
    /** Where the hole was drawn in the magnified context strip (for the mouse), layer px. */
    private var ctxHoleX = 0f
    private var ctxHoleY = 0f
    private var ctxHoleR = 1f
    private var phoneDensity = 3.0
    private var monitorDpi = 96.0
    private var timeScale = 1f
    private var paused = false
    private var pacing = true
    private var stepRequests = 0
    private var simTime = 0.0
    private var lastNs = 0L
    private var pendingSec = 0f
    private var gravityAngle = 0.0
    private var shakeLeft = 0f
    private var shakeSign = 1f

    // fps over ~half-second windows
    private var simFrames = 0
    private var renderFrames = 0
    private var fpsWindowNs = 0L
    private var simFps = 0f
    private var renderFps = 0f
    /** Smoothed CPU time of `creature.step` and of the painter's calls for the main view (not GPU time). */
    private var stepMs = 0.0
    private var drawMs = 0.0

    // main view rect in layer pixels, for the mouse
    private var mainX = 0f
    private var mainY = 0f
    private var mainW = 1
    private var mainH = 1
    private var fingerDown = false
    private var lastMouseNs = 0L
    private var lastMouseX = 0f
    private var lastMouseY = 0f
    private var mouseVx = 0f
    private var mouseVy = 0f

    // --- UI ------------------------------------------------------------------------------------------------------
    private val frame = JFrame("LiveIsland tuner")
    private val layer = SkiaLayer()
    private val cards = JPanel(CardLayout())
    private val seedField = JTextField(10)
    private val readout = JTextArea(11, 40)
    private lateinit var sideColumn: ScrollColumn
    private lateinit var sideScroll: JScrollPane
    private val status = JLabel(" ")
    private var syncing = false
    private val numberRows = ArrayList<NumberRow>()
    private lateinit var paletteBox: JComboBox<String>
    private lateinit var highlightBox: JComboBox<HighlightStyle>
    private lateinit var paletteSeeded: JLabel
    private lateinit var highlightSeeded: JLabel
    private lateinit var eyeStyleBox: JComboBox<EyeStyle>
    private lateinit var eyeStyleSeeded: JLabel
    private val keepOverrides = JCheckBox("Keep overrides across seeds")
    private val gallery = Gallery()

    init {
        val bundled = CreaturePainter.shaderSource()
        val fromFile = shaderFile?.let { f -> runCatching { f.readText() }.getOrNull() }
        gfx = SkiaGfx(bundled)
        if (fromFile != null && fromFile != bundled) {
            val err = gfx.setSource(fromFile)
            showShaderResult(err, "loaded from source tree")
        } else {
            showShaderResult(null, if (shaderFile != null) "watching source file" else "bundled copy (no source file to watch)")
        }
        shaderStamp = shaderFile?.let { it.lastModified() xor it.length() } ?: 0L
        painter = CreaturePainter(gfx)
        rebuild()
        if (startContext != null) {
            phoneContext = true
            wallpaper = startContext
        }
    }

    fun show() {
        monitorDpi = Toolkit.getDefaultToolkit().screenResolution.toDouble()

        layer.renderDelegate = object : SkikoRenderDelegate {
            override fun onRender(canvas: Canvas, width: Int, height: Int, nanoTime: Long) {
                renderFrame(canvas, width, height)
                layer.needRedraw()
            }
        }
        installMouse()
        installKeys()

        cards.add(layer, "editor")
        cards.add(gallery.panel, "gallery")

        val side = buildPanel()
        sideScroll = ScrollColumn.scrollPane(side, SIDE_WIDTH)
        frame.defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
        frame.contentPane.layout = BorderLayout()
        frame.contentPane.add(cards, BorderLayout.CENTER)
        frame.contentPane.add(sideScroll, BorderLayout.EAST)
        frame.setSize(windowSize.width, windowSize.height)
        frame.setLocationRelativeTo(null)
        frame.isVisible = true
        layer.needRedraw()

        Timer(250) { updateReadout() }.start()
        if (shaderFile != null) Timer(300) { pollShader() }.start()
    }

    /**
     * Self-check: after [afterSec], save what the window's SkiaLayer drew to [out], print the render API and exit.
     * Also saves the side panel: `-panel-top.png` (the visible part, scrolled to the top after the readout has
     * updated a few times, to prove it stays there), `-panel-bottom.png` (scrolled to the end) and `-panel-full.png`
     * (the whole column at its real height, to spot clipped rows).
     */
    fun screenshotAndExit(out: File, afterSec: Float) {
        Timer((afterSec * 1000).toInt()) {
            val bitmap = layer.screenshot()
            if (bitmap == null) {
                System.err.println("Window screenshot failed (render info: ${layer.renderInfo})")
                kotlin.system.exitProcess(1)
            }
            val image = org.jetbrains.skia.Image.makeFromBitmap(bitmap)
            out.absoluteFile.parentFile?.mkdirs()
            out.writeBytes(Offscreen.png(image))
            println("Wrote ${out.absolutePath} (${bitmap.width}x${bitmap.height}); ${layer.renderInfo.lines().firstOrNull()}")
            updateReadout()
            println(readout.text)
            panelShots(out)
        }.apply { isRepeats = false }.start()
    }

    private fun panelShots(out: File) {
        val base = out.absolutePath.removeSuffix(".png")
        val bar = sideScroll.verticalScrollBar
        fun save(c: JComponent, w: Int, h: Int, suffix: String) {
            val img = java.awt.image.BufferedImage(w.coerceAtLeast(1), h.coerceAtLeast(1), java.awt.image.BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            c.paint(g)
            g.dispose()
            ImageIO.write(img, "png", File("$base-$suffix.png"))
            println("Wrote $base-$suffix.png (${img.width}x${img.height})")
        }
        bar.value = 0
        // Let the 4 Hz readout update a few times: the panel must stay scrolled to the top.
        Timer(1200) {
            val stayed = bar.value
            save(sideScroll, sideScroll.width, sideScroll.height, "panel-top")
            bar.value = bar.maximum
            sideScroll.validate()
            save(sideScroll, sideScroll.width, sideScroll.height, "panel-bottom")
            val col = sideColumn
            save(col, col.width, col.preferredSize.height.also { col.setSize(col.width, it); col.validate() }, "panel-full")
            println(
                "panel: frame ${frame.width}x${frame.height}, viewport ${sideScroll.viewport.width}x${sideScroll.viewport.height}, " +
                    "column ${col.width}x${col.preferredSize.height}, scroll after readout updates = $stayed (want 0), " +
                    "max ${bar.maximum - bar.visibleAmount}, h-scroll ${sideScroll.horizontalScrollBar.isVisible}",
            )
            kotlin.system.exitProcess(0)
        }.apply { isRepeats = false }.start()
    }

    // ============================================================================================================
    // Creature

    private fun currentGenome(): Genome {
        var g = seedGenome
        for (f in GenomeFields.NUMBERS) numberOverrides[f.label]?.let { g = f.set(g, it) }
        paletteOverride?.let { g = g.copy(palette = it) }
        highlightOverride?.let { g = g.copy(highlight = it) }
        eyeStyleOverride?.let { g = g.copy(eyeStyle = it) }
        return g
    }

    /** New creature from the current genome; keeps mood, hidden and gravity. */
    private fun rebuild() {
        val mood = if (::creature.isInitialized) creature.baseMood else Mood.CONTENT
        genome = currentGenome()
        creature = Creature(genome).also {
            it.setMood(mood)
            it.setHidden(hidden)
            if (islandOn) it.setHoleShape(pillHalf, pillOffset, pillRadius, animate = false)
        }
        applyGravity()
        painter.childCount = children
        painter.showGuides = showGuides
        painter.bind(creature)
        fingerDown = false
    }

    private fun setSeed(s: Long) {
        seed = s
        seedGenome = Genome.from(s)
        if (!keepOverrides.isSelected) {
            numberOverrides.clear()
            paletteOverride = null
            highlightOverride = null
        }
        rebuild()
        syncControls()
    }

    private fun applyGravity() {
        creature.setGravity((STANDARD_G * sin(gravityAngle)).toFloat(), (STANDARD_G * cos(gravityAngle)).toFloat())
    }

    /** Island on/off or new pill dimensions: the creature animates its hole over. */
    private fun applyIsland() {
        if (islandOn) creature.setHoleShape(pillHalf, pillOffset, pillRadius) else creature.setHoleShape(0f)
    }

    private fun pillExtent() = pillHalf + kotlin.math.abs(pillOffset) + (pillRadius - 1f).coerceAtLeast(0f)

    private fun shake() {
        shakeLeft = SHAKE_SEC
        shakeSign = -shakeSign
        creature.setLinearAcceleration(30f * shakeSign, -12f)
    }

    // ============================================================================================================
    // Rendering (EDT, called by Skiko every vsync)

    private fun renderFrame(canvas: Canvas, width: Int, height: Int) {
        val now = System.nanoTime()
        val dt = if (lastNs == 0L) 1f / 60f else ((now - lastNs) / 1e9f).coerceIn(0f, MAX_DT)
        lastNs = now
        pendingSec += dt

        // Pace like CreatureView: only step when the frame state's target rate says a frame is due.
        val target = creature.frameState.targetFps
        val due = when {
            stepRequests > 0 -> true
            !pacing || target == null -> true
            target == 0f -> false
            else -> pendingSec >= 1f / target - PACING_SLACK
        }
        if (target == 0f && pacing) pendingSec = 0f
        if (due) {
            var simDt = if (paused) 0f else pendingSec * timeScale
            if (stepRequests > 0) {
                simDt += Creature.FIXED_STEP
                stepRequests--
            }
            pendingSec = 0f
            if (shakeLeft > 0f) {
                shakeLeft -= simDt
                if (shakeLeft <= 0f) creature.setLinearAcceleration(0f, 0f)
            }
            val t0 = System.nanoTime()
            creature.step(simDt)
            stepMs = stepMs * 0.95 + (System.nanoTime() - t0) / 1e6 * 0.05
            painter.timeSec += simDt
            simTime += simDt
            simFrames++
        }
        renderFrames++
        if (fpsWindowNs == 0L) fpsWindowNs = now
        if (now - fpsWindowNs >= 500_000_000L) {
            val span = (now - fpsWindowNs) / 1e9f
            simFps = simFrames / span
            renderFps = renderFrames / span
            simFrames = 0
            renderFrames = 0
            fpsWindowNs = now
        }

        val wantExtra = if (islandOn) pillExtent() else 0f
        fitExtra += (wantExtra - fitExtra) * (1f - kotlin.math.exp(-dt / FIT_EASE_SEC))
        canvas.clear(0xFF1B1D22.toInt())
        val scale = layer.contentScale
        val m = 12f * scale
        if (phoneContext) {
            val t1 = System.nanoTime()
            drawPhoneContext(canvas, width, height, m)
            drawMs = drawMs * 0.95 + (System.nanoTime() - t1) / 1e6 * 0.05
            return
        }
        val frames = realSizeFrames(scale)
        val columnW = if (realSize) frames.maxOf { it.second } + 2 * m else 0f
        mainX = m
        mainY = m
        mainW = max(1, (width - columnW - 2 * m).toInt())
        mainH = max(1, (height - 2 * m).toInt())
        val t1 = System.nanoTime()
        drawCreatureFrame(canvas, mainX, mainY, mainW, mainH)
        drawMs = drawMs * 0.95 + (System.nanoTime() - t1) / 1e6 * 0.05

        if (realSize) {
            var y = m
            val x = width - columnW + m
            for ((_, size) in frames) {
                val s = size.toInt().coerceAtLeast(8)
                val sh = (s * CreaturePainter.FRAME_H / CreaturePainter.FRAME_W).toInt()
                drawCreatureFrame(canvas, x, y, s, sh)
                y += sh + m
            }
        }
    }

    /**
     * (label, frame width in layer px): the creature around a 9 dp and a 7 dp hole at physical size on this monitor,
     * and around a 9 dp hole at 1:1 phone px. The painter's frame is FRAME_W hole radii wide.
     */
    private fun realSizeFrames(contentScale: Float): List<Pair<String, Float>> = listOf(
        "9 dp hole, physical" to (CreaturePainter.FRAME_W * 9.0 / 160.0 * monitorDpi * contentScale).toFloat(),
        "7 dp hole, physical" to (CreaturePainter.FRAME_W * 7.0 / 160.0 * monitorDpi * contentScale).toFloat(),
        "9 dp hole, phone pixels" to (CreaturePainter.FRAME_W * 9.0 * phoneDensity).toFloat(),
    )

    private fun drawCreatureFrame(canvas: Canvas, x: Float, y: Float, w: Int, h: Int) {
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.clipRect(Rect.makeWH(w.toFloat(), h.toFloat()))
        background.draw(canvas, 0f, 0f, w.toFloat(), h.toFloat())
        gfx.canvas = canvas
        painter.draw(w, h, fitExtra)
        canvas.restoreToCount(save)
        outline.color = 0xFF3A3D45.toInt()
        canvas.drawRect(x - 0.5f, y - 0.5f, x + w + 0.5f, y + h + 0.5f, outline)
    }

    /**
     * Phone context: the top of a phone screen (wallpaper, status bar, punch-hole) with the creature around the hole.
     * Top: at physical size on this monitor (set Monitor DPI). Below: the same strip magnified to the view's width,
     * where the mouse is the finger.
     */
    private fun drawPhoneContext(canvas: Canvas, width: Int, height: Int, m: Float) {
        val stripDp = CONTEXT_STRIP_DP
        val physPerDp = (monitorDpi / 160.0 * layer.contentScale).toFloat()
        var y = m
        drawContextStrip(canvas, (width - context.screenWidthDp * physPerDp) / 2f, y, physPerDp, stripDp)
        y += stripDp * physPerDp + 2 * m
        val magPerDp = minOf((width - 2 * m) / context.screenWidthDp, (height - y - m) / stripDp).coerceAtLeast(0.5f)
        val x = (width - context.screenWidthDp * magPerDp) / 2f
        drawContextStrip(canvas, x, y, magPerDp, stripDp)
        mainX = x
        mainY = y
        mainW = (context.screenWidthDp * magPerDp).toInt()
        mainH = (stripDp * magPerDp).toInt()
        ctxHoleX = x + context.screenWidthDp * magPerDp / 2f
        ctxHoleY = y + context.holeCenterYDp * magPerDp
        ctxHoleR = context.holeRadiusDp * magPerDp
    }

    private fun drawContextStrip(canvas: Canvas, x: Float, y: Float, pxPerDp: Float, stripDp: Float) {
        context.density = pxPerDp
        val w = context.widthPx
        val h = stripDp * pxPerDp
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.clipRect(Rect.makeWH(w, h))
        context.drawBackground(canvas, w, h, wallpaper, LocalTime.now().format(CLOCK))
        context.drawHole(canvas, w / 2f)
        gfx.canvas = canvas
        painter.layoutHole(w / 2f, context.holeCenterYPx, context.holeRadiusPx)
        painter.drawLaidOut(w.toInt(), h.toInt())
        canvas.restoreToCount(save)
        outline.color = 0xFF3A3D45.toInt()
        canvas.drawRect(x - 0.5f, y - 0.5f, x + w + 0.5f, y + h + 0.5f, outline)
    }

    private val outline = Paint().apply {
        mode = PaintMode.STROKE
        strokeWidth = 1f
    }

    // ============================================================================================================
    // Input

    private fun installMouse() {
        val mouse = object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                if (!SwingUtilities.isLeftMouseButton(e)) return
                val (px, py) = toLayerPx(e)
                if (px < mainX || py < mainY || px > mainX + mainW || py > mainY + mainH) return
                fingerDown = true
                lastMouseNs = System.nanoTime()
                lastMouseX = px
                lastMouseY = py
                mouseVx = 0f
                mouseVy = 0f
                touch(TouchInput.Action.DOWN, px, py)
            }

            override fun mouseDragged(e: MouseEvent) {
                if (!fingerDown) return
                val (px, py) = toLayerPx(e)
                val now = System.nanoTime()
                val dt = ((now - lastMouseNs) / 1e9f).coerceAtLeast(1e-3f)
                // Body units per second, lightly smoothed (Android's VelocityTracker does similar).
                val vx = (px - lastMouseX) / painter.scale / dt
                val vy = (py - lastMouseY) / painter.scale / dt
                mouseVx = mouseVx * 0.4f + vx * 0.6f
                mouseVy = mouseVy * 0.4f + vy * 0.6f
                lastMouseNs = now
                lastMouseX = px
                lastMouseY = py
                touch(TouchInput.Action.MOVE, px, py)
            }

            override fun mouseReleased(e: MouseEvent) {
                if (!fingerDown || !SwingUtilities.isLeftMouseButton(e)) return
                fingerDown = false
                val (px, py) = toLayerPx(e)
                touch(TouchInput.Action.UP, px, py)
            }
        }
        layer.addMouseListener(mouse)
        layer.addMouseMotionListener(mouse)
        layer.canvas.cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
    }

    private fun toLayerPx(e: MouseEvent): Pair<Float, Float> {
        val s = layer.contentScale
        return e.x * s to e.y * s
    }

    private fun touch(action: TouchInput.Action, px: Float, py: Float) {
        // The painter's last layout may be a real-size frame, so map with the main view's own layout.
        if (phoneContext) {
            painter.layoutHole(ctxHoleX - mainX, ctxHoleY - mainY, ctxHoleR)
        } else {
            painter.layout(mainW, mainH, fitExtra)
        }
        creature.onTouch(
            TouchInput(
                action = action,
                x = painter.toBodyX(px - mainX),
                y = painter.toBodyY(py - mainY),
                vx = mouseVx,
                vy = mouseVy,
                timeMs = System.currentTimeMillis(),
            ),
        )
    }

    private fun installKeys() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher { e ->
            if (e.id != KeyEvent.KEY_PRESSED || !frame.isActive) return@addKeyEventDispatcher false
            if (KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner is JTextComponent) {
                return@addKeyEventDispatcher false
            }
            when (e.keyCode) {
                KeyEvent.VK_S -> shake()
                KeyEvent.VK_LEFT -> tilt(-TILT_STEP)
                KeyEvent.VK_RIGHT -> tilt(TILT_STEP)
                KeyEvent.VK_UP -> tiltTo(0.0)
                KeyEvent.VK_DOWN -> tiltTo(PI)
                KeyEvent.VK_SPACE -> pauseBox.doClick()
                KeyEvent.VK_PERIOD -> stepRequests++
                else -> return@addKeyEventDispatcher false
            }
            true
        }
    }

    private fun tilt(by: Double) = tiltTo(gravityAngle + by)

    private fun tiltTo(angle: Double) {
        gravityAngle = angle
        applyGravity()
    }

    // ============================================================================================================
    // Side panel

    private val pauseBox = JCheckBox("Pause (Space)")

    private fun buildPanel(): ScrollColumn {
        val p = ScrollColumn()
        sideColumn = p
        p.border = BorderFactory.createEmptyBorder(8, 8, 8, 8)

        p.add(section("Mode"))
        p.add(flow(
            JButton("Editor").apply { addActionListener { showEditor() } },
            JButton("Gallery").apply { addActionListener { showGallery() } },
        ))

        p.add(section("Seed"))
        seedField.addActionListener { applySeedField() }
        p.add(flow(
            seedField,
            JButton("Go").apply { addActionListener { applySeedField() } },
            JButton("◀").apply { addActionListener { setSeed(seed - 1) } },
            JButton("▶").apply { addActionListener { setSeed(seed + 1) } },
            JButton("Random").apply { addActionListener { setSeed(Random.nextLong(1, 1_000_000)) } },
        ))
        p.add(flow(
            JButton("Copy genome").apply { addActionListener { copyGenome() } },
            JButton("Reset all to seed").apply { addActionListener { resetAll() } },
        ))
        p.add(flow(keepOverrides))

        p.add(section("Genome (orange = outside the seeded range)"))
        for (f in GenomeFields.NUMBERS) {
            val row = NumberRow(f)
            numberRows += row
            p.add(row.panel)
        }
        paletteBox = JComboBox(Palettes.ALL.map { it.name }.toTypedArray())
        paletteSeeded = JLabel()
        paletteBox.addActionListener {
            if (syncing) return@addActionListener
            val picked = Palettes.byName(paletteBox.selectedItem as String) ?: return@addActionListener
            val p2 = Palettes.applyLightTipRule(picked)
            paletteOverride = if (p2 == seedGenome.palette) null else p2
            rebuild()
            syncControls()
        }
        p.add(choiceRow("palette", paletteBox, paletteSeeded) { paletteOverride = null })
        highlightBox = JComboBox(GenomeFields.HIGHLIGHTS.toTypedArray())
        highlightSeeded = JLabel()
        highlightBox.addActionListener {
            if (syncing) return@addActionListener
            val h = highlightBox.selectedItem as HighlightStyle
            highlightOverride = if (h == seedGenome.highlight) null else h
            rebuild()
            syncControls()
        }
        p.add(choiceRow("highlight", highlightBox, highlightSeeded) { highlightOverride = null })
        eyeStyleBox = JComboBox(GenomeFields.EYE_STYLES.toTypedArray())
        eyeStyleSeeded = JLabel()
        eyeStyleBox.addActionListener {
            if (syncing) return@addActionListener
            val e = eyeStyleBox.selectedItem as EyeStyle
            eyeStyleOverride = if (e == seedGenome.eyeStyle) null else e
            rebuild()
            syncControls()
        }
        p.add(choiceRow("eyes", eyeStyleBox, eyeStyleSeeded) { eyeStyleOverride = null })

        p.add(section("Mood"))
        val moods = JPanel(GridLayout(0, 4, 4, 4))
        for (m in Mood.entries) {
            moods.add(JButton(m.name.lowercase().replaceFirstChar { it.uppercase() }).apply {
                margin = java.awt.Insets(2, 2, 2, 2)
                addActionListener { creature.setMood(m) }
            })
        }
        p.add(singleRow(moods))

        p.add(section("Hair"))
        val childBox = JComboBox(CHILD_COUNTS.map { it.toString() }.toTypedArray()).apply {
            isEditable = true
            selectedItem = children.toString()
            toolTipText = "Child strands around a round hole (a pill adds more along its sides)"
            addActionListener {
                (selectedItem as? String)?.trim()?.toIntOrNull()?.takeIf { it in 0..20000 }?.let {
                    children = it
                    painter.childCount = it
                    painter.bind(creature)
                }
            }
        }
        val guidesBox = JCheckBox("Show guides").apply {
            toolTipText = "Draw the ${Creature.GUIDES} DFTL guide strands on top (red)"
            addActionListener {
                showGuides = isSelected
                painter.showGuides = showGuides
            }
        }
        p.add(flow(JLabel("Child strands"), childBox, guidesBox))
        p.add(note("All hair is strands: ${Creature.GUIDES} simulated guides, and each drawn child strand blends four of them. The readout shows the CPU cost."))

        p.add(section("Island (hole shape)"))
        val islandBox = JCheckBox("Island on").apply {
            toolTipText = "Animate between the round hole and the pill below (the system island's capsule)"
            addActionListener {
                islandOn = isSelected
                applyIsland()
            }
        }
        p.add(flow(islandBox))
        p.add(pillSlider("half-length", 0f, 6f, pillHalf) { pillHalf = it })
        p.add(pillSlider("radius", 0.8f, 2.2f, pillRadius) { pillRadius = it })
        p.add(pillSlider("offset x", -4f, 4f, pillOffset) { pillOffset = it })
        p.add(note(
            "Hole radii. Default: a guessed capsule ${"%.1f".format(Locale.ROOT, 2 * (pillHalf + pillRadius) / 2f)}× the hole's " +
                "diameter wide (real ones look like 3–6×; measure on the phone). Slider changes animate while the island is on.",
        ))

        p.add(section("View"))
        val bgBox = JComboBox(Background.entries.map { it.label }.toTypedArray())
        bgBox.addActionListener {
            background = Background.entries[bgBox.selectedIndex]
            gallery.refresh()
        }
        val realBox = JCheckBox("Real size", realSize).apply { addActionListener { realSize = isSelected } }
        val hiddenBox = JCheckBox("Hidden").apply {
            addActionListener {
                hidden = isSelected
                creature.setHidden(hidden)
            }
        }
        p.add(flow(JLabel("Background"), bgBox, realBox, hiddenBox))
        val wallBox = JComboBox(Wallpaper.entries.map { it.label }.toTypedArray()).apply {
            selectedIndex = wallpaper.ordinal
            addActionListener {
                wallpaper = Wallpaper.entries[selectedIndex]
                gallery.refresh()
            }
        }
        val holeSpin = JSpinner(SpinnerNumberModel(context.holeRadiusDp.toDouble(), 3.0, 30.0, 0.5)).apply {
            addChangeListener { context.holeRadiusDp = (value as Number).toFloat() }
        }
        val contextBox = JCheckBox("Phone context", phoneContext).apply {
            addActionListener {
                phoneContext = isSelected
                gallery.refresh()
            }
        }
        p.add(flow(contextBox, JLabel("Wallpaper"), wallBox, JLabel("Hole r dp"), holeSpin))
        val density = JSpinner(SpinnerNumberModel(phoneDensity, 1.0, 5.0, 0.0625)).apply {
            addChangeListener { phoneDensity = (value as Number).toDouble() }
        }
        val dpi = JSpinner(SpinnerNumberModel(monitorDpi, 50.0, 400.0, 1.0)).apply {
            addChangeListener { monitorDpi = (value as Number).toDouble() }
        }
        p.add(flow(JLabel("Phone density"), density, JLabel("Monitor DPI"), dpi))
        p.add(note(
            "Right column: the creature around a 9 dp and a 7 dp hole at physical size (set your monitor's real DPI), " +
                "then a 9 dp hole at 1:1 phone pixels (density = `adb shell wm density` / 160). Phone context: a " +
                "mock status bar and punch-hole, at physical size on top and magnified below (the mouse works there).",
        ))

        p.add(section("Time"))
        val scaleLabel = JLabel("×1.00")
        val scaleSlider = JSlider(0, 200, 100).apply {
            addChangeListener {
                timeScale = value / 100f
                scaleLabel.text = "×%.2f".format(Locale.ROOT, timeScale)
            }
        }
        pauseBox.addActionListener { paused = pauseBox.isSelected }
        val pacingBox = JCheckBox("Phone frame pacing", pacing).apply { addActionListener { pacing = isSelected } }
        p.add(flow(JLabel("Speed"), scaleSlider, scaleLabel))
        p.add(flow(pauseBox, JButton("Step (.)").apply { addActionListener { stepRequests++ } }, pacingBox))

        p.add(section("Input"))
        p.add(note(
            "Mouse = finger: click = boop, slow drag = stroke (PETTED), fast drags comb the fur, three quick clicks = " +
                "ANNOYED. S = shake. ←/→ tilt gravity 15°, ↑ upright, ↓ upside down. Click the creature first so " +
                "keys don't go to a text field.",
        ))

        p.add(section("Shader"))
        p.add(note(shaderFile?.let { "Hot reload: ${it.path}" } ?: "No source file: run via ./gradlew :tuner:run to hot reload."))
        p.add(flow(shaderStatus, JButton("Reload now").apply { addActionListener { pollShader(force = true) } }))
        shaderError.isEditable = false
        shaderError.lineWrap = true
        shaderError.foreground = Color(0xE0, 0x50, 0x50)
        shaderError.font = Font(Font.MONOSPACED, Font.PLAIN, 11)
        p.add(singleRow(JScrollPane(shaderError).apply { preferredSize = Dimension(200, 80) }))

        p.add(section("State"))
        readout.isEditable = false
        readout.font = Font(Font.MONOSPACED, Font.PLAIN, 11)
        // Setting the text 4×/s must not move the caret: a caret moved to the end scrolls the side panel to the
        // bottom every time (the "can't scroll up" bug).
        (readout.caret as? DefaultCaret)?.updatePolicy = DefaultCaret.NEVER_UPDATE
        (shaderError.caret as? DefaultCaret)?.updatePolicy = DefaultCaret.NEVER_UPDATE
        // The readout's lines are long; let them scroll sideways inside their own box instead of widening the panel.
        p.add(singleRow(JScrollPane(readout, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED).apply {
            border = BorderFactory.createEmptyBorder()
            preferredSize = Dimension(200, readout.preferredSize.height + 18)
        }))
        p.add(singleRow(status))
        p.add(Box.createVerticalGlue())

        syncControls()
        return p
    }

    private fun pillSlider(label: String, min: Float, max: Float, value: Float, set: (Float) -> Unit): JComponent {
        val steps = 200
        val shown = JLabel("%.2f".format(Locale.ROOT, value)).apply { preferredSize = Dimension(48, preferredSize.height) }
        val slider = JSlider(0, steps, Math.round((value - min) / (max - min) * steps)).apply {
            preferredSize = Dimension(90, preferredSize.height)
            minimumSize = Dimension(40, preferredSize.height)
            addChangeListener {
                val v = min + (max - min) * this.value / steps
                shown.text = "%.2f".format(Locale.ROOT, v)
                set(v)
                if (islandOn) applyIsland()
            }
        }
        return gridRow(JLabel(label).apply { preferredSize = Dimension(88, preferredSize.height) }, slider, shown)
    }

    private fun applySeedField() {
        seedField.text.trim().toLongOrNull()?.let { setSeed(it) }
    }

    private fun resetAll() {
        numberOverrides.clear()
        paletteOverride = null
        highlightOverride = null
        eyeStyleOverride = null
        rebuild()
        syncControls()
    }

    private fun copyGenome() {
        val literal = GenomeFields.kotlinLiteral(genome)
        try {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(literal), null)
            status.text = "Copied Genome(...) for seed $seed to the clipboard (also printed to the console)."
        } catch (e: IllegalStateException) {
            status.text = "Clipboard unavailable; the literal is printed to the console."
        }
        println(literal)
    }

    /** Pushes the current genome and seeded values into every control without triggering listeners. */
    private fun syncControls() {
        syncing = true
        seedField.text = seed.toString()
        for (r in numberRows) r.sync()
        paletteBox.selectedItem = genome.palette.name
        paletteSeeded.text = "seed: ${seedGenome.palette.name}"
        paletteSeeded.foreground = if (paletteOverride != null) OVERRIDDEN else Color.GRAY
        highlightBox.selectedItem = genome.highlight
        highlightSeeded.text = "seed: ${seedGenome.highlight}"
        highlightSeeded.foreground = if (highlightOverride != null) OVERRIDDEN else Color.GRAY
        eyeStyleBox.selectedItem = genome.eyeStyle
        eyeStyleSeeded.text = "seed: ${seedGenome.eyeStyle} (kept across seeds)"
        eyeStyleSeeded.foreground = if (eyeStyleOverride != null) OVERRIDDEN else Color.GRAY
        syncing = false
    }

    private inner class NumberRow(val field: NumberField) {
        val slider = JSlider(0, SLIDER_STEPS, 0)
        val value = JLabel()
        val seeded = JLabel()
        val panel: JComponent

        init {
            slider.preferredSize = Dimension(90, slider.preferredSize.height)
            slider.minimumSize = Dimension(40, slider.preferredSize.height)
            if (field.isInt) {
                slider.maximum = (field.max - field.min).toInt()
                slider.snapToTicks = true
            }
            slider.addChangeListener {
                if (syncing) return@addChangeListener
                numberOverrides[field.label] = fromSlider(slider.value)
                rebuild()
                showValue()
            }
            val reset = JButton("↺").apply {
                margin = java.awt.Insets(0, 4, 0, 4)
                toolTipText = "Reset to the seeded value"
                addActionListener {
                    numberOverrides.remove(field.label)
                    rebuild()
                    syncControls()
                }
            }
            // Size from sample text: an empty JLabel's preferred height is 0, which hid these labels.
            val h = JLabel("seed 0.000").preferredSize.height
            value.preferredSize = Dimension(48, h)
            seeded.preferredSize = Dimension(84, h)
            panel = gridRow(JLabel(field.label).apply { preferredSize = Dimension(88, preferredSize.height) }, slider, value, seeded, reset)
        }

        private fun fromSlider(v: Int): Float =
            if (field.isInt) field.min + v else field.min + (field.max - field.min) * v / SLIDER_STEPS

        private fun toSlider(v: Float): Int =
            if (field.isInt) Math.round(v - field.min) else Math.round((v - field.min) / (field.max - field.min) * SLIDER_STEPS)

        fun sync() {
            slider.value = toSlider(field.get(genome))
            seeded.text = "seed " + fmt(field.get(seedGenome))
            showValue()
        }

        private fun showValue() {
            val v = field.get(genome)
            value.text = fmt(v)
            value.foreground = when {
                !field.inSeedRange(v) -> Color(0xE0, 0x8A, 0x20)
                field.label in numberOverrides -> OVERRIDDEN
                else -> Color.DARK_GRAY
            }
        }

        private fun fmt(v: Float) = if (field.isInt) Math.round(v).toString() else "%.3f".format(Locale.ROOT, v)
    }

    private fun choiceRow(label: String, box: JComponent, seeded: JLabel, reset: () -> Unit): JComponent =
        flow(
            JLabel(label).apply { preferredSize = Dimension(88, preferredSize.height) },
            box,
            seeded,
            JButton("↺").apply {
                margin = java.awt.Insets(0, 4, 0, 4)
                addActionListener {
                    reset()
                    rebuild()
                    syncControls()
                }
            },
        )

    private fun updateReadout() {
        val c = creature
        val target = c.frameState.targetFps?.let { "%.0f".format(Locale.ROOT, it) } ?: "system"
        val f = c.face
        readout.text = buildString {
            append("state %-6s target %-6s sim %5.1f fps  render %5.1f fps\n".format(Locale.ROOT, c.frameState, target, simFps, renderFps))
            append("mood ${c.mood} (base ${c.baseMood})  atRest ${c.isAtRest}  alpha %.2f\n".format(Locale.ROOT, c.alpha))
            append("sim t %.1f s  speed ×%.2f%s\n".format(Locale.ROOT, simTime, timeScale, if (paused) "  PAUSED" else ""))
            append("gravity %+.0f°  shake %s\n".format(Locale.ROOT, Math.toDegrees(gravityAngle), if (shakeLeft > 0f) "on" else "—"))
            append("eyes L %.2f R %.2f  gaze %+.2f %+.2f  lower %.2f  lid %+.2f\n".format(
                Locale.ROOT, f.leftOpen, f.rightOpen, f.gazeX, f.gazeY, f.lowerLid, f.lidAngle))
            append("body sx %.3f sy %.3f tilt %+.3f  hair lift %+.2f agit %.2f\n".format(
                Locale.ROOT, c.body.scaleX, c.body.scaleY, c.body.tilt, f.furLift, f.furAgitation))
            append("arms ${c.arms.pose}  out L %.2f R %.2f   hole L %.2f r %.2f x %+.2f%s  strands ${painter.strandsDrawn}\n".format(
                Locale.ROOT, c.arms.extension[0], c.arms.extension[1], c.hole.halfLength, c.hole.radius, c.hole.centerX,
                if (c.hole.isAtRest()) "" else " (moving)"))
            val g = c.genome
            append("seed=${g.seed} palette=${g.palette.name} highlight=${g.highlight} eyes=${g.eyeStyle}  step %.3f ms  paint+raster %.2f ms (CPU)\n".format(Locale.ROOT, stepMs, drawMs))
            append("crown=%.2f chin=%.2f width=%.2f hair=%.2f dens=%.2f curl=%.2f frizz=%.2f\n".format(
                Locale.ROOT, g.crownHeight, g.chinDepth, g.ballWidth, g.hairLength, g.hairDensity, g.hairCurl, g.hairFrizz))
            append("eye=%.2f dist=%.2f angle=%.0f pupil=%.2f arm=%.2f/%.3f hand=%.2f at %.0f°".format(
                Locale.ROOT, g.eyeSize, g.eyeDistance, g.eyeAngle, g.pupilSize, g.armLength, g.armThickness, g.handSize, g.armAngle))
        }
    }

    // ============================================================================================================
    // Shader hot reload

    private fun pollShader(force: Boolean = false) {
        val f = shaderFile ?: return
        val stamp = f.lastModified() xor f.length()
        if (!force && stamp == shaderStamp) return
        shaderStamp = stamp
        val text = runCatching { f.readText() }.getOrElse {
            showShaderResult(it.toString(), "")
            return
        }
        if (!force && text == gfx.source) return
        showShaderResult(gfx.setSource(text), "reloaded")
        gallery.refresh()
    }

    private fun showShaderResult(error: String?, what: String) {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        if (error == null) {
            shaderStatus.text = "Shader OK, $what $time"
            shaderStatus.foreground = Color(0x30, 0x90, 0x40)
            shaderError.text = ""
        } else {
            shaderStatus.text = "Compile error $time (still showing the last good shader)"
            shaderStatus.foreground = Color(0xC0, 0x40, 0x40)
            shaderError.text = error
            shaderError.caretPosition = 0
        }
    }

    // ============================================================================================================
    // Gallery

    private fun showEditor() {
        (cards.layout as CardLayout).show(cards, "editor")
        lastNs = 0L
        layer.needRedraw()
    }

    private fun showGallery() {
        gallery.first = (seed / GALLERY_PAGE) * GALLERY_PAGE
        gallery.refresh()
        (cards.layout as CardLayout).show(cards, "gallery")
    }

    /** A page of seeds rendered offscreen on a worker thread (its own Skia surface and painter); click opens one. */
    private inner class Gallery {
        var first = 0L
        private var generation = 0
        private val grid = JPanel(GridLayout(GALLERY_ROWS, GALLERY_COLUMNS, 6, 6))
        private val title = JLabel()
        val panel = JPanel(BorderLayout())

        init {
            grid.background = Color(0x1B, 0x1D, 0x22)
            panel.add(flow(
                JButton("◀ Page").apply { addActionListener { first -= GALLERY_PAGE; refresh() } },
                JButton("Page ▶").apply { addActionListener { first += GALLERY_PAGE; refresh() } },
                title,
            ), BorderLayout.NORTH)
            panel.add(grid, BorderLayout.CENTER)
        }

        fun refresh() {
            // Only re-render when the page, background or shader changed since the last render.
            val look = if (phoneContext) "ctx:${wallpaper.name}:${context.holeRadiusDp}" else "bg:${background.name}"
            if (first == lastFirst && look == lastLook && gfx.source === lastSource) return
            lastFirst = first
            lastLook = look
            lastSource = gfx.source
            val gen = ++generation
            title.text = "Seeds $first – ${first + GALLERY_PAGE - 1} (click to open, rendered at t = 0)"
            grid.removeAll()
            val labels = (0 until GALLERY_PAGE).map { i ->
                val s = first + i
                JLabel("$s", SwingConstants.CENTER).apply {
                    foreground = Color.LIGHT_GRAY
                    verticalTextPosition = SwingConstants.BOTTOM
                    horizontalTextPosition = SwingConstants.CENTER
                    cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                    addMouseListener(object : MouseAdapter() {
                        override fun mouseClicked(e: MouseEvent) {
                            setSeed(s)
                            showEditor()
                        }
                    })
                }
            }
            labels.forEach { grid.add(it) }
            grid.revalidate()
            grid.repaint()
            val source = gfx.source
            val bg = background
            val firstSeed = first
            val ctx = if (phoneContext) PhoneContext(density = 2f, holeRadiusDp = context.holeRadiusDp) else null
            val wall = wallpaper
            Thread({
                val off = Offscreen(source)
                for (i in 0 until GALLERY_PAGE) {
                    if (generation != gen) return@Thread
                    val c = Creature(Genome.from(firstSeed + i))
                    val img = if (ctx != null) {
                        c.step(0f)
                        off.renderContext(c, ctx, wall, 150f, 100f)
                    } else {
                        off.render(c, 0f, GALLERY_CELL, GALLERY_CELL, bg)
                    }
                    val buffered = ImageIO.read(ByteArrayInputStream(Offscreen.png(img)))
                    img.close()
                    SwingUtilities.invokeLater { if (generation == gen) labels[i].icon = ImageIcon(buffered) }
                }
            }, "tuner-gallery").apply { isDaemon = true }.start()
        }

        private var lastFirst = Long.MIN_VALUE
        private var lastLook: String? = null
        private var lastSource: String? = null
    }

    // ============================================================================================================
    // Small Swing helpers

    private fun section(title: String) = singleRow(JLabel(title).apply {
        font = font.deriveFont(Font.BOLD, 13f)
        border = BorderFactory.createEmptyBorder(10, 0, 2, 0)
    })

    /** Wrapped help text; its height follows the panel's width. */
    private fun note(text: String) = singleRow(JTextArea(text).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        isOpaque = false
        font = Font(Font.SANS_SERIF, Font.PLAIN, 11)
        (caret as? DefaultCaret)?.updatePolicy = DefaultCaret.NEVER_UPDATE
    })

    private fun flow(vararg items: JComponent) = flowRow(*items)

    /**
     * label | control (stretches) | the rest: one line whatever the panel width, so genome rows never wrap into a
     * mess. The second item takes the spare width.
     */
    private fun gridRow(vararg items: JComponent): JComponent = Row(GridBagLayout()).apply {
        items.forEachIndexed { i, c ->
            add(c, GridBagConstraints().apply {
                gridx = i
                weightx = if (i == 1) 1.0 else 0.0
                fill = if (i == 1) GridBagConstraints.HORIZONTAL else GridBagConstraints.NONE
                anchor = GridBagConstraints.WEST
                insets = java.awt.Insets(1, 2, 1, 2)
            })
        }
    }

    private companion object {
        const val STANDARD_G = 9.81
        const val TILT_STEP = PI / 12
        const val SHAKE_SEC = 0.12f
        const val MAX_DT = 1f / 15f
        const val PACING_SLACK = 0.004f
        const val SLIDER_STEPS = 1000
        /** Side panel width, px (it scrolls vertically; rows wrap to this width). */
        const val SIDE_WIDTH = 460
        val CHILD_COUNTS = listOf(600, 1200, CreaturePainter.DEFAULT_CHILDREN, 2400, 3600)
        const val FIT_EASE_SEC = 0.35f
        const val GALLERY_COLUMNS = 4
        const val GALLERY_ROWS = 3
        const val GALLERY_PAGE = GALLERY_COLUMNS * GALLERY_ROWS
        const val GALLERY_CELL = 200
        val OVERRIDDEN = Color(0x30, 0x70, 0xD0)
        const val CONTEXT_STRIP_DP = 130f
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm")
    }
}
