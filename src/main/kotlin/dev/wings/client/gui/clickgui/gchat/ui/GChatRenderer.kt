package dev.wings.client.gui.clickgui.gchat.ui

import dev.wings.client.gui.clickgui.gchat.GChatClient
import dev.wings.client.gui.clickgui.gchat.model.GChatMessage
import dev.wings.client.gui.clickgui.ClickGuiTheme
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

data class GChatLayout(
    val panelX: Int,
    val panelY: Int,
    val panelWidth: Int,
    val panelHeight: Int,
    val inputBarX: Int,
    val inputBarY: Int,
    val inputBarWidth: Int
) {
    val panelRight: Int get() = panelX + panelWidth
    val panelBottom: Int get() = panelY + panelHeight
    val inputBarRight: Int get() = inputBarX + inputBarWidth

    fun contains(x: Double, y: Double): Boolean {
        return x >= panelX && x < panelRight && y >= panelY && y < panelBottom
    }

    fun isOverInputBar(x: Double, y: Double): Boolean {
        return x >= inputBarX &&
            x < inputBarRight &&
            y >= inputBarY &&
            y < inputBarY + INPUT_BAR_HEIGHT
    }

    companion object {
        const val PANEL_PADDING = 6
        const val INPUT_BAR_HEIGHT = 16
        private const val MAX_WIDTH = 320
        private const val MAX_HEIGHT = 220

        fun calculate(screenWidth: Int, screenHeight: Int, contentTop: Int): GChatLayout {
            val panelWidth = minOf(MAX_WIDTH, maxOf(160, screenWidth - 24))
            val panelHeight = minOf(MAX_HEIGHT, maxOf(100, screenHeight - contentTop - 12))
            val panelX = (screenWidth - panelWidth) / 2
            val panelY = maxOf(contentTop, (screenHeight - panelHeight) / 2)
            return GChatLayout(
                panelX = panelX,
                panelY = panelY,
                panelWidth = panelWidth,
                panelHeight = panelHeight,
                inputBarX = panelX + PANEL_PADDING,
                inputBarY = panelY + panelHeight - PANEL_PADDING - INPUT_BAR_HEIGHT,
                inputBarWidth = panelWidth - PANEL_PADDING * 2
            )
        }
    }
}

object GChatRenderer {
    private const val MESSAGE_TOP_GAP = 6
    private const val STATUS_GAP = 3
    private const val SCROLLBAR_WIDTH = 2
    private const val SCROLLBAR_GAP = 3
    private const val RATE_LIMIT_COLOR = 0xFFFFB454.toInt()
    private const val ERROR_COLOR = 0xFFFF6B6B.toInt()

    private var cachedMessages: List<GChatMessage> = emptyList()
    private var cachedWrapWidth = -1
    private var cachedLines: List<GChatLine> = emptyList()

    fun statusText(): String? {
        val remaining = GChatClient.rateLimitRemainingSeconds()
        if (remaining > 0) {
            return "Rate limited - try again in ${remaining}s"
        }
        GChatClient.notice?.let { return it }
        GChatClient.error?.let { return it }
        return if (!GChatClient.loaded) "Connecting..." else null
    }

    fun maxMessageLines(font: Font, layout: GChatLayout, hasStatus: Boolean): Int {
        val top = messageTop(layout)
        val bottom = messageBottom(layout, font, hasStatus)
        return maxOf(0, (bottom - top) / lineSpacing(font))
    }

    fun wrapMessages(
        font: Font,
        layout: GChatLayout,
        messages: List<GChatMessage>
    ): List<GChatLine> {
        val width = messageTextWidth(layout)
        if (width == cachedWrapWidth && messages == cachedMessages) {
            return cachedLines
        }

        val wrapped = ArrayList<GChatLine>()
        for (message in messages) {
            val component = Component.literal("${message.username}: ${message.message}")
            val parts = font.splitIgnoringLanguage(component, width)
            if (parts.isEmpty()) {
                wrapped += GChatLine(message.id, 0, "${message.username}:")
            } else {
                parts.forEachIndexed { index, part ->
                    wrapped += GChatLine(message.id, index, part.getString(Int.MAX_VALUE))
                }
            }
        }

        cachedMessages = messages
        cachedWrapWidth = width
        cachedLines = wrapped
        return wrapped
    }

    fun renderMessages(
        graphics: GuiGraphicsExtractor,
        font: Font,
        layout: GChatLayout,
        lines: List<GChatLine>,
        window: GChatWindow,
        maxLines: Int,
        status: String?
    ) {
        val top = messageTop(layout)
        val total = lines.size
        if (total == 0 || maxLines == 0) {
            if (total == 0 && status == null && GChatClient.loaded) {
                graphics.text(
                    font,
                    "No messages yet.",
                    layout.panelX + GChatLayout.PANEL_PADDING,
                    top,
                    ClickGuiTheme.textMuted,
                    true
                )
            }
            return
        }

        val maxWidth = messageTextWidth(layout)
        val lineHeight = lineSpacing(font)

        for (index in window.startIndex until window.endIndex) {
            graphics.text(
                font,
                font.plainSubstrByWidth(lines[index].text, maxWidth),
                layout.panelX + GChatLayout.PANEL_PADDING,
                top + (index - window.startIndex) * lineHeight,
                ClickGuiTheme.text,
                true
            )
        }

        if (total > maxLines) {
            val bottom = messageBottom(layout, font, status != null)
            renderScrollbar(graphics, layout, top, bottom, total, maxLines, window)
        }
    }

    fun renderStatus(
        graphics: GuiGraphicsExtractor,
        font: Font,
        layout: GChatLayout,
        status: String?
    ) {
        if (status == null) {
            return
        }
        val color = when {
            GChatClient.rateLimitRemainingSeconds() > 0 -> RATE_LIMIT_COLOR
            GChatClient.notice == null && GChatClient.error != null -> ERROR_COLOR
            else -> ClickGuiTheme.textMuted
        }
        val maxWidth = layout.panelWidth - GChatLayout.PANEL_PADDING * 2
        graphics.text(
            font,
            font.plainSubstrByWidth(status, maxWidth),
            layout.panelX + GChatLayout.PANEL_PADDING,
            layout.inputBarY - 3 - font.lineHeight,
            color,
            true
        )
    }

    fun renderInputBar(graphics: GuiGraphicsExtractor, layout: GChatLayout) {
        val rateLimited = GChatClient.rateLimitRemainingSeconds() > 0
        val borderColor = if (rateLimited) RATE_LIMIT_COLOR else ClickGuiTheme.buttonBorder
        val fillColor = if (rateLimited) {
            ClickGuiTheme.withAlpha(RATE_LIMIT_COLOR, 0x33)
        } else {
            ClickGuiTheme.buttonFill
        }
        graphics.fill(
            layout.inputBarX - 1,
            layout.inputBarY - 1,
            layout.inputBarRight + 1,
            layout.inputBarY + GChatLayout.INPUT_BAR_HEIGHT + 1,
            borderColor
        )
        graphics.fill(
            layout.inputBarX,
            layout.inputBarY,
            layout.inputBarRight,
            layout.inputBarY + GChatLayout.INPUT_BAR_HEIGHT,
            fillColor
        )
    }

    private fun renderScrollbar(
        graphics: GuiGraphicsExtractor,
        layout: GChatLayout,
        top: Int,
        bottom: Int,
        total: Int,
        maxLines: Int,
        window: GChatWindow
    ) {
        val trackHeight = bottom - top
        if (maxLines <= 0 || trackHeight <= 2) {
            return
        }

        val trackX = layout.panelX + layout.panelWidth - GChatLayout.PANEL_PADDING - SCROLLBAR_WIDTH
        graphics.fill(
            trackX,
            top,
            trackX + SCROLLBAR_WIDTH,
            bottom,
            ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0x33)
        )

        val thumbHeight = maxOf(4, trackHeight * maxLines / total).coerceAtMost(trackHeight)
        val travel = maxOf(0, trackHeight - thumbHeight)
        val progress = if (window.maxOffset == 0) {
            1f
        } else {
            ((window.maxOffset - window.offset).toFloat() / window.maxOffset).coerceIn(0f, 1f)
        }
        val thumbY = top + (travel * progress).toInt()
        graphics.fill(
            trackX,
            thumbY,
            trackX + SCROLLBAR_WIDTH,
            thumbY + thumbHeight,
            ClickGuiTheme.accent
        )
    }

    private fun messageTop(layout: GChatLayout): Int {
        return layout.panelY + ClickGuiTheme.panelHeader + MESSAGE_TOP_GAP
    }

    private fun messageBottom(layout: GChatLayout, font: Font, hasStatus: Boolean): Int {
        val statusSpace = if (hasStatus) font.lineHeight + STATUS_GAP * 2 else 0
        return layout.inputBarY - 4 - statusSpace
    }

    private fun messageTextWidth(layout: GChatLayout): Int {
        return maxOf(
            1,
            layout.panelWidth - GChatLayout.PANEL_PADDING * 2 - SCROLLBAR_WIDTH - SCROLLBAR_GAP
        )
    }

    private fun lineSpacing(font: Font): Int = font.lineHeight + 2
}
