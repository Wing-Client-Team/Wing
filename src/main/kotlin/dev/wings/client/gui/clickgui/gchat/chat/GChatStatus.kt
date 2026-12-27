package dev.wings.client.gui.clickgui.gchat.chat


// What the chat screen shows about the connection and account commands.
object GChatStatus {
    private const val NOTICE_DURATION_MS = 6_000L

    @Volatile
    var loaded = false
        private set

    @Volatile
    var error: String? = null
        private set

    @Volatile
    private var noticeText: String? = null

    @Volatile
    private var noticeUntil = 0L

    // Kept apart from connection errors, so new messages don't erase it.
    val notice: String?
        get() = noticeText?.takeIf { System.currentTimeMillis() < noticeUntil }

    fun showNotice(text: String) {
        noticeText = text
        noticeUntil = System.currentTimeMillis() + NOTICE_DURATION_MS
    }

    fun fail(message: String) {
        error = message
    }

    fun succeed() {
        error = null
        loaded = true
    }

    fun clearError() {
        error = null
    }
}
