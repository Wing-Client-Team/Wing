package dev.wings.client.gui.clickgui.gchat.chat

import dev.wings.client.gui.clickgui.gchat.model.GChatMessage

class GChatMessageStore {
    private val messages = mutableListOf<GChatMessage>()
    private var newestSyncedId = 0L

    // The newest id received from the server's feed. Polling resumes after it.
    val lastId: Long
        @Synchronized get() = newestSyncedId

    @Synchronized
    fun snapshot(): List<GChatMessage> = messages.toList()

    // Messages from the socket or a poll.
    @Synchronized
    fun sync(incoming: List<GChatMessage>) {
        add(incoming)
        newestSyncedId = maxOf(newestSyncedId, incoming.maxOfOrNull { it.id } ?: 0L)
    }

    // Also used for our own sent message, which must not move lastId:
    // others may have posted before it that we haven't fetched yet.
    @Synchronized
    fun add(incoming: List<GChatMessage>) {
        if (incoming.isEmpty()) {
            return
        }
        val byId = LinkedHashMap<Long, GChatMessage>(messages.size + incoming.size)
        messages.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        val merged = byId.values.sortedBy { it.id }
        messages.clear()
        messages.addAll(merged.takeLast(MAX_CLIENT_MESSAGES))
    }

    companion object {
        const val MAX_CLIENT_MESSAGES = 100
    }
}
