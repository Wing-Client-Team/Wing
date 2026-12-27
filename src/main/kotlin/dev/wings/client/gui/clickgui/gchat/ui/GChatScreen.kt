package dev.wings.client.gui.clickgui.gchat.ui

import dev.wings.client.gui.clickgui.gchat.GChatClient
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.tabs.ClickGuiTabScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import kotlin.math.abs
import kotlin.math.ceil

class GChatScreen : ClickGuiTabScreen(GChatTab) {
    private val chatInput = EditBox(font, Component.literal("Type a message...")).apply {
        setMaxLength(256)
        setBordered(false)
        setCanLoseFocus(true)
        setTextColor(ClickGuiTheme.textEnabled)
        setTextColorUneditable(ClickGuiTheme.textMuted)
        setTextShadow(true)
        setHint(
            Component.literal("Type a message...")
                .withStyle(Style.EMPTY.withColor(ClickGuiTheme.textMuted))
        )
    }
    private val viewport = GChatViewport()

    private var layout = GChatLayout.calculate(0, 0, 0)

    override fun onTabInit() {
        refreshLayout()
        chatInput.setFocused(true)
        GChatInputHistory.resetNavigation()
        GChatClient.activate()
    }

    override fun onTabRemoved() {
        GChatClient.deactivate()
    }

    override fun tick() {
        super.tick()
        GChatClient.tick()
        GChatClient.consumeRejectedDraftFor(chatInput.value)?.let { draft ->
            chatInput.setValue(draft)
            chatInput.moveCursorToEnd(false)
        }
    }

    override fun renderContent(graphics: GuiGraphicsExtractor) {
        refreshLayout()
        val messages = GChatClient.snapshot()
        val status = GChatRenderer.statusText()
        val maxLines = GChatRenderer.maxMessageLines(font, layout, status != null)
        val lines = GChatRenderer.wrapMessages(font, layout, messages)
        val window = viewport.window(lines, maxLines)

        renderWindow(graphics, layout.panelX, layout.panelY, layout.panelWidth, layout.panelHeight, "Global Chat")
        GChatRenderer.renderMessages(graphics, font, layout, lines, window, maxLines, status)
        GChatRenderer.renderStatus(graphics, font, layout, status)
        GChatRenderer.renderInputBar(graphics, layout)
        chatInput.extractRenderState(graphics)
    }

    override fun contentMouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        refreshLayout()
        if (chatInput.mouseClicked(event, doubleClick)) {
            chatInput.setFocused(true)
            return true
        }
        if (layout.isOverInputBar(event.x(), event.y())) {
            chatInput.setFocused(true)
            return true
        }

        chatInput.setFocused(false)
        return false
    }

    override fun contentMouseDragged(
        event: MouseButtonEvent,
        dragX: Double,
        dragY: Double
    ): Boolean {
        return chatInput.isFocused() && chatInput.mouseDragged(event, dragX, dragY)
    }

    override fun contentMouseReleased(event: MouseButtonEvent): Boolean {
        return chatInput.isFocused() && chatInput.mouseReleased(event)
    }

    override fun contentMouseScrolled(
        mouseX: Double,
        mouseY: Double,
        horizontal: Double,
        vertical: Double
    ): Boolean {
        refreshLayout()
        if (!layout.contains(mouseX, mouseY) || vertical == 0.0) {
            return false
        }
        val magnitude = maxOf(1, ceil(abs(vertical)).toInt())
        scrollBy(if (vertical > 0) magnitude else -magnitude)
        return true
    }

    override fun contentKeyPressed(event: KeyEvent): Boolean {
        if (!chatInput.isFocused()) {
            if (event.isUp()) {
                scrollBy(1)
                return true
            }
            if (event.isDown()) {
                scrollBy(-1)
                return true
            }
            return false
        }

        if (event.isConfirmation()) {
            submitMessage()
            return true
        }
        if (event.isUp() && recallHistory(older = true)) {
            return true
        }
        if (event.isDown() && recallHistory(older = false)) {
            return true
        }

        val handled = chatInput.keyPressed(event)
        if (handled) {
            GChatInputHistory.resetNavigation()
        }
        return handled
    }

    override fun charTyped(event: CharacterEvent): Boolean {
        if (chatInput.isFocused()) {
            GChatInputHistory.resetNavigation()
            return chatInput.charTyped(event)
        }
        return super.charTyped(event)
    }

    private fun submitMessage() {
        val message = chatInput.value.trim()
        if (message.isEmpty()) {
            return
        }
        // Anything starting with "/" is never posted or kept in history, so passwords stay private.
        if (message.startsWith("/")) {
            if (GChatClient.command(minecraft.user.name, message)) {
                chatInput.setValue("")
            }
            return
        }
        if (GChatClient.send(minecraft.user.name, message)) {
            GChatInputHistory.remember(message)
            chatInput.setValue("")
            viewport.reset()
        }
    }

    private fun recallHistory(older: Boolean): Boolean {
        val value = if (older) {
            GChatInputHistory.previous(chatInput.value)
        } else {
            GChatInputHistory.next()
        } ?: return false
        chatInput.setValue(value)
        chatInput.moveCursorToEnd(false)
        return true
    }

    private fun scrollBy(delta: Int) {
        val lines = GChatRenderer.wrapMessages(font, layout, GChatClient.snapshot())
        viewport.scrollBy(delta, lines)
    }

    private fun refreshLayout() {
        layout = GChatLayout.calculate(width, height, contentTop)
        chatInput.setX(layout.inputBarX + 4)
        chatInput.setY(layout.inputBarY + (GChatLayout.INPUT_BAR_HEIGHT - font.lineHeight) / 2)
        chatInput.setWidth(maxOf(1, layout.inputBarWidth - 8))
        chatInput.setHeight(font.lineHeight)
    }
}
