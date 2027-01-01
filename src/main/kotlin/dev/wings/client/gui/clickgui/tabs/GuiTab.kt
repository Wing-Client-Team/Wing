package dev.wings.client.gui.clickgui.tabs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.gui.clickgui.ClickGuiScreen
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.components.SettingRow
import dev.wings.client.gui.compose.WingScreen
import dev.wings.client.module.setting.ColorSetting
import net.minecraft.client.gui.screens.Screen

object GuiTab : ClickGuiTab(
    "GUI",
    "Open key, tooltips, and layout."
) {
    override fun createScreen(): Screen = GuiTabScreen()

    override fun isScreen(screen: Screen): Boolean = screen is GuiTabScreen
}

class GuiTabScreen : WingScreen(GuiTab) {
    private val openPalettes = mutableStateSetOf<ColorSetting>()

    @Composable
    override fun Content() {
        val settings = ClickGuiSettings.generalSettings
        val panelWidth = minOf(260, maxOf(140, guiWidth - 24))
        val panelHeight = ClickGuiTheme.panelHeader + 1 + 6 +
            settings.size * ClickGuiTheme.settingHeight +
            5 + ClickGuiTheme.BUTTON_HEIGHT + 6
        val panelX = (guiWidth - panelWidth) / 2
        val panelY = maxOf(contentTop, (guiHeight - panelHeight) / 2)

        WingWindow(
            "GUI",
            Modifier.offset(panelX.dp, panelY.dp).size(panelWidth.dp, panelHeight.dp)
        ) {
            Column(Modifier.padding(top = 6.dp, start = 1.dp, end = 1.dp)) {
                settings.forEach { setting -> SettingRow(setting, openPalettes) }
                Spacer(Modifier.height(5.dp))
                TabButton(
                    "Reset Layout",
                    "Moves every category panel back to its default position.",
                    Modifier.fillMaxWidth()
                ) {
                    ClickGuiScreen.resetLayout()
                }
            }
        }
    }
}
