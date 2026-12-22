@file:JvmName("Launcher")

package dev.wings.launcher

import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.io.IOException
import java.net.URI
import javax.swing.JLabel
import javax.swing.JOptionPane

private val REPOSITORY: URI = URI.create("https://github.com/Wing-Client-Team/Wing")

fun main() {
    if (GraphicsEnvironment.isHeadless()) {
        System.err.println(
            "Wing is a Minecraft mod, not a launcher or installer. Install Fabric Loader for Minecraft, then place this file in your mods folder."
        )
        return
    }

    val message = """
        <html><div style='width: 400px'>
        You tried to launch Wing (Minecraft mod) directly, but it's not a launcher or an installer.<br><br>
        Instead, you must install Fabric Loader for Minecraft, and then place this file in your mods folder.
        </div></html>
    """.trimIndent()

    val options = arrayOf<Any>("Repository", "Close")
    val selection = JOptionPane.showOptionDialog(
        null,
        JLabel(message),
        "Wing Client",
        JOptionPane.DEFAULT_OPTION,
        JOptionPane.ERROR_MESSAGE,
        null,
        options,
        options[1]
    )

    if (selection == 0) {
        openRepository()
    }
}

private fun openRepository() {
    if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        showBrowserError("Opening a web browser is not supported on this system.")
        return
    }

    try {
        Desktop.getDesktop().browse(REPOSITORY)
    } catch (exception: Exception) {
        when (exception) {
            is IOException, is UnsupportedOperationException -> {
                showBrowserError("Could not open the Wing repository: ${exception.message}")
            }
            else -> throw exception
        }
    }
}

private fun showBrowserError(message: String) {
    JOptionPane.showMessageDialog(null, message, "Wing Client", JOptionPane.ERROR_MESSAGE)
}
