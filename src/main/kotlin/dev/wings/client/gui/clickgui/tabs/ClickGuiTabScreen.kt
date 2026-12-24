package dev.wings.client.gui.clickgui.tabs

import dev.wings.client.gui.ClickGuiManager
import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.HolidayDecor
import dev.wings.client.gui.components.KeybindComponent
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.editor.settings.UiEditorSettings
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

// Shared screen shell for every ClickGUI tab: backdrop, tab bar, tooltips and
// common input. Subclasses only render and handle their own content.
abstract class ClickGuiTabScreen(
    val tab: ClickGuiTab
) : Screen(Component.literal("Wing ${tab.name}")) {
    protected var mouseX = 0
        private set
    protected var mouseY = 0
        private set

    private val hoverProgress = FloatArray(ClickGuiTabs.all.size)

    protected val contentTop: Int
        get() = ClickGuiTheme.tabMetrics(width, height).contentTop

    final override fun init() {
        super.init()
        onTabInit()
    }

    protected open fun onTabInit() = Unit

    protected abstract fun renderContent(graphics: GuiGraphicsExtractor)

    protected open fun contentMouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean = false

    protected open fun contentMouseDragged(
        event: MouseButtonEvent,
        dragX: Double,
        dragY: Double
    ): Boolean = false

    protected open fun contentMouseReleased(event: MouseButtonEvent): Boolean = false

    protected open fun contentMouseScrolled(
        mouseX: Double,
        mouseY: Double,
        horizontal: Double,
        vertical: Double
    ): Boolean = false

    protected open fun contentKeyPressed(event: KeyEvent): Boolean = false

    protected open fun contentTooltipAt(mouseX: Int, mouseY: Int): TooltipInfo? = null

    protected open fun shouldShowTooltip(): Boolean = true

    protected open fun onTabRemoved() = Unit

    final override fun extractBackground(graphics: GuiGraphicsExtractor) {
        if (minecraft.level == null) {
            extractPanorama(graphics)
        }
    }

    final override fun extractRenderState(graphics: GuiGraphicsExtractor) {
        val time = System.nanoTime() / 1_000_000_000.0
        graphics.fill(0, 0, width, height, ClickGuiTheme.screenTint)
        graphics.fillGradient(
            0,
            0,
            width,
            height,
            ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0),
            ClickGuiTheme.screenGradient
        )
        HolidayDecor.renderBackdrop(graphics, 0, 0, width, height, time)

        renderContent(graphics)
        HolidayDecor.renderForeground(graphics, 0, 0, width, height, time)
        renderTabBar(graphics)
        renderTooltip(graphics)
    }

    final override fun mouseMoved(x: Double, y: Double) {
        mouseX = x.toInt()
        mouseY = y.toInt()
    }

    final override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        mouseX = event.x().toInt()
        mouseY = event.y().toInt()

        val clickedTab = tabAt(mouseX, mouseY)
        if (clickedTab != null) {
            if (event.isLeftMouse() && clickedTab !== tab) {
                KeybindComponent.cancelActive()
                ClickGuiTabs.open(clickedTab)
            }
            return true
        }

        return contentMouseClicked(event, doubleClick) || super.mouseClicked(event, doubleClick)
    }

    final override fun mouseDragged(
        event: MouseButtonEvent,
        dragX: Double,
        dragY: Double
    ): Boolean {
        mouseX = event.x().toInt()
        mouseY = event.y().toInt()
        return contentMouseDragged(event, dragX, dragY) ||
            super.mouseDragged(event, dragX, dragY)
    }

    final override fun mouseReleased(event: MouseButtonEvent): Boolean {
        mouseX = event.x().toInt()
        mouseY = event.y().toInt()
        return contentMouseReleased(event) || super.mouseReleased(event)
    }

    final override fun mouseScrolled(
        mouseX: Double,
        mouseY: Double,
        horizontal: Double,
        vertical: Double
    ): Boolean {
        this.mouseX = mouseX.toInt()
        this.mouseY = mouseY.toInt()
        if (tabAt(this.mouseX, this.mouseY) != null) {
            return false
        }
        return contentMouseScrolled(mouseX, mouseY, horizontal, vertical)
    }

    final override fun keyPressed(event: KeyEvent): Boolean {
        if (KeybindComponent.isCapturing()) {
            if (event.isEscape) {
                KeybindComponent.cancelActive()
            } else {
                KeybindComponent.capture(event.key())
            }
            return true
        }

        if (event.isEscape || ClickGuiManager.matchesToggleKey(event)) {
            if (ClickGuiManager.matchesToggleKey(event)) {
                ClickGuiManager.consumeToggleKey()
            }
            onClose()
            return true
        }

        return contentKeyPressed(event) || super.keyPressed(event)
    }

    final override fun removed() {
        KeybindComponent.cancelActive()
        onTabRemoved()
        super.removed()
    }

    final override fun isPauseScreen(): Boolean = false

    protected fun renderWindow(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        title: String
    ) {
        renderWindowFrame(graphics, font, x, y, width, height, title)
    }

    private fun renderTabBar(graphics: GuiGraphicsExtractor) {
        val visibleTabs = ClickGuiTabs.visible
        val metrics = ClickGuiTheme.tabMetrics(width, height)
        val widths = tabWidths(visibleTabs, metrics)
        val barWidth = tabBarWidth(widths, metrics)
        val barX = (width - barWidth) / 2
        val barY = metrics.barTop

        graphics.fill(
            barX - 1,
            barY - 1,
            barX + barWidth + 1,
            barY + metrics.barHeight + 1,
            ClickGuiTheme.panelBorder
        )
        graphics.fill(
            barX,
            barY,
            barX + barWidth,
            barY + metrics.barHeight,
            ClickGuiTheme.tabBarBackground
        )

        var x = barX + metrics.barPadding
        val hoveredTab = tabAt(mouseX, mouseY)
        visibleTabs.forEachIndexed { index, candidate ->
            val tabIndex = ClickGuiTabs.all.indexOf(candidate)
            val tabWidth = widths[index]
            val active = candidate === tab
            val hovered = hoveredTab === candidate
            hoverProgress[tabIndex] = approach(
                hoverProgress[tabIndex],
                if (hovered) 1.0f else 0.0f,
                0.3f
            )

            if (active) {
                graphics.fill(
                    x,
                    barY,
                    x + tabWidth,
                    barY + metrics.barHeight,
                    ClickGuiTheme.tabActive
                )
                val underlineY = barY + metrics.barHeight - metrics.underline
                if (UiEditorSettings.festiveDecorations.value) {
                    HolidayDecor.renderCandyLine(
                        graphics,
                        x,
                        underlineY,
                        tabWidth,
                        metrics.underline
                    )
                } else {
                    graphics.fill(
                        x,
                        underlineY,
                        x + tabWidth,
                        barY + metrics.barHeight,
                        ClickGuiTheme.accent
                    )
                }
            } else if (hoverProgress[tabIndex] > 0.01f) {
                graphics.fill(
                    x,
                    barY,
                    x + tabWidth,
                    barY + metrics.barHeight,
                    ClickGuiTheme.withAlpha(
                        ClickGuiTheme.tabHover,
                        (0x1F * hoverProgress[tabIndex]).toInt()
                    )
                )
            }

            val textColor = when {
                active -> ClickGuiTheme.textHeader
                hovered -> ClickGuiTheme.textEnabled
                else -> ClickGuiTheme.textMuted
            }
            val textY = barY + (metrics.barHeight - font.lineHeight + 1) / 2
            graphics.text(
                font,
                candidate.name,
                x + (tabWidth - font.width(candidate.name)) / 2,
                textY,
                textColor,
                true
            )

            x += tabWidth + metrics.gap
        }

        if (metrics.barHeight >= 14) {
            HolidayDecor.renderSnowCap(graphics, barX, barY, barWidth, 0x7AB)
        }
    }

    private fun tabAt(x: Int, y: Int): ClickGuiTab? {
        val visibleTabs = ClickGuiTabs.visible
        val metrics = ClickGuiTheme.tabMetrics(width, height)
        val barY = metrics.barTop
        if (y < barY || y >= barY + metrics.barHeight) {
            return null
        }

        val widths = tabWidths(visibleTabs, metrics)
        var tabX = (width - tabBarWidth(widths, metrics)) / 2 + metrics.barPadding
        visibleTabs.forEachIndexed { index, candidate ->
            if (x >= tabX && x < tabX + widths[index]) {
                return candidate
            }
            tabX += widths[index] + metrics.gap
        }
        return null
    }

    private fun tabWidths(
        visibleTabs: List<ClickGuiTab>,
        metrics: ClickGuiTheme.TabMetrics
    ): List<Int> {
        return visibleTabs.map { candidate ->
            font.width(candidate.name) + metrics.tabPadding * 2
        }
    }

    private fun tabBarWidth(
        widths: List<Int>,
        metrics: ClickGuiTheme.TabMetrics
    ): Int {
        return widths.sum() +
            metrics.gap * (widths.size - 1) +
            metrics.barPadding * 2
    }

    private fun renderTooltip(graphics: GuiGraphicsExtractor) {
        if (!ClickGuiSettings.tooltips.value ||
            !shouldShowTooltip() ||
            KeybindComponent.isCapturing()
        ) {
            return
        }

        val tooltip = tabAt(mouseX, mouseY)?.let { TooltipInfo(it.name, it.description) }
            ?: contentTooltipAt(mouseX, mouseY)
            ?: return

        val maxTextWidth = minOf(170, maxOf(40, width - 24))
        val lines = buildList {
            wrapTooltip(tooltip.title, maxTextWidth).forEach { line ->
                add(line to ClickGuiTheme.textHeader)
            }
            wrapTooltip(tooltip.description, maxTextWidth).forEach { line ->
                add(line to ClickGuiTheme.textMuted)
            }
        }
        if (lines.isEmpty()) {
            return
        }

        val lineStep = font.lineHeight + 1
        val tooltipWidth = (lines.maxOf { font.width(it.first) } + 14)
            .coerceAtMost(maxOf(40, width - 8))
        val tooltipHeight = 7 + lines.size * lineStep

        var x = mouseX + 10
        var y = mouseY + 12
        x = x.coerceIn(4, maxOf(4, width - tooltipWidth - 4))
        y = y.coerceIn(4, maxOf(4, height - tooltipHeight - 4))

        graphics.fill(
            x - 1,
            y - 1,
            x + tooltipWidth + 1,
            y + tooltipHeight + 1,
            ClickGuiTheme.tooltipBorder
        )
        graphics.fill(x, y, x + tooltipWidth, y + tooltipHeight, ClickGuiTheme.tooltipBackground)

        lines.forEachIndexed { index, (text, color) ->
            graphics.text(
                font,
                text,
                x + 7,
                y + 4 + index * lineStep,
                color,
                true
            )
        }
    }

    private fun wrapTooltip(text: String, maxWidth: Int): List<String> {
        if (text.isBlank()) {
            return emptyList()
        }

        return font.splitIgnoringLanguage(Component.literal(text), maxWidth)
            .map { line -> line.getString(Int.MAX_VALUE) }
            .filter { line -> line.isNotEmpty() }
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }
}
