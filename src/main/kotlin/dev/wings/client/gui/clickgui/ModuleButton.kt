package dev.wings.client.gui.clickgui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.components.SettingRow
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.components.settingRowHeight
import dev.wings.client.gui.compose.WingText
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.rememberHover
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.Module
import dev.wings.client.module.setting.ColorSetting

// module row with expandable settings and sub-modules

private fun visibleSubModules(module: Module): List<Module> {
    return module.subModules.filter { it.visibleIf() }.sortedBy { it.name }
}

// Height of a module row together with everything it currently shows.
internal fun moduleHeight(
    module: Module,
    width: Int,
    expandedModules: Set<Module>,
    openPalettes: Set<ColorSetting>
): Int {
    if (module !in expandedModules) {
        return ClickGuiTheme.rowHeight
    }

    return ClickGuiTheme.rowHeight +
        module.settings.filter { it.visibleIf() }
            .sumOf { settingRowHeight(it, width - 2, openPalettes) } +
        visibleSubModules(module)
            .sumOf { moduleHeight(it, width, expandedModules, openPalettes) }
}

internal fun collapseModule(module: Module, expandedModules: MutableSet<Module>) {
    expandedModules.remove(module)
    module.subModules.forEach { collapseModule(it, expandedModules) }
}

internal fun hasExpanded(module: Module, expandedModules: Set<Module>): Boolean {
    return module in expandedModules ||
        visibleSubModules(module).any { hasExpanded(it, expandedModules) }
}

@Composable
internal fun ModuleButton(
    module: Module,
    expandedModules: MutableSet<Module>,
    openPalettes: MutableSet<ColorSetting>
) {
    val expanded = module in expandedModules

    Column(Modifier.fillMaxWidth()) {
        ModuleHeader(module, expanded) {
            if (expanded) {
                collapseModule(module, expandedModules)
            } else {
                expandedModules.add(module)
            }
        }

        if (expanded) {
            module.settings.filter { it.visibleIf() }.forEach { setting ->
                key(setting) {
                    Box(Modifier.padding(horizontal = 1.dp)) {
                        SettingRow(setting, openPalettes)
                    }
                }
            }
            visibleSubModules(module).forEach { child ->
                key(child) {
                    ModuleButton(child, expandedModules, openPalettes)
                }
            }
        }
    }
}

@Composable
private fun ModuleHeader(module: Module, expanded: Boolean, onToggleExpanded: () -> Unit) {
    val (source, hovered) = rememberHover(TooltipInfo(module.name, module.description))
    val hover by animateFloatAsState(if (hovered) 1f else 0f, tween(60))
    val enabled by animateFloatAsState(if (module.enabled) 1f else 0f, tween(80))
    val color = if (module.enabled) ClickGuiTheme.textEnabled else ClickGuiTheme.text

    Row(
        Modifier.fillMaxWidth()
            .height(ClickGuiTheme.rowHeight.dp)
            .hoverable(source)
            .wingMouse { press ->
                val onExpander = press.x >= press.width - ClickGuiTheme.EXPANDER_WIDTH
                if (press.secondary || onExpander || !module.toggleable) {
                    onToggleExpanded()
                } else {
                    module.toggle()
                }
                true
            }
            .drawBehind {
                if (enabled > 0.01f) {
                    fill(1f, 0f, 1 + (drawWidth - 2) * enabled, drawHeight, ClickGuiTheme.rowEnabled)
                }
                fill(
                    1f,
                    0f,
                    drawWidth - 1,
                    drawHeight,
                    ClickGuiTheme.withAlpha(ClickGuiTheme.settingHover, (0x14 * hover).toInt())
                )
                fill(0f, drawHeight - 1, drawWidth, drawHeight, ClickGuiTheme.rowLine)
            }
            .padding(start = 3.dp, end = 4.dp)
            .offset(y = -(hover * 1.2f).toInt().dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WingText(module.name, color, Modifier.weight(1f))
        WingText(if (expanded) "-" else "+", color)
    }
}
