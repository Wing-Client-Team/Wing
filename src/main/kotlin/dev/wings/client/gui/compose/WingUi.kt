package dev.wings.client.gui.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.clickgui.tabs.ClickGuiTab
import dev.wings.client.gui.clickgui.tabs.ClickGuiTabs
import dev.wings.client.gui.components.KeybindCapture
import dev.wings.client.gui.components.TooltipInfo
import org.polyfrost.compose.text.MinecraftFontFamily
import org.polyfrost.compose.text.MinecraftTextShadow
import org.polyfrost.compose.text.minecraftFontSize

private val LocalWingFontSize = staticCompositionLocalOf<TextUnit> { error("WingRoot is missing") }
private val LocalWingTooltips = staticCompositionLocalOf<WingTooltips> { error("WingShell is missing") }

private class WingTooltips {
    var current by mutableStateOf<TooltipInfo?>(null)
}

// Inside this, 1.dp is one Minecraft GUI pixel, whatever scale PolyCompose itself picked.
// Minecraft text stays 8 GUI pixels tall, so it scales with the GUI scale like the rest.
@Composable
private fun WingRoot(guiWidth: Int, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = Density(constraints.maxWidth.toFloat() / guiWidth.coerceAtLeast(1), 1f)
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalWingFontSize provides minecraftFontSize(),
            content = content
        )
    }
}

@Composable
fun wingText(argb: Int) = TextStyle(
    color = Color(argb),
    fontFamily = MinecraftFontFamily,
    fontSize = LocalWingFontSize.current,
    shadow = MinecraftTextShadow
)

/** A single line of Minecraft text, clipped if it does not fit. */
@Composable
fun WingText(text: String, argb: Int, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier,
        style = wingText(argb),
        overflow = TextOverflow.Clip,
        softWrap = false,
        maxLines = 1
    )
}

// Drawing helpers that work in GUI pixels.
val DrawScope.drawWidth: Float get() = size.width / density
val DrawScope.drawHeight: Float get() = size.height / density

fun DrawScope.fill(left: Float, top: Float, right: Float, bottom: Float, argb: Int) {
    if (right <= left || bottom <= top) return
    drawRect(
        Color(argb),
        Offset(left * density, top * density),
        Size((right - left) * density, (bottom - top) * density)
    )
}

/** A filled box with a one pixel border drawn just outside it. */
fun Modifier.wingFrame(body: Int, border: Int): Modifier = drawBehind {
    fill(-1f, -1f, drawWidth + 1, drawHeight + 1, border)
    fill(0f, 0f, drawWidth, drawHeight, body)
}

/** A mouse position in GUI pixels, relative to the element that received it. */
data class WingMouse(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val secondary: Boolean
)

// Left and right presses, plus left-button drags. Returning true from onPress
// consumes the press so that parents ignore it.
@Composable
fun Modifier.wingMouse(
    onDrag: (WingMouse) -> Unit = {},
    onRelease: () -> Unit = {},
    onPress: (WingMouse) -> Boolean
): Modifier {
    val press by rememberUpdatedState(onPress)
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)

    return pointerInput(Unit) {
        awaitPointerEventScope {
            var held = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: continue
                val primary = event.buttons.isPrimaryPressed
                val secondary = event.buttons.isSecondaryPressed
                val mouse = WingMouse(
                    change.position.x / density,
                    change.position.y / density,
                    size.width / density,
                    size.height / density,
                    secondary
                )

                when (event.type) {
                    PointerEventType.Press ->
                        if (!change.isConsumed && (primary || secondary) && press(mouse)) {
                            change.consume()
                            held = !secondary
                        }

                    PointerEventType.Move -> if (held) {
                        drag(mouse)
                        change.consume()
                    }

                    PointerEventType.Release -> if (held && !primary) {
                        held = false
                        release()
                    }
                }
            }
        }
    }
}

/** Watches presses after the children have had them, without consuming anything. */
@Composable
fun Modifier.afterPress(action: (handledByChild: Boolean) -> Unit): Modifier {
    val current by rememberUpdatedState(action)

    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press) {
                    current(event.changes.any { it.isConsumed })
                }
            }
        }
    }
}

/** Hover state for one element. Its tooltip, if any, shows while it is hovered. */
@Composable
fun rememberHover(tooltip: TooltipInfo? = null): Pair<MutableInteractionSource, Boolean> {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val tooltips = LocalWingTooltips.current

    if (hovered && tooltip != null) {
        DisposableEffect(tooltip) {
            tooltips.current = tooltip
            onDispose {
                if (tooltips.current === tooltip) tooltips.current = null
            }
        }
    }
    return source to hovered
}

/** Backdrop, tab bar and tooltips shared by every tab screen. */
@Composable
fun WingShell(
    current: ClickGuiTab,
    guiWidth: Int,
    guiHeight: Int,
    tooltipsAllowed: () -> Boolean,
    content: @Composable () -> Unit
) {
    WingRoot(guiWidth) {
        val tooltips = remember { WingTooltips() }
        var mouse by remember { mutableStateOf(Offset.Zero) }
        val metrics = ClickGuiTheme.tabMetrics(guiWidth, guiHeight)

        CompositionLocalProvider(LocalWingTooltips provides tooltips) {
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.firstOrNull()?.let { mouse = it.position / density }
                            }
                        }
                    }
                    .background(Color(ClickGuiTheme.screenTint))
                    .background(screenGradient())
            ) {
                content()
                WingTabBar(
                    current,
                    metrics,
                    Modifier.align(Alignment.TopCenter).padding(top = metrics.barTop.dp)
                )

                val tooltip = tooltips.current
                if (tooltip != null &&
                    ClickGuiSettings.tooltips.value &&
                    KeybindCapture.active == null &&
                    tooltipsAllowed()
                ) {
                    WingTooltip(tooltip, guiWidth) { mouse }
                }
            }
        }
    }
}

fun screenGradient(): Brush = Brush.verticalGradient(
    listOf(
        Color(ClickGuiTheme.withAlpha(ClickGuiTheme.accent, 0)),
        Color(ClickGuiTheme.screenGradient)
    )
)

@Composable
fun WingTabBar(
    current: ClickGuiTab,
    metrics: ClickGuiTheme.TabMetrics,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .wingFrame(ClickGuiTheme.tabBarBackground, ClickGuiTheme.panelBorder)
            .height(metrics.barHeight.dp)
            .padding(horizontal = metrics.barPadding.dp),
        horizontalArrangement = Arrangement.spacedBy(metrics.gap.dp)
    ) {
        ClickGuiTabs.visible.forEach { tab ->
            key(tab) {
                val active = tab === current
                val (source, hovered) = rememberHover(TooltipInfo(tab.name, tab.description))
                val hover by animateFloatAsState(if (hovered) 1f else 0f, tween(60))

                Box(
                    Modifier.fillMaxHeight()
                        .hoverable(source)
                        .wingMouse { press ->
                            if (!press.secondary && !active) {
                                KeybindCapture.cancel()
                                ClickGuiTabs.open(tab)
                            }
                            true
                        }
                        .drawBehind {
                            if (active) {
                                fill(0f, 0f, drawWidth, drawHeight, ClickGuiTheme.tabActive)
                                fill(
                                    0f,
                                    drawHeight - metrics.underline,
                                    drawWidth,
                                    drawHeight,
                                    ClickGuiTheme.accent
                                )
                            } else if (hover > 0.01f) {
                                fill(
                                    0f,
                                    0f,
                                    drawWidth,
                                    drawHeight,
                                    ClickGuiTheme.withAlpha(ClickGuiTheme.tabHover, (0x1F * hover).toInt())
                                )
                            }
                        }
                        .padding(horizontal = metrics.tabPadding.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WingText(
                        tab.name,
                        when {
                            active -> ClickGuiTheme.textHeader
                            hovered -> ClickGuiTheme.textEnabled
                            else -> ClickGuiTheme.textMuted
                        }
                    )
                }
            }
        }
    }
}

// Follows the mouse and stays on screen. It has no pointer input, so it never blocks clicks.
@Composable
private fun WingTooltip(info: TooltipInfo, guiWidth: Int, mouse: () -> Offset) {
    Box(
        Modifier.layout { measurable, constraints ->
            val maxWidth = minOf(184, maxOf(54, guiWidth - 8)).dp.roundToPx()
            val box = measurable.measure(Constraints(maxWidth = maxWidth))
            val margin = 4.dp.roundToPx()

            layout(constraints.maxWidth, constraints.maxHeight) {
                val x = (mouse().x + 10).dp.roundToPx()
                val y = (mouse().y + 12).dp.roundToPx()
                box.place(
                    x.coerceIn(margin, maxOf(margin, constraints.maxWidth - box.width - margin)),
                    y.coerceIn(margin, maxOf(margin, constraints.maxHeight - box.height - margin))
                )
            }
        }
    ) {
        Column(
            Modifier.wingFrame(ClickGuiTheme.tooltipBackground, ClickGuiTheme.tooltipBorder)
                .padding(start = 7.dp, end = 7.dp, top = 4.dp, bottom = 3.dp)
        ) {
            BasicText(info.title, style = wingText(ClickGuiTheme.textHeader))
            if (info.description.isNotBlank()) {
                BasicText(info.description, style = wingText(ClickGuiTheme.textMuted))
            }
        }
    }
}
