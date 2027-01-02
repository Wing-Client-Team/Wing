package dev.wings.client.gui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.wings.client.gui.ClickGuiManager
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.tabs.ClickGuiTab
import dev.wings.client.gui.components.KeybindCapture
import net.minecraft.client.Minecraft
import net.minecraft.client.input.KeyEvent
import org.polyfrost.compose.minecraft.screen.ComposeScreen

// Shared screen for every ClickGUI tab: size, common keys and the tab shell.
// Subclasses only supply their content.
abstract class WingScreen(val tab: ClickGuiTab) : ComposeScreen() {
    protected var guiWidth by mutableIntStateOf(Minecraft.getInstance().window.guiScaledWidth)
        private set
    protected var guiHeight by mutableIntStateOf(Minecraft.getInstance().window.guiScaledHeight)
        private set

    protected val contentTop: Int
        get() = ClickGuiTheme.tabMetrics(guiWidth, guiHeight).contentTop

    final override fun init() {
        super.init()
        guiWidth = width
        guiHeight = height
        onTabInit()
    }

    override fun resize(width: Int, height: Int) {
        super.resize(width, height)
        guiWidth = width
        guiHeight = height
        onTabResize()
    }

    protected open fun onTabInit() = Unit

    protected open fun onTabResize() = Unit

    protected open fun onTabRemoved() = Unit

    protected open fun tooltipsAllowed(): Boolean = true

    @Composable
    protected abstract fun Content()

    @Composable
    final override fun compose() {
        WingShell(tab, guiWidth, guiHeight, { tooltipsAllowed() }) {
            Content()
        }
    }

    final override fun keyPressed(event: KeyEvent): Boolean {
        if (KeybindCapture.active != null) {
            if (event.isEscape) {
                KeybindCapture.cancel()
            } else {
                KeybindCapture.capture(event.key())
            }
            return true
        }

        if (ClickGuiManager.isToggleSuppressed(event)) {
            return true
        }

        val toggleKey = ClickGuiManager.matchesToggleKey(event)
        if (event.isEscape || toggleKey) {
            if (toggleKey) {
                ClickGuiManager.consumeToggleKey()
            }
            onClose()
            return true
        }
        return super.keyPressed(event)
    }

    final override fun removed() {
        KeybindCapture.cancel()
        onTabRemoved()
        super.removed()
    }

    final override fun isPauseScreen(): Boolean = false
}
