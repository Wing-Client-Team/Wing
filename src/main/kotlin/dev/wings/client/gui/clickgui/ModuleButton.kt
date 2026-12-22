package dev.wings.client.gui.clickgui

import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.GuiComponent
import dev.wings.client.gui.components.SettingComponent
import dev.wings.client.gui.components.SettingComponents
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.module.Module
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

    // module row with expandable settings and sub-modules

class ModuleButton(
    val module: Module,
    private val expandedModules: MutableSet<Module>
) {
    private val components: List<GuiComponent> = module.settings.mapNotNull { setting ->
        SettingComponents.create(setting)
    }

    private val subModuleButtons: List<ModuleButton> = module.subModules
        .sortedBy { child -> child.name }
        .map { child -> ModuleButton(child, expandedModules) }

    private var enableAnimation = if (module.enabled) 1.0f else 0.0f
    private var hoverProgress = 0.0f

    var x: Int = 0
        private set
    var y: Int = 0
        private set
    var width: Int = ClickGuiTheme.PANEL_WIDTH
        private set

    var expanded: Boolean = expandedModules.contains(module)
        private set

    val height: Int
        get() = ClickGuiTheme.ROW_HEIGHT + if (expanded) {
            components.sumOf { component -> component.height } +
                subModuleButtons.sumOf { button -> button.height }
        } else {
            0
        }

    fun layout(x: Int, y: Int, width: Int) {
        this.x = x
        this.y = y
        this.width = width

        if (!expanded) {
            return
        }

        var top = y + ClickGuiTheme.ROW_HEIGHT
        components.forEach { component ->
            component.layout(x + 1, top, width - 2)
            top += component.height
        }

        subModuleButtons.forEach { button ->
            button.layout(x, top, width)
            top += button.height
        }
    }

    fun contains(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX < x + width &&
            mouseY >= y && mouseY < y + height
    }

    fun isHeader(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX < x + width &&
            mouseY >= y && mouseY < y + ClickGuiTheme.ROW_HEIGHT
    }

    fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = isHeader(mouseX, mouseY)
        hoverProgress = approach(hoverProgress, if (hovered) 1.0f else 0.0f, 0.3f)
        enableAnimation = approach(
            enableAnimation,
            if (module.enabled) 1.0f else 0.0f,
            0.22f
        )

        renderHeader(graphics, font)
        if (expanded) {
            components.forEach { component ->
                component.render(graphics, font, mouseX, mouseY)
            }
            subModuleButtons.forEach { button ->
                button.render(graphics, font, mouseX, mouseY)
            }
        }
    }

    fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (isHeader(mouseX, mouseY)) {
            when {
                action == ClickAction.RIGHT -> toggleExpanded()
                action == ClickAction.LEFT &&
                    (mouseX >= x + width - ClickGuiTheme.EXPANDER_WIDTH ||
                        !module.toggleable) -> toggleExpanded()
                action == ClickAction.LEFT -> module.toggle()
                else -> return false
            }
            return true
        }

        if (!expanded) {
            return false
        }

        if (components.any { component ->
                component.mouseClicked(mouseX, mouseY, action)
            }) {
            return true
        }

        return subModuleButtons.any { button ->
            button.mouseClicked(mouseX, mouseY, action)
        }
    }

    fun mouseDragged(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!expanded) {
            return false
        }

        if (components.any { component ->
                component.mouseDragged(mouseX, mouseY, action)
            }) {
            return true
        }

        return subModuleButtons.any { button ->
            button.mouseDragged(mouseX, mouseY, action)
        }
    }

    fun mouseReleased(mouseX: Int, mouseY: Int, action: ClickAction) {
        components.forEach { component ->
            component.mouseReleased(mouseX, mouseY, action)
        }
        subModuleButtons.forEach { button ->
            button.mouseReleased(mouseX, mouseY, action)
        }
    }

    fun tooltipAt(mouseX: Int, mouseY: Int): TooltipInfo? {
        if (isHeader(mouseX, mouseY)) {
            return TooltipInfo(module.name, module.description)
        }

        if (!expanded) {
            return null
        }

        for (component in components) {
            if (!component.isHovered(mouseX, mouseY)) {
                continue
            }

            val setting = (component as? SettingComponent<*>)?.setting ?: continue
            if (setting.description.isNotBlank()) {
                return TooltipInfo(setting.name, setting.description)
            }
        }

        for (button in subModuleButtons) {
            val tooltip = button.tooltipAt(mouseX, mouseY)
            if (tooltip != null) {
                return tooltip
            }
        }

        return null
    }

    private fun renderHeader(
        graphics: GuiGraphicsExtractor,
        font: Font
    ) {
        if (enableAnimation > 0.01f) {
            val fillRight = x + 1 + ((width - 2) * enableAnimation).toInt()
            graphics.fill(
                x + 1,
                y,
                fillRight,
                y + ClickGuiTheme.ROW_HEIGHT,
                ClickGuiTheme.rowEnabled
            )
        }

        if (hoverProgress > 0.01f) {
            graphics.fill(
                x + 1,
                y,
                x + width - 1,
                y + ClickGuiTheme.ROW_HEIGHT,
                ClickGuiTheme.withAlpha(
                    ClickGuiTheme.settingHover,
                    (0x14 * hoverProgress).toInt()
                )
            )
        }

        graphics.fill(
            x,
            y + ClickGuiTheme.ROW_HEIGHT - 1,
            x + width,
            y + ClickGuiTheme.ROW_HEIGHT,
            ClickGuiTheme.rowLine
        )

        val textY = y + (ClickGuiTheme.ROW_HEIGHT - font.lineHeight + 1) / 2 -
            (hoverProgress * 1.2f).toInt()
        val color = if (module.enabled) {
            ClickGuiTheme.textEnabled
        } else {
            ClickGuiTheme.text
        }

        graphics.text(font, module.name, x + 3, textY, color, true)

        val indicator = if (expanded) "-" else "+"
        graphics.text(
            font,
            indicator,
            x + width - 4 - font.width(indicator),
            textY,
            color,
            true
        )
    }

    private fun toggleExpanded() {
        if (expanded) {
            collapse()
        } else {
            expanded = true
            expandedModules.add(module)
        }
    }

    fun collapse() {
        if (expanded) {
            expanded = false
            expandedModules.remove(module)
        }
        subModuleButtons.forEach { button -> button.collapse() }
    }

    fun hasExpanded(): Boolean {
        return expanded || subModuleButtons.any { button -> button.hasExpanded() }
    }

    private fun approach(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> minOf(target, current + step)
            current > target -> maxOf(target, current - step)
            else -> target
        }
    }
}
