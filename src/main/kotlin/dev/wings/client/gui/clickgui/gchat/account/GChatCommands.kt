package dev.wings.client.gui.clickgui.gchat.account

import dev.wings.client.gui.clickgui.gchat.chat.GChatStatus

// Turns "/..." input into account actions. Returns true if the input was used up.
object GChatCommands {
    private val PASSWORD_LENGTH = 8..128

    fun run(username: String, input: String): Boolean {
        val name = input.substringBefore(' ').lowercase()
        val arguments = input.substringAfter(' ', "").split(' ').filter { it.isNotEmpty() }
        val validPasswords = arguments.all { it.length in PASSWORD_LENGTH }
        return when (name) {
            "/register", "/login" ->
                if (arguments.size == 1 && validPasswords) {
                    GChatAuthApi.signIn(name.drop(1), username, arguments[0])
                } else {
                    usage("$name <password> (8-128 characters, no spaces)")
                }
            "/password" ->
                if (arguments.size == 2 && validPasswords) {
                    GChatAuthApi.changePassword(username, arguments[0], arguments[1])
                } else {
                    usage("/password <old> <new> (8-128 characters)")
                }
            "/logout" -> {
                GChatAuthApi.logout(username)
                true
            }
            else -> {
                GChatStatus.showNotice("Commands: /register, /login, /password, /logout")
                false
            }
        }
    }

    private fun usage(text: String): Boolean {
        GChatStatus.showNotice("Usage: $text")
        return false
    }
}
