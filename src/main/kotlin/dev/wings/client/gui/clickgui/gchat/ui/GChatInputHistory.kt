package dev.wings.client.gui.clickgui.gchat.ui

object GChatInputHistory {
    private const val MAX_ENTRIES = 100

    private val entries = mutableListOf<String>()
    private var index = -1
    private var draft = ""

    fun remember(message: String) {
        entries += message
        while (entries.size > MAX_ENTRIES) {
            entries.removeAt(0)
        }
        resetNavigation()
    }

    fun resetNavigation() {
        index = -1
        draft = ""
    }

    fun previous(currentInput: String): String? {
        if (entries.isEmpty()) {
            return null
        }
        if (index == -1) {
            draft = currentInput
            index = entries.lastIndex
        } else if (index > 0) {
            index--
        }
        return entries[index]
    }

    fun next(): String? {
        if (index == -1) {
            return null
        }
        if (entries.isEmpty()) {
            resetNavigation()
            return null
        }
        if (index < entries.lastIndex) {
            index++
            return entries[index]
        }

        val restored = draft
        resetNavigation()
        return restored
    }
}
