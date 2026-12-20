package dev.wings.client.gui.clickgui.tabs

import dev.wings.client.gui.clickgui.ClickGuiScreen
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.GuiComponent
import dev.wings.client.gui.components.SettingComponent
import dev.wings.client.gui.components.SettingComponents
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.components.clickAction
import dev.wings.client.module.modules.client.ClickGuiModule
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent

object GuiTab : ClickGuiTab(
    "GUI",
    "Open key, tooltips, and layout."
) {
    override fun createScreen(): ClickGuiTabScreen = GuiTabScreen()

    override fun isScreen(screen: Screen): Boolean = screen is GuiTabScreen
}

class GuiTabScreen : ClickGuiTabScreen(GuiTab) {
    private val components: List<GuiComponent> = ClickGuiModule.settings.mapNotNull { setting ->
        SettingComponents.create(setting)
    }

    private val resetButton = TabButton(
        "Reset Layout",
        "Moves every category panel back to its default position."
    ) {
        ClickGuiScreen.resetLayout()
    }

    private var panelX = 0
    private var panelY = 0
    private var panelWidth = 0
    private var panelHeight = 0

    override fun renderContent(graphics: GuiGraphicsExtractor) {
        layoutPanel()
        renderWindow(graphics, panelX, panelY, panelWidth, panelHeight, "GUI")

        components.forEach { component ->
            component.render(graphics, font, mouseX, mouseY)
        }
        resetButton.render(graphics, font, mouseX, mouseY)

    }

    override fun contentMouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        layoutPanel()
        val action = event.clickAction()

        if (components.any { component -> component.mouseClicked(mouseX, mouseY, action) }) {
            return true
        }

        return resetButton.mouseClicked(mouseX, mouseY, action)
    }

    override fun contentMouseDragged(
        event: MouseButtonEvent,
        dragX: Double,
        dragY: Double
    ): Boolean {
        layoutPanel()
        return components.any { component ->
            component.mouseDragged(mouseX, mouseY, event.clickAction())
        }
    }

    override fun contentMouseReleased(event: MouseButtonEvent): Boolean {
        layoutPanel()
        val action = event.clickAction()
        components.forEach { component ->
            component.mouseReleased(mouseX, mouseY, action)
        }
        return true
    }

    override fun contentTooltipAt(mouseX: Int, mouseY: Int): TooltipInfo? {
        layoutPanel()
        for (component in components) {
            if (!component.isHovered(mouseX, mouseY)) {
                continue
            }
            return (component as? SettingComponent<*>)?.tooltip()
        }

        if (resetButton.contains(mouseX, mouseY)) {
            return resetButton.tooltip()
        }
        return null
    }

    private fun layoutPanel() {
        panelWidth = minOf(260, maxOf(140, width - 24))
        panelX = (width - panelWidth) / 2

        var relativeTop = ClickGuiTheme.PANEL_HEADER + 1 + 6
        val componentTops = components.map { component ->
            val top = relativeTop
            relativeTop += component.height
            top
        }

        val buttonTop = relativeTop + 5
        relativeTop = buttonTop + resetButton.height

        panelHeight = font.lineHeight + 6
        panelY = maxOf(contentTop, (height - panelHeight) / 2)

        components.forEachIndexed { index, component ->
            component.layout(panelX + 1, panelY + componentTops[index], panelWidth - 2)
        }
        resetButton.layout(panelX + 1, panelY + buttonTop, panelWidth - 2)
    }
}
