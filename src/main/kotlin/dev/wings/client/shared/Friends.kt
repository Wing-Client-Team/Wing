package dev.wings.client.shared

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import dev.wings.client.config.JsonConfigFile
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.commands.suggestions.SuggestionContext
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player

// Players our modules leave alone. Stored in wing/friends.json, and changed with /friend.
object Friends : JsonConfigFile("friends.json") {
    private const val KEY = "friends"
    private const val NAME = "name"

    // Names don't care about upper and lower case.
    private val names = sortedSetOf(String.CASE_INSENSITIVE_ORDER)

    val all: List<String>
        get() = names.toList()

    fun initialize() {
        initializeConfig {}
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                literal("friend")
                    .then(literal("list").executes(::list))
                    .then(literal("add").then(
                        argument(NAME, StringArgumentType.word())
                            .suggests { context, builder ->
                                SuggestionContext.suggest(context.source.onlinePlayerNames(), builder)
                            }
                            .executes { reply(it, Friends.add(nameIn(it)), "is now a friend", "is already a friend") }
                    ))
                    .then(literal("remove").then(
                        argument(NAME, StringArgumentType.word())
                            .suggests { _, builder -> SuggestionContext.suggest(names, builder) }
                            .executes { reply(it, Friends.remove(nameIn(it)), "is no longer a friend", "is not a friend") }
                    ))
            )
        }
    }

    fun isFriend(player: Player): Boolean = player.gameProfile.name in names

    // Returns false if nothing changed.
    fun add(name: String): Boolean = names.add(name).also { if (it) markDirty() }

    fun remove(name: String): Boolean = names.remove(name).also { if (it) markDirty() }

    override fun read(root: JsonObject) {
        names.clear()
        root.getAsJsonArray(KEY)?.forEach { names += it.asString }
    }

    override fun write(root: JsonObject) {
        root.add(KEY, JsonArray().apply { names.forEach { add(it) } })
    }

    private fun nameIn(context: CommandContext<FabricClientCommandSource>) = StringArgumentType.getString(context, NAME)

    private fun reply(
        context: CommandContext<FabricClientCommandSource>, changed: Boolean, done: String, failed: String
    ): Int {
        context.source.sendFeedback(Component.literal("${nameIn(context)} ${if (changed) done else failed}."))
        return if (changed) 1 else 0
    }

    private fun list(context: CommandContext<FabricClientCommandSource>): Int {
        val text = if (names.isEmpty()) {
            "You have no friends yet. Add one with /friend add <name>."
        } else {
            "Friends: ${names.joinToString()}"
        }
        context.source.sendFeedback(Component.literal(text))
        return names.size
    }
}
