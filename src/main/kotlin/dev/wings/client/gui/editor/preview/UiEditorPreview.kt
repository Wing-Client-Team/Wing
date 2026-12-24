package dev.wings.client.gui.editor.preview

import dev.wings.client.gui.clickgui.CategoryPanel
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.HolidayDecor
import dev.wings.client.gui.clickgui.tabs.ClickGuiTabs
import dev.wings.client.gui.clickgui.tabs.renderWindowFrame
import dev.wings.client.gui.editor.screen.UiEditorTab
import dev.wings.client.gui.editor.settings.UiEditorSettings
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.module.setting.Setting
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

// Live mock of the ClickGUI rendered with the current theme settings.
internal class UiEditorPreview {
    private val previewModules = listOf(
        PreviewModule(
            name = "Aim Assist",
            enabled = true,
            rows = listOf(
                BooleanSetting("Players Only", true),
                NumberSetting(
                    name = "Range",
                    defaultValue = 4.0,
                    minimum = 1.0,
                    maximum = 6.0,
                    step = 0.1,
                    suffix = "m"
                )
            )
        ),
        PreviewModule("Auto Totem", enabled = false),
        PreviewModule("Criticals", enabled = false)
    )

    private val previewExpanded = mutableSetOf<Module>(previewModules.first())
    private val previewPanel = CategoryPanel(
        ModuleTags.COMBAT,
        previewModules,
        previewExpanded
    )

    fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        x: Int,
        y: Int,
        width: Int,
        height: Int
    ) {
        renderWindowFrame(graphics, font, x, y, width, height, "Preview")

        val bodyLeft = x + 1
        val bodyTop = y + ClickGuiTheme.panelHeader + 1
        val bodyRight = x + width - 1
        val bodyBottom = y + height - 1
        if (bodyRight <= bodyLeft || bodyBottom <= bodyTop) {
            return
        }

        val time = System.nanoTime() / 1_000_000_000.0
        graphics.enableScissor(bodyLeft, bodyTop, bodyRight, bodyBottom)
        try {
            // Layer the current backdrop and the same accent gradient as the real screen.
            graphics.fill(bodyLeft, bodyTop, bodyRight, bodyBottom, ClickGuiTheme.screenTint)
            graphics.fillGradient(
                bodyLeft,
                bodyTop,
                bodyRight,
                bodyBottom,
                ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0),
                ClickGuiTheme.screenGradient
            )
            HolidayDecor.renderBackdrop(
                graphics,
                bodyLeft,
                bodyTop,
                bodyRight,
                bodyBottom,
                time
            )

            val panelTop = renderMockTabBar(graphics, font, x, width, bodyTop, height)
            val panelBottom = bodyBottom - 5
            if (panelBottom - panelTop >= previewPanel.minimumHeight) {
                previewPanel.x = x + (width - previewPanel.width) / 2
                previewPanel.y = panelTop
                previewPanel.heightLimit = Int.MAX_VALUE
                previewPanel.scroll = 0
                previewPanel.render(
                    graphics,
                    font,
                    -1,
                    -1,
                    panelBottom + ClickGuiTheme.bottomMargin
                )

                val panelEnd = panelTop + previewPanel.height
                HolidayDecor.renderForeground(
                    graphics,
                    bodyLeft,
                    bodyTop,
                    bodyRight,
                    bodyBottom,
                    time
                )
                renderMockTooltip(graphics, font, bodyRight, bodyBottom, panelEnd)
            } else {
                HolidayDecor.renderForeground(
                    graphics,
                    bodyLeft,
                    bodyTop,
                    bodyRight,
                    bodyBottom,
                    time
                )
            }
        } finally {
            graphics.disableScissor()
        }
    }

    private fun renderMockTabBar(
        graphics: GuiGraphicsExtractor,
        font: Font,
        previewX: Int,
        previewWidth: Int,
        bodyTop: Int,
        previewHeight: Int
    ): Int {
        val metrics = ClickGuiTheme.tabMetrics(previewWidth, previewHeight)
        val visibleTabs = ClickGuiTabs.visible
        val widths = visibleTabs.map { candidate -> font.width(candidate.name) + metrics.tabPadding * 2 }
        val barWidth = widths.sum() +
            metrics.gap * (widths.size - 1).coerceAtLeast(0) +
            metrics.barPadding * 2
        val barX = previewX + (previewWidth - barWidth) / 2
        val barY = bodyTop + 6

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

        var tabX = barX + metrics.barPadding
        visibleTabs.forEachIndexed { index, candidate ->
            val tabWidth = widths[index]
            val active = candidate === UiEditorTab
            if (active) {
                graphics.fill(tabX, barY, tabX + tabWidth, barY + metrics.barHeight, ClickGuiTheme.tabActive)
                val underlineY = barY + metrics.barHeight - metrics.underline
                if (UiEditorSettings.festiveDecorations.value) {
                    HolidayDecor.renderCandyLine(
                        graphics,
                        tabX,
                        underlineY,
                        tabWidth,
                        metrics.underline
                    )
                } else {
                    graphics.fill(
                        tabX,
                        underlineY,
                        tabX + tabWidth,
                        barY + metrics.barHeight,
                        ClickGuiTheme.accent
                    )
                }
            }
            val labelColor = if (active) ClickGuiTheme.textHeader else ClickGuiTheme.textMuted
            graphics.text(
                font,
                candidate.name,
                tabX + (tabWidth - font.width(candidate.name)) / 2,
                barY + (metrics.barHeight - font.lineHeight + 1) / 2,
                labelColor,
                true
            )
            tabX += tabWidth + metrics.gap
        }

        if (metrics.barHeight >= 14) {
            HolidayDecor.renderSnowCap(graphics, barX, barY, barWidth, 0x7AB)
        }
        return barY + metrics.barHeight + 8
    }

    private fun renderMockTooltip(
        graphics: GuiGraphicsExtractor,
        font: Font,
        bodyRight: Int,
        bodyBottom: Int,
        panelEnd: Int
    ) {
        val title = "Tooltip Preview"
        val description = "Muted description text"
        val tooltipWidth = maxOf(font.width(title), font.width(description)) + 14
        val lineStep = font.lineHeight + 1
        val tooltipHeight = 7 + lineStep * 2
        val x = bodyRight - tooltipWidth - 5
        val y = bodyBottom - tooltipHeight - 5
        if (panelEnd + 3 >= y) {
            return
        }

        graphics.fill(
            x - 1,
            y - 1,
            x + tooltipWidth + 1,
            y + tooltipHeight + 1,
            ClickGuiTheme.tooltipBorder
        )
        graphics.fill(x, y, x + tooltipWidth, y + tooltipHeight, ClickGuiTheme.tooltipBackground)
        graphics.text(font, title, x + 7, y + 4, ClickGuiTheme.textHeader, true)
        graphics.text(font, description, x + 7, y + 4 + lineStep, ClickGuiTheme.textMuted, true)
    }

    private class PreviewModule(
        name: String,
        enabled: Boolean,
        rows: List<Setting<*>> = emptyList()
    ) : Module(
        name = name,
        description = "Preview module",
        category = ModuleTags.COMBAT,
        showKeybind = false
    ) {
        init {
            rows.forEach { row -> setting(row) }
            if (enabled) {
                setEnabled(true)
            }
        }
    }
}
