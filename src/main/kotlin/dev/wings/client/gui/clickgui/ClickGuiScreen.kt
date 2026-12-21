package dev.wings.client.gui.clickgui

import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.gui.clickgui.tabs.ClickGuiTabScreen
import dev.wings.client.gui.clickgui.tabs.ModulesTab
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.components.clickAction
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleRegistery
import dev.wings.client.module.ModuleTags
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.MouseButtonEvent

class ClickGuiScreen : ClickGuiTabScreen(ModulesTab) {
    private val panels = mutableListOf<CategoryPanel>()

    private var draggedPanel: CategoryPanel? = null
    private var dragOffsetX = 0
    private var dragOffsetY = 0

    override fun onTabInit() {
        ModuleRegistery.initialize()

        panels.clear()
        ModuleRegistery.populatedTags().forEach { tag ->
            panels += CategoryPanel(tag, ModuleRegistery.modules(tag), expandedModules)
        }

        if (width != lastWidth || height != lastHeight) {
            savedPositions.clear()
            lastWidth = width
            lastHeight = height
        }

        if (savedPositions.isEmpty() || savedPositions.keys != panels.map { it.tag }.toSet()) {
            layoutDefault()
        } else {
            panels.forEach { panel ->
                savedPositions[panel.tag]?.let { position ->
                    panel.x = position.x
                    panel.y = position.y
                }
            }
            layoutPanels()
            clampPanels()
            resolveCollisions()
        }

        savePositions()
    }

    override fun renderContent(graphics: GuiGraphicsExtractor) {
        panels.forEach { panel ->
            panel.render(graphics, font, mouseX, mouseY, height)
        }
    }

    override fun contentMouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        layoutPanels()

        val panel = panelAt(mouseX, mouseY) ?: return false
        bringToFront(panel)

        if (panel.isHeader(mouseX, mouseY)) {
            if (panel.isCollapseButton(mouseX, mouseY)) {
                if (event.isLeftMouse()) {
                    panel.collapseExpanded()
                    layoutPanels()
                }
                return true
            }

            if (event.isLeftMouse()) {
                draggedPanel = panel
                dragOffsetX = mouseX - panel.x
                dragOffsetY = mouseY - panel.y
                setDragging(true)
            }
            return true
        }

        if (panel.mouseClicked(mouseX, mouseY, event.clickAction())) {
            layoutPanels()
            resolveCollisions(panel)
        }
        return true
    }

    override fun contentMouseDragged(
        event: MouseButtonEvent,
        dragX: Double,
        dragY: Double
    ): Boolean {
        val panel = draggedPanel
        if (panel != null) {
            if (!event.isLeftMouse()) {
                return false
            }

            panel.x = (event.x().toInt() - dragOffsetX)
                .coerceIn(0, maxOf(0, width - panel.width))
            panel.y = event.y().toInt() - dragOffsetY
            panel.layout(height)
            panel.y = panel.y.coerceIn(
                contentTop,
                maxOf(contentTop, height - panel.height)
            )
            panel.layout(height)
            resolveCollisions(panel)
            return true
        }

        return panels.any { candidate ->
            candidate.mouseDragged(mouseX, mouseY, event.clickAction())
        }
    }

    override fun contentMouseReleased(event: MouseButtonEvent): Boolean {
        val panel = draggedPanel
        if (panel != null) {
            draggedPanel = null
            setDragging(false)
            savePositions()
            return true
        }

        panels.forEach { candidate ->
            candidate.mouseReleased(event.x().toInt(), event.y().toInt(), event.clickAction())
        }
        return panels.isNotEmpty()
    }

    override fun contentMouseScrolled(
        mouseX: Double,
        mouseY: Double,
        horizontal: Double,
        vertical: Double
    ): Boolean {
        layoutPanels()

        val panel = panelAt(mouseX.toInt(), mouseY.toInt()) ?: return false
        if (panel.maxScroll() <= 0) {
            return false
        }

        val amount = (vertical * 20.0).toInt()
        panel.scroll = (panel.scroll - amount).coerceIn(0, panel.maxScroll())
        panel.layout(height)
        return true
    }

    override fun contentTooltipAt(mouseX: Int, mouseY: Int): TooltipInfo? {
        val panel = panelAt(mouseX, mouseY) ?: return null
        return panel.tooltipAt(mouseX, mouseY)
    }

    override fun shouldShowTooltip(): Boolean = draggedPanel == null

    override fun onTabRemoved() {
        savePositions()
    }

    private fun panelAt(x: Int, y: Int): CategoryPanel? {
        return panels.asReversed().firstOrNull { it.contains(x, y) }
    }

    private fun bringToFront(panel: CategoryPanel) {
        if (panels.remove(panel)) {
            panels.add(panel)
        }
    }

    private fun layoutDefault() {
        if (panels.isEmpty()) {
            return
        }

        var x = ClickGuiTheme.MARGIN_X
        var y = contentTop
        var rowHeight = 0

        panels.forEach { panel ->
            if (x > ClickGuiTheme.MARGIN_X && x + panel.width > width - ClickGuiTheme.MARGIN_X) {
                x = ClickGuiTheme.MARGIN_X
                y += rowHeight + ClickGuiTheme.PANEL_GAP
                rowHeight = 0
            }

            panel.x = x
            panel.y = y
            panel.layout(height)
            rowHeight = maxOf(rowHeight, panel.height)
            x += panel.width + ClickGuiTheme.PANEL_GAP
        }

        clampPanels()
        resolveCollisions()
        savePositions()
    }

    private fun layoutPanels() {
        panels.forEach { panel -> panel.layout(height) }
    }

    private fun resolveCollisions(anchor: CategoryPanel? = null) {
        if (!ClickGuiSettings.panelCollision.value || panels.size < 2) {
            return
        }

        clampPanels()

        repeat(MAX_COLLISION_PASSES) {
            var moved = false

            if (anchor != null) {
                for (other in panels) {
                    if (other === anchor || !overlaps(anchor, other)) {
                        continue
                    }
                    if (tryPush(anchor, other)) {
                        moved = true
                    }
                }
            }

            for (i in panels.indices) {
                val first = panels[i]
                for (j in i + 1 until panels.size) {
                    val second = panels[j]
                    if (!overlaps(first, second)) {
                        continue
                    }

                    val resolved = when {
                        first === anchor -> tryPush(first, second) || tryPush(second, first)
                        second === anchor -> tryPush(second, first) || tryPush(first, second)
                        else -> tryPush(second, first) || tryPush(first, second)
                    }
                    if (resolved) {
                        moved = true
                    }
                }
            }

            if (!moved) {
                return
            }
        }
    }

    private fun overlaps(first: CategoryPanel, second: CategoryPanel): Boolean {
        return first.x < second.x + second.width &&
            second.x < first.x + first.width &&
            first.y < second.y + second.height &&
            second.y < first.y + first.height
    }

    // Moves the mover to the nearest free side of the fixed panel.
    // Returns false and restores the mover when it cannot be separated.
    private fun tryPush(fixed: CategoryPanel, mover: CategoryPanel): Boolean {
        if (!overlaps(fixed, mover)) {
            return true
        }

        val overlapX = minOf(fixed.x + fixed.width, mover.x + mover.width) -
            maxOf(fixed.x, mover.x)
        val overlapY = minOf(fixed.y + fixed.height, mover.y + mover.height) -
            maxOf(fixed.y, mover.y)

        val oldX = mover.x
        val oldY = mover.y

        val fixedCenterX = fixed.x + fixed.width / 2f
        val moverCenterX = mover.x + mover.width / 2f
        val fixedCenterY = fixed.y + fixed.height / 2f
        val moverCenterY = mover.y + mover.height / 2f

        if (overlapX <= overlapY) {
            mover.x = if (moverCenterX >= fixedCenterX) {
                fixed.x + fixed.width
            } else {
                fixed.x - mover.width
            }
            mover.x = mover.x.coerceIn(0, maxOf(0, width - mover.width))
        } else {
            mover.y = if (moverCenterY >= fixedCenterY) {
                fixed.y + fixed.height
            } else {
                fixed.y - mover.height
            }
        }

        mover.layout(height)
        mover.x = mover.x.coerceIn(0, maxOf(0, width - mover.width))
        mover.y = mover.y.coerceIn(
            contentTop,
            maxOf(contentTop, height - mover.height)
        )
        mover.layout(height)

        if (overlaps(fixed, mover) || (mover.x == oldX && mover.y == oldY)) {
            mover.x = oldX
            mover.y = oldY
            mover.layout(height)
            return false
        }
        return true
    }

    private fun clampPanels() {
        panels.forEach { panel ->
            panel.x = panel.x.coerceIn(0, maxOf(0, width - panel.width))
            panel.layout(height)
            panel.y = panel.y.coerceIn(
                contentTop,
                maxOf(contentTop, height - panel.height)
            )
            panel.layout(height)
        }
    }

    private fun savePositions() {
        panels.forEach { panel ->
            savedPositions[panel.tag] = PanelPosition(panel.x, panel.y)
        }
    }

    private data class PanelPosition(val x: Int, val y: Int)

    companion object {
        private const val MAX_COLLISION_PASSES = 32
        private val savedPositions = mutableMapOf<ModuleTags, PanelPosition>()
        private val expandedModules = mutableSetOf<Module>()
        private var lastWidth = -1
        private var lastHeight = -1

        fun resetLayout() {
            savedPositions.clear()
            lastWidth = -1
            lastHeight = -1
        }
    }
}
