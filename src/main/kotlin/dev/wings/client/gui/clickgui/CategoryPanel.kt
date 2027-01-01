package dev.wings.client.gui.clickgui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.afterPress
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.rememberHover
import dev.wings.client.gui.compose.wingFrame
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.ColorSetting

// category panel

// Position and size of one panel. Heights are computed rather than measured,
// so the screen can arrange panels before anything is drawn.
class CategoryPanel(
    val tag: ModuleTags,
    sourceModules: List<Module>,
    internal val expandedModules: MutableSet<Module>,
    initialCollapsed: Boolean = false
) {
    internal val modules = sourceModules.sortedBy { it.name }
    internal val openPalettes = mutableStateSetOf<ColorSetting>()

    var collapsed by mutableStateOf(initialCollapsed)
        private set

    val width: Int
        get() = ClickGuiTheme.panelWidth

    var x: Int by mutableIntStateOf(0)
    var y: Int by mutableIntStateOf(0)
    var heightLimit: Int by mutableIntStateOf(Int.MAX_VALUE)
    private var screenHeight by mutableIntStateOf(0)

    val height: Int
        get() {
            val availableHeight = (screenHeight - ClickGuiTheme.bottomMargin - y)
                .coerceAtLeast(minimumHeight)
            val maxHeight = minOf(availableHeight, heightLimit)
                .coerceAtLeast(minimumHeight)
            return naturalHeight.coerceAtMost(maxHeight)
        }

    private val collapsedHeight: Int
        get() = ClickGuiTheme.panelHeader + 1

    val minimumHeight: Int
        get() = if (collapsed) collapsedHeight else ClickGuiTheme.panelHeader + 1 + ClickGuiTheme.rowHeight

    val naturalHeight: Int
        get() = if (collapsed) {
            collapsedHeight
        } else {
            ClickGuiTheme.panelHeader + 1 +
                modules.sumOf { moduleHeight(it, width, expandedModules, openPalettes) }
        }

    fun toggleCollapsed() {
        collapsed = !collapsed
    }

    fun layout(screenHeight: Int) {
        this.screenHeight = screenHeight
    }

    fun collapseExpanded() {
        modules.forEach { collapseModule(it, expandedModules) }
    }

    fun hasExpandedModules(): Boolean = modules.any { hasExpanded(it, expandedModules) }
}

/**
 * Draws a panel at whatever position the modifier gives it.
 * onContentUsed runs after a click on a row or control has been handled.
 */
@Composable
internal fun CategoryPanelView(
    panel: CategoryPanel,
    height: Int,
    modifier: Modifier,
    onPress: () -> Unit = {},
    onHeaderPress: () -> Unit = {},
    onContentUsed: () -> Unit = {}
) {
    Column(
        modifier
            .size(panel.width.dp, height.dp)
            .afterPress { onPress() }
            .wingFrame(ClickGuiTheme.panelBody, ClickGuiTheme.panelBorder)
    ) {
        PanelHeader(panel, onHeaderPress)

        if (!panel.collapsed) {
            Column(
                Modifier.fillMaxSize()
                    .afterPress { handled -> if (handled) onContentUsed() }
                    .clipToBounds()
                    .verticalScroll(rememberScrollState())
            ) {
                panel.modules.forEach { module ->
                    key(module) {
                        ModuleButton(module, panel.expandedModules, panel.openPalettes)
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelHeader(panel: CategoryPanel, onPress: () -> Unit) {
    val (source, hovered) = rememberHover()
    val hover by animateFloatAsState(if (hovered) 1f else 0f, tween(60))

    Box(
        Modifier.fillMaxWidth()
            .height((ClickGuiTheme.panelHeader + 1).dp)
            .hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) onPress()
                true
            }
            .drawBehind {
                fill(
                    0f,
                    0f,
                    drawWidth,
                    drawHeight - 1,
                    ClickGuiTheme.withAlpha(ClickGuiTheme.accent, (112 + 23 * hover).toInt())
                )
                fill(0f, drawHeight - 1, drawWidth, drawHeight, ClickGuiTheme.headerLine)
            }
    ) {
        WingText(
            panel.tag.displayName,
            ClickGuiTheme.textHeader,
            Modifier.align(Alignment.CenterStart).padding(start = 2.dp, bottom = 1.dp)
        )
        if (!panel.collapsed && panel.hasExpandedModules()) {
            CollapseButton(
                Modifier.align(Alignment.TopEnd),
                panel::collapseExpanded
            )
        } else {
            WingText(
                if (panel.collapsed) "+" else "-",
                ClickGuiTheme.textHeader,
                Modifier.align(Alignment.CenterEnd).padding(end = 4.dp, bottom = 1.dp)
            )
        }
    }
}

@Composable
private fun CollapseButton(modifier: Modifier, onClick: () -> Unit) {
    val (source, hovered) = rememberHover(
        TooltipInfo("Collapse All", "Collapse every expanded module in this category.")
    )

    Box(
        modifier
            .width(ClickGuiTheme.panelHeader.dp)
            .fillMaxHeight()
            .hoverable(source)
            .wingMouse { press ->
                if (!press.secondary) onClick()
                true
            }
            .drawBehind {
                if (hovered) {
                    fill(
                        2f,
                        2f,
                        drawWidth - 2,
                        drawHeight - 3,
                        ClickGuiTheme.withAlpha(ClickGuiTheme.textHeader, 0x28)
                    )
                }
            }
    ) {
        WingText(
            "-",
            ClickGuiTheme.textHeader,
            Modifier.align(Alignment.CenterEnd).padding(end = 4.dp, bottom = 1.dp)
        )
    }
}
