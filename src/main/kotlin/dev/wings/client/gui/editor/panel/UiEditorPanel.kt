package dev.wings.client.gui.editor.panel

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.tabs.TabButton
import dev.wings.client.gui.clickgui.tabs.WingWindow
import dev.wings.client.gui.components.BooleanComponent
import dev.wings.client.gui.components.SliderComponent
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.rememberHover
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.gui.editor.controls.ChannelSlider
import dev.wings.client.gui.editor.controls.ColorTargetRow
import dev.wings.client.gui.editor.controls.PresetButton
import dev.wings.client.gui.editor.controls.SectionHeader
import dev.wings.client.gui.editor.model.EditorColorTarget
import dev.wings.client.gui.editor.presets.UiEditorPresets
import dev.wings.client.gui.editor.settings.UiEditorSettings

private val colorTargets = listOf(
    EditorColorTarget(
        "Accent",
        UiEditorSettings.accentColor,
        "Primary highlight color used across the ClickGUI."
    ),
    EditorColorTarget(
        "Window",
        UiEditorSettings.windowColor,
        "Base color of panels, windows, and the tab bar."
    ),
    EditorColorTarget(
        "Backdrop",
        UiEditorSettings.backdropColor,
        "Color that dims and tints the screen behind the ClickGUI."
    ),
    EditorColorTarget(
        "Text",
        UiEditorSettings.textColor,
        "Primary text color used for module names and setting labels."
    ),
    EditorColorTarget(
        "Highlight",
        UiEditorSettings.brightTextColor,
        "Bright text color used for enabled modules, headers, and active values."
    ),
    EditorColorTarget(
        "Muted",
        UiEditorSettings.mutedTextColor,
        "Secondary text color used for tab labels, tooltips, and editor headings."
    ),
    EditorColorTarget(
        "Tooltip",
        UiEditorSettings.tooltipColor,
        "Background color of tooltips."
    )
)

// What the panel remembers while its screen is open.
internal class UiEditorState {
    var colorTarget by mutableIntStateOf(0)
    val collapsed = mutableStateSetOf<String>()
    val scroll = ScrollState(0)
}

// Scrollable controls panel for the UI Editor tab.
@Composable
internal fun UiEditorPanel(state: UiEditorState, width: Int, modifier: Modifier) {
    WingWindow("UI Editor", modifier) {
        Box(Modifier.fillMaxSize().padding(bottom = 1.dp)) {
            Column(
                Modifier.fillMaxSize()
                    .padding(start = 1.dp, end = 4.dp)
                    .clipToBounds()
                    .verticalScroll(state.scroll)
                    .padding(start = 4.dp, end = 3.dp, top = 6.dp, bottom = 8.dp)
            ) {
                EditorSections(state, width - 12)
            }
            Scrollbar(
                state.scroll,
                Modifier.align(Alignment.CenterEnd).padding(end = 1.dp).width(5.dp).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun EditorSections(state: UiEditorState, innerWidth: Int) {
    val target = colorTargets[state.colorTarget]

    EditorSection(state, "Presets") {
        val columns = if (innerWidth >= 210) 3 else 2
        val buttonWidth = (innerWidth - 3 * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            UiEditorPresets.all.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    row.forEach { preset -> PresetButton(preset, Modifier.width(buttonWidth.dp)) }
                }
            }
        }
    }

    EditorSection(
        state,
        "Colors",
        onReset = { UiEditorSettings.colorSettings.forEach { it.reset() } }
    ) {
        colorTargets.forEachIndexed { index, colorTarget ->
            ColorTargetRow(colorTarget, index == state.colorTarget) { state.colorTarget = index }
        }
    }

    EditorSection(state, "Channels", title = "${target.label} Channels") {
        repeat(3) { channel -> ChannelSlider(channel, target.setting) }
    }

    EditorSection(
        state,
        "Surfaces",
        onReset = { UiEditorSettings.surfaceSettings.forEach { it.reset() } }
    ) {
        UiEditorSettings.surfaceSettings.forEach { SliderComponent(it) }
    }

    EditorSection(
        state,
        "Layout",
        onReset = { UiEditorSettings.layoutSettings.forEach { it.reset() } }
    ) {
        UiEditorSettings.layoutSettings.forEach { SliderComponent(it) }
    }

    EditorSection(
        state,
        "Options",
        onReset = { UiEditorSettings.optionSettings.forEach { it.reset() } }
    ) {
        UiEditorSettings.optionSettings.forEach { BooleanComponent(it) }
    }

    TabButton(
        "Reset Theme",
        "Restore the default ClickGUI colors, surfaces, layout, and options.",
        Modifier.fillMaxWidth()
    ) {
        UiEditorSettings.reset()
    }
}

@Composable
private fun EditorSection(
    state: UiEditorState,
    id: String,
    title: String = id,
    onReset: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val collapsed = id in state.collapsed

    SectionHeader(
        title,
        collapsed,
        onToggle = { if (!state.collapsed.remove(id)) state.collapsed.add(id) },
        onReset = onReset
    )
    if (!collapsed) {
        content()
    }
    Spacer(Modifier.height(9.dp))
}

@Composable
private fun Scrollbar(scroll: ScrollState, modifier: Modifier) {
    val maximum = scroll.maxValue
    // maxValue is Int.MAX_VALUE until the content has been measured.
    if (maximum <= 0 || maximum == Int.MAX_VALUE) {
        return
    }

    val density = LocalDensity.current.density
    val (source, hovered) = rememberHover()
    var dragging by remember { mutableStateOf(false) }
    var grabOffset by remember { mutableStateOf(0f) }

    // All in GUI pixels.
    fun thumbHeight(track: Float): Float {
        return (track * track / (track + maximum / density)).coerceIn(minOf(12f, track), track)
    }

    fun thumbTop(track: Float): Float {
        return (track - thumbHeight(track)) * scroll.value / maximum
    }

    fun scrollTo(mouseY: Float, track: Float) {
        val travel = (track - thumbHeight(track)).coerceAtLeast(1f)
        val fraction = ((mouseY - grabOffset) / travel).coerceIn(0f, 1f)
        scroll.dispatchRawDelta(fraction * maximum - scroll.value)
    }

    Box(
        modifier
            .hoverable(source)
            .wingMouse(
                onDrag = { scrollTo(it.y, it.height) },
                onRelease = { dragging = false }
            ) { press ->
                if (!press.secondary) {
                    val top = thumbTop(press.height)
                    val size = thumbHeight(press.height)
                    grabOffset = if (press.y >= top && press.y < top + size) press.y - top else size / 2
                    dragging = true
                    scrollTo(press.y, press.height)
                }
                !press.secondary
            }
            .drawBehind {
                val highlighted = dragging || hovered
                fill(
                    2f,
                    0f,
                    4f,
                    drawHeight,
                    ClickGuiTheme.withAlpha(ClickGuiTheme.accent, if (highlighted) 0x3A else 0x24)
                )
                val top = thumbTop(drawHeight)
                fill(
                    2f,
                    top,
                    4f,
                    top + thumbHeight(drawHeight),
                    if (highlighted) ClickGuiTheme.textHeader else ClickGuiTheme.accent
                )
            }
    )
}
