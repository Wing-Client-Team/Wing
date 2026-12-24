package dev.wings.client.gui.editor.panel

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.tabs.TabButton
import dev.wings.client.gui.clickgui.tabs.renderWindowFrame
import dev.wings.client.gui.components.BooleanComponent
import dev.wings.client.gui.components.ClickAction
import dev.wings.client.gui.components.GuiComponent
import dev.wings.client.gui.components.SettingComponent
import dev.wings.client.gui.components.SliderComponent
import dev.wings.client.gui.components.TooltipInfo
import dev.wings.client.gui.editor.controls.ChannelSlider
import dev.wings.client.gui.editor.controls.ColorTargetRow
import dev.wings.client.gui.editor.controls.PresetButton
import dev.wings.client.gui.editor.controls.SectionHeader
import dev.wings.client.gui.editor.model.EditorColorTarget
import dev.wings.client.gui.editor.presets.UiEditorPresets
import dev.wings.client.gui.editor.settings.UiEditorSettings
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.math.roundToInt

// Scrollable controls panel for the UI Editor tab.
internal class UiEditorPanel {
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

    private var activeColorTarget = 0
    private val presetButtons = UiEditorPresets.all.map { preset -> PresetButton(preset) }
    private val colorRows = colorTargets.mapIndexed { index, target ->
        ColorTargetRow(target) { selectColorTarget(index) }
    }
    private val channelSliders = (0..2).map { channel -> ChannelSlider(channel) }

    private val surfaceControls: List<GuiComponent> = listOf(
        SliderComponent(UiEditorSettings.panelOpacity),
        SliderComponent(UiEditorSettings.windowOpacity),
        SliderComponent(UiEditorSettings.tabBarOpacity),
        SliderComponent(UiEditorSettings.tooltipOpacity),
        SliderComponent(UiEditorSettings.borderOpacity),
        SliderComponent(UiEditorSettings.backdropOpacity),
        SliderComponent(UiEditorSettings.glowStrength)
    )
    private val layoutControls: List<GuiComponent> = listOf(
        SliderComponent(UiEditorSettings.panelWidth),
        SliderComponent(UiEditorSettings.panelHeaderHeight),
        SliderComponent(UiEditorSettings.rowHeight),
        SliderComponent(UiEditorSettings.settingHeight),
        SliderComponent(UiEditorSettings.panelGap),
        SliderComponent(UiEditorSettings.screenMargin),
        SliderComponent(UiEditorSettings.bottomMargin)
    )
    private val optionControls: List<GuiComponent> = listOf(
        BooleanComponent(UiEditorSettings.showBorders),
        BooleanComponent(UiEditorSettings.showSeparators),
        BooleanComponent(UiEditorSettings.snowfall),
        BooleanComponent(UiEditorSettings.festiveDecorations)
    )

    private val sections = listOf(
        EditorSection(
            title = "Presets",
            controls = presetButtons,
            grid = true
        ),
        EditorSection(
            title = "Colors",
            controls = colorRows,
            onReset = { UiEditorSettings.colorSettings.forEach { it.reset() } }
        ),
        EditorSection(
            title = "Channels",
            controls = channelSliders,
            dynamicTitle = { "${colorTargets[activeColorTarget].label} Channels" }
        ),
        EditorSection(
            title = "Surfaces",
            controls = surfaceControls,
            onReset = { UiEditorSettings.surfaceSettings.forEach { it.reset() } }
        ),
        EditorSection(
            title = "Layout",
            controls = layoutControls,
            onReset = { UiEditorSettings.layoutSettings.forEach { it.reset() } }
        ),
        EditorSection(
            title = "Options",
            controls = optionControls,
            onReset = { UiEditorSettings.optionSettings.forEach { it.reset() } }
        )
    )

    private val headers = sections.map { section ->
        SectionHeader({ section.displayTitle() }, section.onReset)
    }

    private val allControls: List<GuiComponent> = buildList {
        addAll(presetButtons)
        addAll(colorRows)
        addAll(channelSliders)
        addAll(surfaceControls)
        addAll(layoutControls)
        addAll(optionControls)
    }
    private val interactiveControls = mutableListOf<GuiComponent>()

    private val resetThemeButton = TabButton(
        "Reset Theme",
        "Restore the default ClickGUI colors, surfaces, layout, and options."
    ) {
        UiEditorSettings.reset()
    }

    private var editorX = 0
    private var editorY = 0
    private var editorWidth = 0
    private var editorHeight = 0
    private var viewportTop = 0
    private var viewportBottom = 0
    private var contentHeight = 0
    private var scroll = 0
    private var maxScroll = 0
    private var scrollbarDragging = false
    private var scrollbarGrabOffset = 0
    private var scrollbarThumbY = 0
    private var scrollbarThumbHeight = 0

    init {
        selectColorTarget(0)
    }

    fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int,
        x: Int,
        y: Int,
        width: Int,
        height: Int
    ) {
        editorX = x
        editorY = y
        editorWidth = width
        editorHeight = height
        layout()

        renderWindowFrame(graphics, font, editorX, editorY, editorWidth, editorHeight, "UI Editor")
        if (viewportBottom <= viewportTop) {
            return
        }

        graphics.enableScissor(editorX + 1, viewportTop, viewportRight(), viewportBottom)
        sections.forEachIndexed { index, section ->
            val header = headers[index]
            header.render(graphics, font, mouseX, mouseY)
            if (!header.collapsed) {
                section.controls.forEach { component ->
                    component.render(graphics, font, mouseX, mouseY)
                }
            }
        }
        resetThemeButton.render(graphics, font, mouseX, mouseY)
        graphics.disableScissor()

        renderScrollbar(graphics, mouseX, mouseY)
    }

    fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (action == ClickAction.LEFT && isOverScrollbar(mouseX, mouseY)) {
            scrollbarDragging = true
            val onThumb = mouseY >= scrollbarThumbY && mouseY < scrollbarThumbY + scrollbarThumbHeight
            scrollbarGrabOffset = if (onThumb) {
                mouseY - scrollbarThumbY
            } else {
                scrollbarThumbHeight / 2
            }
            updateScrollFromMouse(mouseY)
            return true
        }

        if (!isInViewport(mouseX, mouseY)) {
            return false
        }

        for (header in headers) {
            if (header.mouseClicked(mouseX, mouseY, action)) {
                layout()
                return true
            }
        }

        if (interactiveControls.any { component -> component.mouseClicked(mouseX, mouseY, action) }) {
            return true
        }
        return resetThemeButton.mouseClicked(mouseX, mouseY, action)
    }

    fun mouseDragged(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (scrollbarDragging && action == ClickAction.LEFT) {
            updateScrollFromMouse(mouseY)
            return true
        }
        return interactiveControls.any { component -> component.mouseDragged(mouseX, mouseY, action) }
    }

    fun mouseReleased(mouseX: Int, mouseY: Int, action: ClickAction) {
        scrollbarDragging = false
        allControls.forEach { component -> component.mouseReleased(mouseX, mouseY, action) }
    }

    fun mouseScrolled(mouseX: Int, mouseY: Int, vertical: Double): Boolean {
        if (maxScroll <= 0 || !isInEditorPanel(mouseX, mouseY)) {
            return false
        }

        scroll = (scroll - (vertical * 18.0).toInt()).coerceIn(0, maxScroll)
        layout()
        return true
    }

    fun tooltipAt(mouseX: Int, mouseY: Int): TooltipInfo? {
        if (!isInViewport(mouseX, mouseY)) {
            return null
        }

        for (header in headers) {
            if (!header.isHovered(mouseX, mouseY)) {
                continue
            }
            header.tooltip(mouseX, mouseY)?.let { tooltip -> return tooltip }
        }

        for (component in interactiveControls) {
            if (!component.isHovered(mouseX, mouseY)) {
                continue
            }
            val tooltip = when (component) {
                is PresetButton -> component.tooltip()
                is ColorTargetRow -> component.tooltip()
                is ChannelSlider -> component.tooltip()
                is SettingComponent<*> -> component.tooltip()
                else -> null
            }
            if (tooltip != null) {
                return tooltip
            }
        }

        if (resetThemeButton.contains(mouseX, mouseY)) {
            return resetThemeButton.tooltip()
        }
        return null
    }

    private fun layout() {
        viewportTop = editorY + ClickGuiTheme.panelHeader + 1
        viewportBottom = editorY + editorHeight - 1
        val viewportHeight = (viewportBottom - viewportTop).coerceAtLeast(0)
        val innerX = editorX + 5
        val innerWidth = (editorWidth - 12).coerceAtLeast(1)
        val contentStartY = viewportTop - scroll

        interactiveControls.clear()
        var cursor = 6
        sections.forEachIndexed { index, section ->
            val header = headers[index]
            header.layout(innerX, contentStartY + cursor, innerWidth)
            cursor += header.height
            if (!header.collapsed) {
                if (section.grid) {
                    val controls = section.controls
                    val columns = if (innerWidth >= 210) 3 else 2
                    val gap = 3
                    val controlHeight = controls.firstOrNull()?.height ?: 15
                    val controlWidth = (innerWidth - gap * (columns - 1)) / columns
                    val rows = (controls.size + columns - 1) / columns
                    controls.forEachIndexed { controlIndex, control ->
                        control.layout(
                            innerX + (controlIndex % columns) * (controlWidth + gap),
                            contentStartY + cursor + (controlIndex / columns) * (controlHeight + gap),
                            controlWidth
                        )
                    }
                    cursor += rows * controlHeight +
                        (rows - 1).coerceAtLeast(0) * gap
                    interactiveControls += controls
                } else {
                    section.controls.forEach { component ->
                        component.layout(innerX, contentStartY + cursor, innerWidth)
                        cursor += component.height
                    }
                    interactiveControls += section.controls
                }
            }
            cursor += 9
        }

        resetThemeButton.layout(innerX, contentStartY + cursor, innerWidth)
        cursor += resetThemeButton.height + 8

        val newContentHeight = cursor
        val newMaxScroll = (newContentHeight - viewportHeight).coerceAtLeast(0)
        if (scroll > newMaxScroll) {
            scroll = newMaxScroll
            layout()
            return
        }

        contentHeight = newContentHeight
        maxScroll = newMaxScroll
    }

    private fun selectColorTarget(index: Int) {
        activeColorTarget = index
        colorRows.forEachIndexed { rowIndex, row ->
            row.selected = rowIndex == index
        }
        val setting = colorTargets[index].setting
        channelSliders.forEach { slider -> slider.target = setting }
    }

    private fun renderScrollbar(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (maxScroll <= 0) {
            scrollbarThumbHeight = 0
            return
        }

        val trackHeight = (viewportBottom - viewportTop).coerceAtLeast(1)
        val thumbHeight = (trackHeight * trackHeight / contentHeight.coerceAtLeast(1))
            .coerceIn(12, trackHeight)
        val thumbY = viewportTop +
            ((trackHeight - thumbHeight) * (scroll.toFloat() / maxScroll)).roundToInt()
        val trackX = editorX + editorWidth - 4
        scrollbarThumbY = thumbY
        scrollbarThumbHeight = thumbHeight

        val highlighted = scrollbarDragging || isOverScrollbar(mouseX, mouseY)
        graphics.fill(
            trackX,
            viewportTop,
            trackX + 2,
            viewportBottom,
            ClickGuiTheme.withAlpha(ClickGuiTheme.accent, if (highlighted) 0x3A else 0x24)
        )
        graphics.fill(
            trackX,
            thumbY,
            trackX + 2,
            thumbY + thumbHeight,
            if (highlighted) ClickGuiTheme.textHeader else ClickGuiTheme.accent
        )
    }

    private fun updateScrollFromMouse(mouseY: Int) {
        if (maxScroll <= 0) {
            return
        }

        val trackHeight = (viewportBottom - viewportTop).coerceAtLeast(1)
        val travel = (trackHeight - scrollbarThumbHeight).coerceAtLeast(1)
        val thumbTop = (mouseY - scrollbarGrabOffset)
            .coerceIn(viewportTop, viewportTop + travel)
        val fraction = (thumbTop - viewportTop).toDouble() / travel
        scroll = (fraction * maxScroll).roundToInt().coerceIn(0, maxScroll)
        layout()
    }

    private fun isOverScrollbar(x: Int, y: Int): Boolean {
        return maxScroll > 0 &&
            x >= editorX + editorWidth - 6 && x < editorX + editorWidth - 1 &&
            y >= viewportTop && y < viewportBottom
    }

    private fun isInEditorPanel(x: Int, y: Int): Boolean {
        return editorWidth > 0 && editorHeight > 0 &&
            x >= editorX && x < editorX + editorWidth &&
            y >= editorY && y < editorY + editorHeight
    }

    private fun viewportRight(): Int = editorX + editorWidth - 4

    private fun isInViewport(x: Int, y: Int): Boolean {
        return editorWidth > 0 &&
            x >= editorX + 1 && x < viewportRight() &&
            y >= viewportTop && y < viewportBottom
    }

    private class EditorSection(
        val title: String,
        val controls: List<GuiComponent>,
        val grid: Boolean = false,
        val dynamicTitle: (() -> String)? = null,
        val onReset: (() -> Unit)? = null
    ) {
        fun displayTitle(): String = dynamicTitle?.invoke() ?: title
    }
}
