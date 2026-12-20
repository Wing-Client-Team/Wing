package dev.wings.client.gui.components

import net.minecraft.client.input.MouseButtonEvent

enum class ClickAction {
    LEFT,
    MIDDLE,
    RIGHT,
    OTHER
}

fun MouseButtonEvent.clickAction(): ClickAction {
    return when {
        isLeftMouse() -> ClickAction.LEFT
        isRightMouse() -> ClickAction.RIGHT
        isMiddleMouse() -> ClickAction.MIDDLE
        else -> ClickAction.OTHER
    }
}
