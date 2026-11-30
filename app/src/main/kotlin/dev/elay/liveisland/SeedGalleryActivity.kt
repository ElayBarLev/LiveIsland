package dev.elay.liveisland

import dev.elay.liveisland.core.seed.Genome
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Picture
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.render.CreatureRenderer
import java.io.File

/**
 * A page of seeds rendered one at a time to bitmaps (no live views). Tap opens a seed in the lab; long-press
 * toggles "reject". Rejects go to `rejected-seeds.txt` in the app's external files dir, for `adb pull`.
 */
@SuppressLint("SetTextI18n") // developer screen, English only until the UI gets string resources (review #12)
class SeedGalleryActivity : Activity() {

    private lateinit var grid: GridLayout
    private lateinit var header: TextView
    private var start = 1L
    private val rejects = sortedSetOf<Long>()
    private val cells = HashMap<Long, Cell>()
    private var worker: Thread? = null

    private class Cell(val frame: FrameLayout, val image: ImageView, val label: TextView)

    private val rejectsFile: File? get() = getExternalFilesDir(null)?.let { File(it, REJECTS_FILE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        start = savedInstanceState?.getLong(KEY_START) ?: 1L
        loadRejects()

        setScrollingColumn {
            addView(text("Seed Gallery", 24f))
            header = text("").apply { setPadding(0, dp(6), 0, dp(6)) }
            addView(header)
            addView(LinearLayout(this@SeedGalleryActivity).apply {
                addView(button("◀ Prev $PAGE") { showPage(start - PAGE) }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(button("Next $PAGE ▶") { showPage(start + PAGE) }, LinearLayout.LayoutParams(0, -2, 1f))
            })
            grid = GridLayout(this@SeedGalleryActivity).apply { columnCount = COLUMNS }
            addView(grid)
        }
        showPage(start)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_START, start)
    }

    override fun onDestroy() {
        worker?.interrupt()
        super.onDestroy()
    }

    private fun showPage(first: Long) {
        start = first
        worker?.interrupt()
        grid.removeAllViews()
        cells.clear()
        updateHeader()

        val avail = resources.displayMetrics.widthPixels - dp(40)
        val size = avail / COLUMNS
        for (seed in first until first + PAGE) {
            val image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
            val label = TextView(this).apply {
                textSize = 10f
                gravity = Gravity.START or Gravity.TOP
                setPadding(dp(4), dp(2), 0, 0)
                setTextColor(Color.LTGRAY)
            }
            val frame = FrameLayout(this).apply {
                setBackgroundColor(Color.BLACK)
                addView(image, FrameLayout.LayoutParams(size, size))
                addView(label, FrameLayout.LayoutParams(size, size))
                setOnClickListener {
                    startActivity(Intent(this@SeedGalleryActivity, CreatureLabActivity::class.java)
                        .putExtra(CreatureLabActivity.EXTRA_SEED, seed))
                }
                setOnLongClickListener {
                    toggleReject(seed)
                    true
                }
            }
            val cell = Cell(frame, image, label)
            cells[seed] = cell
            styleCell(seed, cell)
            grid.addView(frame, GridLayout.LayoutParams().apply {
                width = size
                height = size
            })
        }
        renderPage(first, size)
    }

    /** One background thread renders the page seed by seed through HWUI (a recorded Picture → hardware bitmap). */
    private fun renderPage(first: Long, size: Int) {
        val renderer = CreatureRenderer.create(this)
        worker = Thread({
            for (seed in first until first + PAGE) {
                if (Thread.currentThread().isInterrupted) return@Thread
                val creature = Creature(Genome.from(seed))
                creature.step(0f)
                renderer.bind(creature)
                val picture = Picture()
                val canvas = picture.beginRecording(size, size)
                renderer.draw(canvas, size, size)
                picture.endRecording()
                val bitmap = Bitmap.createBitmap(picture)
                runOnUiThread { cells[seed]?.image?.setImageBitmap(bitmap) }
            }
        }, "seed-gallery").apply { start() }
    }

    private fun toggleReject(seed: Long) {
        if (!rejects.remove(seed)) rejects.add(seed)
        cells[seed]?.let { styleCell(seed, it) }
        saveRejects()
        updateHeader()
    }

    private fun styleCell(seed: Long, cell: Cell) {
        val rejected = seed in rejects
        cell.image.alpha = if (rejected) 0.25f else 1f
        cell.label.text = if (rejected) "✕ $seed" else "$seed"
        cell.label.setTextColor(if (rejected) 0xFFFF5A5A.toInt() else Color.LTGRAY)
    }

    private fun updateHeader() {
        header.text = "Seeds $start–${start + PAGE - 1}. Tap: open in the lab. Long-press: reject " +
            "(${rejects.size} so far).\nRejects: ${rejectsFile?.absolutePath ?: "external storage unavailable"}"
    }

    private fun loadRejects() {
        val f = rejectsFile ?: return
        if (!f.exists()) return
        f.readLines().mapNotNullTo(rejects) { SEED_RE.find(it)?.groupValues?.get(1)?.toLongOrNull() }
    }

    /** One line per reject with the genome values, so the ranges can be tightened from the file alone. */
    private fun saveRejects() {
        val f = rejectsFile ?: return
        f.writeText(rejects.joinToString(separator = "\n", postfix = if (rejects.isEmpty()) "" else "\n") {
            Genome.from(it).describe()
        })
    }

    private companion object {
        const val PAGE = 200L
        const val COLUMNS = 4
        const val KEY_START = "start"
        const val REJECTS_FILE = "rejected-seeds.txt"
        val SEED_RE = Regex("""seed=(-?\d+)""")
    }
}
