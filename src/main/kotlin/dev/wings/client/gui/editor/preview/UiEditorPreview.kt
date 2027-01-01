package dev.wings.client.gui.editor.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.CategoryPanel
import dev.wings.client.gui.clickgui.CategoryPanelView
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.tabs.WingWindow
import dev.wings.client.gui.compose.WingTabBar
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.screenGradient
import dev.wings.client.gui.compose.wingFrame
import dev.wings.client.gui.editor.screen.UiEditorTab
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.module.setting.Setting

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

    private val previewExpanded = mutableStateSetOf<Module>(previewModules.first())
    private val previewPanel = CategoryPanel(
        ModuleTags.COMBAT,
        previewModules,
        previewExpanded
    )

    @Composable
    fun View(width: Int, height: Int, modifier: Modifier) {
        WingWindow("Preview", modifier) {
            val bodyHeight = height - ClickGuiTheme.panelHeader - 2
            val metrics = ClickGuiTheme.tabMetrics(width, height)
            val panelTop = 6 + metrics.barHeight + 8
            val available = bodyHeight - 5 - panelTop

            Box(
                Modifier.fillMaxSize()
                    .padding(start = 1.dp, end = 1.dp, bottom = 1.dp)
                    .clipToBounds()
                    .background(Color(ClickGuiTheme.screenTint))
                    .background(screenGradient())
            ) {
                WingTabBar(
                    UiEditorTab,
                    metrics,
                    Modifier.align(Alignment.TopCenter).padding(top = 6.dp)
                )

                if (available >= previewPanel.minimumHeight) {
                    val panelHeight = previewPanel.naturalHeight.coerceAtMost(available)
                    CategoryPanelView(
                        previewPanel,
                        panelHeight,
                        Modifier.align(Alignment.TopCenter).padding(top = panelTop.dp)
                    )
                    // Two lines of text plus padding.
                    if (panelTop + panelHeight + 3 < bodyHeight - 27 - 5) {
                        MockTooltip(Modifier.align(Alignment.BottomEnd).padding(5.dp))
                    }
                }

                // The preview is for looking at: this layer swallows the mouse.
                Box(Modifier.matchParentSize().pointerInput(Unit) {})
            }
        }
    }

    @Composable
    private fun MockTooltip(modifier: Modifier) {
        Column(
            modifier
                .wingFrame(ClickGuiTheme.tooltipBackground, ClickGuiTheme.tooltipBorder)
                .padding(start = 7.dp, end = 7.dp, top = 4.dp, bottom = 3.dp)
        ) {
            WingText("Tooltip Preview", ClickGuiTheme.textHeader)
            WingText("Muted description text", ClickGuiTheme.textMuted)
        }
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
