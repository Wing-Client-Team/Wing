package dev.wings.client.gui.clickgui.gchat

import dev.wings.client.gui.clickgui.gchat.account.GChatCommands
import dev.wings.client.gui.clickgui.gchat.chat.GChatConnection
import dev.wings.client.gui.clickgui.gchat.chat.GChatHistoryFetcher
import dev.wings.client.gui.clickgui.gchat.chat.GChatMessageStore
import dev.wings.client.gui.clickgui.gchat.chat.GChatRateLimit
import dev.wings.client.gui.clickgui.gchat.chat.GChatSender
import dev.wings.client.gui.clickgui.gchat.chat.GChatStatus
import dev.wings.client.gui.clickgui.gchat.model.GChatMessage

// The one entry point the UI talks to. The work happens in the classes behind it.
object GChatClient {
    private val store = GChatMessageStore()
    private val connection = GChatConnection(store, GChatHistoryFetcher(store))
    private val sender = GChatSender(store)

    val loaded: Boolean get() = GChatStatus.loaded
    val error: String? get() = GChatStatus.error
    val notice: String? get() = GChatStatus.notice

    fun activate() = connection.activate()

    fun deactivate() = connection.deactivate()

    fun tick() = connection.tick()

    fun snapshot(): List<GChatMessage> = store.snapshot()

    fun send(username: String, message: String): Boolean = sender.send(username, message)

    fun command(username: String, input: String): Boolean = GChatCommands.run(username, input)

    fun consumeRejectedDraftFor(input: String): String? = sender.consumeRejectedDraftFor(input)

    fun rateLimitRemainingSeconds(): Int = GChatRateLimit.remainingSeconds()
}
