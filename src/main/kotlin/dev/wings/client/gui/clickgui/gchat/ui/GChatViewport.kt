package dev.wings.client.gui.clickgui.gchat.ui

data class GChatLineKey(
    val messageId: Long,
    val lineInMessage: Int
)

data class GChatLine(
    val messageId: Long,
    val lineInMessage: Int,
    val text: String
) {
    val key: GChatLineKey get() = GChatLineKey(messageId, lineInMessage)
}

data class GChatWindow(
    val startIndex: Int,
    val endIndex: Int,
    val offset: Int,
    val maxOffset: Int
)

class GChatViewport {
    private var offset = 0
    private var anchor: GChatLineKey? = null
    private var maxLines = 1

    fun reset() {
        offset = 0
        anchor = null
    }

    fun scrollBy(delta: Int, lines: List<GChatLine>) {
        if (delta == 0) {
            return
        }
        val visibleLines = maxOf(1, maxLines)
        val maxOffset = maxOf(0, lines.size - visibleLines)
        offset = (offset + delta).coerceIn(0, maxOffset)
        anchor = if (offset > 0) {
            lines.getOrNull(startIndex(lines.size, visibleLines))?.key
        } else {
            null
        }
    }

    fun window(lines: List<GChatLine>, visibleLines: Int): GChatWindow {
        maxLines = maxOf(1, visibleLines)
        val total = lines.size
        val maxOffset = maxOf(0, total - visibleLines)

        if (visibleLines <= 0 || offset <= 0 || anchor == null) {
            offset = 0
            anchor = null
        } else {
            val currentAnchor = anchor
            val anchorIndex = lines.indexOfFirst { it.key == currentAnchor }
            if (anchorIndex >= 0) {
                val endExclusive = minOf(total, anchorIndex + visibleLines)
                offset = (total - endExclusive).coerceIn(0, maxOffset)
            } else {
                offset = offset.coerceIn(0, maxOffset)
            }

            if (offset == 0) {
                anchor = null
            } else if (anchorIndex < 0) {
                anchor = lines.getOrNull(startIndex(total, visibleLines))?.key
            }
        }

        val endExclusive = (total - offset).coerceAtLeast(0)
        val start = maxOf(0, endExclusive - visibleLines)
        return GChatWindow(start, endExclusive, offset, maxOffset)
    }

    private fun startIndex(total: Int, lines: Int): Int {
        val maxOffset = maxOf(0, total - lines)
        val clamped = offset.coerceIn(0, maxOffset)
        return maxOf(0, (total - clamped) - lines)
    }
}
