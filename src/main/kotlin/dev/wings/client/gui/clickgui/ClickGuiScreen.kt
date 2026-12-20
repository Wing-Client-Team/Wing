package dev.wings.client.gui.clickgui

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
        savePositions()
    }

    private fun layoutPanels() {
        panels.forEach { panel -> panel.layout(height) }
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
