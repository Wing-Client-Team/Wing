package dev.wings.client.gui.clickgui

import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.editor.settings.UiEditorSettings
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

// category panel 

class CategoryPanel(
    val tag: ModuleTags,
    sourceModules: List<Module>,
    private val expandedModules: MutableSet<Module>
) {
    private val buttons = sourceModules
        .sortedBy { it.name }
        .map { module -> ModuleButton(module, expandedModules) }

    val width: Int
        get() = ClickGuiTheme.panelWidth

    var x: Int = 0
    var y: Int = 0
    var height: Int = 0
        private set
    var heightLimit: Int = Int.MAX_VALUE
    var scroll: Int = 0

    private var headerHover = 0.0f

    val contentTop: Int
        get() = y + ClickGuiTheme.panelHeader + 1

    val minimumHeight: Int
        get() = ClickGuiTheme.panelHeader + 1 + ClickGuiTheme.rowHeight

    val naturalHeight: Int
        get() = ClickGuiTheme.panelHeader + 1 + contentHeight()

    fun contentHeight(): Int = buttons.sumOf { it.height }

    fun maxScroll(): Int {
        val visibleContent = (height - ClickGuiTheme.panelHeader - 1).coerceAtLeast(0)
        return (contentHeight() - visibleContent).coerceAtLeast(0)
    }

    fun layout(screenHeight: Int) {
        val availableHeight = (screenHeight - ClickGuiTheme.bottomMargin - y)
            .coerceAtLeast(minimumHeight)
        val maxHeight = minOf(availableHeight, heightLimit)
            .coerceAtLeast(minimumHeight)
        height = naturalHeight.coerceAtMost(maxHeight)
        scroll = scroll.coerceIn(0, maxScroll())

        var top = contentTop - scroll
        buttons.forEach { button ->
            button.layout(x, top, width)
            top += button.height
        }
    }

    fun contains(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX < x + width &&
            mouseY >= y && mouseY < y + height
    }

    fun isHeader(mouseX: Int, mouseY: Int): Boolean {
        return contains(mouseX, mouseY) && mouseY < y + ClickGuiTheme.panelHeader
    }

    fun isCollapseButton(mouseX: Int, mouseY: Int): Boolean {
        if (!hasExpandedModules()) {
            return false
        }

        return mouseX >= x + width - ClickGuiTheme.panelHeader &&
            mouseX < x + width &&
            mouseY >= y &&
            mouseY < y + ClickGuiTheme.panelHeader
    }

    fun collapseExpanded() {
        buttons.forEach { button -> button.collapse() }
    }

    private fun hasExpandedModules(): Boolean = buttons.any { button -> button.hasExpanded() }

    fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int,
        screenHeight: Int
    ) {
        layout(screenHeight)

        val headerHovered = isHeader(mouseX, mouseY)
        headerHover = approach(headerHover, if (headerHovered) 1.0f else 0.0f, 0.3f)

        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, ClickGuiTheme.panelBorder)
        graphics.fill(x, y, x + width, y + height, ClickGuiTheme.panelBody)

        val headerAlpha = (112 + 23 * headerHover).toInt()
        graphics.fill(
            x,
            y,
            x + width,
            y + ClickGuiTheme.panelHeader,
            ClickGuiTheme.withAlpha(ClickGuiTheme.accent, headerAlpha)
        )
        if (UiEditorSettings.festiveDecorations.value && UiEditorSettings.showSeparators.value) {
            HolidayDecor.renderCandyLine(
                graphics,
                x,
                y + ClickGuiTheme.panelHeader,
                width,
                1
            )
        } else {
            graphics.fill(
                x,
                y + ClickGuiTheme.panelHeader,
                x + width,
                y + ClickGuiTheme.panelHeader + 1,
                ClickGuiTheme.headerLine
            )
        }
        HolidayDecor.renderSnowCap(graphics, x, y, width, tag.ordinal * 31 + 7)
        graphics.text(
            font,
            tag.displayName,
            x + 2,
            y + (ClickGuiTheme.panelHeader - font.lineHeight + 1) / 2,
            ClickGuiTheme.textHeader,
            true
        )

        if (hasExpandedModules()) {
            val buttonLeft = x + width - ClickGuiTheme.panelHeader + 2
            if (isCollapseButton(mouseX, mouseY)) {
                graphics.fill(
                    buttonLeft,
                    y + 2,
                    x + width - 2,
                    y + ClickGuiTheme.panelHeader - 2,
                    ClickGuiTheme.withAlpha(ClickGuiTheme.textHeader, 0x28)
                )
            }

            val indicator = "-"
            graphics.text(
                font,
                indicator,
                x + width - 4 - font.width(indicator),
                y + (ClickGuiTheme.panelHeader - font.lineHeight + 1) / 2,
                ClickGuiTheme.textHeader,
                true
            )
        }

        val clipTop = contentTop
        val clipBottom = y + height
        if (clipBottom <= clipTop) {
            return
        }

        graphics.enableScissor(x, clipTop, x + width, clipBottom)
        buttons.forEach { button ->
            if (button.y + button.height > clipTop && button.y < clipBottom) {
                button.render(graphics, font, mouseX, mouseY)
            }
        }
        graphics.disableScissor()
    }

    fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isContentVisible(mouseX, mouseY)) {
            return false
        }

        val target = buttonAt(mouseX, mouseY) ?: return false
        return target.mouseClicked(mouseX, mouseY, action)
    }

    fun mouseDragged(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        return buttons.any { buttonUnderMouse ->
            buttonUnderMouse.mouseDragged(mouseX, mouseY, action)
        }
    }

    fun mouseReleased(mouseX: Int, mouseY: Int, action: ClickAction) {
        buttons.forEach { buttonUnderMouse ->
            buttonUnderMouse.mouseReleased(mouseX, mouseY, action)
        }
    }

    fun tooltipAt(mouseX: Int, mouseY: Int): TooltipInfo? {
        if (isCollapseButton(mouseX, mouseY)) {
            return TooltipInfo(
                "Collapse All",
                "Collapse every expanded module in this category."
            )
        }

        if (!isContentVisible(mouseX, mouseY)) {
            return null
        }

        return buttonAt(mouseX, mouseY)?.tooltipAt(mouseX, mouseY)
    }

    private fun isContentVisible(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX < x + width &&
            mouseY >= contentTop && mouseY < y + height
    }

    private fun buttonAt(mouseX: Int, mouseY: Int): ModuleButton? {
        return buttons.firstOrNull { it.contains(mouseX, mouseY) }
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }
}
