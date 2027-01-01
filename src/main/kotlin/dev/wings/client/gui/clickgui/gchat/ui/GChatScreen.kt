package dev.wings.client.gui.clickgui.gchat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.gchat.GChatClient
import dev.wings.client.gui.compose.WingScreen
import dev.wings.client.gui.compose.wingText

private const val MAX_LENGTH = 256
private const val RATE_LIMIT_COLOR = 0xFFFFB454.toInt()
private const val ERROR_COLOR = 0xFFFF6B6B.toInt()

class GChatScreen : WingScreen(GChatTab) {
    private var input by mutableStateOf(TextFieldValue(""))

    // GChatClient is not Compose state, so it is copied into state every tick.
    private var view by mutableStateOf(readView())

    private data class View(
        val messages: List<Pair<Long, String>>,
        val status: String?,
        val statusColor: Int,
        val loaded: Boolean,
        val rateLimited: Boolean
    )

    private fun readView(): View {
        val remaining = GChatClient.rateLimitRemainingSeconds()
        val notice = GChatClient.notice
        val error = GChatClient.error
        val status = when {
            remaining > 0 -> "Rate limited - try again in ${remaining}s"
            else -> notice ?: error ?: if (GChatClient.loaded) null else "Connecting..."
        }
        val color = when {
            remaining > 0 -> RATE_LIMIT_COLOR
            notice == null && error != null -> ERROR_COLOR
            else -> ClickGuiTheme.textMuted
        }
        val messages = GChatClient.snapshot().map { it.id to "${it.username}: ${it.message}" }
        return View(messages, status, color, GChatClient.loaded, remaining > 0)
    }

    override fun onTabInit() {
        GChatInputHistory.resetNavigation()
        GChatClient.activate()
    }

    override fun onTabRemoved() {
        GChatClient.deactivate()
    }

    override fun tick() {
        super.tick()
        GChatClient.tick()
        GChatClient.consumeRejectedDraftFor(input.text)?.let(::replaceInput)
        view = readView()
    }

    @Composable
    override fun Content() {
        val list = rememberLazyListState()
        val focus = remember { FocusRequester() }
        val newestId = view.messages.lastOrNull()?.first

        LaunchedEffect(Unit) { focus.requestFocus() }
        // Follow new messages unless the player has scrolled up.
        LaunchedEffect(newestId) {
            if (list.firstVisibleItemIndex <= 1) list.scrollToItem(0)
        }

        Box(
            Modifier.fillMaxSize().padding(top = contentTop.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier.width(320.dp).heightIn(max = 220.dp).fillMaxHeight()
                    .background(Color(ClickGuiTheme.windowBody))
                    .border(1.dp, Color(ClickGuiTheme.panelBorder))
                    .padding(6.dp)
            ) {
                BasicText("Global Chat", style = wingText(ClickGuiTheme.textHeader))
                Spacer(Modifier.size(6.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, reverseLayout = true) {
                    items(view.messages.asReversed(), key = { it.first }) { (_, line) ->
                        BasicText(line, style = wingText(ClickGuiTheme.text))
                    }
                }
                if (view.messages.isEmpty() && view.loaded && view.status == null) {
                    BasicText("No messages yet.", style = wingText(ClickGuiTheme.textMuted))
                }
                view.status?.let { BasicText(it, style = wingText(view.statusColor)) }

                val rate = view.rateLimited
                BasicTextField(
                    value = input,
                    onValueChange = {
                        if (it.text.length <= MAX_LENGTH) {
                            if (it.text != input.text) GChatInputHistory.resetNavigation()
                            input = it
                        }
                    },
                    singleLine = true,
                    textStyle = wingText(ClickGuiTheme.textEnabled),
                    cursorBrush = SolidColor(Color(ClickGuiTheme.textEnabled)),
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 3.dp)
                        .focusRequester(focus)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter -> { submit(); true }
                                Key.DirectionUp -> recall(GChatInputHistory.previous(input.text))
                                Key.DirectionDown -> recall(GChatInputHistory.next())
                                else -> false
                            }
                        },
                    decorationBox = { field ->
                        Box(
                            Modifier.background(Color(ClickGuiTheme.buttonFill))
                                .border(1.dp, Color(if (rate) RATE_LIMIT_COLOR else ClickGuiTheme.buttonBorder))
                                .padding(4.dp)
                        ) {
                            if (input.text.isEmpty()) {
                                BasicText("Type a message...", style = wingText(ClickGuiTheme.textMuted))
                            }
                            field()
                        }
                    }
                )
            }
        }
    }

    private fun submit() {
        val message = input.text.trim()
        if (message.isEmpty()) return
        val username = minecraft.user.name
        // Anything starting with "/" is never posted or kept in history, so passwords stay private.
        if (message.startsWith("/")) {
            if (GChatClient.command(username, message)) replaceInput("")
            return
        }
        if (GChatClient.send(username, message)) {
            GChatInputHistory.remember(message)
            replaceInput("")
        }
    }

    private fun recall(value: String?): Boolean {
        replaceInput(value ?: return false)
        return true
    }

    private fun replaceInput(text: String) {
        input = TextFieldValue(text, TextRange(text.length))
    }
}
