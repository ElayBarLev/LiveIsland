package dev.elay.liveisland.tuner

import java.awt.BorderLayout
import java.awt.Component
import java.awt.Container
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Insets
import java.awt.Rectangle
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.Scrollable
import javax.swing.SwingConstants
import javax.swing.SwingUtilities

/**
 * Swing pieces for the tuner's side panel, so the whole panel stays reachable at any window size:
 *
 * - [ScrollColumn] is a vertical BoxLayout panel that tracks the viewport's *width* (no horizontal scrolling; rows
 *   wrap instead) but not its height, so its preferred height is the real content height and the scroll pane can
 *   reach every section.
 * - [WrapLayout] is a FlowLayout whose preferred size accounts for wrapping at the container's current width
 *   (plain FlowLayout reports a single row, so wrapped rows were clipped).
 * - [Row] reports a maximum height equal to its *current* preferred height, so BoxLayout neither stretches rows nor
 *   clips them when their content wraps (a maximum frozen at build time did both).
 */
class ScrollColumn : JPanel(), Scrollable {
    init {
        layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS)
    }

    override fun getPreferredScrollableViewportSize(): Dimension = preferredSize
    override fun getScrollableUnitIncrement(visibleRect: Rectangle, orientation: Int, direction: Int) = 24
    override fun getScrollableBlockIncrement(visibleRect: Rectangle, orientation: Int, direction: Int) =
        if (orientation == SwingConstants.VERTICAL) (visibleRect.height - 48).coerceAtLeast(24) else visibleRect.width
    override fun getScrollableTracksViewportWidth() = true
    override fun getScrollableTracksViewportHeight() = false

    companion object {
        /** A vertical-only scroll pane around [column]. */
        fun scrollPane(column: ScrollColumn, width: Int): JScrollPane = JScrollPane(
            column,
            JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER,
        ).apply {
            verticalScrollBar.unitIncrement = 24
            verticalScrollBar.blockIncrement = 300
            border = javax.swing.BorderFactory.createEmptyBorder()
            // Only the width matters (BorderLayout.EAST gives it the frame's height); keep it modest so the
            // creature view gets the rest.
            preferredSize = Dimension(width, 200)
            minimumSize = Dimension(width, 100)
        }
    }
}

/** A row in a [ScrollColumn]: full width, exactly as tall as its content needs right now. */
open class Row(layout: java.awt.LayoutManager = BorderLayout()) : JPanel(layout) {
    init {
        alignmentX = Component.LEFT_ALIGNMENT
    }

    override fun getMaximumSize(): Dimension = Dimension(Int.MAX_VALUE, preferredSize.height)
}

/**
 * FlowLayout that wraps and reports the wrapped height (after Rob Camick's well-known WrapLayout). The target width
 * is the nearest ancestor's width that has been laid out, so rows inside a [ScrollColumn] wrap at the viewport.
 */
class WrapLayout(align: Int = LEFT, hgap: Int = 4, vgap: Int = 1) : FlowLayout(align, hgap, vgap) {
    override fun preferredLayoutSize(target: Container): Dimension = layoutSize(target, preferred = true)

    override fun minimumLayoutSize(target: Container): Dimension =
        layoutSize(target, preferred = false).also { it.width -= hgap + 1 }

    private fun layoutSize(target: Container, preferred: Boolean): Dimension = synchronized(target.treeLock) {
        // A row's own width is stale while its column is being resized, so wrap at the column's width.
        val column = SwingUtilities.getAncestorOfClass(ScrollColumn::class.java, target)
        var targetWidth = if (column != null && column.width > 0) column.width - column.insets.left - column.insets.right else target.size.width
        var c: Container = target
        while (targetWidth <= 0 && c.parent != null) {
            c = c.parent
            targetWidth = c.size.width
        }
        if (targetWidth <= 0) targetWidth = Int.MAX_VALUE
        val insets: Insets = target.insets
        val maxWidth = targetWidth - (insets.left + insets.right + hgap * 2)
        val dim = Dimension(0, 0)
        var rowWidth = 0
        var rowHeight = 0
        for (i in 0 until target.componentCount) {
            val m = target.getComponent(i)
            if (!m.isVisible) continue
            val d = if (preferred) m.preferredSize else m.minimumSize
            if (rowWidth + d.width > maxWidth && rowWidth > 0) {
                addRow(dim, rowWidth, rowHeight)
                rowWidth = 0
                rowHeight = 0
            }
            if (rowWidth != 0) rowWidth += hgap
            rowWidth += d.width
            rowHeight = maxOf(rowHeight, d.height)
        }
        addRow(dim, rowWidth, rowHeight)
        dim.width += insets.left + insets.right + hgap * 2
        dim.height += insets.top + insets.bottom + vgap * 2
        // Inside a scroll pane, don't claim the full width (it would stop the pane from shrinking).
        val scroll = SwingUtilities.getAncestorOfClass(JScrollPane::class.java, target)
        if (scroll != null && target.isValid) dim.width -= hgap + 1
        dim
    }

    private fun addRow(dim: Dimension, rowWidth: Int, rowHeight: Int) {
        dim.width = maxOf(dim.width, rowWidth)
        if (dim.height > 0) dim.height += vgap
        dim.height += rowHeight
    }
}

/** A wrapping row of [items]. */
fun flowRow(vararg items: JComponent): Row = Row(WrapLayout()).apply { for (i in items) add(i) }

/** [c] alone on a full-width row. */
fun singleRow(c: JComponent): Row = Row().apply { add(c, BorderLayout.CENTER) }
